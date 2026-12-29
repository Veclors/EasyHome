package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppPickerSheet
import com.example.ui.HomeOptionsSheet
import com.example.ui.HomeScreen
import com.example.ui.LauncherViewModel
import com.example.ui.WallpaperSheet
import com.example.ui.WeatherDialog
import com.example.ui.theme.EasyHomeTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            EasyHomeTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val context = LocalContext.current
                val view = LocalView.current
                val lifecycleOwner = LocalLifecycleOwner.current
                var currentTimeMillis by remember { mutableLongStateOf(viewModel.getDisplayTimeMillis()) }

                // Refresh displayed time immediately whenever internet clock sync finishes or toggles.
                LaunchedEffect(
                    state.clockState.syncedEpochMs,
                    state.clockState.enabled,
                    state.clockState.status,
                ) {
                    currentTimeMillis = viewModel.getDisplayTimeMillis()
                }

                // Keep status bar icons crisp against both light and dark wallpapers.
                val darkStatusBarIcons = if (state.isWallpaperOpen || state.isPickerOpen) {
                    !androidx.compose.foundation.isSystemInDarkTheme()
                } else {
                    !state.wallpaper.useLightHeaderText
                }
                SideEffect {
                    WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars =
                        darkStatusBarIcons
                }

                val defaultHomeRoleLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult(),
                ) {
                    viewModel.refreshSystemState()
                }

                // Zero-permission Android Photo Picker (Google Play compliant).
                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia(),
                ) { uri ->
                    if (uri != null) {
                        viewModel.importWallpaperPhoto(uri)
                    }
                }

                fun requestSetAsDefaultHome() {
                    val roleIntent = viewModel.getDefaultHomeRoleIntent()
                    if (roleIntent != null) {
                        viewModel.closeOptions()
                        defaultHomeRoleLauncher.launch(roleIntent)
                    } else {
                        viewModel.openHomeSettings()
                    }
                }

                fun openHomePickerAndClose() {
                    viewModel.openHomeSettings()
                    finishAndRemoveTask()
                }

                fun switchToDeviceLauncherAndClose() {
                    if (viewModel.switchToOtherDeviceLauncher()) {
                        finishAndRemoveTask()
                    }
                }

                // Zero-CPU clock, network & package listeners: active only while launcher is visible.
                DisposableEffect(lifecycleOwner, context) {
                    val timeReceiver = object : BroadcastReceiver() {
                        override fun onReceive(ctx: Context?, intent: Intent?) {
                            currentTimeMillis = viewModel.getDisplayTimeMillis()
                        }
                    }
                    val packageReceiver = object : BroadcastReceiver() {
                        override fun onReceive(ctx: Context?, intent: Intent?) {
                            viewModel.onPackagesChanged(intent?.data?.schemeSpecificPart)
                        }
                    }
                    val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
                    val networkCallback = object : ConnectivityManager.NetworkCallback() {
                        override fun onAvailable(network: Network) {
                            viewModel.onNetworkAvailable()
                        }
                    }

                    val timeFilter = IntentFilter().apply {
                        addAction(Intent.ACTION_TIME_TICK)
                        addAction(Intent.ACTION_TIME_CHANGED)
                        addAction(Intent.ACTION_TIMEZONE_CHANGED)
                        addAction(Intent.ACTION_DATE_CHANGED)
                    }
                    val packageFilter = IntentFilter().apply {
                        addAction(Intent.ACTION_PACKAGE_ADDED)
                        addAction(Intent.ACTION_PACKAGE_REMOVED)
                        addAction(Intent.ACTION_PACKAGE_CHANGED)
                        addAction(Intent.ACTION_PACKAGE_REPLACED)
                        addDataScheme("package")
                    }
                    val networkRequest = NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build()

                    var receiversRegistered = false

                    fun registerReceivers() {
                        if (receiversRegistered) return
                        ContextCompat.registerReceiver(
                            context,
                            timeReceiver,
                            timeFilter,
                            ContextCompat.RECEIVER_NOT_EXPORTED,
                        )
                        ContextCompat.registerReceiver(
                            context,
                            packageReceiver,
                            packageFilter,
                            ContextCompat.RECEIVER_NOT_EXPORTED,
                        )
                        runCatching {
                            connectivityManager?.registerNetworkCallback(networkRequest, networkCallback)
                        }
                        receiversRegistered = true
                    }

                    fun unregisterReceivers() {
                        if (!receiversRegistered) return
                        runCatching { context.unregisterReceiver(timeReceiver) }
                        runCatching { context.unregisterReceiver(packageReceiver) }
                        runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
                        receiversRegistered = false
                    }

                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> {
                                currentTimeMillis = viewModel.getDisplayTimeMillis()
                                viewModel.refreshSystemState()
                                viewModel.syncInternetClockIfNeeded()
                                viewModel.refreshWeatherIfNeeded()
                                registerReceivers()
                            }
                            Lifecycle.Event.ON_STOP -> {
                                viewModel.persistLastKnownTimeSnapshot()
                                unregisterReceivers()
                            }
                            else -> Unit
                        }
                    }

                    lifecycleOwner.lifecycle.addObserver(observer)
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                        registerReceivers()
                    }

                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        unregisterReceivers()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    HomeScreen(
                        state = state,
                        currentTimeMillis = currentTimeMillis,
                        onAddAppClick = viewModel::openPicker,
                        onOpenOptions = viewModel::openOptions,
                        onExitEditMode = { viewModel.setEditMode(false) },
                        onEnterEditMode = { viewModel.setEditMode(true) },
                        onAppClick = viewModel::launchPinnedApp,
                        onMoveApp = viewModel::movePinned,
                        onRemoveApp = viewModel::removePinned,
                        onSetDefaultHomeClick = ::requestSetAsDefaultHome,
                        onDismissDefaultHint = viewModel::dismissDefaultHint,
                        onDismissMissingDialog = viewModel::dismissMissingAppDialog,
                        onConfirmRemoveMissing = viewModel::removePinned,
                        onBlockedBackPressed = viewModel::onBlockedBackPressed,
                        onDismissExitDialog = viewModel::dismissExitDialog,
                        onOpenHomePickerToExit = ::openHomePickerAndClose,
                        onSwitchToDeviceLauncherNow = ::switchToDeviceLauncherAndClose,
                        onRetryClockSync = { viewModel.syncInternetClock(manual = true) },
                        onWeatherClick = viewModel::openWeatherDialog,
                        onStatusMessageShown = viewModel::consumeStatusMessage,
                        getCachedIcon = viewModel::getCachedIcon,
                        loadIcon = viewModel::loadIcon,
                        getCachedWallpaper = viewModel::getCachedWallpaperBitmap,
                        loadWallpaper = viewModel::loadWallpaperBitmap,
                    )

                    AnimatedVisibility(
                        visible = state.isPickerOpen,
                        enter = slideInVertically(initialOffsetY = { it / 4 }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it / 4 }) + fadeOut(),
                    ) {
                        AppPickerSheet(
                            state = state,
                            onClose = viewModel::closePicker,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onFilterChange = viewModel::setPickerFilter,
                            onToggleApp = viewModel::togglePinned,
                            getCachedIcon = viewModel::getCachedIcon,
                            loadIcon = viewModel::loadIcon,
                        )
                    }

                    AnimatedVisibility(
                        visible = state.isWallpaperOpen,
                        enter = slideInVertically(initialOffsetY = { it / 4 }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it / 4 }) + fadeOut(),
                    ) {
                        WallpaperSheet(
                            state = state,
                            currentTimeMillis = currentTimeMillis,
                            onClose = viewModel::closeWallpaper,
                            onPickPhotoClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            onRemoveCustomPhoto = viewModel::removeCustomWallpaperPhoto,
                            onSelectCustomPhoto = viewModel::selectCustomWallpaperPhoto,
                            onSelectPreset = viewModel::selectWallpaperPreset,
                            onSelectDim = viewModel::selectWallpaperDim,
                            getCachedWallpaper = viewModel::getCachedWallpaperBitmap,
                            loadWallpaper = viewModel::loadWallpaperBitmap,
                            loadPresetThumb = viewModel::loadWallpaperPresetThumb,
                            loadCustomThumb = { _ -> viewModel.loadCustomWallpaperThumb() },
                        )
                    }

                    if (state.isOptionsOpen) {
                        HomeOptionsSheet(
                            state = state,
                            currentTimeMillis = currentTimeMillis,
                            onDismiss = viewModel::closeOptions,
                            onStartEditMode = { viewModel.setEditMode(true) },
                            onSelectTileSize = viewModel::setTileSize,
                            onOpenWallpaper = viewModel::openWallpaper,
                            onToggleInternetClock = viewModel::setInternetClockEnabled,
                            onSyncClockNow = { viewModel.syncInternetClock(manual = true) },
                            onSelectTimeZone = viewModel::setTimeZoneId,
                            onOpenHomeSettings = ::requestSetAsDefaultHome,
                            onOpenSystemSettings = viewModel::openSystemSettings,
                            onExitToDeviceThemeClick = viewModel::requestExitDialog,
                        )
                    }

                    if (state.isWeatherDialogOpen) {
                        WeatherDialog(
                            weather = state.weather,
                            timeZoneId = state.clockState.timeZoneId,
                            citySearchResults = state.citySearchResults,
                            isSearchingCities = state.isSearchingCities,
                            hasSearchedCities = state.hasSearchedCities,
                            onSearchCities = viewModel::searchWeatherCities,
                            onSelectCity = viewModel::selectWeatherCity,
                            onToggleUnit = viewModel::toggleWeatherUnit,
                            onRefresh = { viewModel.refreshWeather(manual = true) },
                            onDismiss = viewModel::closeWeatherDialog,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Pressing Home returns cleanly to Easy Home (closing any open child modal/edit mode)
        // instead of closing Easy Home itself.
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.closePicker()
            viewModel.closeOptions()
            viewModel.closeWallpaper()
            viewModel.closeWeatherDialog()
            viewModel.dismissExitDialog()
            viewModel.setEditMode(false)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        viewModel.handleTrimMemory(level)
    }
}
