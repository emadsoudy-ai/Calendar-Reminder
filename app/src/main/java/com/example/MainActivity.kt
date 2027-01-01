package com.example

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.MessageTemplateEntity
import com.example.data.model.AppointmentItem
import com.example.reminder.DateTimeFormats
import com.example.reminder.TemplateRenderer
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.PermissionSnapshot
import com.example.ui.SimulatedNotificationBanner
import com.example.ui.UiEvent
import com.example.ui.components.NewAppointmentSheet
import com.example.ui.components.ReminderEditorSheet
import com.example.ui.components.TemplateEditorSheet
import com.example.ui.screens.QueueScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.theme.RemindFlowTheme
import com.example.ui.theme.WhatsAppBrandGreen
import com.example.ui.theme.WhatsAppBrandOnGreen

private data class NavDestination(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val NAV_DESTINATIONS = listOf(
    NavDestination(
        tab = AppTab.SCHEDULE,
        label = "Schedule",
        selectedIcon = Icons.Rounded.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
    ),
    NavDestination(
        tab = AppTab.QUEUE,
        label = "Reminders",
        selectedIcon = Icons.Rounded.NotificationsActive,
        unselectedIcon = Icons.Outlined.NotificationsActive,
    ),
    NavDestination(
        tab = AppTab.TEMPLATES,
        label = "Templates",
        selectedIcon = Icons.Rounded.ChatBubble,
        unselectedIcon = Icons.Outlined.ChatBubbleOutline,
    ),
    NavDestination(
        tab = AppTab.SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as RemindFlowApplication

        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModel.Factory(app.repository),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            RemindFlowTheme(dynamicColor = uiState.preferences.dynamicColorEnabled) {
                RemindFlowApp(viewModel = viewModel)
            }
        }
    }
}

private fun readPermissionSnapshot(context: Context): PermissionSnapshot {
    val hasCalendar = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CALENDAR,
    ) == PackageManager.PERMISSION_GRANTED
    val hasContacts = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CONTACTS,
    ) == PackageManager.PERMISSION_GRANTED
    val hasNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
    val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: false
    } else {
        true
    }
    return PermissionSnapshot(
        hasCalendar = hasCalendar,
        hasContacts = hasContacts,
        hasNotifications = hasNotifications,
        canExactAlarm = canExact,
    )
}

