package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.RemindFlowRepository
import com.example.data.SimulationData
import com.example.data.local.MessageTemplateEntity
import com.example.data.local.ReminderScheduleEntity
import com.example.data.local.ReminderStatus
import com.example.data.model.AppointmentItem
import com.example.data.model.AppointmentSource
import com.example.data.model.DeviceCalendarInfo
import com.example.data.model.ResolvedContact
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.WhatsAppVariant
import com.example.reminder.DateTimeFormats
import com.example.reminder.TemplateRenderer
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab(val route: String) {
    SCHEDULE("schedule"),
    TEMPLATES("templates"),
    QUEUE("queue"),
    SETTINGS("settings"),
}

enum class ScheduleFilter(val label: String) {
    ALL("All"),
    READY("Ready"),
    SCHEDULED("Scheduled"),
    NEEDS_PHONE("Needs Phone"),
    SENT("Sent"),
}

enum class QueueFilter(val label: String) {
    ACTIVE("Upcoming & Due"),
    SENT("Sent"),
    ALL("All"),
}

data class PermissionSnapshot(
    val hasCalendar: Boolean = false,
    val hasContacts: Boolean = false,
    val hasNotifications: Boolean = false,
    val canExactAlarm: Boolean = false,
)

data class SimulatedNotificationBanner(
    val schedule: ReminderScheduleEntity,
    val renderedMessage: String,
)

data class MainUiState(
    val appointments: List<AppointmentItem> = emptyList(),
    val calendars: List<DeviceCalendarInfo> = emptyList(),
    val templates: List<MessageTemplateEntity> = emptyList(),
    val reminders: List<ReminderScheduleEntity> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val installedWhatsApp: List<WhatsAppVariant> = emptyList(),
    val searchQuery: String = "",
    val selectedScheduleFilter: ScheduleFilter = ScheduleFilter.ALL,
    val selectedDateMillis: Long? = null,
    val selectedQueueFilter: QueueFilter = QueueFilter.ACTIVE,
    val isSyncing: Boolean = false,
    val lastSyncedAtMillis: Long? = null,
    val isSimulationMode: Boolean = false,
    val simulatedNotification: SimulatedNotificationBanner? = null,
) {
    val defaultTemplate: MessageTemplateEntity?
        get() = templates.firstOrNull { it.isDefault } ?: templates.firstOrNull()

    val upcomingCount: Int
        get() = appointments.size

    val scheduledCount: Int
        get() = reminders.count { it.status == ReminderStatus.SCHEDULED.name || it.status == ReminderStatus.DUE.name }

    val dueCount: Int
        get() = reminders.count { it.status == ReminderStatus.DUE.name }

    val needsPhoneCount: Int
        get() = appointments.count { !it.hasContactPhone && it.reminderStatus != ReminderStatus.SENT }

    val filteredAppointments: List<AppointmentItem>
        get() {
            val q = searchQuery.trim().lowercase()
            return appointments.filter { item ->
                val matchesQuery = q.isBlank() ||
                    item.title.lowercase().contains(q) ||
                    item.effectiveContactName.lowercase().contains(q) ||
                    item.effectivePhone.contains(q) ||
                    item.location.lowercase().contains(q) ||
                    item.calendarName.lowercase().contains(q)
                val matchesFilter = when (selectedScheduleFilter) {
                    ScheduleFilter.ALL -> true
                    ScheduleFilter.READY -> item.hasContactPhone &&
                        (item.reminderStatus == null || item.reminderStatus == ReminderStatus.DUE)
                    ScheduleFilter.SCHEDULED -> item.reminderStatus == ReminderStatus.SCHEDULED ||
                        item.reminderStatus == ReminderStatus.DUE
                    ScheduleFilter.NEEDS_PHONE -> !item.hasContactPhone
                    ScheduleFilter.SENT -> item.reminderStatus == ReminderStatus.SENT
                }
                val matchesDate = selectedDateMillis == null ||
                    DateTimeFormats.startOfDay(item.startTimeMillis) == DateTimeFormats.startOfDay(selectedDateMillis)
                matchesQuery && matchesFilter && matchesDate
            }
        }

    val filteredReminders: List<ReminderScheduleEntity>
        get() = when (selectedQueueFilter) {
            QueueFilter.ACTIVE -> reminders.filter {
                it.status == ReminderStatus.SCHEDULED.name || it.status == ReminderStatus.DUE.name
            }.sortedBy { it.scheduledAtMillis }
            QueueFilter.SENT -> reminders.filter {
                it.status == ReminderStatus.SENT.name
            }.sortedByDescending { it.sentAtMillis ?: it.updatedAtMillis }
            QueueFilter.ALL -> reminders.sortedBy { it.scheduledAtMillis }
        }
}

