package com.netstat.speedmonitor.ui

import android.graphics.Color
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.netstat.speedmonitor.BuildConfig
import com.netstat.speedmonitor.R

class SettingsFragment : PreferenceFragmentCompat() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.preferences, rootKey)

        findPreference<ListPreference>("theme_mode")?.apply {
            summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()
            setOnPreferenceChangeListener { _, newValue ->
                AppCompatDelegate.setDefaultNightMode(
                    when (newValue as String) {
                        "light" -> AppCompatDelegate.MODE_NIGHT_NO
                        "dark" -> AppCompatDelegate.MODE_NIGHT_YES
                        else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    }
                )
                true
            }
        }

        findPreference<ListPreference>("speed_unit")?.apply {
            summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()
        }

        findPreference<ListPreference>("arrow_style")?.apply {
            summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()
        }

        listOf(
            "floating_download_custom_color", "floating_upload_custom_color",
            "floating_download_arrow_custom_color", "floating_upload_arrow_custom_color"
        ).forEach { key ->
            findPreference<EditTextPreference>(key)?.setOnPreferenceChangeListener { _, newValue ->
                val color = newValue as? String ?: return@setOnPreferenceChangeListener false
                try {
                    Color.parseColor(if (color.startsWith("#")) color else "#$color")
                    true
                } catch (_: IllegalArgumentException) {
                    false
                }
            }
        }

        findPreference<Preference>("floating_overlay_enabled")?.setOnPreferenceChangeListener { _, newValue ->
            if (newValue == true && !Settings.canDrawOverlays(requireContext())) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + requireContext().packageName)))
                false
            } else true
        }

        findPreference<Preference>("floating_overlay_permission")?.setOnPreferenceClickListener {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + requireContext().packageName)))
            true
        }

        // About section
        findPreference<Preference>("version")?.apply { summary = BuildConfig.VERSION_NAME }

        findPreference<Preference>("source_code")?.apply {
            setOnPreferenceClickListener {
                val intent =
                        Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://github.com/enigmamehdi/net-stat")
                        )
                startActivity(intent)
                true
            }
        }
    }
}
