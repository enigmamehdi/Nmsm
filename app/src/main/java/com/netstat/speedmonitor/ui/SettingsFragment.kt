package com.netstat.speedmonitor.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.netstat.speedmonitor.BuildConfig
import com.netstat.speedmonitor.R

class SettingsFragment : PreferenceFragmentCompat() {

    private val customColorKeys = listOf(
        "floating_download_custom_color",
        "floating_upload_custom_color",
        "floating_download_arrow_custom_color",
        "floating_upload_arrow_custom_color"
    )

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

        findPreference<ListPreference>("speed_unit")?.summaryProvider =
            ListPreference.SimpleSummaryProvider.getInstance()
        findPreference<ListPreference>("arrow_style")?.summaryProvider =
            ListPreference.SimpleSummaryProvider.getInstance()

        customColorKeys.forEach { key ->
            findPreference<EditTextPreference>(key)?.let { preference ->
                val initial = preference.text ?: preference.getPersistedString(defaultColor(key))
                updateColorPreference(preference, initial)
                preference.setOnPreferenceClickListener {
                    showColorPicker(preference, key)
                    true
                }
            }
        }

        findPreference<Preference>("floating_overlay_enabled")?.setOnPreferenceChangeListener { _, newValue ->
            if (newValue == true && !android.provider.Settings.canDrawOverlays(requireContext())) {
                startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + requireContext().packageName)))
                false
            } else true
        }

        findPreference<Preference>("floating_overlay_permission")?.setOnPreferenceClickListener {
            startActivity(Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + requireContext().packageName)))
            true
        }

        findPreference<Preference>("version")?.summary = BuildConfig.VERSION_NAME
        findPreference<Preference>("source_code")?.setOnPreferenceClickListener {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/enigmamehdi/net-stat")))
            true
        }
    }

    private fun defaultColor(key: String): String = when (key) {
        "floating_upload_custom_color", "floating_upload_arrow_custom_color" -> "#00FF00"
        else -> "#00FFFF"
    }

    private fun showColorPicker(preference: EditTextPreference, key: String) {
        val context = requireContext()
        val initial = preference.text ?: defaultColor(key)
        val input = EditText(context).apply {
            setSingleLine(true)
            hint = "#RRGGBB"
            setText(initial)
            setSelection(text.length)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }
        val swatch = View(context)
        val previewLabel = TextView(context).apply {
            textSize = 14f
            setPadding(0, dp(8), 0, dp(8))
        }
        val preview = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(4))
            addView(swatch, LinearLayout.LayoutParams(dp(52), dp(40)))
            addView(previewLabel, LinearLayout.LayoutParams(0, -2, 1f).apply {
                marginStart = dp(12)
            })
        }
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), 0)
            addView(input, LinearLayout.LayoutParams(-1, -2))
            addView(preview, LinearLayout.LayoutParams(-1, -2))
        }

        fun refreshPreview() {
            val raw = input.text.toString().trim().let {
                if (it.startsWith("#")) it else "#$it"
            }
            val color = try { Color.parseColor(raw) } catch (_: IllegalArgumentException) { null }
            if (color != null) {
                swatch.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(6).toFloat()
                    setColor(color)
                    setStroke(dp(1), Color.GRAY)
                }
                previewLabel.text = raw.uppercase()
                previewLabel.setTextColor(color)
            } else {
                swatch.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(6).toFloat()
                    setColor(Color.TRANSPARENT)
                    setStroke(dp(1), Color.RED)
                }
                previewLabel.text = getString(R.string.pref_invalid_color)
                previewLabel.setTextColor(Color.RED)
            }
        }
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = refreshPreview()
            override fun afterTextChanged(s: Editable?) = Unit
        })
        refreshPreview()

        AlertDialog.Builder(context)
            .setTitle(preference.title)
            .setView(content)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val raw = input.text.toString().trim()
                val normalized = if (raw.startsWith("#")) raw.uppercase() else "#${raw.uppercase()}"
                try {
                    Color.parseColor(normalized)
                    preference.text = normalized
                    updateColorPreference(preference, normalized)
                } catch (_: IllegalArgumentException) {
                    // Invalid values are not saved.
                }
            }
            .show()
    }

    private fun updateColorPreference(preference: EditTextPreference, value: String) {
        val color = try { Color.parseColor(if (value.startsWith("#")) value else "#$value") }
            catch (_: IllegalArgumentException) { Color.WHITE }
        preference.summary = value.uppercase()
        preference.icon = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(5).toFloat()
            setColor(color)
            setStroke(dp(1), Color.GRAY)
            setSize(dp(32), dp(32))
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()
}
