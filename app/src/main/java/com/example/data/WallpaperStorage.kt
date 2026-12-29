package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.graphics.scale
import java.io.File
import java.io.FileOutputStream

/**
 * Lightweight wallpaper storage & image decoder.
 * - Uses zero-permission Photo Picker URIs copied into private internal storage.
 * - Decodes with RGB_565 (~50% less RAM than ARGB_8888) and bounds dimensions to HD+ (720x1280)
 *   for smooth performance on low-RAM phones like Realme C21y.
 */
class WallpaperStorage(context: Context) {

    private val appContext: Context = context.applicationContext
    private val customPhotoFile: File = File(appContext.filesDir, CUSTOM_FILE_NAME)

    // Cache only the single active full wallpaper bitmap (<= 1.8 MB in RGB_565).
    private var activeCacheKey: String? = null
    private var activeBitmap: Bitmap? = null

    fun hasCustomPhoto(): Boolean = customPhotoFile.exists() && customPhotoFile.length() > 0L

    fun importCustomPhoto(uri: Uri): Boolean? {
        val raw = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val sampleSize = computeInSampleSize(
                srcWidth = bounds.outWidth,
                srcHeight = bounds.outHeight,
                reqWidth = MAX_WALLPAPER_W,
                reqHeight = MAX_WALLPAPER_H,
            )
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        }.getOrNull() ?: return null

        val orientation = readExifRotation(uri)
        val rotated = rotateIfNeeded(raw, orientation)
        if (rotated !== raw) raw.recycle()

        val scaled = downscaleIfNeeded(rotated, MAX_WALLPAPER_W, MAX_WALLPAPER_H)
        if (scaled !== rotated) rotated.recycle()

        val isDarkTop = measureIsDarkTop(scaled)

        val saved = runCatching {
            val tempFile = File(appContext.filesDir, "$CUSTOM_FILE_NAME.tmp")
            FileOutputStream(tempFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (customPhotoFile.exists()) customPhotoFile.delete()
            tempFile.renameTo(customPhotoFile)
        }.getOrDefault(false)

        if (!saved) {
            scaled.recycle()
            return null
        }

        // Replace cached active wallpaper immediately so RAM holds only one copy.
        evictActiveBitmap()
        activeCacheKey = null
        scaled.recycle()
        return isDarkTop
    }

    fun deleteCustomPhoto() {
        evictActiveBitmap()
        activeCacheKey = null
        runCatching {
            if (customPhotoFile.exists()) customPhotoFile.delete()
        }
    }

    fun getCachedActiveBitmap(config: WallpaperConfig): Bitmap? {
        val key = configCacheKey(config) ?: return null
        val bmp = activeBitmap
        return if (activeCacheKey == key && bmp != null && !bmp.isRecycled) bmp else null
    }

    fun loadActiveBitmap(config: WallpaperConfig): Bitmap? {
        val key = configCacheKey(config)
        if (key == null) {
            // Zero-RAM gradient preset selected: drop any loaded photo/scenic bitmap immediately.
            evictActiveBitmap()
            return null
        }
        getCachedActiveBitmap(config)?.let { return it }

        val decoded = when (config.mode) {
            WallpaperMode.CUSTOM_PHOTO -> {
                if (!hasCustomPhoto()) null
                else decodeFileBounded(customPhotoFile, MAX_WALLPAPER_W, MAX_WALLPAPER_H)
            }
            WallpaperMode.PRESET -> {
                val resId = config.preset.drawableRes
                if (resId != null) decodeResourceBounded(resId, MAX_WALLPAPER_W, MAX_WALLPAPER_H)
                else null
            }
        }

        evictActiveBitmap()
        activeCacheKey = if (decoded != null) key else null
        activeBitmap = decoded
        return decoded
    }

    fun loadThumbnail(drawableRes: Int): Bitmap? =
        decodeResourceBounded(drawableRes, THUMB_W, THUMB_H)

    fun loadCustomPhotoThumbnail(): Bitmap? {
        if (!hasCustomPhoto()) return null
        return decodeFileBounded(customPhotoFile, THUMB_W, THUMB_H)
    }

    fun evictActiveBitmap() {
        activeBitmap = null
        activeCacheKey = null
    }

    private fun configCacheKey(config: WallpaperConfig): String? = when (config.mode) {
        WallpaperMode.CUSTOM_PHOTO -> "custom_${config.version}"
        WallpaperMode.PRESET -> config.preset.drawableRes?.let { "res_$it" }
    }

    private fun decodeResourceBounded(resId: Int, reqW: Int, reqH: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(appContext.resources, resId, bounds)
        val options = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeResource(appContext.resources, resId, options)
    }.getOrNull()

    private fun decodeFileBounded(file: File, reqW: Int, reqH: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val options = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeFile(file.absolutePath, options)
    }.getOrNull()

    private fun readExifRotation(uri: Uri): Int = runCatching {
        appContext.contentResolver.openInputStream(uri)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
    }.getOrDefault(0)

    private fun rotateIfNeeded(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxW: Int, maxH: Int): Bitmap {
        if (bitmap.width <= maxW && bitmap.height <= maxH) return bitmap
        val ratio = minOf(maxW.toFloat() / bitmap.width, maxH.toFloat() / bitmap.height)
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return bitmap.scale(targetW, targetH, filter = true)
    }

    private fun measureIsDarkTop(bitmap: Bitmap): Boolean {
        val sampleCols = 8
        val sampleRows = 5
        val maxY = (bitmap.height * 0.35f).toInt().coerceAtLeast(1)
        var luminanceSum = 0.0
        var count = 0
        for (r in 0 until sampleRows) {
            val y = ((r + 0.5f) / sampleRows * maxY).toInt().coerceIn(0, bitmap.height - 1)
            for (c in 0 until sampleCols) {
                val x = ((c + 0.5f) / sampleCols * bitmap.width).toInt().coerceIn(0, bitmap.width - 1)
                val pixel = bitmap.getPixel(x, y)
                val lum = (0.299 * Color.red(pixel) + 0.587 * Color.green(pixel) + 0.114 * Color.blue(pixel)) / 255.0
                luminanceSum += lum
                count++
            }
        }
        val avgLuminance = if (count > 0) luminanceSum / count else 1.0
        return avgLuminance < 0.56
    }

    private fun computeInSampleSize(srcWidth: Int, srcHeight: Int, reqWidth: Int, reqHeight: Int): Int {
        var inSampleSize = 1
        if (srcHeight > reqHeight || srcWidth > reqWidth) {
            val halfHeight = srcHeight / 2
            val halfWidth = srcWidth / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    companion object {
        private const val CUSTOM_FILE_NAME = "custom_wallpaper.jpg"
        private const val MAX_WALLPAPER_W = 540
        private const val MAX_WALLPAPER_H = 960
        private const val THUMB_W = 128
        private const val THUMB_H = 224
        private const val JPEG_QUALITY = 72
    }
}
