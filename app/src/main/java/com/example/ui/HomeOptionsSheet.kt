package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ClockSyncStatus
import com.example.data.InternetClockState
import com.example.data.LauncherUiState
import com.example.data.TileSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeOptionsSheet(
    state: LauncherUiState,
    currentTimeMillis: Long,
    onDismiss: () -> Unit,
    onStartEditMode: () -> Unit,
    onSelectTileSize: (TileSize) -> Unit,
    onOpenWallpaper: () -> Unit,
    onToggleInternetClock: (Boolean) -> Unit,
    onSyncClockNow: () -> Unit,
    onSelectTimeZone: (String) -> Unit,
    onOpenHomeSettings: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onExitToDeviceThemeClick: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showTimeZonePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.options_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("options_close_button"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.options_close_cd),
                    )
                }
            }

            // Tile Size selector
            Text(
                text = stringResource(R.string.options_tile_size_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TileSizeOptionCard(
                    title = stringResource(R.string.options_size_xl),
                    subtitle = stringResource(R.string.options_size_xl_sub),
                    iconRes = R.drawable.ic_grid_2,
                    selected = state.tileSize == TileSize.EXTRA_LARGE,
                    onClick = { onSelectTileSize(TileSize.EXTRA_LARGE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tile_size_xl_option"),
                )
                TileSizeOptionCard(
                    title = stringResource(R.string.options_size_large),
                    subtitle = stringResource(R.string.options_size_large_sub),
                    iconRes = R.drawable.ic_grid_3,
                    selected = state.tileSize == TileSize.LARGE,
                    onClick = { onSelectTileSize(TileSize.LARGE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tile_size_large_option"),
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Wallpaper picker
            OptionsActionCard(
                title = stringResource(R.string.options_wallpaper_title),
                subtitle = stringResource(R.string.options_wallpaper_subtitle),
                enabled = true,
                onClick = onOpenWallpaper,
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_wallpaper),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                },
                modifier = Modifier.testTag("options_wallpaper_button"),
            )

            // Internet Clock sync settings
            InternetClockOptionCard(
                clockState = state.clockState,
                currentTimeMillis = currentTimeMillis,
                onToggleEnabled = onToggleInternetClock,
                onSyncNow = onSyncClockNow,
                onOpenTimeZonePicker = { showTimeZonePicker = true },
            )

            // Arrange / Remove Apps
            OptionsActionCard(
                title = stringResource(R.string.options_arrange_title),
                subtitle = stringResource(R.string.options_arrange_subtitle),
                enabled = state.pinnedApps.isNotEmpty(),
                onClick = onStartEditMode,
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit_apps),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                },
                modifier = Modifier.testTag("options_arrange_button"),
            )

            // Default Home Screen setting
            OptionsActionCard(
                title = stringResource(R.string.options_default_launcher_title),
                subtitle = if (state.isDefaultLauncher) {
                    stringResource(R.string.options_default_launcher_active)
                } else {
                    stringResource(R.string.options_default_launcher_subtitle)
                },
                enabled = true,
                onClick = onOpenHomeSettings,
                leadingIcon = {
                    Icon(
                        painter = painterResource(
                            if (state.isDefaultLauncher) R.drawable.ic_check else R.drawable.ic_home,
                        ),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                },
                modifier = Modifier.testTag("options_default_home_button"),
            )

            // Open Phone Settings
            OptionsActionCard(
                title = stringResource(R.string.options_phone_settings_title),
                subtitle = stringResource(R.string.options_phone_settings_subtitle),
                enabled = true,
                onClick = onOpenSystemSettings,
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                },
                modifier = Modifier.testTag("options_phone_settings_button"),
            )

            // Close Easy Home and return to the device's original launcher/theme
            OptionsActionCard(
                title = stringResource(R.string.options_exit_title),
                subtitle = stringResource(R.string.options_exit_subtitle),
                enabled = true,
                onClick = onExitToDeviceThemeClick,
                iconContainerColor = MaterialTheme.colorScheme.errorContainer,
                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
                titleColor = MaterialTheme.colorScheme.error,
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_exit_home),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(24.dp),
                    )
                },
                modifier = Modifier.testTag("options_exit_app_button"),
            )

            Text(
                text = stringResource(R.string.options_memory_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp),
            )
        }
    }

    if (showTimeZonePicker) {
        TimeZonePickerDialog(
            selectedTimeZoneId = state.clockState.timeZoneId,
            currentTimeMillis = currentTimeMillis,
            onSelect = { zoneId ->
                onSelectTimeZone(zoneId)
                showTimeZonePicker = false
            },
            onDismiss = { showTimeZonePicker = false },
        )
    }
}

