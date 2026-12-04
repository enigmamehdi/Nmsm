package com.netstat.speedmonitor.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.preference.PreferenceManager
import com.netstat.speedmonitor.utils.SpeedFormatter
import kotlin.math.max

/** Draggable, density-independent network speed overlay. */
class FloatingSpeedOverlay(private val context: Context) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var label: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var download = 0.0
    private var upload = 0.0

    fun update(downloadSpeed: Double, uploadSpeed: Double) {
        download = downloadSpeed
        upload = uploadSpeed
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        if (!prefs.getBoolean("floating_overlay_enabled", false) || !Settings.canDrawOverlays(context)) {
            remove()
            return
        }
        if (label == null) attach()
        render()
    }

    private fun attach() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val view = TextView(context).apply {
            setPadding(dp(12), dp(8), dp(12), dp(8))
            textSize = prefs.getInt("floating_font_size", 22).toFloat()
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            background = createBackground(prefs)
            elevation = dp(8).toFloat()
            contentDescription = "Network speed. Drag to move."
            setOnTouchListener(DragListener())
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
            x = readPosition(prefs, "floating_x_manual", "floating_x", dp(16)).coerceAtLeast(0)
            y = readPosition(prefs, "floating_y_manual", "floating_y", dp(120)).coerceAtLeast(-statusBarHeight())
        }
        try {
            windowManager.addView(view, lp)
            label = view
            params = lp
        } catch (_: Exception) {
            label = null
            params = null
        }
    }

    private fun render() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val view = label ?: return
        val unit = prefs.getString("speed_unit", "auto") ?: "auto"
        val hideBelowOneKb = prefs.getBoolean("floating_hide_below_1kb", false)
        val showDown = prefs.getBoolean("show_download", true) && (!hideBelowOneKb || download >= 1000.0)
        val showUp = prefs.getBoolean("show_upload", true) && (!hideBelowOneKb || upload >= 1000.0)
        val showUnit = prefs.getBoolean("floating_show_unit", true)
        val down = SpeedFormatter.format(download, unit).let { if (showUnit) it else it.replace(Regex("\\s*[KMGT]?B/s$|\\s*[KMGT]?bps$", RegexOption.IGNORE_CASE), "") }
        val up = SpeedFormatter.format(upload, unit).let { if (showUnit) it else it.replace(Regex("\\s*[KMGT]?B/s$|\\s*[KMGT]?bps$", RegexOption.IGNORE_CASE), "") }
        val arrowStyle = prefs.getString("arrow_style", "arrows") ?: "arrows"
        val downMarker = when (arrowStyle) {
            "triangles" -> "▼"
            "letters" -> "D"
            "none" -> ""
            else -> "↓"
        }
        val upMarker = when (arrowStyle) {
            "triangles" -> "▲"
            "letters" -> "U"
            "none" -> ""
            else -> "↑"
        }
        val styledText = SpannableStringBuilder()
        val layout = prefs.getString("floating_layout", "vertical") ?: "vertical"
        val horizontalSpacing = prefs.getInt("floating_horizontal_spacing", 4).coerceIn(0, 200)
        val separator = if (layout == "horizontal") "\u00A0".repeat(horizontalSpacing) else "\n"
        val swapOrder = prefs.getBoolean("floating_swap_upload_download", false)
        val first = if (swapOrder) Triple(showUp, upMarker, up to resolveColor(prefs.getString("floating_upload_color", "green") ?: "green"))
                    else Triple(showDown, downMarker, down to resolveColor(prefs.getString("floating_download_color", "cyan") ?: "cyan"))
        val second = if (swapOrder) Triple(showDown, downMarker, down to resolveColor(prefs.getString("floating_download_color", "cyan") ?: "cyan"))
                     else Triple(showUp, upMarker, up to resolveColor(prefs.getString("floating_upload_color", "green") ?: "green"))
        var hasFirst = false
        if (first.first) {
            appendColoredValue(styledText, first.second, first.third.first, first.third.second, "")
            hasFirst = true
        }
        if (second.first) {
            appendColoredValue(styledText, second.second, second.third.first, second.third.second,
                if (hasFirst) separator else "")
        }
        view.text = styledText
        view.textSize = prefs.getInt("floating_font_size", 22).coerceIn(1, 48).toFloat()
        view.setTextColor(Color.WHITE)
        view.background = createBackground(prefs)
        view.visibility = if (showDown || showUp) View.VISIBLE else View.GONE
        params?.let { lp ->
            lp.x = readPosition(prefs, "floating_x_manual", "floating_x", lp.x).coerceAtLeast(0)
            lp.y = readPosition(prefs, "floating_y_manual", "floating_y", lp.y).coerceAtLeast(-statusBarHeight())
            try { windowManager.updateViewLayout(view, lp) } catch (_: Exception) {}
        }
    }

    fun remove() {
        val view = label ?: return
        try { windowManager.removeView(view) } catch (_: Exception) {}
        label = null
        params = null
    }

    private inner class DragListener : View.OnTouchListener {
        private var downX = 0
        private var downY = 0
        private var touchX = 0f
        private var touchY = 0f
        override fun onTouch(v: View, event: MotionEvent): Boolean {
            val lp = params ?: return false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = lp.x
                    downY = lp.y
                    touchX = event.rawX
                    touchY = event.rawY
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = max(0, downX + (event.rawX - touchX).toInt())
                    lp.y = max(-statusBarHeight(), downY + (event.rawY - touchY).toInt())
                    PreferenceManager.getDefaultSharedPreferences(context).edit()
                        .putInt("floating_x", lp.x).putInt("floating_y", lp.y)
                        .putString("floating_x_manual", lp.x.toString())
                        .putString("floating_y_manual", lp.y.toString()).apply()
                    try { windowManager.updateViewLayout(v, lp) } catch (_: Exception) {}
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    PreferenceManager.getDefaultSharedPreferences(context).edit()
                        .putInt("floating_x", lp.x).putInt("floating_y", lp.y)
                        .putString("floating_x_manual", lp.x.toString())
                        .putString("floating_y_manual", lp.y.toString()).apply()
                    return true
                }
            }
            return false
        }
    }

    private fun appendColoredValue(
        target: SpannableStringBuilder,
        marker: String,
        value: String,
        color: Int,
        separator: String
    ) {
        target.append(separator)
        val valueStart = target.length
        if (marker.isNotEmpty()) target.append("$marker  ")
        target.append(value)
        target.setSpan(ForegroundColorSpan(color), valueStart, target.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun createBackground(prefs: android.content.SharedPreferences): GradientDrawable {
        val colorName = prefs.getString("floating_background_color", "dark") ?: "dark"
        val opacity = prefs.getInt("floating_background_opacity", 80).coerceIn(0, 100)
        val base = resolveColor(colorName)
        val fill = Color.argb((opacity * 255 / 100), Color.red(base), Color.green(base), Color.blue(base))
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(12).toFloat()
            if (prefs.getBoolean("floating_border_enabled", false)) {
                setStroke(dp(1), resolveColor(prefs.getString("floating_border_color", "white") ?: "white"))
            } else {
                setStroke(0, Color.TRANSPARENT)
            }
        }
    }

    private fun readPosition(prefs: android.content.SharedPreferences, manualKey: String, legacyKey: String, fallback: Int): Int {
        val manual = prefs.getString(manualKey, null)?.toIntOrNull()
        return manual ?: prefs.getInt(legacyKey, fallback)
    }

    private fun statusBarHeight(): Int {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id != 0) context.resources.getDimensionPixelSize(id) else dp(24)
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    private fun resolveColor(name: String): Int = when (name) {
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
}
