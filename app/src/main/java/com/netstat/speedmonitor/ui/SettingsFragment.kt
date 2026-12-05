package com.netstat.speedmonitor.ui

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import com.netstat.speedmonitor.BuildConfig
import com.netstat.speedmonitor.R
import kotlin.math.abs
import kotlin.math.roundToInt

class SettingsFragment : PreferenceFragmentCompat() {
    private val colors = listOf(
        ColorSetting("floating_background_hsl", "Background color", "#202124"),
        ColorSetting("floating_border_hsl", "Border color", "#FFFFFF"),
        ColorSetting("floating_download_text_hsl", "Download text color", "#00FFFF"),
        ColorSetting("floating_upload_text_hsl", "Upload text color", "#00FF00"),
        ColorSetting("floating_download_arrow_hsl", "Download arrow color", "#00FFFF"),
        ColorSetting("floating_upload_arrow_hsl", "Upload arrow color", "#00FF00"),
        ColorSetting("wifi_download_text_hsl", "Wi-Fi download text color", "#00FFFF"),
        ColorSetting("wifi_upload_text_hsl", "Wi-Fi upload text color", "#00FF00"),
        ColorSetting("wifi_download_arrow_hsl", "Wi-Fi download arrow color", "#00FFFF"),
        ColorSetting("wifi_upload_arrow_hsl", "Wi-Fi upload arrow color", "#00FF00"),
        ColorSetting("mobile_download_text_hsl", "Mobile data download text color", "#00FFFF"),
        ColorSetting("mobile_upload_text_hsl", "Mobile data upload text color", "#00FF00"),
        ColorSetting("mobile_download_arrow_hsl", "Mobile data download arrow color", "#00FFFF"),
        ColorSetting("mobile_upload_arrow_hsl", "Mobile data upload arrow color", "#00FF00")
    )

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.preferences, rootKey)
        val prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())

        val backupLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) exportSettings(uri)
        }
        val restoreLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) importSettings(uri)
        }
        findPreference<Preference>("backup_settings")?.setOnPreferenceClickListener {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            backupLauncher.launch("Nmsm-settings-$stamp.json")
            true
        }
        findPreference<Preference>("restore_settings")?.setOnPreferenceClickListener {
            restoreLauncher.launch(arrayOf("application/json", "text/json", "*/*"))
            true
        }

        findPreference<ListPreference>("theme_mode")?.apply {
            summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()
            setOnPreferenceChangeListener { _, value ->
                AppCompatDelegate.setDefaultNightMode(when (value as String) {
                    "light" -> AppCompatDelegate.MODE_NIGHT_NO
                    "dark" -> AppCompatDelegate.MODE_NIGHT_YES
                    else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                })
                true
            }
        }

        listOf("speed_base", "speed_measure", "arrow_style")
            .forEach { key ->
                findPreference<ListPreference>(key)?.summaryProvider =
                    ListPreference.SimpleSummaryProvider.getInstance()
            }

        findPreference<EditTextPreference>("speed_min_bytes_per_second")?.apply {
            summary = "${prefs.getString("speed_min_bytes_per_second", "0") ?: "0"} B/s"
            setOnPreferenceChangeListener { preference, value ->
                val entered = (value as? String)?.trim() ?: return@setOnPreferenceChangeListener false
                val bytesPerSecond = entered.toLongOrNull()?.takeIf { it >= 0L }
                    ?: return@setOnPreferenceChangeListener false
                preference.summary = "$bytesPerSecond B/s"
                true
            }
        }

        colors.forEach { setting ->
            findPreference<Preference>(setting.key)?.let { preference ->
                val selected = prefs.getString(setting.key, setting.defaultColor) ?: setting.defaultColor
                updateColorPreference(preference, selected)
                preference.setOnPreferenceClickListener {
                    showHslPicker(preference, setting, selected)
                    true
                }
            }
        }

        val positionPairs = listOf(
            "floating_download_x_manual" to "floating_download_x",
            "floating_download_y_manual" to "floating_download_y",
            "floating_upload_x_manual" to "floating_upload_x",
            "floating_upload_y_manual" to "floating_upload_y"
        )
        positionPairs.forEach { (textKey, positionKey) ->
            findPreference<EditTextPreference>(textKey)?.setOnPreferenceChangeListener { _, value ->
                val position = (value as? String)?.toIntOrNull() ?: return@setOnPreferenceChangeListener false
                prefs.edit().putInt(positionKey, position).apply()
                true
            }
        }

        findPreference<Preference>("floating_overlay_enabled")?.setOnPreferenceChangeListener { _, value ->
            if (value == true && !android.provider.Settings.canDrawOverlays(requireContext())) {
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


    private fun exportSettings(uri: Uri) {
        try {
            val all = PreferenceManager.getDefaultSharedPreferences(requireContext()).all
            val values = JSONObject()
            all.forEach { (key, value) ->
                val item = JSONObject()
                when (value) {
                    is String -> { item.put("type", "string"); item.put("value", value) }
                    is Boolean -> { item.put("type", "boolean"); item.put("value", value) }
                    is Int -> { item.put("type", "int"); item.put("value", value) }
                    is Long -> { item.put("type", "long"); item.put("value", value) }
                    is Float -> { item.put("type", "float"); item.put("value", value.toDouble()) }
                    is Set<*> -> {
                        item.put("type", "string_set")
                        item.put("value", JSONArray(value.filterIsInstance<String>()))
                    }
                }
                if (item.has("type")) values.put(key, item)
            }
            val backup = JSONObject().put("format", "nmsm-settings").put("version", 1).put("preferences", values)
            requireContext().contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                it.write(backup.toString(2))
            } ?: error("Unable to open destination")
            Toast.makeText(requireContext(), R.string.settings_backup_success, Toast.LENGTH_LONG).show()
        } catch (error: Exception) {
            Toast.makeText(requireContext(), getString(R.string.settings_backup_failed, error.localizedMessage ?: ""), Toast.LENGTH_LONG).show()
        }
    }

    private fun importSettings(uri: Uri) {
        try {
            val raw = requireContext().contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Unable to open file")
            val backup = JSONObject(raw)
            require(backup.optString("format") == "nmsm-settings" && backup.optInt("version") == 1) {
                "Unsupported backup file"
            }
            val values = backup.getJSONObject("preferences")
            val editor = PreferenceManager.getDefaultSharedPreferences(requireContext()).edit().clear()
            val keys = values.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val item = values.getJSONObject(key)
                when (item.getString("type")) {
                    "string" -> editor.putString(key, item.getString("value"))
                    "boolean" -> editor.putBoolean(key, item.getBoolean("value"))
                    "int" -> editor.putInt(key, item.getInt("value"))
                    "long" -> editor.putLong(key, item.getLong("value"))
                    "float" -> editor.putFloat(key, item.getDouble("value").toFloat())
                    "string_set" -> {
                        val array = item.getJSONArray("value")
                        val set = (0 until array.length()).map { array.getString(it) }.toSet()
                        editor.putStringSet(key, set)
                    }
                    else -> error("Unknown preference type")
                }
            }
            check(editor.commit()) { "Could not save settings" }
            Toast.makeText(requireContext(), R.string.settings_restore_success, Toast.LENGTH_LONG).show()
        } catch (error: Exception) {
            Toast.makeText(requireContext(), getString(R.string.settings_restore_failed, error.localizedMessage ?: ""), Toast.LENGTH_LONG).show()
        }
    }

    private fun showHslPicker(preference: Preference, setting: ColorSetting, initial: String) {
        val context = requireContext()
        val initialColor = try { Color.parseColor(initial) } catch (_: IllegalArgumentException) {
            Color.parseColor(setting.defaultColor)
        }
        val hsl = rgbToHsl(Color.red(initialColor), Color.green(initialColor), Color.blue(initialColor))
        var hue = hsl[0]
        var saturation = hsl[1]
        var lightness = hsl[2]

        val preview = View(context)
        val readout = TextView(context).apply { textSize = 14f }
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(8))
            addView(preview, LinearLayout.LayoutParams(-1, dp(52)))
            addView(readout, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        }
        val bars = listOf(
            SeekBar(context).apply { max = 360; progress = hue.roundToInt() },
            SeekBar(context).apply { max = 100; progress = (saturation * 100).roundToInt() },
            SeekBar(context).apply { max = 100; progress = (lightness * 100).roundToInt() }
        )
        val labels = listOf("Hue", "Saturation", "Lightness")
        fun render() {
            val color = hslToColor(hue, saturation, lightness)
            preview.background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(color)
                setStroke(dp(1), Color.GRAY)
            }
            readout.text = "H: ${hue.roundToInt()}°    S: ${(saturation * 100).roundToInt()}%    L: ${(lightness * 100).roundToInt()}%"
        }
        bars.forEachIndexed { index, bar ->
            layout.addView(TextView(context).apply {
                text = labels[index]
                textSize = 13f
                setPadding(0, dp(10), 0, 0)
            })
            layout.addView(bar, LinearLayout.LayoutParams(-1, -2))
            bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    when (index) {
                        0 -> hue = progress.toFloat()
                        1 -> saturation = progress / 100f
                        else -> lightness = progress / 100f
                    }
                    render()
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
                override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
            })
        }
        render()
        AlertDialog.Builder(context)
            .setTitle(setting.title)
            .setView(layout)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val value = String.format("#%06X", 0xFFFFFF and hslToColor(hue, saturation, lightness))
                prefs().edit().putString(setting.key, value).apply()
                updateColorPreference(preference, value)
            }
            .show()
    }

    private fun updateColorPreference(preference: Preference, value: String) {
        val color = try { Color.parseColor(value) } catch (_: IllegalArgumentException) { Color.WHITE }
        val hsl = rgbToHsl(Color.red(color), Color.green(color), Color.blue(color))
        preference.summary = "H ${hsl[0].roundToInt()}°  •  S ${(hsl[1] * 100).roundToInt()}%  •  L ${(hsl[2] * 100).roundToInt()}%"
        preference.icon = GradientDrawable().apply {
            cornerRadius = dp(5).toFloat()
            setColor(color)
            setStroke(dp(1), Color.GRAY)
            setSize(dp(32), dp(32))
        }
    }

    private fun prefs() = PreferenceManager.getDefaultSharedPreferences(requireContext())

    private fun rgbToHsl(red: Int, green: Int, blue: Int): FloatArray {
        val r = red / 255f
        val g = green / 255f
        val b = blue / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        val lightness = (max + min) / 2f
        var hue = 0f
        val saturation = if (delta == 0f) 0f else delta / (1f - abs(2f * lightness - 1f))
        if (delta != 0f) {
            hue = when (max) {
                r -> 60f * (((g - b) / delta) % 6f)
                g -> 60f * ((b - r) / delta + 2f)
                else -> 60f * ((r - g) / delta + 4f)
            }
            if (hue < 0f) hue += 360f
        }
        return floatArrayOf(hue, saturation.coerceIn(0f, 1f), lightness.coerceIn(0f, 1f))
    }

    private fun hslToColor(hue: Float, saturation: Float, lightness: Float): Int {
        val chroma = (1f - abs(2f * lightness - 1f)) * saturation
        val x = chroma * (1f - abs((hue / 60f) % 2f - 1f))
        val m = lightness - chroma / 2f
        val (r, g, b) = when {
            hue < 60f -> Triple(chroma, x, 0f)
            hue < 120f -> Triple(x, chroma, 0f)
            hue < 180f -> Triple(0f, chroma, x)
            hue < 240f -> Triple(0f, x, chroma)
            hue < 300f -> Triple(x, 0f, chroma)
            else -> Triple(chroma, 0f, x)
        }
        return Color.rgb(
            ((r + m) * 255f).roundToInt().coerceIn(0, 255),
            ((g + m) * 255f).roundToInt().coerceIn(0, 255),
            ((b + m) * 255f).roundToInt().coerceIn(0, 255)
        )
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    private data class ColorSetting(val key: String, val title: String, val defaultColor: String)
}