sealed interface UiEvent {
    data class ShowMessage(val text: String) : UiEvent
}

private data class SyncState(
    val googleEvents: List<AppointmentItem> = emptyList(),
    val calendars: List<DeviceCalendarInfo> = emptyList(),
    val isSyncing: Boolean = false,
    val lastSyncedAtMillis: Long? = null,
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val installedWhatsApp: List<WhatsAppVariant> = emptyList(),
)

private data class FilterState(
    val searchQuery: String = "",
    val scheduleFilter: ScheduleFilter = ScheduleFilter.ALL,
    val selectedDateMillis: Long? = null,
    val queueFilter: QueueFilter = QueueFilter.ACTIVE,
)

private data class SimulationState(
    val enabled: Boolean = true,
    val events: List<AppointmentItem> = emptyList(),
    val reminders: List<ReminderScheduleEntity> = emptyList(),
    val calendars: List<DeviceCalendarInfo> = emptyList(),
    val notificationBanner: SimulatedNotificationBanner? = null,
)

class MainViewModel(private val repository: RemindFlowRepository) : ViewModel() {

    private val syncState = MutableStateFlow(SyncState())
    private val filterState = MutableStateFlow(FilterState())
    private val simulationState = MutableStateFlow(SimulationState())
    private val _events = MutableSharedFlow<UiEvent>()
    val events = _events.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        combine(
            repository.localAppointmentsFlow,
            repository.remindersFlow,
            repository.templatesFlow,
            repository.preferencesFlow,
        ) { local, reminders, templates, prefs ->
            Quad(local, reminders, templates, prefs)
        },
        combine(syncState, filterState, simulationState) { s, f, sim ->
            Triple(s, f, sim)
        },
    ) { (localEntities, realReminders, templates, prefs), (sync, filters, sim) ->
        if (sim.enabled) {
            val reminderMap = sim.reminders.associateBy { it.appointmentKey }
            val mergedSim = sim.events.map { ev -> ev.copy(reminder = reminderMap[ev.key]) }
                .sortedBy { it.startTimeMillis }

            MainUiState(
                appointments = mergedSim,
                calendars = sim.calendars,
                templates = templates,
                reminders = sim.reminders,
                preferences = prefs,
                permissions = sync.permissions,
                installedWhatsApp = sync.installedWhatsApp,
                searchQuery = filters.searchQuery,
                selectedScheduleFilter = filters.scheduleFilter,
                selectedDateMillis = filters.selectedDateMillis,
                selectedQueueFilter = filters.queueFilter,
                isSyncing = false,
                lastSyncedAtMillis = sync.lastSyncedAtMillis ?: System.currentTimeMillis(),
                isSimulationMode = true,
                simulatedNotification = sim.notificationBanner,
            )
        } else {
            val reminderMap = realReminders.associateBy { it.appointmentKey }
            val mergedGoogle = sync.googleEvents.map { ev ->
                ev.copy(reminder = reminderMap[ev.key])
            }
            val mergedLocal = localEntities.map { entity ->
                repository.mapLocalToAppointmentItem(entity, reminderMap["local_${entity.id}"])
            }
            val allAppointments = (mergedGoogle + mergedLocal).sortedBy { it.startTimeMillis }

            MainUiState(
                appointments = allAppointments,
                calendars = sync.calendars,
                templates = templates,
                reminders = realReminders,
                preferences = prefs,
                permissions = sync.permissions,
                installedWhatsApp = sync.installedWhatsApp,
                searchQuery = filters.searchQuery,
                selectedScheduleFilter = filters.scheduleFilter,
                selectedDateMillis = filters.selectedDateMillis,
                selectedQueueFilter = filters.queueFilter,
                isSyncing = sync.isSyncing,
                lastSyncedAtMillis = sync.lastSyncedAtMillis,
                isSimulationMode = false,
                simulatedNotification = null,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState(isSimulationMode = true),
    )

    init {
        viewModelScope.launch {
            repository.ensureSeedTemplates()
            val templates = repository.templatesFlow.first()
            val (events, reminders) = SimulationData.appointments(templates)
            simulationState.update {
                it.copy(
                    enabled = true,
                    events = events,
                    reminders = reminders,
                    calendars = SimulationData.calendars(),
                )
            }
            refreshEnvironmentAndSync()
        }
    }

    fun setSimulationMode(enabled: Boolean) {
        if (enabled) {
            viewModelScope.launch {
                val templates = uiState.value.templates
                val (events, reminders) = SimulationData.appointments(templates)
                simulationState.update {
                    it.copy(
                        enabled = true,
                        events = events,
                        reminders = reminders,
                        calendars = SimulationData.calendars(),
                        notificationBanner = null,
                    )
                }
                _events.emit(UiEvent.ShowMessage("Simulation mode enabled with sample appointments."))
            }
        } else {
            simulationState.update { it.copy(enabled = false, notificationBanner = null) }
            syncCalendar()
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Switched to live Google Calendar data."))
            }
        }
    }

    fun triggerSimulatedNotification() {
        val sim = simulationState.value
        if (!sim.enabled) return
        val candidate = sim.reminders.firstOrNull { it.status == ReminderStatus.DUE.name }
            ?: sim.reminders.firstOrNull { it.status == ReminderStatus.SCHEDULED.name }
            ?: sim.reminders.firstOrNull()
        if (candidate == null) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("No simulated reminders to preview."))
            }
            return
        }
        val rendered = resolveMessageForSchedule(candidate)
        simulationState.update {
            it.copy(notificationBanner = SimulatedNotificationBanner(candidate, rendered))
        }
    }

    fun dismissSimulatedNotification() {
        simulationState.update { it.copy(notificationBanner = null) }
    }

    fun updatePermissions(snapshot: PermissionSnapshot) {
        val hadCalendar = syncState.value.permissions.hasCalendar
        val hadContacts = syncState.value.permissions.hasContacts
        syncState.update {
            it.copy(
                permissions = snapshot,
                installedWhatsApp = repository.installedWhatsAppVariants(),
            )
        }
        if (!simulationState.value.enabled &&
            ((!hadCalendar && snapshot.hasCalendar) || (!hadContacts && snapshot.hasContacts))
        ) {
            syncCalendar()
        }
    }

    fun refreshEnvironmentAndSync() {
        syncState.update {
            it.copy(installedWhatsApp = repository.installedWhatsAppVariants())
        }
        syncCalendar()
    }

    fun syncCalendar() {
        if (simulationState.value.enabled) {
            viewModelScope.launch {
                syncState.update { it.copy(lastSyncedAtMillis = System.currentTimeMillis()) }
                _events.emit(UiEvent.ShowMessage("Simulated Google Calendar refreshed."))
            }
            return
        }
        viewModelScope.launch {
            syncState.update { it.copy(isSyncing = true) }
            try {
                val prefs = uiState.value.preferences
                val calendars = repository.loadCalendars()
                val events = repository.syncGoogleCalendarEvents(prefs)
                syncState.update {
                    it.copy(
                        calendars = calendars,
                        googleEvents = events,
                        isSyncing = false,
                        lastSyncedAtMillis = if (it.permissions.hasCalendar) System.currentTimeMillis() else it.lastSyncedAtMillis,
                    )
                }
            } catch (_: Exception) {
                syncState.update { it.copy(isSyncing = false) }
                _events.emit(UiEvent.ShowMessage("Couldn't refresh calendar right now."))
            }
        }
    }

    fun setSearchQuery(query: String) {
        filterState.update { it.copy(searchQuery = query) }
    }

    fun setScheduleFilter(filter: ScheduleFilter) {
        filterState.update { it.copy(scheduleFilter = filter) }
    }

    fun setSelectedDate(dateMillis: Long?) {
        filterState.update { it.copy(selectedDateMillis = dateMillis) }
    }

    fun setQueueFilter(filter: QueueFilter) {
        filterState.update { it.copy(queueFilter = filter) }
    }

    fun createLocalAppointment(
        title: String,
        location: String,
        description: String,
        startTimeMillis: Long,
        endTimeMillis: Long,
        clientName: String,
        clientPhone: String,
        autoScheduleReminder: Boolean,
    ) {
        if (simulationState.value.enabled) {
            val simId = System.currentTimeMillis()
            val key = "sim_custom_$simId"
            val newItem = AppointmentItem(
                key = key,
                localId = simId,
                title = title.trim(),
                description = description.trim(),
                location = location.trim(),
                startTimeMillis = startTimeMillis,
                endTimeMillis = endTimeMillis,
                calendarName = "My Appointments",
                source = AppointmentSource.LOCAL,
                resolvedContact = ResolvedContact(clientName.trim(), clientPhone.trim(), source = "manual"),
            )
            val newReminder = if (autoScheduleReminder) {
                val prefs = uiState.value.preferences
                val template = uiState.value.defaultTemplate
                val scheduledAt = (startTimeMillis - prefs.defaultLeadMinutes * 60_000L)
                    .coerceAtLeast(System.currentTimeMillis() + 60_000L)
                ReminderScheduleEntity(
                    appointmentKey = key,
                    sourceTitle = newItem.title,
                    appointmentStartMillis = startTimeMillis,
                    appointmentEndMillis = endTimeMillis,
                    location = newItem.location,
                    calendarName = newItem.calendarName,
                    contactName = clientName.trim(),
                    phoneNumber = clientPhone.trim(),
                    templateId = template?.id,
                    scheduledAtMillis = scheduledAt,
                    leadPreset = leadPresetForMinutes(prefs.defaultLeadMinutes),
                    status = ReminderStatus.SCHEDULED.name,
                    isAutoEnabled = true,
                )
            } else null

            simulationState.update { sim ->
                sim.copy(
                    events = sim.events + newItem,
                    reminders = if (newReminder != null) sim.reminders + newReminder else sim.reminders,
                )
            }
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Simulated appointment added."))
            }
            return
        }

        viewModelScope.launch {
            val id = repository.createLocalAppointment(
                title = title,
                location = location,
                description = description,
                startTimeMillis = startTimeMillis,
                endTimeMillis = endTimeMillis,
                clientName = clientName,
                clientPhone = clientPhone,
            )
            if (autoScheduleReminder) {
                val prefs = uiState.value.preferences
                val template = uiState.value.defaultTemplate
                val scheduledAt = (startTimeMillis - prefs.defaultLeadMinutes * 60_000L)
                    .coerceAtLeast(System.currentTimeMillis() + 60_000L)
                val item = AppointmentItem(
                    key = "local_$id",
                    localId = id,
                    title = title.trim(),
                    description = description.trim(),
                    location = location.trim(),
                    startTimeMillis = startTimeMillis,
                    endTimeMillis = endTimeMillis,
                    calendarName = "My Appointments",
                    source = AppointmentSource.LOCAL,
                    resolvedContact = ResolvedContact(clientName.trim(), clientPhone.trim()),
                )
                val body = template?.body ?: "Hi {name}, reminder for {title} on {date} at {time}."
                val rendered = TemplateRenderer.render(body, item, clientName, clientPhone)
                repository.saveReminder(
                    appointment = item,
                    contactName = clientName,
                    phoneNumber = clientPhone,
                    templateId = template?.id,
                    customMessage = null,
                    scheduledAtMillis = scheduledAt,
                    leadPreset = leadPresetForMinutes(prefs.defaultLeadMinutes),
                    isAutoEnabled = true,
                    renderedMessage = rendered,
                )
            }
            _events.emit(UiEvent.ShowMessage("Appointment saved."))
        }
    }

    fun deleteLocalAppointment(localId: Long) {
        if (simulationState.value.enabled) {
            val key = "sim_custom_$localId"
            simulationState.update { sim ->
                sim.copy(
                    events = sim.events.filterNot { it.localId == localId },
                    reminders = sim.reminders.filterNot { it.appointmentKey == key },
                )
            }
            viewModelScope.launch { _events.emit(UiEvent.ShowMessage("Simulated appointment removed.")) }
            return
        }
        viewModelScope.launch {
            repository.deleteLocalAppointment(localId)
            _events.emit(UiEvent.ShowMessage("Appointment removed."))
        }
    }

    suspend fun resolvePickedContact(uri: Uri): ResolvedContact? =
        repository.resolvePickedContact(uri)

    fun saveReminder(
        appointment: AppointmentItem,
        contactName: String,
        phoneNumber: String,
        templateId: Long?,
        customMessage: String?,
        scheduledAtMillis: Long,
        leadPreset: String,
        isAutoEnabled: Boolean,
        renderedMessage: String,
    ) {
        if (simulationState.value.enabled) {
            val status = if (scheduledAtMillis <= System.currentTimeMillis()) {
                ReminderStatus.DUE.name
            } else {
                ReminderStatus.SCHEDULED.name
            }
            val entity = ReminderScheduleEntity(
                appointmentKey = appointment.key,
                sourceTitle = appointment.title,
                appointmentStartMillis = appointment.startTimeMillis,
                appointmentEndMillis = appointment.endTimeMillis,
                location = appointment.location,
                calendarName = appointment.calendarName,
                contactName = contactName.trim(),
                phoneNumber = phoneNumber.trim(),
                templateId = templateId,
                customMessage = customMessage?.takeIf { it.isNotBlank() },
                scheduledAtMillis = scheduledAtMillis,
                leadPreset = leadPreset,
                status = status,
                isAutoEnabled = isAutoEnabled,
                sentAtMillis = null,
                updatedAtMillis = System.currentTimeMillis(),
            )
            simulationState.update { sim ->
                val without = sim.reminders.filterNot { it.appointmentKey == appointment.key }
                sim.copy(reminders = without + entity)
            }
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Simulated reminder scheduled."))
            }
            return
        }

        viewModelScope.launch {
            repository.saveReminder(
                appointment = appointment,
                contactName = contactName,
                phoneNumber = phoneNumber,
                templateId = templateId,
                customMessage = customMessage,
                scheduledAtMillis = scheduledAtMillis,
                leadPreset = leadPreset,
                isAutoEnabled = isAutoEnabled,
                renderedMessage = renderedMessage,
            )
            _events.emit(UiEvent.ShowMessage(if (isAutoEnabled) "Reminder scheduled." else "Reminder saved."))
        }
    }

    fun sendViaWhatsApp(
        appointment: AppointmentItem,
        contactName: String,
        phoneNumber: String,
        renderedMessage: String,
        templateId: Long?,
        scheduledAtMillis: Long,
        leadPreset: String,
    ) {
        if (simulationState.value.enabled) {
            val entity = ReminderScheduleEntity(
                appointmentKey = appointment.key,
                sourceTitle = appointment.title,
                appointmentStartMillis = appointment.startTimeMillis,
                appointmentEndMillis = appointment.endTimeMillis,
                location = appointment.location,
                calendarName = appointment.calendarName,
                contactName = contactName.trim(),
                phoneNumber = phoneNumber.trim(),
                templateId = templateId,
                customMessage = renderedMessage,
                scheduledAtMillis = scheduledAtMillis,
                leadPreset = leadPreset,
                status = ReminderStatus.SENT.name,
                isAutoEnabled = false,
                sentAtMillis = System.currentTimeMillis(),
            )
            simulationState.update { sim ->
                val without = sim.reminders.filterNot { it.appointmentKey == appointment.key }
                sim.copy(
                    reminders = without + entity,
                    notificationBanner = SimulatedNotificationBanner(entity, renderedMessage),
                )
            }
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Simulated WhatsApp send to ${contactName.ifBlank { phoneNumber }}!"))
            }
            return
        }

        viewModelScope.launch {
            val ok = repository.launchWhatsAppAndRecord(
                appointment = appointment,
                contactName = contactName,
                phoneNumber = phoneNumber,
                renderedMessage = renderedMessage,
                templateId = templateId,
                scheduledAtMillis = scheduledAtMillis,
                leadPreset = leadPreset,
            )
            if (!ok) {
                _events.emit(UiEvent.ShowMessage("Could not open WhatsApp on this device."))
            }
        }
    }

    fun sendScheduleNow(schedule: ReminderScheduleEntity) {
        if (simulationState.value.enabled) {
            val rendered = resolveMessageForSchedule(schedule)
            val sent = schedule.copy(
                status = ReminderStatus.SENT.name,
                isAutoEnabled = false,
                sentAtMillis = System.currentTimeMillis(),
            )
            simulationState.update { sim ->
                sim.copy(
                    reminders = sim.reminders.map {
                        if (it.appointmentKey == schedule.appointmentKey) sent else it
                    },
                    notificationBanner = SimulatedNotificationBanner(sent, rendered),
                )
            }
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("Simulated WhatsApp send to ${schedule.contactName.ifBlank { "client" }}!"))
            }
            return
        }

        viewModelScope.launch {
            val rendered = resolveMessageForSchedule(schedule)
            val ok = repository.launchWhatsAppForSchedule(schedule, rendered, uiState.value.preferences)
            if (ok) {
                repository.markReminderSent(schedule.appointmentKey)
            } else {
                _events.emit(UiEvent.ShowMessage("Could not open WhatsApp on this device."))
            }
        }
    }

    fun resolveMessageForSchedule(schedule: ReminderScheduleEntity): String {
        val template = uiState.value.templates.firstOrNull { it.id == schedule.templateId }
            ?: uiState.value.defaultTemplate
        val body = schedule.customMessage?.takeIf { it.isNotBlank() }
            ?: template?.body
            ?: "Hi {name}, reminder for {title} on {date} at {time}."
        val tempAppointment = AppointmentItem(
            key = schedule.appointmentKey,
            title = schedule.sourceTitle,
            location = schedule.location,
            startTimeMillis = schedule.appointmentStartMillis,
            endTimeMillis = schedule.appointmentEndMillis,
            calendarName = schedule.calendarName,
            source = AppointmentSource.LOCAL,
            resolvedContact = ResolvedContact(schedule.contactName, schedule.phoneNumber),
            reminder = schedule,
        )
        return TemplateRenderer.render(body, tempAppointment, schedule.contactName, schedule.phoneNumber)
    }

    fun findAppointmentForSchedule(schedule: ReminderScheduleEntity): AppointmentItem {
        return uiState.value.appointments.firstOrNull { it.key == schedule.appointmentKey }
            ?: AppointmentItem(
                key = schedule.appointmentKey,
                title = schedule.sourceTitle,
                location = schedule.location,
                startTimeMillis = schedule.appointmentStartMillis,
                endTimeMillis = schedule.appointmentEndMillis,
                calendarName = schedule.calendarName,
                source = AppointmentSource.LOCAL,
                resolvedContact = ResolvedContact(schedule.contactName, schedule.phoneNumber),
                reminder = schedule,
            )
    }

    fun toggleReminderAuto(schedule: ReminderScheduleEntity, enabled: Boolean) {
        if (simulationState.value.enabled) {
            simulationState.update { sim ->
                sim.copy(
                    reminders = sim.reminders.map {
                        if (it.appointmentKey == schedule.appointmentKey) it.copy(isAutoEnabled = enabled) else it
                    },
                )
            }
            return
        }
        viewModelScope.launch {
            repository.toggleReminderAutoEnabled(schedule, enabled)
        }
    }

    fun markReminderSent(key: String) {
        if (simulationState.value.enabled) {
            simulationState.update { sim ->
                sim.copy(
                    reminders = sim.reminders.map {
                        if (it.appointmentKey == key) {
                            it.copy(
                                status = ReminderStatus.SENT.name,
                                isAutoEnabled = false,
                                sentAtMillis = System.currentTimeMillis(),
                            )
                        } else it
                    },
                )
            }
            viewModelScope.launch { _events.emit(UiEvent.ShowMessage("Marked as sent.")) }
            return
        }
        viewModelScope.launch {
            repository.markReminderSent(key)
            _events.emit(UiEvent.ShowMessage("Marked as sent."))
        }
    }

    fun deleteReminder(key: String) {
        if (simulationState.value.enabled) {
            simulationState.update { sim ->
                sim.copy(reminders = sim.reminders.filterNot { it.appointmentKey == key })
            }
            viewModelScope.launch { _events.emit(UiEvent.ShowMessage("Reminder removed.")) }
            return
        }
        viewModelScope.launch {
            repository.deleteReminder(key)
            _events.emit(UiEvent.ShowMessage("Reminder removed."))
        }
    }

    fun saveTemplate(id: Long, name: String, category: String, body: String, isDefault: Boolean) {
        viewModelScope.launch {
            repository.saveTemplate(id, name, category, body, isDefault)
            _events.emit(UiEvent.ShowMessage(if (id == 0L) "Template created." else "Template updated."))
        }
    }

    fun setDefaultTemplate(id: Long) {
        viewModelScope.launch {
            repository.setDefaultTemplate(id)
            _events.emit(UiEvent.ShowMessage("Default template updated."))
        }
    }

    fun deleteTemplate(template: MessageTemplateEntity) {
        viewModelScope.launch {
            repository.deleteTemplate(template)
            _events.emit(UiEvent.ShowMessage("Template deleted."))
        }
    }

    fun setDefaultLeadMinutes(minutes: Int) {
        viewModelScope.launch { repository.preferencesRepository.setDefaultLeadMinutes(minutes) }
    }

    fun setCountryCode(code: String) {
        viewModelScope.launch { repository.preferencesRepository.setCountryCode(code) }
    }

    fun setWhatsAppVariant(variant: WhatsAppVariant) {
        viewModelScope.launch { repository.preferencesRepository.setWhatsAppVariant(variant) }
    }

    fun setOnlyGoogleCalendars(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesRepository.setOnlyGoogleCalendars(enabled)
            syncCalendar()
        }
    }

    fun setAutoMatchContacts(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferencesRepository.setAutoMatchContacts(enabled)
            syncCalendar()
        }
    }

    fun setSyncRangeDays(days: Int) {
        viewModelScope.launch {
            repository.preferencesRepository.setSyncRangeDays(days)
            syncCalendar()
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesRepository.setDynamicColorEnabled(enabled) }
    }

    fun toggleCalendarSelection(calendarId: String) {
        viewModelScope.launch {
            val allIds = uiState.value.calendars.map { it.id }.toSet()
            repository.preferencesRepository.toggleCalendarSelection(calendarId, allIds)
            syncCalendar()
        }
    }

    private fun leadPresetForMinutes(minutes: Int): String = when (minutes) {
        1440 -> "24h"
        120 -> "2h"
        60 -> "1h"
        30 -> "30m"
        else -> "custom"
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    class Factory(private val repository: RemindFlowRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
