package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewTimeline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ReminderStatus
import com.example.data.model.AppointmentItem
import com.example.data.model.AppointmentSource
import com.example.reminder.DateTimeFormats
import com.example.ui.MainUiState
import com.example.ui.ScheduleFilter
import com.example.ui.components.DayTimelineView
import com.example.ui.components.InlineCalendarCard
import com.example.ui.components.ReminderStatusBadge
import com.example.ui.components.StatSummaryCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.WhatsAppBrandGreen
import com.example.ui.theme.WhatsAppBrandOnGreen
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    uiState: MainUiState,
    onSearchChange: (String) -> Unit,
    onFilterChange: (ScheduleFilter) -> Unit,
    onSelectedDateChange: (Long?) -> Unit,
    onSyncClick: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenAppointment: (AppointmentItem) -> Unit,
    onQuickSendWhatsApp: (AppointmentItem) -> Unit,
    onCreateAppointmentClick: () -> Unit,
    onCreateAppointmentAtHour: (Int) -> Unit,
    onToggleSimulationMode: (Boolean) -> Unit,
    onPreviewAlert: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    var showSearch by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var useTimelineForSelectedDate by remember { mutableStateOf(true) }

    val selectedDate = uiState.selectedDateMillis

    // Android back button returns from selected day Timeline back to the Month Calendar
    BackHandler(enabled = selectedDate != null) {
        onSelectedDateChange(null)
    }

    val groupedAppointments = remember(uiState.filteredAppointments) {
        uiState.filteredAppointments.groupBy { DateTimeFormats.startOfDay(it.startTimeMillis) }
    }
    val eventDayStarts = remember(uiState.appointments) {
        uiState.appointments.map { DateTimeFormats.startOfDay(it.startTimeMillis) }.toSet()
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedContent(
            targetState = selectedDate,
            transitionSpec = {
                if (targetState != null && initialState == null) {
                    (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 3 } + fadeOut())
                } else if (targetState == null && initialState != null) {
                    (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 3 } + fadeOut())
                } else {
                    fadeIn() togetherWith fadeOut()
                }
            },
            label = "calendar_day_switch",
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) { activeDate ->
            if (activeDate != null) {
                // Dedicated full-screen Day Timeline / List View immediately shown when ANY date is selected
                SelectedDayScheduleView(
                    selectedDateMillis = activeDate,
                    uiState = uiState,
                    useTimeline = useTimelineForSelectedDate,
                    onToggleUseTimeline = { useTimelineForSelectedDate = it },
                    onBackToCalendar = { onSelectedDateChange(null) },
                    onChangeDay = { deltaDays ->
                        val next = Calendar.getInstance().apply {
                            timeInMillis = activeDate
                            add(Calendar.DAY_OF_YEAR, deltaDays)
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                        onSelectedDateChange(next)
                    },
                    onOpenDatePicker = { showDatePicker = true },
                    onFilterChange = onFilterChange,
                    onOpenAppointment = onOpenAppointment,
                    onQuickSendWhatsApp = onQuickSendWhatsApp,
                    onCreateAppointment = onCreateAppointmentClick,
                    onCreateAppointmentAtHour = onCreateAppointmentAtHour,
                    contentPadding = contentPadding,
                )
            } else {
                // Month Calendar + Overview Screen (shown on app start)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = contentPadding.calculateTopPadding() + 8.dp,
                        bottom = contentPadding.calculateBottomPadding() + 92.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Top Header
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "RemindFlow",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = when {
                                        uiState.isSimulationMode -> "Simulation Mode • Tap any day for timeline"
                                        uiState.isSyncing -> "Syncing Google Calendar..."
                                        uiState.lastSyncedAtMillis != null ->
                                            "Synced ${DateTimeFormats.formatTime(uiState.lastSyncedAtMillis)}"
                                        !uiState.permissions.hasCalendar -> "Connect Google Calendar to auto-sync"
                                        else -> "Tap any day to open its timeline"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (uiState.isSimulationMode) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    fontWeight = if (uiState.isSimulationMode) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showDatePicker = true },
                                    modifier = Modifier.testTag("pick_schedule_date_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = "Choose date",
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        showSearch = !showSearch
                                        if (!showSearch) onSearchChange("")
                                    },
                                    modifier = Modifier.testTag("toggle_search_button"),
                                ) {
                                    Icon(
                                        imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                                        contentDescription = if (showSearch) "Close search" else "Search appointments",
                                    )
                                }
                                IconButton(
                                    onClick = onSyncClick,
                                    enabled = !uiState.isSyncing,
                                    modifier = Modifier.testTag("sync_calendar_button"),
                                ) {
                                    if (uiState.isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Sync,
                                            contentDescription = "Sync calendar",
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Expandable Search Bar
                    item {
                        AnimatedVisibility(visible = showSearch) {
                            OutlinedTextField(
                                value = uiState.searchQuery,
                                onValueChange = onSearchChange,
                                placeholder = { Text("Search client, appointment, or phone...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("schedule_search_input"),
                            )
                        }
                    }

                    // Prominent Inline Year / Month / Day Calendar visible immediately on start
                    item {
                        InlineCalendarCard(
                            selectedDateMillis = null,
                            eventDayStarts = eventDayStarts,
                            onSelectDate = { dateMillis ->
                                if (dateMillis != null) {
                                    useTimelineForSelectedDate = true
                                    onSelectedDateChange(dateMillis)
                                }
                            },
                        )
                    }

                    // Tonal Summary Stats
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StatSummaryCard(
                                value = uiState.upcomingCount.toString(),
                                label = "Appointments",
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            StatSummaryCard(
                                value = uiState.scheduledCount.toString(),
                                label = "Scheduled",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            StatSummaryCard(
                                value = uiState.needsPhoneCount.toString(),
                                label = "Needs Phone",
                                containerColor = if (uiState.needsPhoneCount > 0) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (uiState.needsPhoneCount > 0) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Prominent Simulation Mode Banner
                    if (uiState.isSimulationMode) {
                        item {
                            SimulationModeBanner(
                                onPreviewAlert = onPreviewAlert,
                                onExitSimulation = { onToggleSimulationMode(false) },
                            )
                        }
                    }

                    // Permission Banner (Honest real integration prompt when not simulating)
                    if (!uiState.isSimulationMode && (!uiState.permissions.hasCalendar || !uiState.permissions.hasContacts)) {
                        item {
                            CalendarConnectCard(
                                hasCalendar = uiState.permissions.hasCalendar,
                                hasContacts = uiState.permissions.hasContacts,
                                onConnectClick = onRequestPermissions,
                            )
                        }
                    }

                    // Filter Chips
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ScheduleFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = uiState.selectedScheduleFilter == filter,
                                    onClick = { onFilterChange(filter) },
                                    label = { Text(filter.label) },
                                    modifier = Modifier.testTag("schedule_filter_${filter.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    if (uiState.filteredAppointments.isEmpty()) {
                        item {
                            ScheduleEmptyState(
                                hasCalendarPermission = uiState.permissions.hasCalendar,
                                hasActiveFilter = uiState.selectedScheduleFilter != ScheduleFilter.ALL ||
                                    uiState.searchQuery.isNotBlank(),
                                hasSelectedDate = false,
                                isSimulationMode = uiState.isSimulationMode,
                                onSyncOrConnect = {
                                    if (uiState.permissions.hasCalendar) onSyncClick() else onRequestPermissions()
                                },
                                onCreateAppointment = onCreateAppointmentClick,
                                onStartSimulation = { onToggleSimulationMode(true) },
                            )
                        }
                    } else {
                        groupedAppointments.forEach { (dayStartMillis, dayItems) ->
                            item(key = "header_$dayStartMillis") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            useTimelineForSelectedDate = true
                                            onSelectedDateChange(dayStartMillis)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${DateTimeFormats.formatYearMonthDay(dayStartMillis)} • ${DateTimeFormats.formatDaySectionLabel(dayStartMillis)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Timeline ›",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            items(
                                items = dayItems,
                                key = { it.key },
                            ) { appointment ->
                                AppointmentCard(
                                    appointment = appointment,
                                    onClick = { onOpenAppointment(appointment) },
                                    onQuickSend = { onQuickSendWhatsApp(appointment) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = selectedDate ?: System.currentTimeMillis()
        val currentLocalCal = Calendar.getInstance().apply { timeInMillis = initialMillis }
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
                            val localPicked = Calendar.getInstance().apply {
                                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                                set(Calendar.HOUR_OF_DAY, 0)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }.timeInMillis
                            useTimelineForSelectedDate = true
                            onSelectedDateChange(localPicked)
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("confirm_schedule_date_button"),
                ) { Text("View timeline") }
            },
            dismissButton = {
                Row {
                    if (selectedDate != null) {
                        TextButton(
                            onClick = {
                                onSelectedDateChange(null)
                                showDatePicker = false
                            },
                        ) { Text("Show all") }
                    }
                    TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
                }
            },
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = "Choose Schedule Date",
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
                    )
                },
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        }
    }
}

@Composable
private fun SelectedDayScheduleView(
    selectedDateMillis: Long,
    uiState: MainUiState,
    useTimeline: Boolean,
    onToggleUseTimeline: (Boolean) -> Unit,
    onBackToCalendar: () -> Unit,
    onChangeDay: (Int) -> Unit,
    onOpenDatePicker: () -> Unit,
    onFilterChange: (ScheduleFilter) -> Unit,
    onOpenAppointment: (AppointmentItem) -> Unit,
    onQuickSendWhatsApp: (AppointmentItem) -> Unit,
    onCreateAppointment: () -> Unit,
    onCreateAppointmentAtHour: (Int) -> Unit,
    contentPadding: PaddingValues,
) {
    val dayAppointments = remember(uiState.appointments, uiState.selectedScheduleFilter, uiState.searchQuery, selectedDateMillis) {
        val targetStart = DateTimeFormats.startOfDay(selectedDateMillis)
        val q = uiState.searchQuery.trim().lowercase()
        uiState.appointments.filter { item ->
            val sameDay = DateTimeFormats.startOfDay(item.startTimeMillis) == targetStart
            val matchesQuery = q.isBlank() ||
                item.title.lowercase().contains(q) ||
                item.effectiveContactName.lowercase().contains(q) ||
                item.effectivePhone.contains(q)
            val matchesFilter = when (uiState.selectedScheduleFilter) {
                ScheduleFilter.ALL -> true
                ScheduleFilter.READY -> item.hasContactPhone &&
                    (item.reminderStatus == null || item.reminderStatus == ReminderStatus.DUE)
                ScheduleFilter.SCHEDULED -> item.reminderStatus == ReminderStatus.SCHEDULED ||
                    item.reminderStatus == ReminderStatus.DUE
                ScheduleFilter.NEEDS_PHONE -> !item.hasContactPhone
                ScheduleFilter.SENT -> item.reminderStatus == ReminderStatus.SENT
            }
            sameDay && matchesQuery && matchesFilter
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("selected_day_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 92.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Immediate Top Bar with Back to Calendar, YYYY/MM/DD date, Prev/Next day arrows
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    IconButton(
                        onClick = onBackToCalendar,
                        modifier = Modifier.testTag("back_to_calendar_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to calendar",
                        )
                    }
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenDatePicker)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = DateTimeFormats.formatYearMonthDay(selectedDateMillis),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${DateTimeFormats.formatDaySectionLabel(selectedDateMillis)} • ${dayAppointments.size} ${if (dayAppointments.size == 1) "event" else "events"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onChangeDay(-1) },
                        modifier = Modifier.testTag("prev_day_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous day",
                        )
                    }
                    IconButton(
                        onClick = { onChangeDay(1) },
                        modifier = Modifier.testTag("next_day_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next day",
                        )
                    }
                }
            }
        }

        // Compact Timeline / List Toggle + Optional Simulation Pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = useTimeline,
                        onClick = { onToggleUseTimeline(true) },
                        label = { Text("Timeline") },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.ViewTimeline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.testTag("view_mode_timeline_chip"),
                    )
                    FilterChip(
                        selected = !useTimeline,
                        onClick = { onToggleUseTimeline(false) },
                        label = { Text("List") },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.ViewAgenda,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.testTag("view_mode_list_chip"),
                    )
                }
                if (uiState.isSimulationMode) {
                    StatusPill(
                        label = "Demo",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        icon = Icons.Rounded.Science,
                    )
                }
            }
        }

        // Filter Chips (only show if user wants to filter inside this day)
        if (uiState.selectedScheduleFilter != ScheduleFilter.ALL) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ScheduleFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = uiState.selectedScheduleFilter == filter,
                            onClick = { onFilterChange(filter) },
                            label = { Text(filter.label) },
                        )
                    }
                }
            }
        }

        // Immediately Visible Hourly Time-Scale Timeline OR List View
        if (useTimeline) {
            item(key = "day_timeline_$selectedDateMillis") {
                DayTimelineView(
                    selectedDateMillis = selectedDateMillis,
                    appointments = dayAppointments,
                    onOpenAppointment = onOpenAppointment,
                    onQuickSendWhatsApp = onQuickSendWhatsApp,
                    onTapEmptyHour = onCreateAppointmentAtHour,
                )
            }
        } else if (dayAppointments.isEmpty()) {
            item {
                ScheduleEmptyState(
                    hasCalendarPermission = uiState.permissions.hasCalendar,
                    hasActiveFilter = true,
                    hasSelectedDate = true,
                    isSimulationMode = uiState.isSimulationMode,
                    onSyncOrConnect = onBackToCalendar,
                    onCreateAppointment = onCreateAppointment,
                    onStartSimulation = {},
                )
            }
        } else {
            items(
                items = dayAppointments,
                key = { it.key },
            ) { appointment ->
                AppointmentCard(
                    appointment = appointment,
                    onClick = { onOpenAppointment(appointment) },
                    onQuickSend = { onQuickSendWhatsApp(appointment) },
                )
            }
        }
    }
}

