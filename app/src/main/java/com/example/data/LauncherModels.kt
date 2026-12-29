package com.example.data

import androidx.compose.runtime.Immutable

/**
 * Unique identifier for an installed launchable activity.
 * Using packageName + activityName distinguishes apps that expose multiple launcher icons.
 */
@Immutable
data class PinnedApp(
    val packageName: String,
    val activityName: String,
    val label: String,
    val isInstalled: Boolean = true,
) {
    val componentKey: String
        get() = "$packageName/$activityName"
}

@Immutable
data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val label: String,
) {
    val componentKey: String
        get() = "$packageName/$activityName"
}

enum class TileSize(val columns: Int) {
    EXTRA_LARGE(2),
    LARGE(3);

    companion object {
        fun fromColumns(columns: Int): TileSize =
            entries.firstOrNull { it.columns == columns } ?: EXTRA_LARGE
    }
}

enum class PickerFilter {
    ALL,
    ADDED,
}

@Immutable
data class LauncherUiState(
    val pinnedApps: List<PinnedApp> = emptyList(),
    val installedApps: List<InstalledApp> = emptyList(),
    val isLoadingInstalled: Boolean = false,
    val isEditMode: Boolean = false,
    val tileSize: TileSize = TileSize.EXTRA_LARGE,
    val isDefaultLauncher: Boolean = false,
    val isDefaultHintDismissed: Boolean = false,
    val isPickerOpen: Boolean = false,
    val isOptionsOpen: Boolean = false,
    val isWallpaperOpen: Boolean = false,
    val isSavingWallpaper: Boolean = false,
    val isExitDialogOpen: Boolean = false,
    val isWeatherDialogOpen: Boolean = false,
    val wallpaper: WallpaperConfig = WallpaperConfig(),
    val clockState: InternetClockState = InternetClockState(),
    val weather: WeatherState = WeatherState(),
    val citySearchResults: List<WeatherCityResult> = emptyList(),
    val isSearchingCities: Boolean = false,
    val hasSearchedCities: Boolean = false,
    val searchQuery: String = "",
    val pickerFilter: PickerFilter = PickerFilter.ALL,
    val iconCacheVersion: Int = 0,
    val statusMessage: String? = null,
    val missingAppToConfirm: PinnedApp? = null,
)
