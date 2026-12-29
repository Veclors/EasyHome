package com.example.ui

import android.graphics.Bitmap
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ClockSyncStatus
import com.example.data.LauncherUiState
import com.example.data.PinnedApp
import com.example.data.TileSize
import com.example.data.WallpaperConfig
import com.example.data.WeatherState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun HomeScreen(
    state: LauncherUiState,
    currentTimeMillis: Long,
    onAddAppClick: () -> Unit,
    onOpenOptions: () -> Unit,
    onExitEditMode: () -> Unit,
    onEnterEditMode: () -> Unit,
    onAppClick: (PinnedApp) -> Unit,
    onMoveApp: (PinnedApp, Int) -> Unit,
    onRemoveApp: (PinnedApp) -> Unit,
    onSetDefaultHomeClick: () -> Unit,
    onDismissDefaultHint: () -> Unit,
    onDismissMissingDialog: () -> Unit,
    onConfirmRemoveMissing: (PinnedApp) -> Unit,
    onBlockedBackPressed: () -> Unit,
    onDismissExitDialog: () -> Unit,
    onOpenHomePickerToExit: () -> Unit,
    onSwitchToDeviceLauncherNow: () -> Unit,
    onRetryClockSync: () -> Unit,
    onWeatherClick: () -> Unit,
    onStatusMessageShown: () -> Unit,
    getCachedIcon: (String, Boolean) -> Bitmap?,
    loadIcon: suspend (String, String, Boolean) -> Bitmap?,
    getCachedWallpaper: (WallpaperConfig) -> Bitmap?,
    loadWallpaper: suspend (WallpaperConfig) -> Bitmap?,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val wallpaper = state.wallpaper
    val useLightHeaderText = wallpaper.useLightHeaderText

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onStatusMessageShown()
    }

    // Pressing Back never closes Easy Home unexpectedly; exit is only via Home Options button.
    BackHandler(
        enabled = !state.isPickerOpen &&
            !state.isOptionsOpen &&
            !state.isWallpaperOpen &&
            !state.isExitDialogOpen &&
            !state.isWeatherDialogOpen,
    ) {
        if (state.isEditMode) {
            onExitEditMode()
        } else {
            onBlockedBackPressed()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        WallpaperBackdrop(
            config = wallpaper,
            getCachedBitmap = getCachedWallpaper,
            loadBitmap = loadWallpaper,
            modifier = Modifier.fillMaxSize(),
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
        floatingActionButton = {
            if (!state.isEditMode) {
                ExtendedFloatingActionButton(
                    onClick = onAddAppClick,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(20.dp),
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 3.dp,
                        pressedElevation = 6.dp,
                    ),
                    modifier = Modifier
                        .height(58.dp)
                        .testTag("add_app_fab"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = stringResource(R.string.home_add_app_cd),
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.home_add_app),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                HomeClockHeader(
                    currentTimeMillis = currentTimeMillis,
                    timeZoneId = state.clockState.timeZoneId,
                    clockStatus = state.clockState.status,
                    weather = state.weather,
                    isEditMode = state.isEditMode,
                    useLightText = useLightHeaderText,
                    onExitEditMode = onExitEditMode,
                    onOpenOptions = onOpenOptions,
                    onRetryClockSync = onRetryClockSync,
                    onWeatherClick = onWeatherClick,
                )

                if (state.isEditMode) {
                    Spacer(modifier = Modifier.height(12.dp))
                    EditModeBanner(onDone = onExitEditMode)
                }

                if (!state.isEditMode && !state.isDefaultLauncher && !state.isDefaultHintDismissed) {
                    Spacer(modifier = Modifier.height(12.dp))
                    SetDefaultHintCard(
                        onSetup = onSetDefaultHomeClick,
                        onDismiss = onDismissDefaultHint,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (state.pinnedApps.isEmpty()) {
                    EmptyHomeState(
                        onAddAppClick = onAddAppClick,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                } else {
                    val columns = state.tileSize.columns
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("pinned_apps_grid"),
                        contentPadding = PaddingValues(bottom = 104.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(
                            items = state.pinnedApps,
                            key = { _, app -> app.componentKey },
                        ) { index, app ->
                            PinnedAppTile(
                                app = app,
                                tileSize = state.tileSize,
                                isEditMode = state.isEditMode,
                                canMoveLeft = index > 0,
                                canMoveRight = index < state.pinnedApps.lastIndex,
                                cacheVersion = state.iconCacheVersion,
                                onClick = { onAppClick(app) },
                                onLongClick = { if (!state.isEditMode) onEnterEditMode() },
                                onMoveLeft = { onMoveApp(app, -1) },
                                onMoveRight = { onMoveApp(app, 1) },
                                onRemove = { onRemoveApp(app) },
                                isOverPhoto = wallpaper.isPhotoOrScenic,
                                getCachedIcon = getCachedIcon,
                                loadIcon = loadIcon,
                            )
                        }

                        if (!state.isEditMode) {
                            item(key = "add_tile_inline", span = { GridItemSpan(1) }) {
                                InlineAddAppTile(
                                    tileSize = state.tileSize,
                                    isOverPhoto = wallpaper.isPhotoOrScenic,
                                    onClick = onAddAppClick,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }

    val missingApp = state.missingAppToConfirm
    if (missingApp != null) {
        AlertDialog(
            onDismissRequest = onDismissMissingDialog,
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_warning),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
            },
            title = {
                Text(
                    text = missingApp.label,
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.home_app_missing),
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                Button(
                    onClick = { onConfirmRemoveMissing(missingApp) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_remove_missing_button"),
                ) {
                    Text(stringResource(R.string.home_app_missing_action))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissMissingDialog) {
                    Text(stringResource(R.string.home_edit_done))
                }
            },
        )
    }

    if (state.isExitDialogOpen) {
        AlertDialog(
            onDismissRequest = onDismissExitDialog,
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_exit_home),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.exit_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (state.isDefaultLauncher) {
                            stringResource(R.string.exit_dialog_message_default)
                        } else {
                            stringResource(R.string.exit_dialog_message_normal)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (state.isDefaultLauncher) {
                        TextButton(
                            onClick = onSwitchToDeviceLauncherNow,
                            modifier = Modifier.testTag("exit_switch_now_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.exit_dialog_switch_now),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (state.isDefaultLauncher) {
                            onOpenHomePickerToExit()
                        } else {
                            onSwitchToDeviceLauncherNow()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_exit_app_button"),
                ) {
                    Text(
                        text = if (state.isDefaultLauncher) {
                            stringResource(R.string.exit_dialog_confirm_default)
                        } else {
                            stringResource(R.string.exit_dialog_confirm_normal)
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissExitDialog,
                    modifier = Modifier.testTag("cancel_exit_app_button"),
                ) {
                    Text(stringResource(R.string.exit_dialog_cancel))
                }
            },
        )
    }
}

@Composable
private fun HomeClockHeader(
    currentTimeMillis: Long,
    timeZoneId: String,
    clockStatus: ClockSyncStatus,
    weather: WeatherState,
    isEditMode: Boolean,
    useLightText: Boolean,
    onExitEditMode: () -> Unit,
    onOpenOptions: () -> Unit,
    onRetryClockSync: () -> Unit,
    onWeatherClick: () -> Unit,
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val timeZone = remember(timeZoneId) {
        if (timeZoneId.isBlank()) TimeZone.getDefault() else TimeZone.getTimeZone(timeZoneId)
    }
    val date = remember(currentTimeMillis) { Date(currentTimeMillis) }
    val timeText = remember(currentTimeMillis, is24Hour, timeZoneId) {
        val pattern = if (is24Hour) "HH:mm" else "h:mm"
        SimpleDateFormat(pattern, Locale.getDefault()).apply { this.timeZone = timeZone }.format(date)
    }
    val amPmText = remember(currentTimeMillis, is24Hour, timeZoneId) {
        if (is24Hour) "" else SimpleDateFormat("a", Locale.getDefault()).apply {
            this.timeZone = timeZone
        }.format(date)
    }
    val dayAndDateText = remember(currentTimeMillis, timeZoneId) {
        SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).apply {
            this.timeZone = timeZone
        }.format(date)
    }
    val primaryInk = if (useLightText) Color.White else Color(0xFF161D1C)
    val accentInk = if (useLightText) Color(0xFFD6F2EE) else MaterialTheme.colorScheme.primary
    val dateInk = if (useLightText) Color.White.copy(alpha = 0.88f) else Color(0xFF3E4B48)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 8.dp, bottom = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 46.sp,
                        lineHeight = 52.sp,
                    ),
                    color = primaryInk,
                    maxLines = 1,
                    modifier = Modifier.testTag("home_clock_text"),
                )
                if (amPmText.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = amPmText,
                        style = MaterialTheme.typography.labelLarge,
                        color = accentInk,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isEditMode) {
                Button(
                    onClick = onExitEditMode,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("header_done_button"),
                ) {
                    Text(
                        text = stringResource(R.string.home_edit_done),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WeatherPill(
                        weather = weather,
                        onClick = onWeatherClick,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        IconButton(
                            onClick = onOpenOptions,
                            modifier = Modifier.testTag("home_options_button"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = stringResource(R.string.home_options_cd),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = dayAndDateText,
            style = MaterialTheme.typography.titleMedium,
            color = dateInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("home_date_text"),
        )

        if (clockStatus == ClockSyncStatus.SYNCING ||
            clockStatus == ClockSyncStatus.NEEDS_RESYNC_AFTER_REBOOT
        ) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        enabled = clockStatus != ClockSyncStatus.SYNCING,
                        onClick = onRetryClockSync,
                    )
                    .testTag("home_clock_sync_badge"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sync),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (clockStatus == ClockSyncStatus.SYNCING) {
                            stringResource(R.string.clock_home_badge_syncing)
                        } else {
                            stringResource(R.string.clock_home_badge_waiting)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherPill(
    weather: WeatherState,
    onClick: () -> Unit,
) {
    val label = when {
        weather.hasData -> weather.formattedTemperature()
        weather.hasCity -> "--°"
        else -> stringResource(R.string.weather_pill_setup)
    }
    val cd = if (weather.hasData) {
        val summary = "${weather.formattedTemperature(includeUnit = true)}, ${stringResource(weather.conditionLabelRes())}"
        stringResource(R.string.weather_pill_cd, summary)
    } else {
        stringResource(R.string.weather_pill_setup_cd)
    }
    val iconRes = if (weather.hasData) weather.iconRes() else R.drawable.ic_weather_sun

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = cd }
            .testTag("weather_pill_button"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (weather.hasCity) 12.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = label,
                style = if (weather.hasCity) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.labelMedium
                },
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EditModeBanner(onDone: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.home_edit_mode_banner),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                onClick = onDone,
                modifier = Modifier.testTag("banner_done_button"),
            ) {
                Text(
                    text = stringResource(R.string.home_edit_done),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
private fun SetDefaultHintCard(
    onSetup: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("default_home_hint_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_set_default_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.home_set_default_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }
            TextButton(
                onClick = onSetup,
                modifier = Modifier.testTag("set_default_setup_button"),
            ) {
                Text(
                    text = stringResource(R.string.home_set_default_action),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_default_hint_button"),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.home_dismiss_cd),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedAppTile(
    app: PinnedApp,
    tileSize: TileSize,
    isEditMode: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    cacheVersion: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRemove: () -> Unit,
    isOverPhoto: Boolean,
    getCachedIcon: (String, Boolean) -> Bitmap?,
    loadIcon: suspend (String, String, Boolean) -> Bitmap?,
) {
    val isExtraLarge = tileSize == TileSize.EXTRA_LARGE
    val iconSize = if (isExtraLarge) 64.dp else 50.dp
    val tileMinHeight = if (isExtraLarge) 154.dp else 132.dp
    val openCd = stringResource(R.string.home_open_app_cd, app.label)
    val moveLeftCd = stringResource(R.string.home_move_left_cd, app.label)
    val moveRightCd = stringResource(R.string.home_move_right_cd, app.label)
    val removeCd = stringResource(R.string.home_remove_cd, app.label)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isEditMode) tileMinHeight + 48.dp else tileMinHeight)
            .clip(RoundedCornerShape(24.dp))
            .then(
                if (isEditMode) {
                    Modifier
                } else {
                    Modifier.combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongClick,
                    )
                }
            )
            .semantics {
                if (!isEditMode) contentDescription = openCd
            }
            .testTag("pinned_app_${app.packageName}"),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isOverPhoto) 0.92f else 1f),
        border = BorderStroke(
            width = if (isEditMode) 2.dp else 1.dp,
            color = if (isEditMode) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.outline
            },
        ),
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(iconSize)
                    .alpha(if (app.isInstalled) 1f else 0.45f),
            ) {
                AppIconImage(
                    packageName = app.packageName,
                    activityName = app.activityName,
                    label = app.label,
                    cacheVersion = cacheVersion,
                    forPicker = false,
                    getCached = getCachedIcon,
                    loadIcon = loadIcon,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = app.label,
                style = if (isExtraLarge) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, lineHeight = 18.sp)
                },
                color = if (app.isInstalled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )

            if (isEditMode) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onMoveLeft,
                        enabled = canMoveLeft,
                        modifier = Modifier.testTag("move_left_${app.packageName}"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = moveLeftCd,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .testTag("remove_app_${app.packageName}"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_remove_minus),
                            contentDescription = removeCd,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(
                        onClick = onMoveRight,
                        enabled = canMoveRight,
                        modifier = Modifier.testTag("move_right_${app.packageName}"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_forward),
                            contentDescription = moveRightCd,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineAddAppTile(
    tileSize: TileSize,
    isOverPhoto: Boolean,
    onClick: () -> Unit,
) {
    val isExtraLarge = tileSize == TileSize.EXTRA_LARGE
    val tileHeight = if (isExtraLarge) 154.dp else 132.dp
    val circleSize = if (isExtraLarge) 58.dp else 46.dp

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(tileHeight)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("inline_add_app_tile"),
        shape = RoundedCornerShape(24.dp),
        color = if (isOverPhoto) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        },
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(circleSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(if (isExtraLarge) 32.dp else 26.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (isExtraLarge) {
                    stringResource(R.string.home_add_app)
                } else {
                    stringResource(R.string.home_edit_quick_add)
                },
                style = if (isExtraLarge) {
                    MaterialTheme.typography.titleMedium
                } else {
                    MaterialTheme.typography.labelLarge
                },
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun EmptyHomeState(
    onAddAppClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .padding(bottom = 84.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_easy_home_mark),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(22.dp)),
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.home_empty_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.home_empty_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onAddAppClick,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("empty_state_add_button"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.home_add_app),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}
