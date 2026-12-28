package com.example.autoadskipper

import android.content.Context
import android.content.SharedPreferences

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("ad_skipper_prefs", Context.MODE_PRIVATE)

    var isServiceEnabled: Boolean
        get() = prefs.getBoolean("service_enabled", false)
        set(value) = prefs.edit().putBoolean("service_enabled", value).apply()

    var isNotificationsEnabled: Boolean
        get() = prefs.getBoolean("notifications_enabled", true)
        set(value) = prefs.edit().putBoolean("notifications_enabled", value).apply()

    // Language override: "auto", "en", or "tr"
    var appLanguage: String
        get() = prefs.getString("app_language", "auto") ?: "auto"
        set(value) = prefs.edit().putString("app_language", value).apply()

    // Theme override: "system", "dark", or "light"
    var appTheme: String
        get() = prefs.getString("app_theme", "dark") ?: "dark"
        set(value) = prefs.edit().putString("app_theme", value).apply()

    var whitelistedPackages: Set<String>
        get() = prefs.getStringSet("whitelist", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("whitelist", value).apply()

    var scanIntervalSeconds: Int
        get() = prefs.getInt("scan_interval_seconds", 3)
        set(value) = prefs.edit().putInt("scan_interval_seconds", value.coerceIn(1, 10)).apply()

    // Dedicated interval for checking the saved region image (1 - 10 sec)
    var imageCheckIntervalSeconds: Int
        get() = prefs.getInt("image_check_interval_seconds", 2)
        set(value) = prefs.edit().putInt("image_check_interval_seconds", value.coerceIn(1, 10)).apply()

    // User-configurable similarity threshold percentage (50% - 99%)
    var similarityThresholdPercent: Int
        get() = prefs.getInt("similarity_threshold_percent", 85)
        set(value) = prefs.edit().putInt("similarity_threshold_percent", value.coerceIn(50, 99)).apply()

    var skippedCount: Int
        get() = prefs.getInt("skipped_count", 0)
        set(value) = prefs.edit().putInt("skipped_count", value).apply()

    // Saved fixed-region template matching info
    var regionX: Int
        get() = prefs.getInt("region_x", 0)
        set(value) = prefs.edit().putInt("region_x", value).apply()

    var regionY: Int
        get() = prefs.getInt("region_y", 0)
        set(value) = prefs.edit().putInt("region_y", value).apply()

    var regionWidth: Int
        get() = prefs.getInt("region_width", 0)
        set(value) = prefs.edit().putInt("region_width", value).apply()

    var regionHeight: Int
        get() = prefs.getInt("region_height", 0)
        set(value) = prefs.edit().putInt("region_height", value).apply()

    var regionTargetPackage: String
        get() = prefs.getString("region_target_package", "") ?: ""
        set(value) = prefs.edit().putString("region_target_package", value).apply()

    fun hasSavedRegion(): Boolean {
        return regionWidth > 0 && regionHeight > 0 && regionTargetPackage.isNotEmpty()
    }
}
