package com.ar.bitstrack.settings

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.ListPreference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SeekBarPreference
import androidx.preference.SwitchPreferenceCompat
import com.ar.bitstrack.R
import com.ar.bitstrack.data.SettingsRepository
import com.ar.bitstrack.service.NetworkService
import com.ar.bitstrack.service.OverlayService
import com.google.android.material.color.DynamicColors

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DynamicColors.applyToActivitiesIfAvailable(application)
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
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    class SettingsFragment : PreferenceFragmentCompat() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)

            val themePreference = findPreference<ListPreference>(SettingsRepository.KEY_THEME)
            themePreference?.setOnPreferenceChangeListener { _, newValue ->
                val intent = Intent("com.ar.bitstrack.THEME_CHANGED").apply {
                    putExtra("theme", newValue as String)
                    setPackage(requireContext().packageName)
                }
                requireContext().sendBroadcast(intent)
                true
            }

            val overlayEnabledPreference = findPreference<SwitchPreferenceCompat>(SettingsRepository.KEY_OVERLAY_ENABLED)
            val showSeparatePreference = findPreference<SwitchPreferenceCompat>(SettingsRepository.KEY_SHOW_SEPARATE)
            val autoHidePreference = findPreference<SwitchPreferenceCompat>(SettingsRepository.KEY_AUTO_HIDE)
            val overlaySizePreference = findPreference<ListPreference>(SettingsRepository.KEY_OVERLAY_SIZE)
            val transparencyPreference = findPreference<SeekBarPreference>(SettingsRepository.KEY_TRANSPARENCY)

            val settingsChangedListener = androidx.preference.Preference.OnPreferenceChangeListener { preference, newValue ->
                if (preference.key == SettingsRepository.KEY_OVERLAY_ENABLED) {
                    val enabled = newValue as Boolean
                    if (enabled && NetworkService.isRunning) {
                        if (Settings.canDrawOverlays(requireContext())) {
                            requireContext().startService(Intent(requireContext(), OverlayService::class.java))
                        }
                    }
                }
                
                val intent = Intent(OverlayService.ACTION_OVERLAY_SETTINGS_CHANGED)
                    .setPackage(requireContext().packageName)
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
