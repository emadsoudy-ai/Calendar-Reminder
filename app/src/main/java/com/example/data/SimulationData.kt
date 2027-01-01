package com.example.data

import com.example.data.local.MessageTemplateEntity
import com.example.data.local.ReminderScheduleEntity
import com.example.data.local.ReminderStatus
import com.example.data.model.AppointmentItem
import com.example.data.model.AppointmentSource
import com.example.data.model.DeviceCalendarInfo
import com.example.data.model.ResolvedContact
import java.util.Calendar
import java.util.concurrent.TimeUnit

object SimulationData {

    fun calendars(): List<DeviceCalendarInfo> = listOf(
        DeviceCalendarInfo(
            id = "sim_cal_work",
            displayName = "Client Bookings",
            accountName = "clinic@example.com",
            accountType = "com.google",
            colorInt = 0xFF0F6B50.toInt(),
            isGoogleAccount = true,
        ),
        DeviceCalendarInfo(
            id = "sim_cal_followups",
            displayName = "Follow-ups",
            accountName = "clinic@example.com",
            accountType = "com.google",
            colorInt = 0xFF9A5D00.toInt(),
            isGoogleAccount = true,
        ),
    )

    fun appointments(templates: List<MessageTemplateEntity>): Pair<List<AppointmentItem>, List<ReminderScheduleEntity>> {
        val now = System.currentTimeMillis()
        val defaultTplId = templates.firstOrNull { it.isDefault }?.id ?: templates.firstOrNull()?.id
        val urgentTplId = templates.firstOrNull { it.category.equals("Urgent", ignoreCase = true) }?.id ?: defaultTplId
        val confirmTplId = templates.firstOrNull { it.category.equals("Confirmation", ignoreCase = true) }?.id ?: defaultTplId
        val followUpTplId = templates.firstOrNull { it.category.equals("Follow-up", ignoreCase = true) }?.id ?: defaultTplId

        fun atDayOffset(daysAhead: Int, hour: Int, minute: Int): Long {
            return Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, daysAhead)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val todayStart1 = atDayOffset(0, 15, 30)
        val todayStart2 = atDayOffset(0, 17, 15)
        val tmrwStart1 = atDayOffset(1, 9, 30)
        val tmrwStart2 = atDayOffset(1, 11, 0)
        val tmrwStart3 = atDayOffset(1, 14, 45)
        val day2Start1 = atDayOffset(2, 10, 0)
        val day3Start1 = atDayOffset(3, 16, 0)

        val simEvents = listOf(
            AppointmentItem(
                key = "sim_evt_1",
                title = "Initial Consultation",
                description = "New client intake and care plan review.",
                location = "Room 2B • Oakwood Studio",
                startTimeMillis = todayStart1,
                endTimeMillis = todayStart1 + TimeUnit.MINUTES.toMillis(45),
                calendarName = "Client Bookings",
                calendarColor = 0xFF0F6B50.toInt(),
                source = AppointmentSource.GOOGLE_CALENDAR,
                attendeeNames = listOf("Maya Lin"),
                attendeeEmails = listOf("maya.lin@example.com"),
                resolvedContact = ResolvedContact(
                    name = "Maya Lin",
                    phoneNumber = "+1 555 234 8910",
                    email = "maya.lin@example.com",
                    source = "contact_email",
                ),
            ),
            AppointmentItem(
                key = "sim_evt_2",
                title = "Strategy Review Call",
                description = "Call client directly on +44 7700 900421 before sharing link.",
                location = "Google Meet",
                startTimeMillis = todayStart2,
                endTimeMillis = todayStart2 + TimeUnit.MINUTES.toMillis(60),
                calendarName = "Follow-ups",
                calendarColor = 0xFF9A5D00.toInt(),
                source = AppointmentSource.GOOGLE_CALENDAR,
                attendeeNames = listOf("Omar Hassan"),
                resolvedContact = ResolvedContact(
                    name = "Omar Hassan",
                    phoneNumber = "+44 7700 900421",
                    source = "event_text",
                ),
            ),
            AppointmentItem(
                key = "sim_evt_3",
                title = "Wellness Check-Up",
                description = "Annual check-up and follow-up schedule.",
                location = "Main St. Clinic • Suite 4",
                startTimeMillis = tmrwStart1,
                endTimeMillis = tmrwStart1 + TimeUnit.MINUTES.toMillis(45),
                calendarName = "Client Bookings",
                calendarColor = 0xFF0F6B50.toInt(),
                source = AppointmentSource.GOOGLE_CALENDAR,
                attendeeNames = listOf("Elena Morales"),
                attendeeEmails = listOf("elena.m@example.com"),
                resolvedContact = ResolvedContact(
                    name = "Elena Morales",
                    phoneNumber = "+1 555 812 3409",
                    email = "elena.m@example.com",
                    source = "contact_email",
                ),
            ),
            AppointmentItem(
                key = "sim_evt_4",
                title = "Portrait Session",
                description = "Outdoor lighting walkthrough at north entrance.",
                location = "Botanical Courtyard",
                startTimeMillis = tmrwStart2,
                endTimeMillis = tmrwStart2 + TimeUnit.MINUTES.toMillis(90),
                calendarName = "Client Bookings",
                calendarColor = 0xFF0F6B50.toInt(),
                source = AppointmentSource.GOOGLE_CALENDAR,
                attendeeNames = listOf("Devon Carter"),
                resolvedContact = ResolvedContact(
                    name = "Devon Carter",
                    phoneNumber = "+1 555 440 7781",
                    source = "contact_name",
                ),
            ),
            AppointmentItem(
                key = "sim_evt_5",
                title = "Walk-in Follow-Up",
                description = "No phone listed in invite yet — tap to pick a contact.",
                location = "Front Desk",
                startTimeMillis = tmrwStart3,
                endTimeMillis = tmrwStart3 + TimeUnit.MINUTES.toMillis(30),
                calendarName = "Follow-ups",
                calendarColor = 0xFF9A5D00.toInt(),
                source = AppointmentSource.GOOGLE_CALENDAR,
                attendeeNames = listOf("Jordan Patel"),
                resolvedContact = ResolvedContact(
                    name = "Jordan Patel",
                    phoneNumber = "",
                    source = "manual",
                ),
            ),
            AppointmentItem(
                key = "sim_evt_6",
                title = "Tax Planning Session",
                description = "Bring last quarter summary and receipts.",
                location = "Harbor Office • Floor 5",
                startTimeMillis = day2Start1,
                endTimeMillis = day2Start1 + TimeUnit.MINUTES.toMillis(60),
                calendarName = "Client Bookings",
                calendarColor = 0xFF0F6B50.toInt(),
                source = AppointmentSource.GOOGLE_CALENDAR,
                attendeeNames = listOf("Sofia Rossi"),
                attendeeEmails = listOf("sofia.rossi@example.com"),
                resolvedContact = ResolvedContact(
                    name = "Sofia Rossi",
                    phoneNumber = "+1 555 693 1152",
                    email = "sofia.rossi@example.com",
                    source = "contact_email",
                ),
            ),
            AppointmentItem(
                key = "sim_evt_7",
                title = "Quarterly Check-In",
                description = "Review progress and upcoming milestones.",
                location = "Video Call",
                startTimeMillis = day3Start1,
                endTimeMillis = day3Start1 + TimeUnit.MINUTES.toMillis(45),
                calendarName = "Follow-ups",
                calendarColor = 0xFF9A5D00.toInt(),
                source = AppointmentSource.GOOGLE_CALENDAR,
                attendeeNames = listOf("Noah Kim"),
                resolvedContact = ResolvedContact(
                    name = "Noah Kim",
                    phoneNumber = "+1 555 309 6284",
                    source = "contact_name",
                ),
            ),
        )

        val simReminders = listOf(
            ReminderScheduleEntity(
                appointmentKey = "sim_evt_1",
                sourceTitle = "Initial Consultation",
                appointmentStartMillis = todayStart1,
                appointmentEndMillis = todayStart1 + TimeUnit.MINUTES.toMillis(45),
                location = "Room 2B • Oakwood Studio",
                calendarName = "Client Bookings",
                contactName = "Maya Lin",
                phoneNumber = "+1 555 234 8910",
                templateId = urgentTplId,
                scheduledAtMillis = now - TimeUnit.MINUTES.toMillis(8),
                leadPreset = "1h",
                status = ReminderStatus.DUE.name,
                isAutoEnabled = true,
            ),
            ReminderScheduleEntity(
                appointmentKey = "sim_evt_2",
                sourceTitle = "Strategy Review Call",
                appointmentStartMillis = todayStart2,
                appointmentEndMillis = todayStart2 + TimeUnit.MINUTES.toMillis(60),
                location = "Google Meet",
                calendarName = "Follow-ups",
                contactName = "Omar Hassan",
                phoneNumber = "+44 7700 900421",
                templateId = confirmTplId,
                scheduledAtMillis = now - TimeUnit.HOURS.toMillis(3),
                leadPreset = "24h",
                status = ReminderStatus.SENT.name,
                isAutoEnabled = false,
                sentAtMillis = now - TimeUnit.HOURS.toMillis(3),
            ),
            ReminderScheduleEntity(
                appointmentKey = "sim_evt_3",
                sourceTitle = "Wellness Check-Up",
                appointmentStartMillis = tmrwStart1,
                appointmentEndMillis = tmrwStart1 + TimeUnit.MINUTES.toMillis(45),
                location = "Main St. Clinic • Suite 4",
                calendarName = "Client Bookings",
                contactName = "Elena Morales",
                phoneNumber = "+1 555 812 3409",
                templateId = defaultTplId,
                scheduledAtMillis = now + TimeUnit.HOURS.toMillis(2),
                leadPreset = "24h",
                status = ReminderStatus.SCHEDULED.name,
                isAutoEnabled = true,
            ),
            ReminderScheduleEntity(
                appointmentKey = "sim_evt_4",
                sourceTitle = "Portrait Session",
                appointmentStartMillis = tmrwStart2,
                appointmentEndMillis = tmrwStart2 + TimeUnit.MINUTES.toMillis(90),
                location = "Botanical Courtyard",
                calendarName = "Client Bookings",
                contactName = "Devon Carter",
                phoneNumber = "+1 555 440 7781",
                templateId = defaultTplId,
                scheduledAtMillis = now + TimeUnit.HOURS.toMillis(5),
                leadPreset = "morning",
                status = ReminderStatus.SCHEDULED.name,
                isAutoEnabled = true,
            ),
            ReminderScheduleEntity(
                appointmentKey = "sim_evt_6",
                sourceTitle = "Tax Planning Session",
                appointmentStartMillis = day2Start1,
                appointmentEndMillis = day2Start1 + TimeUnit.MINUTES.toMillis(60),
                location = "Harbor Office • Floor 5",
                calendarName = "Client Bookings",
                contactName = "Sofia Rossi",
                phoneNumber = "+1 555 693 1152",
                templateId = followUpTplId,
                scheduledAtMillis = day2Start1 - TimeUnit.HOURS.toMillis(24),
                leadPreset = "24h",
                status = ReminderStatus.SCHEDULED.name,
                isAutoEnabled = true,
            ),
        )

        return simEvents to simReminders
    }
}
