package com.netstat.speedmonitor.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import androidx.preference.PreferenceManager
import com.netstat.speedmonitor.utils.SpeedFormatter
import kotlin.math.max

/** Independently draggable download and upload speed overlays. */
class FloatingSpeedOverlay(private val context: Context) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var downView: TextView? = null
    private var upView: TextView? = null
    private var downLp: WindowManager.LayoutParams? = null
    private var upLp: WindowManager.LayoutParams? = null
    private var downSpeed = 0.0
    private var upSpeed = 0.0

    fun update(downloadSpeed: Double, uploadSpeed: Double) {
        downSpeed = downloadSpeed
        upSpeed = uploadSpeed
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        if (!prefs.getBoolean("floating_overlay_enabled", false) || !Settings.canDrawOverlays(context)) {
            remove()
            return
        }
        if (downView == null) attach(true)
        if (upView == null) attach(false)
        render()
    }

    private fun attach(isDown: Boolean) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val xKey = if (isDown) "floating_download_x" else "floating_upload_x"
        val yKey = if (isDown) "floating_download_y" else "floating_upload_y"
        val legacyX = prefs.getString("floating_x_manual", null)?.toIntOrNull() ?: prefs.getInt("floating_x", dp(16))
        val legacyY = prefs.getString("floating_y_manual", null)?.toIntOrNull() ?: prefs.getInt("floating_y", dp(120))
        val view = TextView(context).apply {
            setPadding(dp(8), dp(6), dp(8), dp(6))
            textSize = prefs.getInt("floating_font_size", 13).coerceIn(1, 48).toFloat()
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            background = background(prefs)
            elevation = dp(8).toFloat()
            contentDescription = if (isDown) "Download speed. Drag to move." else "Upload speed. Drag to move."
            setOnTouchListener(DragListener(isDown))
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt(xKey, legacyX).coerceAtLeast(0)
            y = prefs.getInt(yKey, legacyY).coerceAtLeast(-statusBarHeight())
        }
        try {
            wm.addView(view, lp)
            if (isDown) { downView = view; downLp = lp } else { upView = view; upLp = lp }
        } catch (_: Exception) { }
    }

    private fun render() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val unit = prefs.getString("speed_unit", "auto") ?: "auto"
        val hideLow = prefs.getBoolean("floating_hide_below_1kb", false)
        val showDown = prefs.getBoolean("show_download", true) && (!hideLow || downSpeed >= 1000.0)
        val showUp = prefs.getBoolean("show_upload", true) && (!hideLow || upSpeed >= 1000.0)
        val arrow = prefs.getString("arrow_style", "triangles") ?: "triangles"
        val downMark = when (arrow) {
            "triangles" -> "▼"; "letters" -> "D"; "none" -> ""
            "custom" -> prefs.getString("floating_custom_download_arrow", "↓") ?: "↓"
            else -> "↓"
        }
        val upMark = when (arrow) {
            "triangles" -> "▲"; "letters" -> "U"; "none" -> ""
            "custom" -> prefs.getString("floating_custom_upload_arrow", "↑") ?: "↑"
            else -> "↑"
        }
        val showUnit = prefs.getBoolean("floating_show_unit", true)
        fun formatted(speed: Double): String {
            val base = (prefs.getString("speed_base", "1024") ?: "1024").toIntOrNull() ?: 1024
            val value = SpeedFormatter.format(speed, unit, base)
            return if (showUnit) value else value.replace(Regex("\\s*[KMGT]?B/s$|\\s*[KMGT]?bps$", RegexOption.IGNORE_CASE), "")
        }
        downView?.apply {
            text = composeLabel(downMark, formatted(downSpeed), speedColor(prefs, true), arrowColor(prefs, true))
            setTextColor(speedColor(prefs, true))
            textSize = prefs.getInt("floating_font_size", 13).coerceIn(1, 48).toFloat()
            background = this@FloatingSpeedOverlay.background(prefs)
            visibility = if (showDown) View.VISIBLE else View.GONE
        }
        upView?.apply {
            text = composeLabel(upMark, formatted(upSpeed), speedColor(prefs, false), arrowColor(prefs, false))
            setTextColor(speedColor(prefs, false))
            textSize = prefs.getInt("floating_font_size", 13).coerceIn(1, 48).toFloat()
            background = this@FloatingSpeedOverlay.background(prefs)
            visibility = if (showUp) View.VISIBLE else View.GONE
        }
        // Apply spacing and the selected initial layout until the user moves either label.
        val baseX = prefs.getString("floating_x_manual", null)?.toIntOrNull() ?: prefs.getInt("floating_x", dp(16))
        val baseY = prefs.getString("floating_y_manual", null)?.toIntOrNull() ?: prefs.getInt("floating_y", dp(120))
        val horizontal = prefs.getString("floating_layout", "horizontal") == "horizontal"
        val spacing = prefs.getInt("floating_horizontal_spacing", 40).coerceIn(40, 200)
        downView?.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val width = downView?.measuredWidth ?: dp(100)
        val height = downView?.measuredHeight ?: dp(40)
        downLp?.let { lp ->
            if (!prefs.contains("floating_download_x")) lp.x = baseX.coerceAtLeast(0)
            if (!prefs.contains("floating_download_y")) lp.y = baseY.coerceAtLeast(-statusBarHeight())
            try { wm.updateViewLayout(downView, lp) } catch (_: Exception) {}
        }
        upLp?.let { lp ->
            if (!prefs.contains("floating_upload_x")) lp.x = if (horizontal) baseX + width + dp(spacing) else baseX
            if (!prefs.contains("floating_upload_y")) lp.y = if (horizontal) baseY else baseY + height + dp(4)
            try { wm.updateViewLayout(upView, lp) } catch (_: Exception) {}
        }
    }

    private inner class DragListener(private val isDown: Boolean) : View.OnTouchListener {
        private var startX = 0
        private var startY = 0
        private var rawX = 0f
        private var rawY = 0f
        override fun onTouch(v: View, event: MotionEvent): Boolean {
            val lp = if (isDown) downLp else upLp
            lp ?: return false
            val xKey = if (isDown) "floating_download_x" else "floating_upload_x"
            val yKey = if (isDown) "floating_download_y" else "floating_upload_y"
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x; startY = lp.y; rawX = event.rawX; rawY = event.rawY
                    return true
                }
                MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                    lp.x = max(0, startX + (event.rawX - rawX).toInt())
                    lp.y = max(-statusBarHeight(), startY + (event.rawY - rawY).toInt())
                    PreferenceManager.getDefaultSharedPreferences(context).edit()
                        .putInt(xKey, lp.x).putInt(yKey, lp.y).apply()
                    try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
                    return true
                }
            }
            return false
        }
    }


    private fun composeLabel(marker: String, speed: String, speedColor: Int, markerColor: Int): CharSequence {
        if (marker.isEmpty()) return speed
        val value = "$marker  $speed"
        return SpannableString(value).apply {
            setSpan(ForegroundColorSpan(markerColor), 0, marker.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(speedColor), marker.length + 2, value.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun arrowColor(prefs: android.content.SharedPreferences, isDown: Boolean): Int {
        val key = if (isDown) "floating_download_arrow_color" else "floating_upload_arrow_color"
        val customKey = if (isDown) "floating_download_arrow_custom_color" else "floating_upload_arrow_custom_color"
        val selected = prefs.getString(key, "match") ?: "match"
        if (selected == "match") return speedColor(prefs, isDown)
        val raw = if (selected == "custom") prefs.getString(customKey, if (isDown) "#00FFFF" else "#00FF00") ?: "#FFFFFF" else selected
        return parseColor(raw)
    }

    private fun speedColor(prefs: android.content.SharedPreferences, isDown: Boolean): Int {
        val key = if (isDown) "floating_download_color" else "floating_upload_color"
        val customKey = if (isDown) "floating_download_custom_color" else "floating_upload_custom_color"
        val default = if (isDown) "cyan" else "green"
        val selected = prefs.getString(key, default) ?: default
        val raw = if (selected == "custom") prefs.getString(customKey, if (isDown) "#00FFFF" else "#00FF00") ?: "#FFFFFF" else selected
        return parseColor(raw)
    }

    private fun background(prefs: android.content.SharedPreferences): GradientDrawable {
        val opacity = prefs.getInt("floating_background_opacity", 50).coerceIn(0, 100)
        val base = parseColor(prefs.getString("floating_background_color", "dark") ?: "dark")
        val fill = Color.argb(opacity * 255 / 100, Color.red(base), Color.green(base), Color.blue(base))
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(12).toFloat()
            if (prefs.getBoolean("floating_border_enabled", false)) {
                setStroke(dp(1), parseColor(prefs.getString("floating_border_color", "white") ?: "white"))
            } else setStroke(0, Color.TRANSPARENT)
        }
    }

    private fun parseColor(value: String): Int = try {
        if (value.startsWith("#")) Color.parseColor(value) else when (value.lowercase()) {
            "black" -> Color.BLACK
            "green" -> Color.GREEN
            "cyan" -> Color.CYAN
            "yellow" -> Color.YELLOW
            "red" -> Color.RED
            "orange" -> Color.rgb(255, 165, 0)
            "purple" -> Color.rgb(180, 120, 255)
            "gray" -> Color.GRAY
            "dark" -> Color.rgb(32, 33, 36)
            "blue" -> Color.BLUE
            else -> Color.WHITE
        }
    } catch (_: IllegalArgumentException) { Color.WHITE }

    fun remove() {
        downView?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        upView?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        downView = null; upView = null; downLp = null; upLp = null
    }

    private fun statusBarHeight(): Int {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id != 0) context.resources.getDimensionPixelSize(id) else dp(24)
    }
    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()
}