package com.example.data

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import android.util.LruCache
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale

/**
 * Discovers installed launchable apps and caches small downsampled icons in bounded RAM.
 * Engineered specifically for low-RAM devices like Realme C21y (HD+ display, 3-4 GB RAM).
 */
class AppCatalog(context: Context) {

    private val appContext: Context = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager
    private val ownPackage: String = appContext.packageName

    // Small bounded cache (~24 home icons at 128px max -> < 1.6 MB total heap).
    private val homeIconCache = object : LruCache<String, Bitmap>(MAX_HOME_ICONS_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    // Separate disposable cache for picker scrolling; cleared immediately when picker closes.
    private val pickerIconCache = object : LruCache<String, Bitmap>(MAX_PICKER_ICONS_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun queryInstalledApps(): List<InstalledApp> {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }

        val seenKeys = HashSet<String>(resolved.size)
        val apps = ArrayList<InstalledApp>(resolved.size)
        for (info in resolved) {
            val activityInfo = info.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            val act = activityInfo.name ?: continue
            // Hide Easy Home itself inside the "Add Apps" picker to avoid self-shortcut loops.
            if (pkg == ownPackage) continue
            val key = "$pkg/$act"
            if (!seenKeys.add(key)) continue
            val label = runCatching { info.loadLabel(packageManager).toString().trim() }
                .getOrDefault(pkg)
                .ifEmpty { pkg }
            apps.add(InstalledApp(packageName = pkg, activityName = act, label = label))
        }
        apps.sortWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        return apps
    }

    fun getCachedIcon(componentKey: String, forPicker: Boolean): Bitmap? =
        if (forPicker) {
            pickerIconCache.get(componentKey) ?: homeIconCache.get(componentKey)
        } else {
            homeIconCache.get(componentKey) ?: pickerIconCache.get(componentKey)
        }

    fun loadAndCacheIcon(packageName: String, activityName: String, forPicker: Boolean): Bitmap? {
        val key = "$packageName/$activityName"
        getCachedIcon(key, forPicker)?.let { return it }

        val targetPx = if (forPicker) PICKER_ICON_PX else HOME_ICON_PX
        val drawable: Drawable = runCatching {
            val component = ComponentName(packageName, activityName)
            packageManager.getActivityIcon(component)
        }.recoverCatching {
            packageManager.getApplicationIcon(packageName)
        }.getOrNull() ?: return null

        val bitmap = drawableToBoundedBitmap(drawable, targetPx)
        if (forPicker) {
            pickerIconCache.put(key, bitmap)
        } else {
            homeIconCache.put(key, bitmap)
        }
        return bitmap
    }

    fun clearPickerIcons() {
        pickerIconCache.evictAll()
    }

    fun clearAllIcons() {
        pickerIconCache.evictAll()
        homeIconCache.evictAll()
    }

    fun evictIcon(componentKey: String) {
        homeIconCache.remove(componentKey)
        pickerIconCache.remove(componentKey)
    }

    fun isComponentInstalled(packageName: String, activityName: String): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(packageName, activityName)
        }
        val matches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
        return matches.isNotEmpty()
    }

    fun launchApp(packageName: String, activityName: String): Boolean {
        val explicitIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(packageName, activityName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        val launchedExplicit = runCatching {
            appContext.startActivity(explicitIntent)
            true
        }.getOrDefault(false)
        if (launchedExplicit) return true

        val fallback = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return runCatching {
            appContext.startActivity(fallback)
            true
        }.getOrDefault(false)
    }

    fun isDefaultLauncher(): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolveInfo?.activityInfo?.packageName == ownPackage
    }

    /**
     * Returns the one-tap system RoleManager prompt on Android 10+ (API 29+) when available,
     * falling back to Home settings on older versions or when the role cannot be requested directly.
     */
    fun createDefaultHomeRoleIntent(): Intent? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = appContext.getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return null
    }

    fun openHomeSettings(): Boolean {
        val homeSettings = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(homeSettings)
            true
        }.recoverCatching {
            openSystemSettings()
        }.getOrDefault(false)
    }

    /**
     * Opens another installed HOME launcher (the device's own theme/home screen)
     * so Easy Home can close cleanly and return the user to it.
     */
    fun openOtherDeviceLauncher(): Boolean {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val candidates: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }

        val other = candidates.firstOrNull { info ->
            val pkg = info.activityInfo?.packageName
            pkg != null && pkg != ownPackage
        } ?: return false

        val launchOther = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            component = ComponentName(other.activityInfo.packageName, other.activityInfo.name)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
        return runCatching {
            appContext.startActivity(launchOther)
            true
        }.getOrDefault(false)
    }

    fun openSystemSettings(): Boolean {
        val settings = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(settings)
            true
        }.getOrDefault(false)
    }

    private fun drawableToBoundedBitmap(drawable: Drawable, maxPx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (!src.isRecycled && src.width > 0 && src.height > 0) {
                return if (src.width > maxPx || src.height > maxPx) {
                    val ratio = minOf(maxPx.toFloat() / src.width, maxPx.toFloat() / src.height)
                    val w = (src.width * ratio).toInt().coerceAtLeast(1)
                    val h = (src.height * ratio).toInt().coerceAtLeast(1)
                    src.scale(w, h, filter = true)
                } else {
                    src
                }
            }
        }
        val width = if (drawable.intrinsicWidth in 1..maxPx) drawable.intrinsicWidth else maxPx
        val height = if (drawable.intrinsicHeight in 1..maxPx) drawable.intrinsicHeight else maxPx
        val bitmap = createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        private const val HOME_ICON_PX = 96
        private const val PICKER_ICON_PX = 72
        private const val MAX_HOME_ICONS_BYTES = 1 * 1024 * 1024 // 1 MB hard cap
        private const val MAX_PICKER_ICONS_BYTES = 1280 * 1024 // 1.25 MB cap, evicted on close/UI hidden
    }
}
