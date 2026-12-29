package com.example.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * Ultra-lightweight local storage backed by Android SharedPreferences.
 * Avoids Room/SQLite/DataStore overhead so RAM, storage, and startup stay minimal.
 */
class LauncherPrefsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadPinnedApps(): List<PinnedApp> {
        val raw = prefs.getString(KEY_PINNED_APPS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val pkg = obj.optString(FIELD_PACKAGE).trim()
                    val activity = obj.optString(FIELD_ACTIVITY).trim()
                    val label = obj.optString(FIELD_LABEL).trim()
                    if (pkg.isNotEmpty() && activity.isNotEmpty()) {
                        add(
                            PinnedApp(
                                packageName = pkg,
                                activityName = activity,
                                label = label.ifEmpty { pkg },
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun savePinnedApps(apps: List<PinnedApp>) {
        val array = JSONArray()
        for (app in apps) {
            array.put(
                JSONObject().apply {
                    put(FIELD_PACKAGE, app.packageName)
                    put(FIELD_ACTIVITY, app.activityName)
                    put(FIELD_LABEL, app.label)
                }
            )
        }
        prefs.edit().putString(KEY_PINNED_APPS, array.toString()).apply()
    }

    fun loadTileSize(): TileSize =
        TileSize.fromColumns(prefs.getInt(KEY_TILE_COLUMNS, TileSize.EXTRA_LARGE.columns))

    fun saveTileSize(tileSize: TileSize) {
        prefs.edit().putInt(KEY_TILE_COLUMNS, tileSize.columns).apply()
    }

    fun isDefaultHintDismissed(): Boolean =
        prefs.getBoolean(KEY_DEFAULT_HINT_DISMISSED, false)

    fun setDefaultHintDismissed(dismissed: Boolean) {
        prefs.edit().putBoolean(KEY_DEFAULT_HINT_DISMISSED, dismissed).apply()
    }

    fun loadWallpaperConfig(hasCustomPhoto: Boolean): WallpaperConfig {
        val rawMode = prefs.getString(KEY_WALLPAPER_MODE, WallpaperMode.PRESET.name)
        val parsedMode = WallpaperMode.entries.firstOrNull { it.name == rawMode } ?: WallpaperMode.PRESET
        val safeMode = if (parsedMode == WallpaperMode.CUSTOM_PHOTO && !hasCustomPhoto) {
            WallpaperMode.PRESET
        } else {
            parsedMode
        }
        return WallpaperConfig(
            mode = safeMode,
            preset = WallpaperPreset.fromName(prefs.getString(KEY_WALLPAPER_PRESET, null)),
            dim = WallpaperDim.fromName(prefs.getString(KEY_WALLPAPER_DIM, null)),
            hasCustomPhoto = hasCustomPhoto,
            customIsDarkTop = prefs.getBoolean(KEY_WALLPAPER_CUSTOM_DARK, false),
        )
    }

    fun saveWallpaperConfig(config: WallpaperConfig) {
        prefs.edit()
            .putString(KEY_WALLPAPER_MODE, config.mode.name)
            .putString(KEY_WALLPAPER_PRESET, config.preset.name)
            .putString(KEY_WALLPAPER_DIM, config.dim.name)
            .putBoolean(KEY_WALLPAPER_CUSTOM_DARK, config.customIsDarkTop)
            .apply()
    }

    fun loadInternetClockState(currentBootCount: Int): InternetClockState {
        val enabled = prefs.getBoolean(KEY_CLOCK_ENABLED, true)
        val syncedEpochMs = prefs.getLong(KEY_CLOCK_SYNCED_EPOCH, 0L)
        val syncedElapsedMs = prefs.getLong(KEY_CLOCK_SYNCED_ELAPSED, 0L)
        val savedBootCount = prefs.getInt(KEY_CLOCK_BOOT_COUNT, -1)
        val lastKnownEpochMs = prefs.getLong(KEY_CLOCK_LAST_KNOWN_EPOCH, syncedEpochMs)
        val lastSyncWallMs = prefs.getLong(KEY_CLOCK_LAST_SYNC_WALL, 0L)
        val timeZoneId = prefs.getString(KEY_CLOCK_TIME_ZONE_ID, "") ?: ""

        val base = InternetClockState(
            enabled = enabled,
            syncedEpochMs = syncedEpochMs,
            syncedElapsedMs = syncedElapsedMs,
            savedBootCount = savedBootCount,
            lastKnownEpochMs = lastKnownEpochMs,
            lastSyncWallMs = lastSyncWallMs,
            timeZoneId = timeZoneId,
        )
        val initialStatus = when {
            !enabled -> ClockSyncStatus.DISABLED
            syncedEpochMs <= 0L -> ClockSyncStatus.NOT_SYNCED
            base.isSameBoot(currentBootCount) -> ClockSyncStatus.SYNCED
            else -> ClockSyncStatus.NEEDS_RESYNC_AFTER_REBOOT
        }
        return base.copy(status = initialStatus)
    }

    fun saveInternetClockState(state: InternetClockState) {
        prefs.edit()
            .putBoolean(KEY_CLOCK_ENABLED, state.enabled)
            .putLong(KEY_CLOCK_SYNCED_EPOCH, state.syncedEpochMs)
            .putLong(KEY_CLOCK_SYNCED_ELAPSED, state.syncedElapsedMs)
            .putInt(KEY_CLOCK_BOOT_COUNT, state.savedBootCount)
            .putLong(KEY_CLOCK_LAST_KNOWN_EPOCH, state.lastKnownEpochMs)
            .putLong(KEY_CLOCK_LAST_SYNC_WALL, state.lastSyncWallMs)
            .putString(KEY_CLOCK_TIME_ZONE_ID, state.timeZoneId)
            .apply()
    }

    fun updateLastKnownEpoch(epochMs: Long) {
        if (epochMs > prefs.getLong(KEY_CLOCK_LAST_KNOWN_EPOCH, 0L)) {
            prefs.edit().putLong(KEY_CLOCK_LAST_KNOWN_EPOCH, epochMs).apply()
        }
    }

    fun loadWeatherState(): WeatherState {
        val lat = prefs.getString(KEY_WEATHER_LAT, null)?.toDoubleOrNull() ?: Double.NaN
        val lon = prefs.getString(KEY_WEATHER_LON, null)?.toDoubleOrNull() ?: Double.NaN
        val temp = prefs.getString(KEY_WEATHER_TEMP, null)?.toDoubleOrNull() ?: 0.0
        return WeatherState(
            cityName = prefs.getString(KEY_WEATHER_CITY, "") ?: "",
            latitude = lat,
            longitude = lon,
            useFahrenheit = prefs.getBoolean(KEY_WEATHER_USE_F, false),
            hasData = prefs.getBoolean(KEY_WEATHER_HAS_DATA, false),
            temperatureCelsius = temp,
            weatherCode = prefs.getInt(KEY_WEATHER_CODE, 0),
            isDay = prefs.getBoolean(KEY_WEATHER_IS_DAY, true),
            lastUpdatedMs = prefs.getLong(KEY_WEATHER_UPDATED_MS, 0L),
        )
    }

    fun saveWeatherState(state: WeatherState) {
        prefs.edit()
            .putString(KEY_WEATHER_CITY, state.cityName)
            .putString(KEY_WEATHER_LAT, if (state.latitude.isNaN()) "" else state.latitude.toString())
            .putString(KEY_WEATHER_LON, if (state.longitude.isNaN()) "" else state.longitude.toString())
            .putBoolean(KEY_WEATHER_USE_F, state.useFahrenheit)
            .putBoolean(KEY_WEATHER_HAS_DATA, state.hasData)
            .putString(KEY_WEATHER_TEMP, state.temperatureCelsius.toString())
            .putInt(KEY_WEATHER_CODE, state.weatherCode)
            .putBoolean(KEY_WEATHER_IS_DAY, state.isDay)
            .putLong(KEY_WEATHER_UPDATED_MS, state.lastUpdatedMs)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "easy_home_prefs"
        private const val KEY_PINNED_APPS = "pinned_apps_json"
        private const val KEY_TILE_COLUMNS = "tile_columns"
        private const val KEY_DEFAULT_HINT_DISMISSED = "default_hint_dismissed"
        private const val KEY_WALLPAPER_MODE = "wallpaper_mode"
        private const val KEY_WALLPAPER_PRESET = "wallpaper_preset"
        private const val KEY_WALLPAPER_DIM = "wallpaper_dim"
        private const val KEY_WALLPAPER_CUSTOM_DARK = "wallpaper_custom_dark_top"
        private const val KEY_CLOCK_ENABLED = "clock_internet_enabled"
        private const val KEY_CLOCK_SYNCED_EPOCH = "clock_synced_epoch_ms"
        private const val KEY_CLOCK_SYNCED_ELAPSED = "clock_synced_elapsed_ms"
        private const val KEY_CLOCK_BOOT_COUNT = "clock_boot_count"
        private const val KEY_CLOCK_LAST_KNOWN_EPOCH = "clock_last_known_epoch_ms"
        private const val KEY_CLOCK_LAST_SYNC_WALL = "clock_last_sync_wall_ms"
        private const val KEY_CLOCK_TIME_ZONE_ID = "clock_time_zone_id"
        private const val KEY_WEATHER_CITY = "weather_city"
        private const val KEY_WEATHER_LAT = "weather_lat"
        private const val KEY_WEATHER_LON = "weather_lon"
        private const val KEY_WEATHER_USE_F = "weather_use_f"
        private const val KEY_WEATHER_HAS_DATA = "weather_has_data"
        private const val KEY_WEATHER_TEMP = "weather_temp_c"
        private const val KEY_WEATHER_CODE = "weather_code"
        private const val KEY_WEATHER_IS_DAY = "weather_is_day"
        private const val KEY_WEATHER_UPDATED_MS = "weather_updated_ms"

        private const val FIELD_PACKAGE = "pkg"
        private const val FIELD_ACTIVITY = "act"
        private const val FIELD_LABEL = "lbl"
    }
}
