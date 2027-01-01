package com.example.reminder

import com.example.data.model.AppointmentItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object DateTimeFormats {
    private val dateFull get() = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
    private val dateShort get() = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
    private val dayMonth get() = SimpleDateFormat("MMM d", Locale.getDefault())
    private val dayNumber get() = SimpleDateFormat("d", Locale.getDefault())
    private val dayOfWeekShort get() = SimpleDateFormat("EEE", Locale.getDefault())
    private val timeShort get() = SimpleDateFormat("h:mm a", Locale.getDefault())
    private val dateTimeShort get() = SimpleDateFormat("MMM d • h:mm a", Locale.getDefault())
    private val dateYmd get() = SimpleDateFormat("yyyy/MM/dd", Locale.US)

    fun formatFullDate(millis: Long): String = dateFull.format(Date(millis))
    fun formatShortDate(millis: Long): String = dateShort.format(Date(millis))
    fun formatDayMonth(millis: Long): String = dayMonth.format(Date(millis))
    fun formatDayNumber(millis: Long): String = dayNumber.format(Date(millis))
    fun formatDayOfWeek(millis: Long): String = dayOfWeekShort.format(Date(millis)).uppercase(Locale.getDefault())
    fun formatTime(millis: Long): String = timeShort.format(Date(millis))
    fun formatDateTime(millis: Long): String = dateTimeShort.format(Date(millis))
    fun formatYearMonthDay(millis: Long): String = dateYmd.format(Date(millis))

    fun formatDaySectionLabel(millis: Long): String {
        val target = Calendar.getInstance().apply { timeInMillis = millis }
        val today = Calendar.getInstance()
        val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }

        return when {
            isSameDay(target, today) -> "Today • ${formatDayMonth(millis)}"
            isSameDay(target, tomorrow) -> "Tomorrow • ${formatDayMonth(millis)}"
            else -> formatShortDate(millis)
        }
    }

    fun formatCountdown(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val diff = targetMillis - nowMillis
        if (diff <= 0L) return "Due now"
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff)
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        return when {
            days >= 1 -> if (days == 1L) "In 1 day" else "In $days days"
            hours >= 1 -> {
                val remMin = minutes % 60
                if (remMin > 0) "In ${hours}h ${remMin}m" else "In ${hours}h"
            }
            minutes >= 1 -> "In ${minutes}m"
            else -> "In <1m"
        }
    }

    fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    fun startOfDay(millis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun morningOfAtNine(appointmentStartMillis: Long): Long = Calendar.getInstance().apply {
        timeInMillis = appointmentStartMillis
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

data class TemplatePlaceholder(val token: String, val label: String)

object TemplateRenderer {
    val PLACEHOLDERS = listOf(
        TemplatePlaceholder("{name}", "Client Name"),
        TemplatePlaceholder("{title}", "Appointment"),
        TemplatePlaceholder("{date}", "Date"),
        TemplatePlaceholder("{time}", "Time"),
        TemplatePlaceholder("{location}", "Location"),
        TemplatePlaceholder("{phone}", "Phone"),
        TemplatePlaceholder("{calendar}", "Calendar"),
    )

    fun render(
        templateBody: String,
        appointment: AppointmentItem,
        contactNameOverride: String? = null,
        phoneOverride: String? = null,
    ): String {
        val displayName = contactNameOverride?.takeIf { it.isNotBlank() }
            ?: appointment.effectiveContactName.takeIf { it.isNotBlank() }
            ?: "there"
        val displayPhone = phoneOverride?.takeIf { it.isNotBlank() }
            ?: appointment.effectivePhone
        val location = appointment.location.takeIf { it.isNotBlank() } ?: "our scheduled location"

        return templateBody
            .replace("{name}", displayName)
            .replace("{phone}", displayPhone)
            .replace("{title}", appointment.title)
            .replace("{date}", DateTimeFormats.formatFullDate(appointment.startTimeMillis))
            .replace("{time}", DateTimeFormats.formatTime(appointment.startTimeMillis))
            .replace("{location}", location)
            .replace("{calendar}", appointment.calendarName.ifBlank { "Calendar" })
    }

    fun renderSample(templateBody: String): String {
        val sampleTime = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(1)
        return templateBody
            .replace("{name}", "Maya")
            .replace("{phone}", "+1 555-234-8910")
            .replace("{title}", "Dental Check-Up")
            .replace("{date}", DateTimeFormats.formatFullDate(sampleTime))
            .replace("{time}", "10:30 AM")
            .replace("{location}", "Main St. Clinic")
            .replace("{calendar}", "Google Calendar")
    }
}
