package com.ar.bitstrack.settings

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.ar.bitstrack.R
import com.ar.bitstrack.data.SettingsRepository
import com.google.android.material.color.DynamicColors

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Apply dynamic colors if available
        DynamicColors.applyToActivitiesIfAvailable(this)

        setContentView(R.layout.activity_settings)
        if (savedInstanceState == null) {
            supportFragmentManager
                .beginTransaction()
                .replace(R.id.settings, SettingsFragment())
                .commit()
        }
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(R.string.settings_title)
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }

    class SettingsFragment : PreferenceFragmentCompat() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)

            // Add listener for theme changes
            val themePreference = findPreference<ListPreference>(SettingsRepository.KEY_THEME)
            themePreference?.setOnPreferenceChangeListener { _, newValue ->
                // Send broadcast to notify MainActivity of theme change
                val intent = Intent("com.ar.bitstrack.THEME_CHANGED").apply {
                    putExtra("theme", newValue as String)
                }
                requireContext().sendBroadcast(intent)
                true
            }

            // Add listener for overlay settings changes
            val overlayEnabledPreference = findPreference<androidx.preference.SwitchPreferenceCompat>(SettingsRepository.KEY_OVERLAY_ENABLED)
            val showSeparatePreference = findPreference<androidx.preference.SwitchPreferenceCompat>(SettingsRepository.KEY_SHOW_SEPARATE)
            val autoHidePreference = findPreference<androidx.preference.SwitchPreferenceCompat>(SettingsRepository.KEY_AUTO_HIDE)
            val overlaySizePreference = findPreference<ListPreference>(SettingsRepository.KEY_OVERLAY_SIZE)
            val transparencyPreference = findPreference<androidx.preference.SeekBarPreference>(SettingsRepository.KEY_TRANSPARENCY)

            val settingsChangedListener = androidx.preference.Preference.OnPreferenceChangeListener { _, _ ->
                // Send broadcast to notify OverlayService of settings change
                val intent = Intent("com.ar.bitstrack.OVERLAY_SETTINGS_CHANGED")
                requireContext().sendBroadcast(intent)
                true
            }

            overlayEnabledPreference?.onPreferenceChangeListener = settingsChangedListener
            showSeparatePreference?.onPreferenceChangeListener = settingsChangedListener
            autoHidePreference?.onPreferenceChangeListener = settingsChangedListener
            overlaySizePreference?.onPreferenceChangeListener = settingsChangedListener
            transparencyPreference?.onPreferenceChangeListener = settingsChangedListener
        }
    }
}