@Composable
private fun CalendarConnectCard(
    hasCalendar: Boolean,
    hasContacts: Boolean,
    onConnectClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (!hasCalendar) "Sync Google Calendar & Contacts"
                        else "Enable Contact Auto-Matching",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = if (!hasCalendar) {
                            "Automatically import upcoming appointments and match client phone numbers."
                        } else {
                            "Allow Contacts access so RemindFlow fills client names & numbers automatically."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    )
                }
            }
            Button(
                onClick = onConnectClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("connect_permissions_button"),
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (!hasCalendar) "Connect Calendar & Contacts" else "Allow Contacts Access")
            }
        }
    }
}

@Composable
private fun AppointmentCard(
    appointment: AppointmentItem,
    onClick: () -> Unit,
    onQuickSend: () -> Unit,
) {
    val accentColor = remember(appointment.calendarColor) {
        if (appointment.calendarColor != 0) Color(appointment.calendarColor) else null
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("appointment_card_${appointment.key}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Left Time Rail
            Column(
                modifier = Modifier.width(64.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = DateTimeFormats.formatTime(appointment.startTimeMillis),
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor ?: MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Box(
                    modifier = Modifier
                        .size(width = 3.dp, height = 18.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            (accentColor ?: MaterialTheme.colorScheme.primary).copy(alpha = 0.35f),
                        ),
                )
                Text(
                    text = if (appointment.source == AppointmentSource.GOOGLE_CALENDAR) "Google" else "Local",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            // Center Content
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = appointment.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = if (appointment.hasContactPhone) Icons.Rounded.Phone else Icons.Rounded.Person,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = if (appointment.hasContactPhone) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = buildString {
                            val name = appointment.effectiveContactName
                            val phone = appointment.effectivePhone
                            when {
                                name.isNotBlank() && phone.isNotBlank() -> append("$name • $phone")
                                name.isNotBlank() -> append(name)
                                phone.isNotBlank() -> append(phone)
                                else -> append("Tap to link client contact")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (appointment.location.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = appointment.location,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ReminderStatusBadge(
                        status = appointment.reminderStatus,
                        hasPhone = appointment.hasContactPhone,
                    )
                    val scheduled = appointment.reminder?.scheduledAtMillis
                    if (scheduled != null &&
                        (appointment.reminderStatus == ReminderStatus.SCHEDULED ||
                            appointment.reminderStatus == ReminderStatus.DUE)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = DateTimeFormats.formatDateTime(scheduled),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Quick Send WhatsApp Action (48dp touch target)
            IconButton(
                onClick = onQuickSend,
                modifier = Modifier.testTag("quick_send_${appointment.key}"),
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (appointment.hasContactPhone) WhatsAppBrandGreen
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (appointment.hasContactPhone) WhatsAppBrandOnGreen
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send WhatsApp reminder",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SimulationModeBanner(
    onPreviewAlert: () -> Unit,
    onExitSimulation: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("simulation_mode_banner"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Science,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Simulation Mode Active",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Showing sample Google Calendar events & reminders. Tap any event or calendar date to try it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.88f),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onPreviewAlert,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("preview_alert_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Preview Alert", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onExitSimulation,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("exit_simulation_button"),
                ) {
                    Text("Use Live Data")
                }
            }
        }
    }
}

@Composable
private fun ScheduleEmptyState(
    hasCalendarPermission: Boolean,
    hasActiveFilter: Boolean,
    hasSelectedDate: Boolean,
    isSimulationMode: Boolean,
    onSyncOrConnect: () -> Unit,
    onCreateAppointment: () -> Unit,
    onStartSimulation: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_schedule_1798839634137)
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = R.drawable.img_empty_schedule_1798839634137,
                contentDescription = "Empty schedule illustration",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(18.dp)),
            )
            Text(
                text = when {
                    hasSelectedDate -> "No events on this date"
                    hasActiveFilter -> "No matching appointments"
                    hasCalendarPermission -> "Your calendar is clear"
                    else -> "Ready to automate reminders"
                },
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                text = when {
                    hasSelectedDate -> "Go back to pick another date, or schedule a new appointment for this day."
                    hasActiveFilter -> "Try switching filters or clearing your search query."
                    hasCalendarPermission -> "Add an appointment here or refresh after syncing your Google Calendar events."
                    else -> "Connect your Google Calendar to pull appointments automatically, or add a client appointment right now."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onSyncOrConnect,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("empty_sync_button"),
                ) {
                    Icon(
                        imageVector = if (hasSelectedDate) Icons.Rounded.CalendarMonth else Icons.Rounded.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            hasSelectedDate -> "Calendar"
                            hasCalendarPermission -> "Refresh"
                            else -> "Sync"
                        },
                    )
                }
                Button(
                    onClick = onCreateAppointment,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("empty_new_appointment_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Event")
                }
            }
            if (!isSimulationMode) {
                TextButton(
                    onClick = onStartSimulation,
                    modifier = Modifier.testTag("try_simulation_button"),
                ) {
                    Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Preview with Simulation Mode")
                }
            }
        }
    }
}
