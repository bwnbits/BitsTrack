package com.ar.bitstrack.data

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)

    companion object {
        const val KEY_THEME = "theme"
        const val KEY_OVERLAY_ENABLED = "overlay_enabled"
        const val KEY_SHOW_SEPARATE = "show_separate"
        const val KEY_UNITS = "units"
        const val KEY_AUTO_HIDE = "auto_hide"
        const val KEY_START_ON_BOOT = "start_on_boot"
        const val KEY_OVERLAY_SIZE = "overlay_size"
        const val KEY_TRANSPARENCY = "transparency"
        const val KEY_OVERLAY_X = "overlay_x"
        const val KEY_OVERLAY_Y = "overlay_y"
        
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"
        
        const val SIZE_SMALL = "small"
        const val SIZE_MEDIUM = "medium"
        const val SIZE_LARGE = "large"
    }

    var theme: String
        get() = prefs.getString(KEY_THEME, THEME_SYSTEM) ?: THEME_SYSTEM
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    var overlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_OVERLAY_ENABLED, value).apply()

    var showSeparate: Boolean
        get() = prefs.getBoolean(KEY_SHOW_SEPARATE, true)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_SEPARATE, value).apply()

    var units: String
        get() = prefs.getString(KEY_UNITS, "auto") ?: "auto"
        set(value) = prefs.edit().putString(KEY_UNITS, value).apply()

    var autoHide: Boolean
        get() = prefs.getBoolean(KEY_AUTO_HIDE, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_HIDE, value).apply()

    var startOnBoot: Boolean
        get() = prefs.getBoolean(KEY_START_ON_BOOT, false)
        set(value) = prefs.edit().putBoolean(KEY_START_ON_BOOT, value).apply()

    var overlaySize: String
        get() = prefs.getString(KEY_OVERLAY_SIZE, SIZE_MEDIUM) ?: SIZE_MEDIUM
        set(value) = prefs.edit().putString(KEY_OVERLAY_SIZE, value).apply()

    var transparency: Int
        get() = prefs.getInt(KEY_TRANSPARENCY, 80)
        set(value) = prefs.edit().putInt(KEY_TRANSPARENCY, value).apply()

    var overlayX: Int
        get() = prefs.getInt(KEY_OVERLAY_X, -1)
        set(value) = prefs.edit().putInt(KEY_OVERLAY_X, value).apply()

    var overlayY: Int
        get() = prefs.getInt(KEY_OVERLAY_Y, -1)
        set(value) = prefs.edit().putInt(KEY_OVERLAY_Y, value).apply()
}
