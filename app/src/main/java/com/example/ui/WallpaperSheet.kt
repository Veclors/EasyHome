package com.example.ui

import android.graphics.Bitmap
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LauncherUiState
import com.example.data.WallpaperConfig
import com.example.data.WallpaperDim
import com.example.data.WallpaperMode
import com.example.data.WallpaperPreset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun WallpaperSheet(
    state: LauncherUiState,
    currentTimeMillis: Long,
    onClose: () -> Unit,
    onPickPhotoClick: () -> Unit,
    onRemoveCustomPhoto: () -> Unit,
    onSelectCustomPhoto: () -> Unit,
    onSelectPreset: (WallpaperPreset) -> Unit,
    onSelectDim: (WallpaperDim) -> Unit,
    getCachedWallpaper: (WallpaperConfig) -> Bitmap?,
    loadWallpaper: suspend (WallpaperConfig) -> Bitmap?,
    loadPresetThumb: suspend (Int) -> Bitmap?,
    loadCustomThumb: suspend (Int) -> Bitmap?,
) {
    BackHandler(onBack = onClose)

    val config = state.wallpaper
    // Show scenic wallpapers right alongside calm gradients so users see them immediately.
    val orderedPresets = remember {
        listOf(
            WallpaperPreset.MEADOW,
            WallpaperPreset.HORIZON,
            WallpaperPreset.CREAM,
            WallpaperPreset.SAGE,
            WallpaperPreset.SKY,
            WallpaperPreset.SAND,
            WallpaperPreset.TEAL,
            WallpaperPreset.SLATE,
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.wallpaper_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("wallpaper_close_button"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.wallpaper_close_cd),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Live preview card
                    item(key = "preview", span = { GridItemSpan(2) }) {
                        WallpaperLivePreviewCard(
                            config = config,
                            currentTimeMillis = currentTimeMillis,
                            timeZoneId = state.clockState.timeZoneId,
                            getCachedWallpaper = getCachedWallpaper,
                            loadWallpaper = loadWallpaper,
                        )
                    }

                    // Choose photo from phone (zero-permission Photo Picker)
                    item(key = "photo_actions", span = { GridItemSpan(2) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = onPickPhotoClick,
                                enabled = !state.isSavingWallpaper,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("wallpaper_choose_photo_button"),
                            ) {
                                if (state.isSavingWallpaper) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.wallpaper_saving_photo),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_wallpaper),
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.wallpaper_choose_photo),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            if (config.hasCustomPhoto) {
                                OutlinedButton(
                                    onClick = onRemoveCustomPhoto,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .height(54.dp)
                                        .testTag("wallpaper_remove_photo_button"),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_delete),
                                        contentDescription = stringResource(R.string.wallpaper_remove_photo),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Dim shade selector
                    item(key = "dim_selector", span = { GridItemSpan(2) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.wallpaper_dim_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                WallpaperDim.entries.forEach { dim ->
                                    val selected = config.dim == dim
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { onSelectDim(dim) }
                                            .testTag("wallpaper_dim_${dim.name.lowercase()}"),
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        border = BorderStroke(
                                            width = if (selected) 0.dp else 1.dp,
                                            color = MaterialTheme.colorScheme.outline,
                                        ),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = stringResource(dim.labelRes),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Section header
                    item(key = "presets_header", span = { GridItemSpan(2) }) {
                        Text(
                            text = stringResource(R.string.wallpaper_presets_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }

                    // Saved custom photo tile (if user picked one)
                    if (config.hasCustomPhoto) {
                        item(key = "custom_photo_card") {
                            CustomPhotoSwatchCard(
                                version = config.version,
                                selected = config.mode == WallpaperMode.CUSTOM_PHOTO,
                                onClick = onSelectCustomPhoto,
                                loadCustomThumb = loadCustomThumb,
                            )
                        }
                    }

                    // Calm colors & scenic presets
                    items(
                        items = orderedPresets,
                        key = { it.name },
                    ) { preset ->
                        PresetSwatchCard(
                            preset = preset,
                            selected = config.mode == WallpaperMode.PRESET && config.preset == preset,
                            onClick = { onSelectPreset(preset) },
                            loadPresetThumb = loadPresetThumb,
                        )
                    }
                }

                // Sticky Bottom Done Bar
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Button(
                            onClick = onClose,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("wallpaper_done_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.wallpaper_done),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperLivePreviewCard(
    config: WallpaperConfig,
    currentTimeMillis: Long,
    timeZoneId: String,
    getCachedWallpaper: (WallpaperConfig) -> Bitmap?,
    loadWallpaper: suspend (WallpaperConfig) -> Bitmap?,
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val timeZone = remember(timeZoneId) {
        if (timeZoneId.isBlank()) TimeZone.getDefault() else TimeZone.getTimeZone(timeZoneId)
    }
    val date = remember(currentTimeMillis) { Date(currentTimeMillis) }
    val timeText = remember(currentTimeMillis, is24Hour, timeZoneId) {
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        SimpleDateFormat(pattern, Locale.getDefault()).apply { this.timeZone = timeZone }.format(date)
    }
    val dateText = remember(currentTimeMillis, timeZoneId) {
        SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).apply {
            this.timeZone = timeZone
        }.format(date)
    }
    val inkColor = if (config.useLightHeaderText) Color.White else Color(0xFF161D1C)
    val subInkColor = if (config.useLightHeaderText) {
        Color.White.copy(alpha = 0.88f)
    } else {
        Color(0xFF3E4B48)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .testTag("wallpaper_preview_card"),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            WallpaperBackdrop(
                config = config,
                getCachedBitmap = getCachedWallpaper,
                loadBitmap = loadWallpaper,
                modifier = Modifier.fillMaxSize(),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = inkColor,
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = subInkColor,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PreviewMiniTile(
                        label = stringResource(R.string.wallpaper_preview_sample_one),
                        modifier = Modifier.weight(1f),
                    )
                    PreviewMiniTile(
                        label = stringResource(R.string.wallpaper_preview_sample_two),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewMiniTile(
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(62.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PresetSwatchCard(
    preset: WallpaperPreset,
    selected: Boolean,
    onClick: () -> Unit,
    loadPresetThumb: suspend (Int) -> Bitmap?,
) {
    val thumb by produceState<Bitmap?>(initialValue = null, key1 = preset.drawableRes) {
        val resId = preset.drawableRes
        value = if (resId != null) loadPresetThumb(resId) else null
    }
    val imageBitmap = remember(thumb) { thumb?.asImageBitmap() }
    val brush = remember(preset) {
        Brush.verticalGradient(listOf(preset.topColor, preset.bottomColor))
    }

    SwatchCardFrame(
        label = stringResource(preset.labelRes),
        selected = selected,
        onClick = onClick,
        testTag = "wallpaper_preset_${preset.name.lowercase()}",
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(brush),
        ) {
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun CustomPhotoSwatchCard(
    version: Int,
    selected: Boolean,
    onClick: () -> Unit,
    loadCustomThumb: suspend (Int) -> Bitmap?,
) {
    val thumb by produceState<Bitmap?>(initialValue = null, key1 = version) {
        value = loadCustomThumb(version)
    }
    val imageBitmap = remember(thumb) { thumb?.asImageBitmap() }

    SwatchCardFrame(
        label = stringResource(R.string.wallpaper_my_photo),
        selected = selected,
        onClick = onClick,
        testTag = "wallpaper_custom_photo_card",
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun SwatchCardFrame(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1.15f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = if (selected) 3.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            },
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()

            if (selected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}
