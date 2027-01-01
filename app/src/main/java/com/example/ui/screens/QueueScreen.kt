package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ReminderScheduleEntity
import com.example.data.local.ReminderStatus
import com.example.reminder.DateTimeFormats
import com.example.ui.MainUiState
import com.example.ui.QueueFilter
import com.example.ui.components.ReminderStatusBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.WhatsAppBrandGreen
import com.example.ui.theme.WhatsAppBrandOnGreen

@Composable
fun QueueScreen(
    uiState: MainUiState,
    onFilterChange: (QueueFilter) -> Unit,
    onToggleAuto: (ReminderScheduleEntity, Boolean) -> Unit,
    onSendNow: (ReminderScheduleEntity) -> Unit,
    onReschedule: (ReminderScheduleEntity) -> Unit,
    onMarkSent: (String) -> Unit,
    onDelete: (String) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 92.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Reminders Queue",
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text(
                        text = "Track scheduled alerts and dispatch WhatsApp reminders on time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (uiState.isSimulationMode) {
                        StatusPill(
                            label = "Simulation Mode • Sample Queue",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            icon = Icons.Rounded.Science,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QueueFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = uiState.selectedQueueFilter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("queue_filter_${filter.name.lowercase()}"),
                        )
                    }
                }
            }

            if (uiState.filteredReminders.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(44.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            )
                            Text(
                                text = "No reminders in this view",
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Open any appointment in Schedule to set a custom reminder date, time, and WhatsApp template.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                items(
                    items = uiState.filteredReminders,
                    key = { it.appointmentKey },
                ) { schedule ->
                    QueueReminderCard(
                        schedule = schedule,
                        onToggleAuto = { enabled -> onToggleAuto(schedule, enabled) },
                        onSendNow = { onSendNow(schedule) },
                        onReschedule = { onReschedule(schedule) },
                        onMarkSent = { onMarkSent(schedule.appointmentKey) },
                        onDelete = { onDelete(schedule.appointmentKey) },
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueReminderCard(
    schedule: ReminderScheduleEntity,
    onToggleAuto: (Boolean) -> Unit,
    onSendNow: () -> Unit,
    onReschedule: () -> Unit,
    onMarkSent: () -> Unit,
    onDelete: () -> Unit,
) {
    val status = runCatching { ReminderStatus.valueOf(schedule.status) }.getOrNull()
    val hasPhone = schedule.phoneNumber.filter { it.isDigit() }.length >= 7
    val isActive = status == ReminderStatus.SCHEDULED || status == ReminderStatus.DUE

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("queue_card_${schedule.appointmentKey}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReminderStatusBadge(status = status, hasPhone = hasPhone)
                        if (isActive) {
                            StatusPill(
                                label = DateTimeFormats.formatCountdown(schedule.scheduledAtMillis),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                icon = Icons.Rounded.Schedule,
                            )
                        }
                    }
                    Text(
                        text = schedule.sourceTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isActive) {
                    Switch(
                        checked = schedule.isAutoEnabled,
                        onCheckedChange = onToggleAuto,
                        modifier = Modifier.testTag("queue_auto_switch_${schedule.appointmentKey}"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Rounded.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = buildString {
                            append(schedule.contactName.ifBlank { "Client" })
                            if (schedule.phoneNumber.isNotBlank()) append(" • ${schedule.phoneNumber}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Text(
                text = if (status == ReminderStatus.SENT && schedule.sentAtMillis != null) {
                    "Sent ${DateTimeFormats.formatDateTime(schedule.sentAtMillis)}"
                } else {
                    "Reminder set for ${DateTimeFormats.formatDateTime(schedule.scheduledAtMillis)} • Appt ${DateTimeFormats.formatShortDate(schedule.appointmentStartMillis)}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onSendNow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppBrandGreen,
                        contentColor = WhatsAppBrandOnGreen,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("queue_send_${schedule.appointmentKey}"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (status == ReminderStatus.SENT) "Resend" else "Send")
                }

                OutlinedButton(
                    onClick = onReschedule,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("queue_reschedule_${schedule.appointmentKey}"),
                ) {
                    Icon(Icons.Rounded.EditCalendar, contentDescription = "Reschedule", modifier = Modifier.size(18.dp))
                }

                if (isActive) {
                    IconButton(
                        onClick = onMarkSent,
                        modifier = Modifier.testTag("queue_mark_sent_${schedule.appointmentKey}"),
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircleOutline,
                            contentDescription = "Mark as sent",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("queue_delete_${schedule.appointmentKey}"),
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete reminder",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
