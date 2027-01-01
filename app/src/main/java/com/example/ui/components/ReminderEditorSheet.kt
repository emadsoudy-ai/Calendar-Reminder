package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.MessageTemplateEntity
import com.example.data.model.AppointmentItem
import com.example.data.model.AppointmentSource
import com.example.data.model.ResolvedContact
import com.example.reminder.DateTimeFormats
import com.example.reminder.TemplateRenderer
import com.example.ui.theme.WhatsAppBrandGreen
import com.example.ui.theme.WhatsAppBrandOnGreen
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

private data class LeadPreset(val id: String, val label: String)

private val LEAD_PRESETS = listOf(
    LeadPreset("24h", "24h before"),
    LeadPreset("2h", "2h before"),
    LeadPreset("1h", "1h before"),
    LeadPreset("30m", "30m before"),
    LeadPreset("morning", "9 AM day of"),
    LeadPreset("custom", "Custom"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderEditorSheet(
    appointment: AppointmentItem,
    templates: List<MessageTemplateEntity>,
    defaultLeadMinutes: Int,
    onDismiss: () -> Unit,
    onResolvePickedContact: suspend (Uri) -> ResolvedContact?,
    onSaveSchedule: (
        contactName: String,
        phoneNumber: String,
        templateId: Long?,
        customMessage: String?,
        scheduledAtMillis: Long,
        leadPreset: String,
        isAutoEnabled: Boolean,
        renderedMessage: String,
    ) -> Unit,
    onSendNow: (
        contactName: String,
        phoneNumber: String,
        renderedMessage: String,
        templateId: Long?,
        scheduledAtMillis: Long,
        leadPreset: String,
    ) -> Unit,
    onDeleteLocalAppointment: ((Long) -> Unit)? = null,
    onDeleteReminder: ((String) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val existing = appointment.reminder
    var contactName by remember(appointment.key) { mutableStateOf(appointment.effectiveContactName) }
    var phoneNumber by remember(appointment.key) { mutableStateOf(appointment.effectivePhone) }
    var contactBadgeLabel by remember(appointment.key) {
        mutableStateOf(
            when {
                !existing?.phoneNumber.isNullOrBlank() -> "Saved contact"
                appointment.resolvedContact.source == "contact_email" -> "Auto-matched by email"
                appointment.resolvedContact.source == "contact_name" -> "Auto-matched by name"
                appointment.resolvedContact.source == "event_text" -> "Extracted from invite"
                appointment.hasContactPhone -> "Matched"
                else -> "Needs phone number"
            },
        )
    }

    val initialTemplate = remember(appointment.key, templates) {
        existing?.templateId?.let { id -> templates.firstOrNull { it.id == id } }
            ?: templates.firstOrNull { it.isDefault }
            ?: templates.firstOrNull()
    }
    var selectedTemplateId by remember(appointment.key, templates) { mutableStateOf(initialTemplate?.id) }
    var isEditingCustomText by remember(appointment.key) { mutableStateOf(!existing?.customMessage.isNullOrBlank()) }
    var customBody by remember(appointment.key) { mutableStateOf(existing?.customMessage.orEmpty()) }

    val initialScheduledAt = remember(appointment.key) {
        existing?.scheduledAtMillis
            ?: (appointment.startTimeMillis - defaultLeadMinutes * 60_000L)
                .coerceAtLeast(System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(5))
    }
    var scheduledAtMillis by remember(appointment.key) { mutableLongStateOf(initialScheduledAt) }
    var selectedPreset by remember(appointment.key) {
        mutableStateOf(
            existing?.leadPreset ?: when (defaultLeadMinutes) {
                1440 -> "24h"
                120 -> "2h"
                60 -> "1h"
                30 -> "30m"
                else -> "custom"
            },
        )
    }
    var isAutoEnabled by remember(appointment.key) { mutableStateOf(existing?.isAutoEnabled ?: true) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val resolved = onResolvePickedContact(uri)
                if (resolved != null) {
                    contactName = resolved.name
                    if (resolved.phoneNumber.isNotBlank()) {
                        phoneNumber = resolved.phoneNumber
                    }
                    contactBadgeLabel = "Picked from contacts"
                }
            }
        }
    }

    val activeTemplate = templates.firstOrNull { it.id == selectedTemplateId } ?: templates.firstOrNull()
    val renderedMessage = remember(customBody, isEditingCustomText, activeTemplate, contactName, phoneNumber, appointment) {
        val base = if (isEditingCustomText && customBody.isNotBlank()) customBody
        else activeTemplate?.body ?: "Hi {name}, reminder for \"{title}\" on {date} at {time}."
        TemplateRenderer.render(base, appointment, contactName, phoneNumber)
    }

    val applyPreset: (String) -> Unit = { presetId ->
        selectedPreset = presetId
        val nextMillis = when (presetId) {
            "24h" -> appointment.startTimeMillis - TimeUnit.HOURS.toMillis(24)
            "2h" -> appointment.startTimeMillis - TimeUnit.HOURS.toMillis(2)
            "1h" -> appointment.startTimeMillis - TimeUnit.HOURS.toMillis(1)
            "30m" -> appointment.startTimeMillis - TimeUnit.MINUTES.toMillis(30)
            "morning" -> DateTimeFormats.morningOfAtNine(appointment.startTimeMillis)
            else -> scheduledAtMillis
        }
        scheduledAtMillis = nextMillis
        if (presetId == "custom") {
            showDatePicker = true
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusPill(
                        label = when (appointment.source) {
                            AppointmentSource.GOOGLE_CALENDAR -> "Google Calendar"
                            AppointmentSource.DEVICE_CALENDAR -> appointment.calendarName.ifBlank { "Calendar" }
                            AppointmentSource.LOCAL -> "My Appointments"
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = appointment.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "${DateTimeFormats.formatShortDate(appointment.startTimeMillis)} • ${DateTimeFormats.formatTime(appointment.startTimeMillis)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (appointment.location.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = appointment.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_reminder_sheet_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Contact Section
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = contactBadgeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        TextButton(
                            onClick = { contactPickerLauncher.launch(null) },
                            modifier = Modifier.testTag("pick_contact_button"),
                        ) {
                            Icon(
                                Icons.Rounded.Contacts,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Pick")
                        }
                    }

                    OutlinedTextField(
                        value = contactName,
                        onValueChange = { contactName = it },
                        label = { Text("Client Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reminder_contact_name_input"),
                        shape = RoundedCornerShape(14.dp),
                    )
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = it },
                        label = { Text("WhatsApp Phone Number") },
                        placeholder = { Text("+1 555 234 5678") },
                        singleLine = true,
                        isError = phoneNumber.isNotBlank() && phoneNumber.filter { it.isDigit() }.length < 7,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reminder_phone_input"),
                        shape = RoundedCornerShape(14.dp),
                    )
                }
            }

            // Reminder Date & Time Picker Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Reminder Date & Time",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (isAutoEnabled) "Alert on" else "Paused",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Switch(
                            checked = isAutoEnabled,
                            onCheckedChange = { isAutoEnabled = it },
                            modifier = Modifier.testTag("auto_alert_switch"),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LEAD_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = selectedPreset == preset.id,
                            onClick = { applyPreset(preset.id) },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("preset_chip_${preset.id}"),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            selectedPreset = "custom"
                            showDatePicker = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("reminder_date_button"),
                    ) {
                        Icon(
                            Icons.Rounded.CalendarMonth,
                            contentDescription = "Choose reminder date",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = DateTimeFormats.formatShortDate(scheduledAtMillis),
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            selectedPreset = "custom"
                            showTimePicker = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("reminder_time_button"),
                    ) {
                        Icon(
                            Icons.Rounded.AccessTime,
                            contentDescription = "Choose reminder time",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = DateTimeFormats.formatTime(scheduledAtMillis),
                            maxLines = 1,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = if (scheduledAtMillis > System.currentTimeMillis()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        },
                    )
                    Text(
                        text = if (scheduledAtMillis > System.currentTimeMillis()) {
                            "Triggers ${DateTimeFormats.formatCountdown(scheduledAtMillis)} with one-tap WhatsApp action"
                        } else {
                            "Selected time is in the past — ready to send now"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Template Picker & Live Preview
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "WhatsApp Message",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextButton(
                        onClick = {
                            if (!isEditingCustomText && customBody.isBlank()) {
                                customBody = activeTemplate?.body.orEmpty()
                            }
                            isEditingCustomText = !isEditingCustomText
                        },
                        modifier = Modifier.testTag("toggle_custom_message_button"),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isEditingCustomText) "Use template" else "Customize")
                    }
                }

                if (templates.isNotEmpty() && !isEditingCustomText) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        templates.forEach { tpl ->
                            FilterChip(
                                selected = selectedTemplateId == tpl.id,
                                onClick = { selectedTemplateId = tpl.id },
                                label = { Text(tpl.name) },
                                modifier = Modifier.testTag("template_select_${tpl.id}"),
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = isEditingCustomText) {
                    OutlinedTextField(
                        value = customBody,
                        onValueChange = { customBody = it },
                        label = { Text("Custom message for this client") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_message_input"),
                        shape = RoundedCornerShape(14.dp),
                    )
                }

                WhatsAppPreviewBubble(
                    message = renderedMessage,
                    recipientLabel = "Preview • ${contactName.ifBlank { "Client" }}${if (phoneNumber.isNotBlank()) " ($phoneNumber)" else ""}",
                )
            }

            // Primary Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onSaveSchedule(
                            contactName,
                            phoneNumber,
                            selectedTemplateId,
                            if (isEditingCustomText) customBody else null,
                            scheduledAtMillis,
                            selectedPreset,
                            isAutoEnabled,
                            renderedMessage,
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("save_reminder_schedule_button"),
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Schedule")
                }

                Button(
                    onClick = {
                        onSendNow(
                            contactName,
                            phoneNumber,
                            renderedMessage,
                            selectedTemplateId,
                            scheduledAtMillis,
                            selectedPreset,
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppBrandGreen,
                        contentColor = WhatsAppBrandOnGreen,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("send_whatsapp_now_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Send WhatsApp")
                }
            }

            // Secondary Delete Options
            if (existing != null || appointment.localId != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    if (existing != null && onDeleteReminder != null) {
                        TextButton(
                            onClick = { onDeleteReminder(appointment.key) },
                            modifier = Modifier.testTag("delete_reminder_button"),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Remove reminder", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (appointment.localId != null && onDeleteLocalAppointment != null) {
                        TextButton(
                            onClick = { onDeleteLocalAppointment(appointment.localId) },
                            modifier = Modifier.testTag("delete_local_appointment_button"),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Delete event", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    if (showDatePicker) {
        val currentLocalCal = Calendar.getInstance().apply { timeInMillis = scheduledAtMillis }
        val utcInit = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                currentLocalCal.get(Calendar.YEAR),
                currentLocalCal.get(Calendar.MONTH),
                currentLocalCal.get(Calendar.DAY_OF_MONTH),
            )
        }.timeInMillis
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = utcInit)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.padding(horizontal = 16.dp),
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedUtc ->
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = selectedUtc
                            }
                            val updated = Calendar.getInstance().apply {
                                timeInMillis = scheduledAtMillis
                                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                            }
                            scheduledAtMillis = updated.timeInMillis
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("confirm_reminder_date_button"),
                ) { Text("Set date") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = "Select Reminder Date",
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
                    )
                },
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        }
    }

    if (showTimePicker) {
        val cal = Calendar.getInstance().apply { timeInMillis = scheduledAtMillis }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Reminder Time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updated = Calendar.getInstance().apply {
                            timeInMillis = scheduledAtMillis
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        scheduledAtMillis = updated.timeInMillis
                        showTimePicker = false
                    },
                ) { Text("Set time") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            },
        )
    }
}