@Composable
private fun RemindFlowApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(AppTab.SCHEDULE) }
    var editingAppointment by remember { mutableStateOf<AppointmentItem?>(null) }
    var showNewAppointmentSheet by remember { mutableStateOf(false) }
    var newAppointmentInitialHour by remember { mutableStateOf<Int?>(null) }
    var editingTemplate by remember { mutableStateOf<MessageTemplateEntity?>(null) }
    var showTemplateSheet by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.updatePermissions(readPermissionSnapshot(context))
    }

    val requestAppPermissions = {
        val list = buildList {
            add(Manifest.permission.READ_CALENDAR)
            add(Manifest.permission.READ_CONTACTS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionLauncher.launch(list.toTypedArray())
    }

    // Keep permissions & exact alarm state fresh on start and resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.updatePermissions(readPermissionSnapshot(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.updatePermissions(readPermissionSnapshot(context))
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text)
            }
        }
    }

    // Predictive back from secondary tabs returns to Schedule
    BackHandler(enabled = currentTab != AppTab.SCHEDULE) {
        currentTab = AppTab.SCHEDULE
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                icon = {
                                    val badgeCount = if (dest.tab == AppTab.QUEUE) uiState.dueCount else 0
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge { Text(badgeCount.toString()) }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    }
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.tab.route}"),
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                when (currentTab) {
                    AppTab.SCHEDULE -> ExtendedFloatingActionButton(
                        onClick = { showNewAppointmentSheet = true },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("New Event") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_new_appointment"),
                    )
                    AppTab.TEMPLATES -> FloatingActionButton(
                        onClick = {
                            editingTemplate = null
                            showTemplateSheet = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_new_template"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Create message template")
                    }
                    else -> Unit
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                icon = {
                                    val badgeCount = if (dest.tab == AppTab.QUEUE) uiState.dueCount else 0
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge { Text(badgeCount.toString()) }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    }
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.tab.route}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Crossfade(
                        targetState = currentTab,
                        label = "tab_crossfade",
                    ) { tab ->
                        val effectivePadding = if (useRail) {
                            PaddingValues(
                                top = innerPadding.calculateTopPadding(),
                                bottom = innerPadding.calculateBottomPadding(),
                            )
                        } else {
                            innerPadding
                        }

                        when (tab) {
                            AppTab.SCHEDULE -> ScheduleScreen(
                                uiState = uiState,
                                onSearchChange = viewModel::setSearchQuery,
                                onFilterChange = viewModel::setScheduleFilter,
                                onSelectedDateChange = viewModel::setSelectedDate,
                                onSyncClick = {
                                    if (uiState.permissions.hasCalendar) viewModel.syncCalendar()
                                    else requestAppPermissions()
                                },
                                onRequestPermissions = requestAppPermissions,
                                onOpenAppointment = { editingAppointment = it },
                                onQuickSendWhatsApp = { appointment ->
                                    if (appointment.hasContactPhone) {
                                        val template = appointment.reminder?.templateId?.let { id ->
                                            uiState.templates.firstOrNull { it.id == id }
                                        } ?: uiState.defaultTemplate
                                        val body = appointment.reminder?.customMessage?.takeIf { it.isNotBlank() }
                                            ?: template?.body
                                            ?: "Hi {name}, reminder for {title} on {date} at {time}."
                                        val rendered = TemplateRenderer.render(body, appointment)
                                        viewModel.sendViaWhatsApp(
                                            appointment = appointment,
                                            contactName = appointment.effectiveContactName,
                                            phoneNumber = appointment.effectivePhone,
                                            renderedMessage = rendered,
                                            templateId = template?.id,
                                            scheduledAtMillis = appointment.reminder?.scheduledAtMillis
                                                ?: System.currentTimeMillis(),
                                            leadPreset = appointment.reminder?.leadPreset ?: "custom",
                                        )
                                    } else {
                                        editingAppointment = appointment
                                    }
                                },
                                onCreateAppointmentClick = {
                                    newAppointmentInitialHour = null
                                    showNewAppointmentSheet = true
                                },
                                onCreateAppointmentAtHour = { hour ->
                                    newAppointmentInitialHour = hour
                                    showNewAppointmentSheet = true
                                },
                                onToggleSimulationMode = viewModel::setSimulationMode,
                                onPreviewAlert = viewModel::triggerSimulatedNotification,
                                contentPadding = effectivePadding,
                            )

                            AppTab.QUEUE -> QueueScreen(
                                uiState = uiState,
                                onFilterChange = viewModel::setQueueFilter,
                                onToggleAuto = viewModel::toggleReminderAuto,
                                onSendNow = viewModel::sendScheduleNow,
                                onReschedule = { schedule ->
                                    editingAppointment = viewModel.findAppointmentForSchedule(schedule)
                                },
                                onMarkSent = viewModel::markReminderSent,
                                onDelete = viewModel::deleteReminder,
                                contentPadding = effectivePadding,
                            )

                            AppTab.TEMPLATES -> TemplatesScreen(
                                templates = uiState.templates,
                                onEditTemplate = { tpl ->
                                    editingTemplate = tpl
                                    showTemplateSheet = true
                                },
                                onSetDefault = viewModel::setDefaultTemplate,
                                onDeleteTemplate = viewModel::deleteTemplate,
                                contentPadding = effectivePadding,
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                onRequestPermissions = requestAppPermissions,
                                onDefaultLeadMinutesChange = viewModel::setDefaultLeadMinutes,
                                onCountryCodeChange = viewModel::setCountryCode,
                                onWhatsAppVariantChange = viewModel::setWhatsAppVariant,
                                onOnlyGoogleCalendarsChange = viewModel::setOnlyGoogleCalendars,
                                onAutoMatchContactsChange = viewModel::setAutoMatchContacts,
                                onSyncRangeDaysChange = viewModel::setSyncRangeDays,
                                onDynamicColorChange = viewModel::setDynamicColor,
                                onToggleCalendar = viewModel::toggleCalendarSelection,
                                onSimulationModeChange = viewModel::setSimulationMode,
                                contentPadding = effectivePadding,
                            )
                        }
                    }
                }
            }
        }

        // Simulated Heads-Up WhatsApp Reminder Notification Preview
        AnimatedVisibility(
            visible = uiState.simulatedNotification != null,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            uiState.simulatedNotification?.let { banner ->
                SimulatedNotificationOverlay(
                    banner = banner,
                    onSend = {
                        viewModel.sendScheduleNow(banner.schedule)
                        viewModel.dismissSimulatedNotification()
                    },
                    onDismiss = viewModel::dismissSimulatedNotification,
                )
            }
        }
    }

    // Reminder Schedule & WhatsApp Modal Sheet
    editingAppointment?.let { appointment ->
        ReminderEditorSheet(
            appointment = appointment,
            templates = uiState.templates,
            defaultLeadMinutes = uiState.preferences.defaultLeadMinutes,
            onDismiss = { editingAppointment = null },
            onResolvePickedContact = viewModel::resolvePickedContact,
            onSaveSchedule = { name, phone, templateId, customMsg, scheduledAt, preset, autoEnabled, rendered ->
                viewModel.saveReminder(
                    appointment = appointment,
                    contactName = name,
                    phoneNumber = phone,
                    templateId = templateId,
                    customMessage = customMsg,
                    scheduledAtMillis = scheduledAt,
                    leadPreset = preset,
                    isAutoEnabled = autoEnabled,
                    renderedMessage = rendered,
                )
                editingAppointment = null
            },
            onSendNow = { name, phone, rendered, templateId, scheduledAt, preset ->
                viewModel.sendViaWhatsApp(
                    appointment = appointment,
                    contactName = name,
                    phoneNumber = phone,
                    renderedMessage = rendered,
                    templateId = templateId,
                    scheduledAtMillis = scheduledAt,
                    leadPreset = preset,
                )
                editingAppointment = null
            },
            onDeleteLocalAppointment = appointment.localId?.let { id ->
                {
                    viewModel.deleteLocalAppointment(id)
                    editingAppointment = null
                }
            },
            onDeleteReminder = appointment.reminder?.let {
                {
                    viewModel.deleteReminder(appointment.key)
                    editingAppointment = null
                }
            },
        )
    }

    // New Local Appointment Modal Sheet
    if (showNewAppointmentSheet) {
        NewAppointmentSheet(
            initialDateMillis = uiState.selectedDateMillis,
            initialHour = newAppointmentInitialHour,
            onDismiss = {
                showNewAppointmentSheet = false
                newAppointmentInitialHour = null
            },
            onResolvePickedContact = viewModel::resolvePickedContact,
            onSave = { title, location, desc, start, end, name, phone, autoSchedule ->
                viewModel.createLocalAppointment(
                    title = title,
                    location = location,
                    description = desc,
                    startTimeMillis = start,
                    endTimeMillis = end,
                    clientName = name,
                    clientPhone = phone,
                    autoScheduleReminder = autoSchedule,
                )
                showNewAppointmentSheet = false
                newAppointmentInitialHour = null
            },
        )
    }

    // Template Editor Modal Sheet
    if (showTemplateSheet) {
        TemplateEditorSheet(
            existing = editingTemplate,
            onDismiss = {
                showTemplateSheet = false
                editingTemplate = null
            },
            onSave = { id, name, category, body, isDefault ->
                viewModel.saveTemplate(id, name, category, body, isDefault)
                showTemplateSheet = false
                editingTemplate = null
            },
        )
    }
}

@Composable
private fun SimulatedNotificationOverlay(
    banner: SimulatedNotificationBanner,
    onSend: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("simulated_notification_overlay"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = WhatsAppBrandGreen,
                )
                Text(
                    text = "WhatsApp Reminder • ${banner.schedule.sourceTitle}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = DateTimeFormats.formatTime(banner.schedule.appointmentStartMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.75f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss notification preview",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.inverseOnSurface,
                    )
                }
            }
            Text(
                text = "To ${banner.schedule.contactName.ifBlank { "Client" }} (${banner.schedule.phoneNumber.ifBlank { "No phone" }})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.75f),
            )
            Text(
                text = "\"${banner.renderedMessage}\"",
                style = MaterialTheme.typography.bodySmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        "Dismiss",
                        color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.85f),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onSend,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppBrandGreen,
                        contentColor = WhatsAppBrandOnGreen,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("simulated_notif_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Send via WhatsApp")
                }
            }
        }
    }
}
