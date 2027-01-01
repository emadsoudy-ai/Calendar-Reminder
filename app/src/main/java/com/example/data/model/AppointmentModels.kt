package com.example.data.model

import com.example.data.local.ReminderScheduleEntity
import com.example.data.local.ReminderStatus

enum class AppointmentSource {
    GOOGLE_CALENDAR,
    DEVICE_CALENDAR,
    LOCAL,
}

data class DeviceCalendarInfo(
    val id: String,
    val displayName: String,
    val accountName: String,
    val accountType: String,
    val colorInt: Int,
    val isGoogleAccount: Boolean,
)

data class ResolvedContact(
    val name: String,
    val phoneNumber: String,
    val email: String = "",
    val source: String = "manual", // "contact_email", "contact_name", "event_text", "picked", "manual"
)

data class AppointmentItem(
    val key: String,
    val localId: Long? = null,
    val title: String,
    val description: String = "",
    val location: String = "",
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val calendarName: String = "",
    val calendarColor: Int = 0,
    val source: AppointmentSource,
    val attendeeEmails: List<String> = emptyList(),
    val attendeeNames: List<String> = emptyList(),
    val resolvedContact: ResolvedContact = ResolvedContact("", ""),
    val reminder: ReminderScheduleEntity? = null,
) {
    val effectiveContactName: String
        get() = reminder?.contactName?.takeIf { it.isNotBlank() } ?: resolvedContact.name

    val effectivePhone: String
        get() = reminder?.phoneNumber?.takeIf { it.isNotBlank() } ?: resolvedContact.phoneNumber

    val hasContactPhone: Boolean
        get() = effectivePhone.filter { it.isDigit() }.length >= 7

    val reminderStatus: ReminderStatus?
        get() = reminder?.status?.let {
            runCatching { ReminderStatus.valueOf(it) }.getOrNull()
        }
}
