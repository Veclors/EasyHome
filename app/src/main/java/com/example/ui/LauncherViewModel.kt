package com.example.ui

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AppCatalog
import com.example.data.ClockSyncStatus
import com.example.data.InstalledApp
import com.example.data.InternetClockSync
import com.example.data.LauncherPrefsRepository
import com.example.data.LauncherUiState
import com.example.data.PickerFilter
import com.example.data.PinnedApp
import com.example.data.TileSize
import com.example.data.WallpaperConfig
import com.example.data.WallpaperDim
import com.example.data.WallpaperMode
import com.example.data.WallpaperPreset
import com.example.data.WallpaperStorage
import com.example.data.WeatherCityResult
import com.example.data.WeatherClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = LauncherPrefsRepository(application)
    private val catalog = AppCatalog(application)
    private val wallpaperStorage = WallpaperStorage(application)
    private val clockSync = InternetClockSync(application)
    private val weatherClient = WeatherClient()
    private var clockSyncJob: Job? = null
    private var weatherJob: Job? = null
    private var citySearchJob: Job? = null

    private val _uiState = MutableStateFlow(
        LauncherUiState(
            pinnedApps = prefs.loadPinnedApps(),
            tileSize = prefs.loadTileSize(),
            isDefaultLauncher = catalog.isDefaultLauncher(),
            isDefaultHintDismissed = prefs.isDefaultHintDismissed(),
            wallpaper = prefs.loadWallpaperConfig(wallpaperStorage.hasCustomPhoto()),
            clockState = prefs.loadInternetClockState(clockSync.getCurrentBootCount()),
            weather = prefs.loadWeatherState(),
        )
    )
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    init {
        refreshSystemState()
        syncInternetClockIfNeeded()
        refreshWeatherIfNeeded()
    }

    /**
     * Re-checks default launcher status and verifies pinned apps still exist on the phone.
     * Runs cheaply on IO without scanning all packages unless the picker is opened.
     */
    fun refreshSystemState() {
        viewModelScope.launch {
            val isDefault = withContext(Dispatchers.IO) { catalog.isDefaultLauncher() }
            val currentPinned = _uiState.value.pinnedApps
            val verified = if (currentPinned.isEmpty()) {
                currentPinned
            } else {
                withContext(Dispatchers.IO) {
                    currentPinned.map { app ->
                        app.copy(isInstalled = catalog.isComponentInstalled(app.packageName, app.activityName))
                    }
                }
            }
            _uiState.update { state ->
                state.copy(
                    isDefaultLauncher = isDefault,
                    pinnedApps = verified,
                )
            }
        }
    }

    fun onPackagesChanged(packageName: String?) {
        if (packageName != null) {
            val currentPinned = _uiState.value.pinnedApps
            currentPinned.filter { it.packageName == packageName }.forEach {
                catalog.evictIcon(it.componentKey)
            }
        }
        refreshSystemState()
        _uiState.update { it.copy(iconCacheVersion = it.iconCacheVersion + 1) }
        if (_uiState.value.isPickerOpen) {
            loadInstalledApps()
        }
    }

    fun openPicker() {
        _uiState.update {
            it.copy(
                isPickerOpen = true,
                isOptionsOpen = false,
                searchQuery = "",
                pickerFilter = PickerFilter.ALL,
            )
        }
        loadInstalledApps()
    }

    fun closePicker() {
        // Release both installed apps list and picker icon RAM immediately when returning to home.
        _uiState.update {
            it.copy(
                isPickerOpen = false,
                searchQuery = "",
                installedApps = emptyList(),
            )
        }
        catalog.clearPickerIcons()
    }

    fun openOptions() {
        _uiState.update { it.copy(isOptionsOpen = true) }
        refreshSystemState()
    }

    fun closeOptions() {
        _uiState.update { it.copy(isOptionsOpen = false) }
    }

    fun openWallpaper() {
        _uiState.update {
            it.copy(
                isOptionsOpen = false,
                isWallpaperOpen = true,
            )
        }
    }

    fun closeWallpaper() {
        _uiState.update { it.copy(isWallpaperOpen = false) }
    }

    fun selectWallpaperPreset(preset: WallpaperPreset) {
        val updated = _uiState.value.wallpaper.copy(
            mode = WallpaperMode.PRESET,
            preset = preset,
        )
        prefs.saveWallpaperConfig(updated)
        if (preset.drawableRes == null) {
            wallpaperStorage.evictActiveBitmap()
        }
        _uiState.update { it.copy(wallpaper = updated) }
    }

    fun selectCustomWallpaperPhoto() {
        if (!wallpaperStorage.hasCustomPhoto()) return
        val updated = _uiState.value.wallpaper.copy(
            mode = WallpaperMode.CUSTOM_PHOTO,
            hasCustomPhoto = true,
        )
        prefs.saveWallpaperConfig(updated)
        _uiState.update { it.copy(wallpaper = updated) }
    }

    fun selectWallpaperDim(dim: WallpaperDim) {
        val updated = _uiState.value.wallpaper.copy(dim = dim)
        prefs.saveWallpaperConfig(updated)
        _uiState.update { it.copy(wallpaper = updated) }
    }

    fun importWallpaperPhoto(uri: Uri) {
        _uiState.update { it.copy(isSavingWallpaper = true) }
        viewModelScope.launch {
            val isDarkTop = withContext(Dispatchers.IO) {
                wallpaperStorage.importCustomPhoto(uri)
            }
            if (isDarkTop != null) {
                val updated = _uiState.value.wallpaper.copy(
                    mode = WallpaperMode.CUSTOM_PHOTO,
                    hasCustomPhoto = true,
                    customIsDarkTop = isDarkTop,
                    version = _uiState.value.wallpaper.version + 1,
                )
                prefs.saveWallpaperConfig(updated)
                _uiState.update {
                    it.copy(
                        wallpaper = updated,
                        isSavingWallpaper = false,
                    )
                }
            } else {
                val message = getApplication<Application>().getString(R.string.wallpaper_photo_error)
                _uiState.update {
                    it.copy(
                        isSavingWallpaper = false,
                        statusMessage = message,
                    )
                }
            }
        }
    }

    fun removeCustomWallpaperPhoto() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                wallpaperStorage.deleteCustomPhoto()
            }
            val current = _uiState.value.wallpaper
            val updated = current.copy(
                mode = if (current.mode == WallpaperMode.CUSTOM_PHOTO) WallpaperMode.PRESET else current.mode,
                hasCustomPhoto = false,
                version = current.version + 1,
            )
            prefs.saveWallpaperConfig(updated)
            _uiState.update { it.copy(wallpaper = updated) }
        }
    }

    fun getCachedWallpaperBitmap(config: WallpaperConfig): Bitmap? =
        wallpaperStorage.getCachedActiveBitmap(config)

    suspend fun loadWallpaperBitmap(config: WallpaperConfig): Bitmap? =
        withContext(Dispatchers.IO) {
            wallpaperStorage.loadActiveBitmap(config)
        }

    suspend fun loadWallpaperPresetThumb(drawableRes: Int): Bitmap? =
        withContext(Dispatchers.IO) {
            wallpaperStorage.loadThumbnail(drawableRes)
        }

    suspend fun loadCustomWallpaperThumb(): Bitmap? =
        withContext(Dispatchers.IO) {
            wallpaperStorage.loadCustomPhotoThumbnail()
        }

    fun getDisplayTimeMillis(): Long =
        _uiState.value.clockState.computeDisplayTimeMillis(clockSync.getCurrentBootCount())

    fun setInternetClockEnabled(enabled: Boolean) {
        val current = _uiState.value.clockState
        val newStatus = when {
            !enabled -> ClockSyncStatus.DISABLED
            current.syncedEpochMs <= 0L -> ClockSyncStatus.NOT_SYNCED
            current.isSameBoot(clockSync.getCurrentBootCount()) -> ClockSyncStatus.SYNCED
            else -> ClockSyncStatus.NEEDS_RESYNC_AFTER_REBOOT
        }
        val updated = current.copy(enabled = enabled, status = newStatus)
        prefs.saveInternetClockState(updated)
        _uiState.update { it.copy(clockState = updated) }
        if (enabled) {
            syncInternetClock(manual = false)
        }
    }

    fun setTimeZoneId(timeZoneId: String) {
        val updated = _uiState.value.clockState.copy(timeZoneId = timeZoneId)
        prefs.saveInternetClockState(updated)
        _uiState.update { it.copy(clockState = updated) }
    }

    fun syncInternetClockIfNeeded() {
        val clock = _uiState.value.clockState
        if (!clock.enabled || clockSyncJob?.isActive == true) return
        val bootCount = clockSync.getCurrentBootCount()
        val sameBoot = clock.isSameBoot(bootCount)
        val stale = clock.syncedEpochMs <= 0L ||
            !sameBoot ||
            (clock.computeDisplayTimeMillis(bootCount) - clock.syncedEpochMs) >= InternetClockSync.RESYNC_INTERVAL_MS
        if (stale) {
            syncInternetClock(manual = false)
        }
    }

    fun onNetworkAvailable() {
        val clock = _uiState.value.clockState
        if (clock.enabled && (
                clock.status == ClockSyncStatus.NEEDS_RESYNC_AFTER_REBOOT ||
                    clock.status == ClockSyncStatus.OFFLINE ||
                    clock.status == ClockSyncStatus.NOT_SYNCED
                )
        ) {
            syncInternetClock(manual = false)
        }
        refreshWeatherIfNeeded()
    }

    fun openWeatherDialog() {
        _uiState.update {
            it.copy(
                isWeatherDialogOpen = true,
                citySearchResults = emptyList(),
                isSearchingCities = false,
                hasSearchedCities = false,
            )
        }
        refreshWeatherIfNeeded()
    }

    fun closeWeatherDialog() {
        citySearchJob?.cancel()
        _uiState.update {
            it.copy(
                isWeatherDialogOpen = false,
                citySearchResults = emptyList(),
                isSearchingCities = false,
                hasSearchedCities = false,
            )
        }
    }

    fun searchWeatherCities(query: String) {
        citySearchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _uiState.update {
                it.copy(
                    citySearchResults = emptyList(),
                    isSearchingCities = false,
                    hasSearchedCities = false,
                )
            }
            return
        }
        _uiState.update {
            it.copy(isSearchingCities = true, hasSearchedCities = false)
        }
        citySearchJob = viewModelScope.launch {
            val results = withContext(Dispatchers.IO) {
                weatherClient.searchCities(trimmed)
            }
            _uiState.update {
                it.copy(
                    citySearchResults = results,
                    isSearchingCities = false,
                    hasSearchedCities = true,
                )
            }
        }
    }

    fun selectWeatherCity(city: WeatherCityResult) {
        val updated = _uiState.value.weather.copy(
            cityName = city.name,
            latitude = city.latitude,
            longitude = city.longitude,
            hasData = false,
            lastUpdatedMs = 0L,
            errorText = null,
        )
        prefs.saveWeatherState(updated)
        _uiState.update {
            it.copy(
                weather = updated,
                citySearchResults = emptyList(),
                isSearchingCities = false,
                hasSearchedCities = false,
            )
        }
        refreshWeather(manual = true)
    }

    fun toggleWeatherUnit() {
        val updated = _uiState.value.weather.copy(
            useFahrenheit = !_uiState.value.weather.useFahrenheit,
        )
        prefs.saveWeatherState(updated)
        _uiState.update { it.copy(weather = updated) }
    }

    fun refreshWeatherIfNeeded() {
        val weather = _uiState.value.weather
        if (!weather.hasCity || weatherJob?.isActive == true) return
        val now = getDisplayTimeMillis()
        val stale = !weather.hasData ||
            weather.lastUpdatedMs <= 0L ||
            (now - weather.lastUpdatedMs) >= WeatherClient.REFRESH_INTERVAL_MS
        if (stale) {
            refreshWeather(manual = false)
        }
    }

    fun refreshWeather(manual: Boolean) {
        val current = _uiState.value.weather
        if (!current.hasCity || weatherJob?.isActive == true) return
        _uiState.update {
            it.copy(weather = it.weather.copy(isLoading = true, errorText = null))
        }
        weatherJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                if (!clockSync.hasInternetConnection()) null
                else weatherClient.fetchCurrentWeather(current.latitude, current.longitude)
            }
            if (result != null) {
                val updated = _uiState.value.weather.copy(
                    hasData = true,
                    temperatureCelsius = result.temperatureCelsius,
                    weatherCode = result.weatherCode,
                    isDay = result.isDay,
                    lastUpdatedMs = getDisplayTimeMillis(),
                    isLoading = false,
                    errorText = null,
                )
                prefs.saveWeatherState(updated)
                _uiState.update { it.copy(weather = updated) }
            } else {
                val error = if (manual) {
                    getApplication<Application>().getString(R.string.weather_offline_error)
                } else {
                    null
                }
                _uiState.update {
                    it.copy(
                        weather = it.weather.copy(
                            isLoading = false,
                            errorText = error,
                        ),
                    )
                }
            }
        }
    }

    fun syncInternetClock(manual: Boolean) {
        val current = _uiState.value.clockState
        if (!current.enabled) return
        if (clockSyncJob?.isActive == true) return

        val bootCount = clockSync.getCurrentBootCount()
        _uiState.update {
            it.copy(clockState = it.clockState.copy(status = ClockSyncStatus.SYNCING))
        }

        clockSyncJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                if (!clockSync.hasInternetConnection()) null else clockSync.fetchAccurateTime()
            }
            if (result != null) {
                val updated = _uiState.value.clockState.copy(
                    status = ClockSyncStatus.SYNCED,
                    syncedEpochMs = result.epochMs,
                    syncedElapsedMs = result.elapsedMs,
                    savedBootCount = result.bootCount,
                    lastKnownEpochMs = maxOf(_uiState.value.clockState.lastKnownEpochMs, result.epochMs),
                    lastSyncWallMs = result.epochMs,
                )
                prefs.saveInternetClockState(updated)
                val message = if (manual) {
                    getApplication<Application>().getString(R.string.clock_sync_success)
                } else {
                    null
                }
                _uiState.update {
                    it.copy(
                        clockState = updated,
                        statusMessage = message ?: it.statusMessage,
                    )
                }
            } else {
                val latest = _uiState.value.clockState
                val fallbackStatus = when {
                    latest.syncedEpochMs > 0L && !latest.isSameBoot(bootCount) ->
                        ClockSyncStatus.NEEDS_RESYNC_AFTER_REBOOT
                    latest.syncedEpochMs > 0L -> ClockSyncStatus.OFFLINE
                    else -> ClockSyncStatus.OFFLINE
                }
                val updated = latest.copy(status = fallbackStatus)
                prefs.saveInternetClockState(updated)
                val message = if (manual) {
                    getApplication<Application>().getString(R.string.clock_sync_failed)
                } else {
                    null
                }
                _uiState.update {
                    it.copy(
                        clockState = updated,
                        statusMessage = message ?: it.statusMessage,
                    )
                }
            }
        }
    }

    fun persistLastKnownTimeSnapshot() {
        val current = _uiState.value.clockState
        if (!current.enabled) return
        val bootCount = clockSync.getCurrentBootCount()
        if (current.isSameBoot(bootCount)) {
            val displayTime = current.computeDisplayTimeMillis(bootCount)
            prefs.updateLastKnownEpoch(displayTime)
            if (displayTime > current.lastKnownEpochMs) {
                _uiState.update {
                    it.copy(clockState = it.clockState.copy(lastKnownEpochMs = displayTime))
                }
            }
        }
    }

    fun requestExitDialog() {
        refreshSystemState()
        _uiState.update {
            it.copy(
                isOptionsOpen = false,
                isExitDialogOpen = true,
            )
        }
    }

    fun dismissExitDialog() {
        _uiState.update { it.copy(isExitDialogOpen = false) }
    }

    fun onBlockedBackPressed() {
        val message = getApplication<Application>().getString(R.string.home_back_blocked_hint)
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun setEditMode(enabled: Boolean) {
        _uiState.update {
            it.copy(
                isEditMode = enabled && it.pinnedApps.isNotEmpty(),
                isOptionsOpen = false,
            )
        }
    }

    fun setTileSize(tileSize: TileSize) {
        prefs.saveTileSize(tileSize)
        _uiState.update { it.copy(tileSize = tileSize) }
    }

    fun dismissDefaultHint() {
        prefs.setDefaultHintDismissed(true)
        _uiState.update { it.copy(isDefaultHintDismissed = true) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setPickerFilter(filter: PickerFilter) {
        _uiState.update { it.copy(pickerFilter = filter) }
    }

    fun togglePinned(app: InstalledApp) {
        val current = _uiState.value.pinnedApps
        val existingIndex = current.indexOfFirst { it.componentKey == app.componentKey }
        val updated = if (existingIndex >= 0) {
            current.filterNot { it.componentKey == app.componentKey }
        } else {
            current + PinnedApp(
                packageName = app.packageName,
                activityName = app.activityName,
                label = app.label,
                isInstalled = true,
            )
        }
        prefs.savePinnedApps(updated)
        _uiState.update { state ->
            state.copy(
                pinnedApps = updated,
                isEditMode = if (updated.isEmpty()) false else state.isEditMode,
            )
        }
    }

    fun removePinned(app: PinnedApp) {
        val updated = _uiState.value.pinnedApps.filterNot { it.componentKey == app.componentKey }
        prefs.savePinnedApps(updated)
        catalog.evictIcon(app.componentKey)
        _uiState.update { state ->
            state.copy(
                pinnedApps = updated,
                isEditMode = if (updated.isEmpty()) false else state.isEditMode,
                missingAppToConfirm = if (state.missingAppToConfirm?.componentKey == app.componentKey) {
                    null
                } else {
                    state.missingAppToConfirm
                },
            )
        }
    }

    fun movePinned(app: PinnedApp, delta: Int) {
        val current = _uiState.value.pinnedApps
        val index = current.indexOfFirst { it.componentKey == app.componentKey }
        if (index == -1) return
        val target = (index + delta).coerceIn(0, current.lastIndex)
        if (target == index) return
        val mutable = current.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(target, item)
        prefs.savePinnedApps(mutable)
        _uiState.update { it.copy(pinnedApps = mutable) }
    }

    fun launchPinnedApp(app: PinnedApp) {
        if (!app.isInstalled) {
            _uiState.update { it.copy(missingAppToConfirm = app) }
            return
        }
        val launched = catalog.launchApp(app.packageName, app.activityName)
        if (!launched) {
            val stillInstalled = catalog.isComponentInstalled(app.packageName, app.activityName)
            if (!stillInstalled) {
                val updated = _uiState.value.pinnedApps.map {
                    if (it.componentKey == app.componentKey) it.copy(isInstalled = false) else it
                }
                _uiState.update {
                    it.copy(
                        pinnedApps = updated,
                        missingAppToConfirm = app.copy(isInstalled = false),
                    )
                }
            } else {
                val message = getApplication<Application>().getString(
                    R.string.home_app_launch_error,
                    app.label,
                )
                _uiState.update { it.copy(statusMessage = message) }
            }
        }
    }

    fun dismissMissingAppDialog() {
        _uiState.update { it.copy(missingAppToConfirm = null) }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun getDefaultHomeRoleIntent(): Intent? = catalog.createDefaultHomeRoleIntent()

    fun openHomeSettings() {
        catalog.openHomeSettings()
        _uiState.update { it.copy(isOptionsOpen = false, isExitDialogOpen = false) }
    }

    fun switchToOtherDeviceLauncher(): Boolean {
        val switched = catalog.openOtherDeviceLauncher()
        if (!switched) {
            val message = getApplication<Application>().getString(R.string.exit_switch_error)
            _uiState.update { it.copy(statusMessage = message, isExitDialogOpen = false) }
        } else {
            _uiState.update { it.copy(isExitDialogOpen = false) }
        }
        return switched
    }

    fun openSystemSettings() {
        catalog.openSystemSettings()
        _uiState.update { it.copy(isOptionsOpen = false) }
    }

    fun getCachedIcon(componentKey: String, forPicker: Boolean): Bitmap? =
        catalog.getCachedIcon(componentKey, forPicker)

    suspend fun loadIcon(packageName: String, activityName: String, forPicker: Boolean): Bitmap? =
        withContext(Dispatchers.IO) {
            catalog.loadAndCacheIcon(packageName, activityName, forPicker)
        }

    fun handleTrimMemory(level: Int) {
        @Suppress("DEPRECATION")
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
                catalog.clearAllIcons()
                wallpaperStorage.evictActiveBitmap()
                if (!_uiState.value.isPickerOpen) {
                    _uiState.update { it.copy(installedApps = emptyList()) }
                }
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                if (!_uiState.value.isPickerOpen) {
                    catalog.clearPickerIcons()
                    _uiState.update { it.copy(installedApps = emptyList()) }
                }
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                catalog.clearPickerIcons()
            }
            !_uiState.value.isPickerOpen -> catalog.clearPickerIcons()
        }
    }

    private fun loadInstalledApps() {
        _uiState.update { it.copy(isLoadingInstalled = true) }
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) { catalog.queryInstalledApps() }
            _uiState.update {
                it.copy(
                    installedApps = apps,
                    isLoadingInstalled = false,
                )
            }
        }
    }
}
