package com.ar.bitstrack

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.ar.bitstrack.data.SettingsRepository
import com.google.android.material.color.DynamicColors

class BitsTrackApp : Application() {

    override fun onCreate() {
        super.onCreate()

        applyDynamicColors()
        applySavedTheme()
    }

    /* ---------------- MATERIAL YOU ---------------- */

    private fun applyDynamicColors() {
        DynamicColors.applyToActivitiesIfAvailable(this)
    }

    /* ---------------- THEME ---------------- */

    private fun applySavedTheme() {
        val repository = SettingsRepository(this)

        val mode = when (repository.theme) {
            SettingsRepository.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            SettingsRepository.THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }

        AppCompatDelegate.setDefaultNightMode(mode)
    }
}