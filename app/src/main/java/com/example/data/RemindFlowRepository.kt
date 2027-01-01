package com.example.data

import android.content.Context
import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.local.LocalAppointmentEntity
import com.example.data.local.MessageTemplateEntity
import com.example.data.local.ReminderScheduleEntity
import com.example.data.local.ReminderStatus
import com.example.data.model.AppointmentItem
import com.example.data.model.AppointmentSource
import com.example.data.model.DeviceCalendarInfo
import com.example.data.model.ResolvedContact
import com.example.data.prefs.AppPreferencesRepository
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.WhatsAppVariant
import com.example.data.sync.CalendarSyncManager
import com.example.data.sync.ContactResolver
import com.example.reminder.ReminderAlarmScheduler
import com.example.reminder.TemplateRenderer
import com.example.reminder.WhatsAppLauncher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class RemindFlowRepository(
    private val context: Context,
    private val database: AppDatabase,
    val preferencesRepository: AppPreferencesRepository,
    val contactResolver: ContactResolver,
    val calendarSyncManager: CalendarSyncManager,
    val alarmScheduler: ReminderAlarmScheduler,
) {
    val templatesFlow: Flow<List<MessageTemplateEntity>> = database.templateDao().observeAll()
    val localAppointmentsFlow: Flow<List<LocalAppointmentEntity>> = database.localAppointmentDao().observeAll()
    val remindersFlow: Flow<List<ReminderScheduleEntity>> = database.reminderScheduleDao().observeAll()
    val preferencesFlow: Flow<UserPreferences> = preferencesRepository.preferences

    suspend fun ensureSeedTemplates() {
        if (database.templateDao().count() == 0) {
            database.templateDao().insertAll(AppDatabase.STARTER_TEMPLATES)
        }
    }

    suspend fun loadCalendars(): List<DeviceCalendarInfo> = calendarSyncManager.loadCalendars()

    suspend fun syncGoogleCalendarEvents(prefs: UserPreferences): List<AppointmentItem> {
        return calendarSyncManager.loadUpcomingEvents(
            daysAhead = prefs.syncRangeDays,
            onlyGoogleCalendars = prefs.onlyGoogleCalendars,
            selectedCalendarIds = prefs.selectedCalendarIds,
            autoMatchContacts = prefs.autoMatchContacts,
        )
    }

    fun mapLocalToAppointmentItem(
        entity: LocalAppointmentEntity,
        reminder: ReminderScheduleEntity?,
    ): AppointmentItem {
        return AppointmentItem(
            key = "local_${entity.id}",
            localId = entity.id,
            title = entity.title,
            description = entity.description,
            location = entity.location,
            startTimeMillis = entity.startTimeMillis,
            endTimeMillis = entity.endTimeMillis,
            calendarName = "My Appointments",
            calendarColor = 0,
            source = AppointmentSource.LOCAL,
            resolvedContact = ResolvedContact(
                name = entity.clientName,
                phoneNumber = entity.clientPhone,
                source = if (entity.clientPhone.isNotBlank()) "manual" else "manual",
            ),
            reminder = reminder,
        )
    }

    suspend fun createLocalAppointment(
        title: String,
        location: String,
        description: String,
        startTimeMillis: Long,
        endTimeMillis: Long,
        clientName: String,
        clientPhone: String,
    ): Long {
        return database.localAppointmentDao().insert(
            LocalAppointmentEntity(
                title = title.trim(),
                location = location.trim(),
                description = description.trim(),
                startTimeMillis = startTimeMillis,
                endTimeMillis = endTimeMillis,
                clientName = clientName.trim(),
                clientPhone = clientPhone.trim(),
            ),
        )
    }

    suspend fun deleteLocalAppointment(localId: Long) {
        database.localAppointmentDao().deleteById(localId)
        val key = "local_$localId"
        alarmScheduler.cancel(key)
        database.reminderScheduleDao().deleteByKey(key)
    }

    suspend fun resolvePickedContact(uri: Uri): ResolvedContact? =
        contactResolver.resolvePickedContactUri(uri)

    suspend fun saveReminder(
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
        database.reminderScheduleDao().upsert(entity)
        if (isAutoEnabled && status == ReminderStatus.SCHEDULED.name) {
            alarmScheduler.schedule(entity, renderedMessage)
        } else {
            alarmScheduler.cancel(appointment.key)
        }
    }

    suspend fun toggleReminderAutoEnabled(schedule: ReminderScheduleEntity, enabled: Boolean) {
        database.reminderScheduleDao().updateAutoEnabled(schedule.appointmentKey, enabled)
        if (enabled && schedule.status == ReminderStatus.SCHEDULED.name) {
            val templates = database.templateDao().getAll()
            val template = templates.firstOrNull { it.id == schedule.templateId }
                ?: templates.firstOrNull { it.isDefault }
                ?: templates.firstOrNull()
            val body = schedule.customMessage?.takeIf { it.isNotBlank() }
                ?: template?.body
                ?: "Hi {name}, reminder for {title} on {date} at {time}."
            val dummyItem = AppointmentItem(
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
            alarmScheduler.schedule(
                schedule.copy(isAutoEnabled = true),
                TemplateRenderer.render(body, dummyItem, schedule.contactName, schedule.phoneNumber),
            )
        } else {
            alarmScheduler.cancel(schedule.appointmentKey)
        }
    }

    suspend fun markReminderSent(appointmentKey: String) {
        alarmScheduler.cancel(appointmentKey)
        database.reminderScheduleDao().updateStatus(
            key = appointmentKey,
            status = ReminderStatus.SENT.name,
            sentAt = System.currentTimeMillis(),
        )
    }

    suspend fun markReminderSkipped(appointmentKey: String) {
        alarmScheduler.cancel(appointmentKey)
        database.reminderScheduleDao().updateStatus(
            key = appointmentKey,
            status = ReminderStatus.SKIPPED.name,
            sentAt = null,
        )
    }

    suspend fun deleteReminder(appointmentKey: String) {
        alarmScheduler.cancel(appointmentKey)
        database.reminderScheduleDao().deleteByKey(appointmentKey)
    }

    suspend fun saveTemplate(
        id: Long = 0L,
        name: String,
        category: String,
        body: String,
        isDefault: Boolean,
    ) {
        val dao = database.templateDao()
        if (isDefault) dao.clearDefaultFlags()
        if (id == 0L) {
            dao.insert(
                MessageTemplateEntity(
                    name = name.trim(),
                    category = category.trim().ifBlank { "Reminder" },
                    body = body.trim(),
                    isDefault = isDefault,
                ),
            )
        } else {
            dao.update(
                MessageTemplateEntity(
                    id = id,
                    name = name.trim(),
                    category = category.trim().ifBlank { "Reminder" },
                    body = body.trim(),
                    isDefault = isDefault,
                ),
            )
        }
    }

    suspend fun setDefaultTemplate(id: Long) {
        database.templateDao().clearDefaultFlags()
        database.templateDao().setDefaultFlag(id)
    }

    suspend fun deleteTemplate(template: MessageTemplateEntity) {
        database.templateDao().delete(template)
        val remaining = database.templateDao().getAll()
        if (remaining.isNotEmpty() && remaining.none { it.isDefault }) {
            database.templateDao().setDefaultFlag(remaining.first().id)
        }
    }

    suspend fun launchWhatsAppAndRecord(
        appointment: AppointmentItem,
        contactName: String,
        phoneNumber: String,
        renderedMessage: String,
        templateId: Long?,
        scheduledAtMillis: Long,
        leadPreset: String,
    ): Boolean {
        val prefs = preferencesFlow.first()
        val launched = WhatsAppLauncher.launchWhatsApp(
            context = context,
            rawPhone = phoneNumber,
            message = renderedMessage,
            defaultCountryCode = prefs.preferredCountryCode,
            preferredVariant = prefs.whatsAppVariant,
        )
        if (launched) {
            alarmScheduler.cancel(appointment.key)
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
            database.reminderScheduleDao().upsert(entity)
        }
        return launched
    }

    fun launchWhatsAppForSchedule(
        schedule: ReminderScheduleEntity,
        renderedMessage: String,
        prefs: UserPreferences,
    ): Boolean {
        return WhatsAppLauncher.launchWhatsApp(
            context = context,
            rawPhone = schedule.phoneNumber,
            message = renderedMessage,
            defaultCountryCode = prefs.preferredCountryCode,
            preferredVariant = prefs.whatsAppVariant,
        )
    }

    fun installedWhatsAppVariants(): List<WhatsAppVariant> =
        WhatsAppLauncher.detectInstalledVariants(context)
}
