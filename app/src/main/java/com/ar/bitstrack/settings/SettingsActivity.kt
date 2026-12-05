package com.ar.bitstrack.settings

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.ListPreference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SeekBarPreference
import androidx.preference.SwitchPreferenceCompat
import com.ar.bitstrack.R
import com.ar.bitstrack.data.SettingsRepository
import com.ar.bitstrack.data.UsageHistory
import com.ar.bitstrack.service.NetworkService
import com.ar.bitstrack.service.OverlayService
import com.google.android.material.color.DynamicColors
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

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
        private data class GithubRelease(
            val tagName: String,
            val name: String,
            val body: String,
            val pageUrl: String,
            val apkUrl: String?
        )

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)

            findPreference<Preference>("usage_summary")?.setOnPreferenceClickListener {
                showUsageSummary()
                true
            }

            findPreference<Preference>("github_release")?.setOnPreferenceClickListener {
                checkLatestRelease()
                true
            }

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

        private fun showUsageSummary() {
            val usage = UsageHistory.getSummary(requireContext())
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.pref_usage_summary_title)
                .setMessage(
                    "Today: ${formatBytes(usage.todayBytes)}\n" +
                        "Last 7 days: ${formatBytes(usage.last7DaysBytes)}\n" +
                        "This month: ${formatBytes(usage.thisMonthBytes)}\n\n" +
                        "Usage is recorded while monitoring is running."
                )
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }

        private fun formatBytes(bytes: Long): String {
            val kibibytes = bytes / 1024.0
            val mebibytes = kibibytes / 1024.0
            val gibibytes = mebibytes / 1024.0
            return when {
                gibibytes >= 1 -> String.format(Locale.US, "%.2f GB", gibibytes)
                mebibytes >= 1 -> String.format(Locale.US, "%.2f MB", mebibytes)
                kibibytes >= 1 -> String.format(Locale.US, "%.1f KB", kibibytes)
                else -> "$bytes B"
            }
        }

        private fun checkLatestRelease() {
            Toast.makeText(requireContext(), "Checking GitHub for the latest release…", Toast.LENGTH_SHORT)
                .show()

            Thread({
                val result = try {
                    Result.success(fetchLatestRelease())
                } catch (error: Exception) {
                    Result.failure(error)
                }

                activity?.runOnUiThread {
                    if (!isAdded) return@runOnUiThread
                    result
                        .onSuccess(::showRelease)
                        .onFailure(::showReleaseError)
                }
            }, "bits-track-release-check").start()
        }

        private fun fetchLatestRelease(): GithubRelease {
            val connection = URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = NETWORK_TIMEOUT_MS
                connection.readTimeout = NETWORK_TIMEOUT_MS
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", "BitsTrack-Android")

                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IOException("GitHub returned HTTP ${connection.responseCode}.")
                }

                val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                val tagName = release.optString("tag_name")
                val pageUrl = release.optString("html_url")
                if (tagName.isBlank() || !pageUrl.startsWith("https://github.com/bwnbits/BitsTrack/releases/")) {
                    throw IOException("GitHub returned invalid release information.")
                }

                val assets = release.optJSONArray("assets")
                val apkUrl = (0 until (assets?.length() ?: 0))
                    .asSequence()
                    .mapNotNull { assets?.optJSONObject(it) }
                    .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
                    ?.optString("browser_download_url")
                    ?.takeIf { it.startsWith("https://github.com/bwnbits/BitsTrack/releases/download/") }

                return GithubRelease(
                    tagName = tagName,
                    name = release.optString("name").ifBlank { tagName },
                    body = release.optString("body").trim(),
                    pageUrl = pageUrl,
                    apkUrl = apkUrl
                )
            } finally {
                connection.disconnect()
            }
        }

        private fun showRelease(release: GithubRelease) {
            val message = buildString {
                appendLine("Latest release: ${release.name}")
                if (release.body.isNotBlank()) {
                    appendLine()
                    append(release.body)
                }
            }
            val dialog = AlertDialog.Builder(requireContext())
                .setTitle("BitsTrack on GitHub")
                .setMessage(message)
                .setNeutralButton("View release") { _, _ -> openReleasePage(release.pageUrl) }
                .setNegativeButton(android.R.string.cancel, null)

            if (release.apkUrl != null) {
                dialog.setPositiveButton("Download APK") { _, _ -> downloadApk(release) }
            } else {
                dialog.setPositiveButton("Open release") { _, _ -> openReleasePage(release.pageUrl) }
            }
            dialog.show()
        }

        private fun downloadApk(release: GithubRelease) {
            val context = requireContext()
            val apkUrl = release.apkUrl ?: return
            val safeTag = release.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val request = DownloadManager.Request(Uri.parse(apkUrl))
                .setTitle("BitsTrack ${release.tagName}")
                .setDescription("Downloading the latest BitsTrack APK")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    "BitsTrack-$safeTag.apk"
                )

            val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            if (downloadManager == null) {
                showReleaseError(IllegalStateException("Android's download service is unavailable."))
                return
            }

            downloadManager.enqueue(request)
            Toast.makeText(
                context,
                "Download started. Open the download notification when it finishes to install.",
                Toast.LENGTH_LONG
            ).show()
        }

        private fun openReleasePage(url: String) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: ActivityNotFoundException) {
                showReleaseError(IllegalStateException("No browser is available to open GitHub."))
            }
        }

        private fun showReleaseError(error: Throwable) {
            if (!isAdded) return
            AlertDialog.Builder(requireContext())
                .setTitle("Could not check GitHub")
                .setMessage(error.message ?: "Check your internet connection and try again.")
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }

        companion object {
            private const val LATEST_RELEASE_API =
                "https://api.github.com/repos/bwnbits/BitsTrack/releases/latest"
            private const val NETWORK_TIMEOUT_MS = 15_000
        }
    }
}
