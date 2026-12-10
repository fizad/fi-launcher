package com.example.model

import android.content.ComponentName
import android.content.Intent

data class AppEntry(
    val label: String,
    val packageName: String,
    val activityName: String,
    val isSystemApp: Boolean
) {
    val componentKey: String
        get() = "$packageName/$activityName"

    fun toLaunchIntent(): Intent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        component = ComponentName(packageName, activityName)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
    }
}
