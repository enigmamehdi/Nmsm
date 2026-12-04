package com.netstat.speedmonitor.ui

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.netstat.speedmonitor.BuildConfig
import com.netstat.speedmonitor.R
import kotlin.math.max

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
        val startColor = try {
            Color.parseColor(if (initial.startsWith("#")) initial else "#$initial")
        } catch (_: IllegalArgumentException) {
            Color.CYAN
        }

        val hexInput = EditText(context).apply {
            setSingleLine(true)
            hint = "#RRGGBB"
            setText(String.format("#%06X", 0xFFFFFF and startColor))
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

        val redInput = channelInput(Color.red(startColor))
        val greenInput = channelInput(Color.green(startColor))
        val blueInput = channelInput(Color.blue(startColor))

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

        var currentColor = startColor
        var syncing = false

        fun parsedHex(): Int? {
            val raw = hexInput.text.toString().trim().let {
                if (it.startsWith("#")) it else "#$it"
            }
            return try { Color.parseColor(raw) } catch (_: IllegalArgumentException) { null }
        }

        fun validRgb(): Int? {
            val values = listOf(redInput, greenInput, blueInput).map {
                it.text.toString().toIntOrNull()
            }
            if (values.any { it == null || it !in 0..255 }) return null
            return Color.rgb(values[0]!!, values[1]!!, values[2]!!)
        }

        fun renderPreview(color: Int) {
            currentColor = color
            swatch.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(6).toFloat()
                setColor(color)
                setStroke(dp(1), Color.GRAY)
            }
            previewLabel.text = String.format("#%06X", 0xFFFFFF and color)
            previewLabel.setTextColor(color)
        }

        fun syncFields(color: Int, updateHex: Boolean, updateRgb: Boolean) {
            syncing = true
            val hex = String.format("#%06X", 0xFFFFFF and color)
            if (updateHex) {
                hexInput.setText(hex)
                hexInput.setSelection(hexInput.text.length)
            }
            if (updateRgb) {
                redInput.setText(Color.red(color).toString())
                greenInput.setText(Color.green(color).toString())
                blueInput.setText(Color.blue(color).toString())
            }
            syncing = false
            renderPreview(color)
        }

        val picker = HsvColorPickerView(context, startColor) { color ->
            syncFields(color, updateHex = true, updateRgb = true)
        }

        val moreContent = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            addView(TextView(context).apply { text = "HEX" })
            addView(hexInput, LinearLayout.LayoutParams(-1, -2))
            addView(TextView(context).apply {
                text = "RGB (0-255)"
                setPadding(0, dp(8), 0, dp(2))
            })
            addView(rgbRow, LinearLayout.LayoutParams(-1, -2))
        }

        val moreToggle = TextView(context).apply {
            text = "More  ⌄"
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, dp(8))
            setOnClickListener {
                val expanded = moreContent.visibility != View.VISIBLE
                moreContent.visibility = if (expanded) View.VISIBLE else View.GONE
                text = if (expanded) "Less  ⌃" else "More  ⌄"
            }
        }

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
            addView(picker, LinearLayout.LayoutParams(-1, dp(250)))
            addView(preview, LinearLayout.LayoutParams(-1, -2))
            addView(moreToggle, LinearLayout.LayoutParams(-1, -2))
            addView(moreContent, LinearLayout.LayoutParams(-1, -2))
        }
        val scrollContent = ScrollView(context).apply {
            isFillViewport = true
            addView(content, ViewGroup.LayoutParams(-1, -2))
        }

        var lastEditedSource = "picker"

        hexInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (syncing) return
                lastEditedSource = "hex"
                val color = parsedHex() ?: return
                picker.setColor(color)
                syncFields(color, updateHex = false, updateRgb = true)
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
        listOf(redInput, greenInput, blueInput).forEach { edit ->
            edit.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (syncing) return
                    lastEditedSource = "rgb"
                    val color = validRgb() ?: return
                    picker.setColor(color)
                    syncFields(color, updateHex = true, updateRgb = false)
                }
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }

        val dialog = AlertDialog.Builder(context)
            .setTitle(preference.title)
            .setView(scrollContent)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val selectedColor = when (lastEditedSource) {
                    "hex" -> parsedHex()
                    "rgb" -> validRgb()
                    else -> currentColor
                }
                if (selectedColor == null) {
                    if (lastEditedSource == "hex") {
                        hexInput.error = getString(R.string.pref_invalid_color)
                    } else {
                        listOf(redInput, greenInput, blueInput).forEach { input ->
                            val channel = input.text.toString().toIntOrNull()
                            if (channel == null || channel !in 0..255) {
                                input.error = getString(R.string.pref_invalid_rgb)
                            }
                        }
                    }
                    return@setOnClickListener
                }

                val normalized = String.format("#%06X", 0xFFFFFF and selectedColor)
                preference.text = normalized
                updateColorPreference(preference, normalized)
                dialog.dismiss()
            }
        }
        dialog.show()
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

