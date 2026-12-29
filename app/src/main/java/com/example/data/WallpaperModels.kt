package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.R

enum class WallpaperMode {
    PRESET,
    CUSTOM_PHOTO,
}

enum class WallpaperDim(val overlayAlpha: Float, @param:StringRes val labelRes: Int) {
    NONE(0f, R.string.wallpaper_dim_none),
    SOFT(0.28f, R.string.wallpaper_dim_soft),
    STRONG(0.50f, R.string.wallpaper_dim_strong);

    companion object {
        fun fromName(name: String?): WallpaperDim =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

enum class WallpaperPreset(
    @param:StringRes val labelRes: Int,
    val topColor: Color,
    val bottomColor: Color,
    val isDarkTop: Boolean,
    @param:DrawableRes val drawableRes: Int? = null,
) {
    CREAM(
        labelRes = R.string.wallpaper_preset_cream,
        topColor = Color(0xFFF7F5F0),
        bottomColor = Color(0xFFECE6D9),
        isDarkTop = false,
    ),
    SAGE(
        labelRes = R.string.wallpaper_preset_sage,
        topColor = Color(0xFFEAF3EC),
        bottomColor = Color(0xFFCEE2D4),
        isDarkTop = false,
    ),
    SKY(
        labelRes = R.string.wallpaper_preset_sky,
        topColor = Color(0xFFE8F2FA),
        bottomColor = Color(0xFFC8DFF2),
        isDarkTop = false,
    ),
    SAND(
        labelRes = R.string.wallpaper_preset_sand,
        topColor = Color(0xFFFAF0E4),
        bottomColor = Color(0xFFECD5BE),
        isDarkTop = false,
    ),
    TEAL(
        labelRes = R.string.wallpaper_preset_teal,
        topColor = Color(0xFF1A625E),
        bottomColor = Color(0xFF0E3B3A),
        isDarkTop = true,
    ),
    SLATE(
        labelRes = R.string.wallpaper_preset_slate,
        topColor = Color(0xFF1F2B33),
        bottomColor = Color(0xFF11181C),
        isDarkTop = true,
    ),
    MEADOW(
        labelRes = R.string.wallpaper_preset_meadow,
        topColor = Color(0xFFE4EEF2),
        bottomColor = Color(0xFF8EA18B),
        isDarkTop = false,
        drawableRes = R.drawable.img_wall_meadow,
    ),
    HORIZON(
        labelRes = R.string.wallpaper_preset_horizon,
        topColor = Color(0xFF1B566E),
        bottomColor = Color(0xFF163D4E),
        isDarkTop = true,
        drawableRes = R.drawable.img_wall_horizon,
    );

    companion object {
        fun fromName(name: String?): WallpaperPreset =
            entries.firstOrNull { it.name == name } ?: CREAM
    }
}

@Immutable
data class WallpaperConfig(
    val mode: WallpaperMode = WallpaperMode.PRESET,
    val preset: WallpaperPreset = WallpaperPreset.CREAM,
    val dim: WallpaperDim = WallpaperDim.NONE,
    val hasCustomPhoto: Boolean = false,
    val customIsDarkTop: Boolean = false,
    val version: Int = 0,
) {
    /**
     * Determines whether light (white) text should be rendered over the top clock area.
     * Accounts for both the wallpaper's natural brightness and the user's dim shade overlay.
     */
    val useLightHeaderText: Boolean
        get() {
            if (dim == WallpaperDim.STRONG) return true
            val baseDark = when (mode) {
                WallpaperMode.CUSTOM_PHOTO -> customIsDarkTop
                WallpaperMode.PRESET -> preset.isDarkTop
            }
            if (baseDark) return true
            return dim == WallpaperDim.SOFT && mode == WallpaperMode.CUSTOM_PHOTO
        }

    val isPhotoOrScenic: Boolean
        get() = mode == WallpaperMode.CUSTOM_PHOTO || preset.drawableRes != null
}
