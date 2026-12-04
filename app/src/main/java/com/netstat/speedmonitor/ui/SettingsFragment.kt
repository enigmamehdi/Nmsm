package com.netstat.speedmonitor.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.Gravity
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
                val initial = preference.text ?: defaultColor(key)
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
        val hexInput = EditText(context).apply {
            setSingleLine(true)
            hint = "#RRGGBB"
            setText(initial)
            setSelection(text.length)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }

        fun channelInput(value: Int): EditText = EditText(context).apply {
            setSingleLine(true)
            hint = "0-255"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(InputFilter.LengthFilter(3))
            setText(value.toString())
            gravity = Gravity.CENTER
        }

        val parsedInitial = try {
            Color.parseColor(if (initial.startsWith("#")) initial else "#$initial")
        } catch (_: IllegalArgumentException) {
            Color.CYAN
        }
        val redInput = channelInput(Color.red(parsedInitial))
        val greenInput = channelInput(Color.green(parsedInitial))
        val blueInput = channelInput(Color.blue(parsedInitial))

        fun channelBox(label: String, input: EditText): LinearLayout =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                addView(TextView(context).apply {
                    text = label
                    textSize = 12f
                    gravity = Gravity.CENTER
                })
                addView(input, LinearLayout.LayoutParams(-1, dp(48)))
            }

        val rgbRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(channelBox("R", redInput), LinearLayout.LayoutParams(0, -2, 1f).apply {
                marginEnd = dp(6)
            })
            addView(channelBox("G", greenInput), LinearLayout.LayoutParams(0, -2, 1f).apply {
                marginEnd = dp(6)
            })
            addView(channelBox("B", blueInput), LinearLayout.LayoutParams(0, -2, 1f))
        }

        val swatch = View(context)
        val previewLabel = TextView(context).apply {
            textSize = 14f
            setPadding(0, dp(8), 0, dp(8))
        }
        val preview = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(4))
            addView(swatch, LinearLayout.LayoutParams(dp(52), dp(40)))
            addView(previewLabel, LinearLayout.LayoutParams(0, -2, 1f).apply {
                marginStart = dp(12)
            })
        }
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), 0)
            addView(TextView(context).apply { text = "HEX" })
            addView(hexInput, LinearLayout.LayoutParams(-1, -2))
            addView(TextView(context).apply {
                text = "RGB (0-255)"
                setPadding(0, dp(12), 0, dp(4))
            })
            addView(rgbRow, LinearLayout.LayoutParams(-1, -2))
            addView(preview, LinearLayout.LayoutParams(-1, -2))
        }

        var syncing = false

        fun parsedHex(): Int? {
            val raw = hexInput.text.toString().trim().let {
                if (it.startsWith("#")) it else "#$it"
            }
            return try { Color.parseColor(raw) } catch (_: IllegalArgumentException) { null }
        }

        fun setPreview(color: Int, label: String) {
            swatch.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(6).toFloat()
                setColor(color)
                setStroke(dp(1), Color.GRAY)
            }
            previewLabel.text = label
            previewLabel.setTextColor(color)
        }

        fun refreshFromHex() {
            val color = parsedHex()
            if (color == null) {
                previewLabel.text = getString(R.string.pref_invalid_color)
                previewLabel.setTextColor(Color.RED)
                swatch.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(6).toFloat()
                    setColor(Color.TRANSPARENT)
                    setStroke(dp(1), Color.RED)
                }
                return
            }
            syncing = true
            redInput.setText(Color.red(color).toString())
            greenInput.setText(Color.green(color).toString())
            blueInput.setText(Color.blue(color).toString())
            syncing = false
            setPreview(color, hexInput.text.toString().uppercase())
        }

        fun refreshFromRgb() {
            val channels = listOf(redInput, greenInput, blueInput).map {
                it.text.toString().toIntOrNull()
            }
            if (channels.any { it == null || it !in 0..255 }) {
                previewLabel.text = getString(R.string.pref_invalid_rgb)
                previewLabel.setTextColor(Color.RED)
                return
            }
            val color = Color.rgb(channels[0]!!, channels[1]!!, channels[2]!!)
            val hex = String.format("#%02X%02X%02X", channels[0], channels[1], channels[2])
            syncing = true
            hexInput.setText(hex)
            hexInput.setSelection(hexInput.text.length)
            syncing = false
            setPreview(color, hex)
        }

        hexInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!syncing) refreshFromHex()
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        listOf(redInput, greenInput, blueInput).forEach { edit ->
            edit.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (!syncing) refreshFromRgb()
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        refreshFromHex()

        AlertDialog.Builder(context)
            .setTitle(preference.title)
            .setView(content)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val channels = listOf(redInput, greenInput, blueInput).map {
                    it.text.toString().toIntOrNull()
                }
                val rgbValid = channels.all { it != null && it in 0..255 }
                val hexColor = parsedHex()
                if (rgbValid && hexColor != null) {
                    val normalized = String.format(
                        "#%02X%02X%02X", channels[0], channels[1], channels[2]
                    )
                    preference.text = normalized
                    updateColorPreference(preference, normalized)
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
