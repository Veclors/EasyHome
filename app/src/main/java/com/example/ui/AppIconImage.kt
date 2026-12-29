package com.example.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun AppIconImage(
    packageName: String,
    activityName: String,
    label: String,
    cacheVersion: Int,
    forPicker: Boolean,
    getCached: (String, Boolean) -> Bitmap?,
    loadIcon: suspend (String, String, Boolean) -> Bitmap?,
    modifier: Modifier = Modifier,
) {
    val componentKey = "$packageName/$activityName"
    val initialBitmap = remember(componentKey, cacheVersion, forPicker) {
        getCached(componentKey, forPicker)
    }
    val bitmap by produceState(
        initialValue = initialBitmap,
        key1 = componentKey,
        key2 = cacheVersion,
        key3 = forPicker,
    ) {
        if (value == null) {
            value = loadIcon(packageName, activityName, forPicker)
        }
    }

    val currentBitmap = bitmap
    val imageBitmap = remember(currentBitmap) { currentBitmap?.asImageBitmap() }

    if (imageBitmap != null) {
        Image(
            bitmap = imageBitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.clip(RoundedCornerShape(14.dp)),
        )
    } else {
        val initial = label.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize(),
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}
