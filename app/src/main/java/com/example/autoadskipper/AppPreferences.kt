package com.example.autoadskipper

import android.content.Context
import android.content.SharedPreferences

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("ad_skipper_prefs", Context.MODE_PRIVATE)

    var isServiceEnabled: Boolean
        get() = prefs.getBoolean("service_enabled", false)
        set(value) = prefs.edit().putBoolean("service_enabled", value).apply()

    var whitelistedPackages: Set<String>
        get() = prefs.getStringSet("whitelist", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("whitelist", value).apply()

    var scanIntervalSeconds: Int
        get() = prefs.getInt("scan_interval_seconds", 3)
        set(value) = prefs.edit().putInt("scan_interval_seconds", value.coerceIn(1, 10)).apply()

    var skippedCount: Int
        get() = prefs.getInt("skipped_count", 0)
        set(value) = prefs.edit().putInt("skipped_count", value).apply()
}
