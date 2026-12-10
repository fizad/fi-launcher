package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import com.example.model.AppEntry

class PinnedAppsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var cachedKeys: List<String>? = null

    fun getPinnedKeys(): List<String> {
        cachedKeys?.let { return it }
        val raw = prefs.getString(KEY_PINNED_APPS, null).orEmpty()
        val parsed = if (raw.isBlank()) {
            emptyList()
        } else {
            raw.split(DELIMITER).filter { it.isNotBlank() }
        }
        cachedKeys = parsed
        return parsed
    }

    fun isPinned(componentKey: String): Boolean {
        return getPinnedKeys().contains(componentKey)
    }

    fun pin(componentKey: String) {
        val current = getPinnedKeys()
        if (current.contains(componentKey)) return
        val updated = ArrayList<String>(current.size + 1).apply {
            addAll(current)
            add(componentKey)
        }
        save(updated)
    }

    fun unpin(componentKey: String) {
        val current = getPinnedKeys()
        if (!current.contains(componentKey)) return
        val updated = current.filter { it != componentKey }
        save(updated)
    }

    fun pruneMissing(validKeys: Set<String>) {
        val current = getPinnedKeys()
        val filtered = current.filter { it in validKeys }
        if (filtered.size != current.size) {
            save(filtered)
        }
    }

    fun seedDefaultsIfNeeded(
        installedApps: List<AppEntry>,
        packageManager: PackageManager,
        initialCount: Int
    ) {
        if (prefs.getBoolean(KEY_DOCK_INITIALIZED, false)) return
        if (installedApps.isEmpty()) return

        val byPackage = installedApps.associateBy { it.packageName }
        val seeded = LinkedHashSet<String>()

        val defaultIntents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        )

        for (intent in defaultIntents) {
            if (seeded.size >= initialCount) break
            val resolved = resolveActivityCompat(packageManager, intent) ?: continue
            val entry = byPackage[resolved.activityInfo.packageName] ?: continue
            seeded.add(entry.componentKey)
        }

        for (app in installedApps) {
            if (seeded.size >= initialCount.coerceAtMost(4)) break
            seeded.add(app.componentKey)
        }

        save(seeded.toList())
        prefs.edit().putBoolean(KEY_DOCK_INITIALIZED, true).apply()
    }

    private fun resolveActivityCompat(
        packageManager: PackageManager,
        intent: Intent
    ) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.resolveActivity(
            intent,
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
        )
    } else {
        @Suppress("DEPRECATION")
        packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    }

    private fun save(keys: List<String>) {
        cachedKeys = keys
        prefs.edit()
            .putString(KEY_PINNED_APPS, keys.joinToString(DELIMITER))
            .apply()
    }

    private companion object {
        const val PREFS_NAME = "pure_home_prefs"
        const val KEY_PINNED_APPS = "pinned_components"
        const val KEY_DOCK_INITIALIZED = "dock_initialized"
        const val DELIMITER = "\n"
    }
}
