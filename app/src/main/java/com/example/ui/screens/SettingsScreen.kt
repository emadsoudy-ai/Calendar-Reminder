package com.example.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.example.data.prefs.WhatsAppVariant
import com.example.ui.MainUiState
import com.example.ui.components.StatusPill

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onRequestPermissions: () -> Unit,
    onDefaultLeadMinutesChange: (Int) -> Unit,
    onCountryCodeChange: (String) -> Unit,
    onWhatsAppVariantChange: (WhatsAppVariant) -> Unit,
    onOnlyGoogleCalendarsChange: (Boolean) -> Unit,
    onAutoMatchContactsChange: (Boolean) -> Unit,
    onSyncRangeDaysChange: (Int) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onToggleCalendar: (String) -> Unit,
    onSimulationModeChange: (Boolean) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var countryCodeDraft by remember(uiState.preferences.preferredCountryCode) {
        mutableStateOf(uiState.preferences.preferredCountryCode)
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineLarge,
                    )
                    Text(
                        text = "Configure Google Calendar sync, contact matching, and WhatsApp defaults.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Simulation Mode Toggle
            item {
                SettingsSectionCard(title = "Interactive Demo") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Science,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                            )
                            Column {
                                Text("Simulation Mode", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = "Preview sample Google Calendar events & WhatsApp alerts without touching real data",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = uiState.isSimulationMode,
                            onCheckedChange = onSimulationModeChange,
                            modifier = Modifier.testTag("setting_simulation_switch"),
                        )
                    }
                }
            }

            // Permissions & System Status
            item {
                SettingsSectionCard(title = "Connections & Permissions") {
                    PermissionStatusRow(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "Google Calendar Access",
                        granted = uiState.permissions.hasCalendar,
                        onAction = onRequestPermissions,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    PermissionStatusRow(
                        icon = Icons.Rounded.Contacts,
                        title = "Contacts Auto-Match",
                        granted = uiState.permissions.hasContacts,
                        onAction = onRequestPermissions,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    PermissionStatusRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Reminder Notifications",
                        granted = uiState.permissions.hasNotifications,
                        onAction = onRequestPermissions,
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        PermissionStatusRow(
                            icon = Icons.Rounded.Alarm,
                            title = "Exact Reminder Timing",
                            granted = uiState.permissions.canExactAlarm,
                            actionLabel = if (uiState.permissions.canExactAlarm) "Enabled" else "Open",
                            onAction = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        },
                                    )
                                }
                            },
                        )
                    }
                }
            }

            // Calendar Sync Settings
            item {
                SettingsSectionCard(title = "Google Calendar Sync") {
                    ToggleRow(
                        title = "Google accounts only",
                        subtitle = "Filter out local or holiday calendars",
                        checked = uiState.preferences.onlyGoogleCalendars,
                        onCheckedChange = onOnlyGoogleCalendarsChange,
                        testTag = "setting_only_google_switch",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    ToggleRow(
                        title = "Auto-match client contacts",
                        subtitle = "Lookup phone numbers from attendee email, name, or invite notes",
                        checked = uiState.preferences.autoMatchContacts,
                        onCheckedChange = onAutoMatchContactsChange,
                        testTag = "setting_auto_match_switch",
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Sync window", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(7 to "7 days", 14 to "14 days", 30 to "30 days", 90 to "90 days").forEach { (days, label) ->
                                FilterChip(
                                    selected = uiState.preferences.syncRangeDays == days,
                                    onClick = { onSyncRangeDaysChange(days) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }

                    if (uiState.calendars.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Detected calendars", style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                uiState.calendars.forEach { cal ->
                                    val selected = uiState.preferences.selectedCalendarIds.isEmpty() ||
                                        cal.id in uiState.preferences.selectedCalendarIds
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onToggleCalendar(cal.id) },
                                        label = { Text(cal.displayName) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // WhatsApp & Automation Defaults
            item {
                SettingsSectionCard(title = "WhatsApp & Defaults") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Preferred WhatsApp app", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WhatsAppVariant.entries.forEach { variant ->
                                val installed = variant in uiState.installedWhatsApp
                                FilterChip(
                                    selected = uiState.preferences.whatsAppVariant == variant,
                                    onClick = { onWhatsAppVariantChange(variant) },
                                    label = {
                                        Text(if (installed) "${variant.label} • Ready" else variant.label)
                                    },
                                    modifier = Modifier.testTag("wa_variant_${variant.name.lowercase()}"),
                                )
                            }
                        }
                        if (uiState.installedWhatsApp.isEmpty()) {
                            Text(
                                text = "WhatsApp isn't detected on this device yet — RemindFlow will open via api.whatsapp.com link when triggered.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = countryCodeDraft,
                            onValueChange = { countryCodeDraft = it },
                            label = { Text("Default Country Code") },
                            placeholder = { Text("+1") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("country_code_input"),
                        )
                        TextButton(
                            onClick = { onCountryCodeChange(countryCodeDraft) },
                            modifier = Modifier.testTag("save_country_code_button"),
                        ) {
                            Text("Save")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Default reminder lead time", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                30 to "30 min",
                                60 to "1 hour",
                                120 to "2 hours",
                                1440 to "24 hours",
                            ).forEach { (mins, label) ->
                                FilterChip(
                                    selected = uiState.preferences.defaultLeadMinutes == mins,
                                    onClick = { onDefaultLeadMinutesChange(mins) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }
            }

            // Appearance
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item {
                    SettingsSectionCard(title = "Appearance") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text("Material You dynamic color", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        text = "Adapt app colors to your Android wallpaper",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = uiState.preferences.dynamicColorEnabled,
                                onCheckedChange = onDynamicColorChange,
                                modifier = Modifier.testTag("dynamic_color_switch"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            content()
        }
    }
}

@Composable
private fun PermissionStatusRow(
    icon: ImageVector,
    title: String,
    granted: Boolean,
    actionLabel: String? = null,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.width(8.dp))
        if (granted) {
            StatusPill(
                label = actionLabel ?: "Granted",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                icon = Icons.Rounded.CheckCircle,
            )
        } else {
            TextButton(onClick = onAction) {
                Icon(
                    Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.tertiary,
                )
                Spacer(Modifier.width(4.dp))
                Text(actionLabel ?: "Allow")
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
