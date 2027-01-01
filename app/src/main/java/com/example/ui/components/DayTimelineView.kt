package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import com.example.data.local.ReminderStatus
import com.example.data.model.AppointmentItem
import com.example.reminder.DateTimeFormats
import com.example.ui.theme.WhatsAppBrandGreen
import com.example.ui.theme.WhatsAppBrandOnGreen
import java.util.Calendar
import java.util.Locale

private val HOUR_HEIGHT = 72.dp
private val TIME_LABEL_WIDTH = 56.dp

private data class PositionedAppointment(
    val appointment: AppointmentItem,
    val startMinutesFromStartHour: Int,
    val durationMinutes: Int,
    val laneIndex: Int,
    val laneCount: Int,
)

@Composable
fun DayTimelineView(
    selectedDateMillis: Long,
    appointments: List<AppointmentItem>,
    onOpenAppointment: (AppointmentItem) -> Unit,
    onQuickSendWhatsApp: (AppointmentItem) -> Unit,
    onTapEmptyHour: (hourOfDay: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val startHour = remember(appointments, selectedDateMillis) {
        val earliest = appointments.minOfOrNull { minuteOfDay(it.startTimeMillis) / 60 }
        if (earliest != null && earliest < 8) earliest.coerceAtLeast(0) else 8
    }
    val endHour = remember(appointments, selectedDateMillis) {
        val latest = appointments.maxOfOrNull {
            val endMin = minuteOfDay(it.endTimeMillis.coerceAtLeast(it.startTimeMillis + 30 * 60_000L))
            ((endMin + 59) / 60).coerceAtMost(24)
        }
        if (latest != null && latest > 20) latest.coerceAtMost(24) else 20
    }

    val hourCount = (endHour - startHour).coerceAtLeast(1)
    val totalHeight = hourCount * HOUR_HEIGHT

    val positioned = remember(appointments, startHour) {
        layoutAppointmentsInLanes(appointments, startHour)
    }

    val isToday = remember(selectedDateMillis) {
        val today = Calendar.getInstance()
        val sel = Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
        DateTimeFormats.isSameDay(today, sel)
    }
    val nowMinutesFromStart = remember(isToday, startHour, endHour) {
        if (!isToday) null
        else {
            val nowMin = minuteOfDay(System.currentTimeMillis())
            val offset = nowMin - startHour * 60
            if (offset in 0..(hourCount * 60)) offset else null
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("day_timeline_view"),
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            if (appointments.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "No events yet — tap any hour slot below to add one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalHeight)
                    .padding(end = 12.dp),
            ) {
                val trackWidth = (maxWidth - TIME_LABEL_WIDTH).coerceAtLeast(100.dp)

                // Hour Grid Rows & Tappable Empty Slots
                Column(modifier = Modifier.fillMaxSize()) {
                    for (h in startHour until endHour) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(HOUR_HEIGHT)
                                .clickable { onTapEmptyHour(h) }
                                .testTag("timeline_slot_$h"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = formatHourLabel(h),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier
                                        .width(TIME_LABEL_WIDTH)
                                        .padding(end = 10.dp),
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                        thickness = 1.dp,
                                    )
                                }
                            }
                            // Subtle half-hour guide line
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = TIME_LABEL_WIDTH)
                                    .align(Alignment.CenterStart),
                            ) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                                    thickness = 0.75.dp,
                                )
                            }
                        }
                    }
                }

                // Positioned Appointment Blocks
                positioned.forEach { block ->
                    val topOffset = (block.startMinutesFromStartHour / 60f) * HOUR_HEIGHT
                    val rawHeight = (block.durationMinutes / 60f) * HOUR_HEIGHT
                    val blockHeight = rawHeight.coerceAtLeast(44.dp)
                    val laneWidth = trackWidth / block.laneCount
                    val leftOffset = TIME_LABEL_WIDTH + (block.laneIndex * laneWidth) + 2.dp
                    val cardWidth = (laneWidth - 4.dp).coerceAtLeast(48.dp)

                    TimelineAppointmentBlock(
                        appointment = block.appointment,
                        compact = blockHeight < 64.dp,
                        onClick = { onOpenAppointment(block.appointment) },
                        onQuickSend = { onQuickSendWhatsApp(block.appointment) },
                        modifier = Modifier
                            .offset(x = leftOffset, y = topOffset + 1.dp)
                            .width(cardWidth)
                            .height(blockHeight - 2.dp),
                    )
                }

                // Current-Time Indicator Line
                if (nowMinutesFromStart != null) {
                    val lineY = (nowMinutesFromStart / 60f) * HOUR_HEIGHT
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .offset(x = TIME_LABEL_WIDTH - 5.dp, y = lineY - 5.dp)
                            .width(trackWidth + 5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(2.dp)
                                .background(MaterialTheme.colorScheme.error),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineAppointmentBlock(
    appointment: AppointmentItem,
    compact: Boolean,
    onClick: () -> Unit,
    onQuickSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = remember(appointment.calendarColor) {
        if (appointment.calendarColor != 0) Color(appointment.calendarColor) else null
    } ?: MaterialTheme.colorScheme.primary

    val containerBg = when (appointment.reminderStatus) {
        ReminderStatus.SENT -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
        ReminderStatus.DUE -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.9f)
        else -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.82f)
    }

    val onContainer = when (appointment.reminderStatus) {
        ReminderStatus.SENT -> MaterialTheme.colorScheme.onPrimaryContainer
        ReminderStatus.DUE -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerBg,
        contentColor = onContainer,
        tonalElevation = 2.dp,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("timeline_event_${appointment.key}"),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // Accent stripe
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accent),
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = appointment.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        val statusIcon = when (appointment.reminderStatus) {
                            ReminderStatus.SENT -> Icons.Rounded.CheckCircle
                            ReminderStatus.DUE -> Icons.Rounded.NotificationsActive
                            ReminderStatus.SCHEDULED -> Icons.Rounded.Schedule
                            else -> null
                        }
                        if (statusIcon != null) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = appointment.reminderStatus?.name,
                                modifier = Modifier.size(14.dp),
                                tint = accent,
                            )
                        }
                    }

                    Text(
                        text = buildString {
                            append(DateTimeFormats.formatTime(appointment.startTimeMillis))
                            append(" – ")
                            append(DateTimeFormats.formatTime(appointment.endTimeMillis))
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = onContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (!compact) {
                        val contactLine = buildString {
                            val name = appointment.effectiveContactName
                            val phone = appointment.effectivePhone
                            when {
                                name.isNotBlank() && phone.isNotBlank() -> append("$name • $phone")
                                name.isNotBlank() -> append(name)
                                phone.isNotBlank() -> append(phone)
                            }
                        }
                        if (contactLine.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(top = 2.dp),
                            ) {
                                Icon(
                                    imageVector = if (appointment.hasContactPhone) Icons.Rounded.Phone else Icons.Rounded.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = onContainer.copy(alpha = 0.8f),
                                )
                                Text(
                                    text = contactLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = onContainer.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                if (!compact) {
                    IconButton(
                        onClick = onQuickSend,
                        modifier = Modifier.testTag("timeline_send_${appointment.key}"),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (appointment.hasContactPhone) WhatsAppBrandGreen
                            else MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = if (appointment.hasContactPhone) WhatsAppBrandOnGreen
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send WhatsApp reminder",
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun minuteOfDay(millis: Long): Int {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
}

private fun formatHourLabel(hour24: Int): String {
    return when {
        hour24 == 0 -> "12 AM"
        hour24 < 12 -> "$hour24 AM"
        hour24 == 12 -> "12 PM"
        else -> String.format(Locale.US, "%d PM", hour24 - 12)
    }
}

private fun layoutAppointmentsInLanes(
    appointments: List<AppointmentItem>,
    startHour: Int,
): List<PositionedAppointment> {
    if (appointments.isEmpty()) return emptyList()
    val sorted = appointments.sortedBy { it.startTimeMillis }
    val startBaseMinutes = startHour * 60

    data class RawBlock(
        val appointment: AppointmentItem,
        val startMin: Int,
        val endMin: Int,
        var lane: Int = 0,
    )

    val blocks = sorted.map { appt ->
        val s = (minuteOfDay(appt.startTimeMillis) - startBaseMinutes).coerceAtLeast(0)
        val duration = ((appt.endTimeMillis - appt.startTimeMillis) / 60_000L).toInt().coerceAtLeast(30)
        RawBlock(appt, s, s + duration)
    }

    // Group overlapping blocks into clusters for clean side-by-side lane placement
    val result = mutableListOf<PositionedAppointment>()
    var cluster = mutableListOf<RawBlock>()
    var clusterEnd = -1

    fun flushCluster() {
        if (cluster.isEmpty()) return
        val laneEndTimes = mutableListOf<Int>()
        for (b in cluster) {
            var assigned = -1
            for (i in laneEndTimes.indices) {
                if (laneEndTimes[i] <= b.startMin) {
                    assigned = i
                    laneEndTimes[i] = b.endMin
                    break
                }
            }
            if (assigned == -1) {
                assigned = laneEndTimes.size
                laneEndTimes.add(b.endMin)
            }
            b.lane = assigned
        }
        val totalLanes = laneEndTimes.size.coerceAtLeast(1)
        for (b in cluster) {
            result.add(
                PositionedAppointment(
                    appointment = b.appointment,
                    startMinutesFromStartHour = b.startMin,
                    durationMinutes = b.endMin - b.startMin,
                    laneIndex = b.lane,
                    laneCount = totalLanes,
                ),
            )
        }
        cluster = mutableListOf()
        clusterEnd = -1
    }

    for (b in blocks) {
        if (cluster.isNotEmpty() && b.startMin >= clusterEnd) {
            flushCluster()
        }
        cluster.add(b)
        if (b.endMin > clusterEnd) clusterEnd = b.endMin
    }
    flushCluster()

    return result
}
