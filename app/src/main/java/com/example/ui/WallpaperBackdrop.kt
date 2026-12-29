package com.example.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.example.data.WallpaperConfig

/**
 * Renders the active wallpaper behind the home screen or preview card.
 * - Zero-byte vertical gradients require no Bitmap allocation at all.
 * - Photo/scenic wallpapers load asynchronously off the main thread in RGB_565.
 * - Adds the user's chosen shade overlay so clock and app labels stay ultra legible.
 */
@Composable
fun WallpaperBackdrop(
    config: WallpaperConfig,
    getCachedBitmap: (WallpaperConfig) -> Bitmap?,
    loadBitmap: suspend (WallpaperConfig) -> Bitmap?,
    modifier: Modifier = Modifier,
) {
    val cacheKey = "${config.mode}_${config.preset.name}_${config.version}"
    val initialBitmap = remember(cacheKey) { getCachedBitmap(config) }
    val bitmap by produceState(initialValue = initialBitmap, key1 = cacheKey) {
        value = loadBitmap(config)
    }

    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }

    val fallbackBrush = remember(config.preset) {
        Brush.verticalGradient(
            colors = listOf(config.preset.topColor, config.preset.bottomColor),
        )
    }

    Box(modifier = modifier.background(fallbackBrush)) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (config.dim.overlayAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = config.dim.overlayAlpha)),
            )
        } else if (config.isPhotoOrScenic && config.useLightHeaderText) {
            // Very soft top vignette keeps white clock crisp on scenic dark wallpapers.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.22f),
                            0.35f to Color.Transparent,
                        ),
                    ),
            )
        }
    }
}
