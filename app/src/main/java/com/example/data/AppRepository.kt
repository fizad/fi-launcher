package com.example.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.os.Build
import com.example.model.AppEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator

class AppRepository(
    context: Context,
    private val iconCache: AppIconCache
) {
    private val appContext = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager
    private val selfPackageName: String = appContext.packageName

    suspend fun loadInstalledApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved: List<ResolveInfo> = queryIntentActivitiesCompat(launcherIntent)
        val seenKeys = HashSet<String>(resolved.size)
        val apps = ArrayList<AppEntry>(resolved.size)

        for (info in resolved) {
            val activityInfo = info.activityInfo ?: continue
            val packageName = activityInfo.packageName ?: continue
            if (packageName == selfPackageName) continue

            val activityName = activityInfo.name ?: continue
            val key = "$packageName/$activityName"
            if (!seenKeys.add(key)) continue

            val appInfo = activityInfo.applicationInfo
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0

            val label = info.loadLabel(packageManager).toString().trim()
                .ifEmpty { packageName }

            apps.add(
                AppEntry(
                    label = label,
                    packageName = packageName,
                    activityName = activityName,
                    isSystemApp = isSystem
                )
            )
        }

        val collator = Collator.getInstance().apply {
            strength = Collator.PRIMARY
        }
        apps.sortWith { a, b ->
            val cmp = collator.compare(a.label, b.label)
            if (cmp != 0) cmp else a.packageName.compareTo(b.packageName)
        }
        apps
    }

    fun getCachedIcon(componentKey: String): Bitmap? = iconCache.get(componentKey)

    suspend fun loadIcon(app: AppEntry, targetSizePx: Int): Bitmap? {
        iconCache.get(app.componentKey)?.let { return it }

        return withContext(Dispatchers.IO) {
            iconCache.get(app.componentKey)?.let { return@withContext it }
            try {
                val drawable = packageManager.getActivityIcon(
                    ComponentName(app.packageName, app.activityName)
                )
                val bitmap = iconCache.rasterizeDrawable(drawable, targetSizePx)
                iconCache.put(app.componentKey, bitmap)
                bitmap
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }
    }

    fun evictPackageIcon(packageName: String) {
        iconCache.evictPackage(packageName)
    }

    fun clearIconCache() {
        iconCache.clear()
    }

    private fun queryIntentActivitiesCompat(intent: Intent): List<ResolveInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }
    }
}