private class HsvColorPickerView(
    context: android.content.Context,
    initialColor: Int,
    private val onColorChanged: (Int) -> Unit
) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val square = RectF()
    private val hueBar = RectF()
    private var hue = 0f
    private var saturation = 1f
    private var value = 1f
    private var draggingHue = false
    private var draggingPicker = false
    private val density = resources.displayMetrics.density

    init {
        setColor(initialColor)
        isFocusable = true
        contentDescription = "Color spectrum picker. Drag inside the square to select saturation and brightness, or drag the vertical rainbow bar to change hue."
    }

    fun setColor(color: Int) {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hue = hsv[0]
        saturation = hsv[1]
        value = hsv[2]
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = 2f * density
        val barWidth = 28f * density
        val gap = 12f * density
        val top = paddingTop.toFloat() + pad
        val bottom = height.toFloat() - paddingBottom - pad
        val left = paddingLeft.toFloat() + pad
        val right = width.toFloat() - paddingRight - pad
        val squareRight = right - barWidth - gap
        square.set(left, top, squareRight, bottom)
        hueBar.set(squareRight + gap, top, right, bottom)

        paint.shader = null
        paint.color = Color.HSVToColor(floatArrayOf(hue, 1f, 1f))
        canvas.drawRoundRect(square, 5f * density, 5f * density, paint)

        paint.shader = LinearGradient(
            square.left, 0f, square.right, 0f,
            Color.WHITE, Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(square, 5f * density, 5f * density, paint)

        paint.shader = LinearGradient(
            0f, square.top, 0f, square.bottom,
            Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(square, 5f * density, 5f * density, paint)
        paint.shader = null

        paint.shader = LinearGradient(
            0f, hueBar.top, 0f, hueBar.bottom,
            intArrayOf(Color.RED, Color.MAGENTA, Color.BLUE, Color.CYAN, Color.GREEN, Color.YELLOW, Color.RED),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(hueBar, 5f * density, 5f * density, paint)
        paint.shader = null

        val markerX = square.left + saturation * square.width()
        val markerY = square.top + (1f - value) * square.height()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * density
        paint.color = Color.WHITE
        canvas.drawCircle(markerX, markerY, 7f * density, paint)
        paint.strokeWidth = density
        paint.color = Color.BLACK
        canvas.drawCircle(markerX, markerY, 9f * density, paint)
        paint.style = Paint.Style.FILL

        val hueY = hueBar.top + (hue / 360f) * hueBar.height()
        paint.color = Color.WHITE
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f * density
        canvas.drawRoundRect(
            RectF(hueBar.left - density, hueY - 4f * density, hueBar.right + density, hueY + 4f * density),
            4f * density, 4f * density, paint
        )
        paint.style = Paint.Style.FILL
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                draggingHue = hueBar.contains(x, y)
                draggingPicker = square.contains(x, y)
                if (!draggingHue && !draggingPicker) return false
                updateSelection(x, y)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!draggingHue && !draggingPicker) return false
                updateSelection(x, y)
                return true
            }
            MotionEvent.ACTION_UP -> {
                val wasDragging = draggingHue || draggingPicker
                draggingHue = false
                draggingPicker = false
                if (wasDragging) performClick()
                return wasDragging
            }
            MotionEvent.ACTION_CANCEL -> {
                draggingHue = false
                draggingPicker = false
                return true
            }
        }
        return true
    }

    private fun updateSelection(x: Float, y: Float) {
        if (draggingHue) {
            hue = (((y - hueBar.top) / max(1f, hueBar.height())) * 360f).coerceIn(0f, 360f)
        } else if (draggingPicker) {
            saturation = ((x - square.left) / max(1f, square.width())).coerceIn(0f, 1f)
            value = (1f - (y - square.top) / max(1f, square.height())).coerceIn(0f, 1f)
        }
        invalidate()
        onColorChanged(Color.HSVToColor(floatArrayOf(hue, saturation, value)))
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