@Composable
private fun TileSizeOptionCard(
    title: String,
    subtitle: String,
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(22.dp),
                )
                if (selected) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InternetClockOptionCard(
    clockState: InternetClockState,
    currentTimeMillis: Long,
    onToggleEnabled: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onOpenTimeZonePicker: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { android.text.format.DateFormat.is24HourFormat(context) }
    val activeZone = remember(clockState.timeZoneId) { clockState.resolveTimeZone() }
    val lastSyncText = remember(clockState.lastSyncWallMs, is24Hour, clockState.timeZoneId) {
        if (clockState.lastSyncWallMs <= 0L) "" else {
            val pattern = if (is24Hour) "HH:mm" else "h:mm a"
            SimpleDateFormat(pattern, Locale.getDefault()).apply {
                timeZone = activeZone
            }.format(Date(clockState.lastSyncWallMs))
        }
    }
    val currentZoneLabel = if (clockState.timeZoneId.isBlank()) {
        stringResource(R.string.clock_timezone_auto)
    } else {
        formatZoneDisplayLabel(clockState.timeZoneId, currentTimeMillis)
    }
    val statusText = when {
        !clockState.enabled -> stringResource(R.string.clock_status_phone)
        clockState.status == ClockSyncStatus.SYNCING -> stringResource(R.string.options_clock_syncing)
        clockState.status == ClockSyncStatus.SYNCED && lastSyncText.isNotEmpty() ->
            stringResource(R.string.clock_status_synced, lastSyncText)
        clockState.status == ClockSyncStatus.NEEDS_RESYNC_AFTER_REBOOT ->
            stringResource(R.string.clock_status_waiting_boot)
        clockState.status == ClockSyncStatus.OFFLINE -> stringResource(R.string.clock_status_offline)
        else -> stringResource(R.string.clock_status_not_synced)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sync),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.options_clock_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = clockState.enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("internet_clock_switch"),
                )
            }

            // Time Zone selector row (always accessible so clock matches user's country immediately)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenTimeZonePicker)
                    .testTag("clock_timezone_button"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.clock_timezone_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = currentZoneLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_forward),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (clockState.enabled) {
                OutlinedButton(
                    onClick = onSyncNow,
                    enabled = clockState.status != ClockSyncStatus.SYNCING,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sync_clock_now_button"),
                ) {
                    if (clockState.status == ClockSyncStatus.SYNCING) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.options_clock_syncing))
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.ic_sync),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.options_clock_sync_now))
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeZonePickerDialog(
    selectedTimeZoneId: String,
    currentTimeMillis: Long,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { android.text.format.DateFormat.is24HourFormat(context) }
    var query by remember { mutableStateOf("") }

    val zoneOptions = remember {
        val featured = listOf(
            "",
            "Asia/Dhaka",
            "Asia/Kolkata",
            "Asia/Karachi",
            "Asia/Kathmandu",
            "Asia/Colombo",
            "Asia/Dubai",
            "Asia/Bangkok",
            "Asia/Singapore",
            "Asia/Kuala_Lumpur",
            "Asia/Jakarta",
            "Asia/Manila",
            "Asia/Tokyo",
            "Europe/London",
            "Europe/Paris",
            "America/New_York",
            "America/Chicago",
            "America/Los_Angeles",
            "Australia/Sydney",
            "UTC",
        )
        val available = TimeZone.getAvailableIDs()
            .filter { it.contains('/') && !it.startsWith("Etc/") && it !in featured }
            .sorted()
        featured + available
    }

    val filtered = remember(query, zoneOptions) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) zoneOptions
        else zoneOptions.filter { id ->
            val label = if (id.isEmpty()) "Phone default" else id.replace('_', ' ')
            label.contains(trimmed, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.clock_timezone_picker_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = {
                        Text(stringResource(R.string.clock_timezone_search_hint))
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timezone_search_input"),
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered, key = { it.ifEmpty { "auto" } }) { zoneId ->
                        val isSelected = zoneId == selectedTimeZoneId
                        val resolvedZone = remember(zoneId) {
                            if (zoneId.isEmpty()) TimeZone.getDefault() else TimeZone.getTimeZone(zoneId)
                        }
                        val previewTime = remember(currentTimeMillis, zoneId, is24Hour) {
                            val pattern = if (is24Hour) "HH:mm" else "h:mm a"
                            SimpleDateFormat(pattern, Locale.getDefault()).apply {
                                timeZone = resolvedZone
                            }.format(Date(currentTimeMillis))
                        }
                        val label = if (zoneId.isEmpty()) {
                            stringResource(R.string.clock_timezone_auto)
                        } else {
                            formatZoneDisplayLabel(zoneId, currentTimeMillis)
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelect(zoneId) }
                                .testTag("timezone_item_${zoneId.ifEmpty { "auto" }}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = previewTime,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.home_edit_done))
            }
        },
    )
}

private fun formatZoneDisplayLabel(zoneId: String, nowMs: Long): String {
    val tz = TimeZone.getTimeZone(zoneId)
    val offsetMs = tz.getOffset(nowMs)
    val sign = if (offsetMs >= 0) "+" else "-"
    val absMin = kotlin.math.abs(offsetMs) / 60_000
    val hours = absMin / 60
    val mins = absMin % 60
    val offsetText = if (mins == 0) "UTC$sign$hours" else "UTC$sign$hours:${mins.toString().padStart(2, '0')}"
    val city = zoneId.substringAfterLast('/').replace('_', ' ')
    return "$city ($offsetText)"
}

@Composable
private fun OptionsActionCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    leadingIcon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    iconContainerColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primaryContainer,
    borderColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.outline,
    titleColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (enabled) 1f else 0.55f),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconContainerColor),
            ) {
                leadingIcon()
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
