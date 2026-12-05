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
    private var downVisible = true
    private var upVisible = true
    private var currentNetworkIsWifi: Boolean? = null
    private var lastDownSignature: String? = null
    private var lastUpSignature: String? = null
    private var lastBackgroundSignature: Int? = null
    private var lastDownX: Int? = null
    private var lastDownY: Int? = null
    private var lastUpX: Int? = null
    private var lastUpY: Int? = null

    fun update(downloadSpeed: Double, uploadSpeed: Double, minimumBytesPerSecond: Double = 0.0, isWifi: Boolean? = null) {
        downSpeed = downloadSpeed
        upSpeed = uploadSpeed
        currentNetworkIsWifi = isWifi
        downVisible = downloadSpeed >= minimumBytesPerSecond
        upVisible = uploadSpeed >= minimumBytesPerSecond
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
        if (isDown) lastDownSignature = null else lastUpSignature = null
        lastBackgroundSignature = null
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val xKey = if (isDown) "floating_download_x" else "floating_upload_x"
        val yKey = if (isDown) "floating_download_y" else "floating_upload_y"
        val legacyX = prefs.getString("floating_x_manual", null)?.toIntOrNull() ?: prefs.getInt("floating_x", dp(16))
        val legacyY = prefs.getString("floating_y_manual", null)?.toIntOrNull() ?: prefs.getInt("floating_y", dp(120))
        val savedX = if (prefs.contains(xKey)) prefs.getInt(xKey, legacyX)
            else prefs.getString(if (isDown) "floating_download_x_manual" else "floating_upload_x_manual", null)?.toIntOrNull() ?: legacyX
        val savedY = if (prefs.contains(yKey)) prefs.getInt(yKey, legacyY)
            else prefs.getString(if (isDown) "floating_download_y_manual" else "floating_upload_y_manual", null)?.toIntOrNull() ?: legacyY
        val view = TextView(context).apply {
            val padding = prefs.getInt("floating_background_padding", 0).coerceIn(0, 24)
            setPadding(dp(padding), dp(padding), dp(padding), dp(padding))
            textSize = prefs.getInt("floating_font_size", 22).coerceIn(8, 96).toFloat()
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
            x = savedX.coerceAtLeast(0)
            y = savedY.coerceAtLeast(-statusBarHeight())
        }
        try {
            wm.addView(view, lp)
            if (isDown) { downView = view; downLp = lp } else { upView = view; upLp = lp }
        } catch (_: Exception) { }
    }

    private fun render() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val base = (prefs.getString("speed_base", "1000") ?: "1000").toIntOrNull() ?: 1000
        val measure = prefs.getString("speed_measure", "bytes") ?: "bytes"
        val showDown = prefs.getBoolean("show_download", true)
        val showUp = prefs.getBoolean("show_upload", true)
        val arrow = prefs.getString("arrow_style", "arrows") ?: "arrows"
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
            val value = SpeedFormatter.format(speed, base, measure)
            return if (showUnit) value else value.substringBefore(" ")
        }
        val fontSize = prefs.getInt("floating_font_size", 22).coerceIn(1, 48).toFloat()
        val padding = dp(prefs.getInt("floating_background_padding", 0).coerceIn(0, 24))
        val bgSignature = listOf(
            prefs.getString("floating_background_hsl", "#202124"),
            prefs.getInt("floating_background_opacity", 80),
            prefs.getBoolean("floating_border_enabled", false),
            prefs.getString("floating_border_hsl", "#FFFFFF")
        ).hashCode()
        if (lastBackgroundSignature != bgSignature) {
            val drawableDown = background(prefs)
            val drawableUp = background(prefs)
            downView?.background = drawableDown
            upView?.background = drawableUp
            lastBackgroundSignature = bgSignature
        }

        val downText = formatted(downSpeed)
        val downTextColor = speedColor(prefs, true, currentNetworkIsWifi)
        val downArrowColor = arrowColor(prefs, true, currentNetworkIsWifi)
        val downShown = showDown && downVisible
        val downSignature = listOf(downMark, downText, downTextColor, downArrowColor, fontSize, padding, downShown).hashCode().toString()
        downView?.apply {
            if (lastDownSignature != downSignature) {
                text = composeLabel(downMark, downText, downTextColor, downArrowColor)
                setTextColor(downTextColor)
                textSize = fontSize
                setPadding(padding, padding, padding, padding)
                visibility = if (downShown) View.VISIBLE else View.GONE
                lastDownSignature = downSignature
            }
        }

        val upText = formatted(upSpeed)
        val upTextColor = speedColor(prefs, false, currentNetworkIsWifi)
        val upArrowColor = arrowColor(prefs, false, currentNetworkIsWifi)
        val upShown = showUp && upVisible
        val upSignature = listOf(upMark, upText, upTextColor, upArrowColor, fontSize, padding, upShown).hashCode().toString()
        upView?.apply {
            if (lastUpSignature != upSignature) {
                text = composeLabel(upMark, upText, upTextColor, upArrowColor)
                setTextColor(upTextColor)
                textSize = fontSize
                setPadding(padding, padding, padding, padding)
                visibility = if (upShown) View.VISIBLE else View.GONE
                lastUpSignature = upSignature
            }
        }
        // Each label has independent X/Y coordinates. Horizontal layout only supplies
        // the initial upload position; the user can then position both labels freely.
        val baseX = prefs.getString("floating_x_manual", null)?.toIntOrNull() ?: prefs.getInt("floating_x", dp(16))
        val baseY = prefs.getString("floating_y_manual", null)?.toIntOrNull() ?: prefs.getInt("floating_y", dp(120))
        val horizontal = prefs.getString("floating_layout", "vertical") == "horizontal"
        // Calculate the download label bounds from its text metrics instead of
        // running a full View.measure() pass on every sampling tick.
        val downHeight = textHeight(downView, dp(40))
        val downWidth = textWidth(downView, dp(100))
        val downX = if (prefs.contains("floating_download_x")) prefs.getInt("floating_download_x", baseX)
            else prefs.getString("floating_download_x_manual", null)?.toIntOrNull() ?: baseX
        val downY = if (prefs.contains("floating_download_y")) prefs.getInt("floating_download_y", baseY)
            else prefs.getString("floating_download_y_manual", null)?.toIntOrNull() ?: baseY
        val upDefaultX = if (horizontal) downX + downWidth + dp(4) else downX
        val upDefaultY = if (horizontal) downY else downY + downHeight + dp(4)
        val upX = if (prefs.contains("floating_upload_x")) prefs.getInt("floating_upload_x", upDefaultX)
            else prefs.getString("floating_upload_x_manual", null)?.toIntOrNull() ?: upDefaultX
        val upY = if (prefs.contains("floating_upload_y")) prefs.getInt("floating_upload_y", upDefaultY)
            else prefs.getString("floating_upload_y_manual", null)?.toIntOrNull() ?: upDefaultY
        downLp?.let { lp ->
            val targetX = downX.coerceAtLeast(0)
            val targetY = downY.coerceAtLeast(-statusBarHeight())
            if (lastDownX != targetX || lastDownY != targetY) {
                lp.x = targetX
                lp.y = targetY
                try { downView?.let { wm.updateViewLayout(it, lp) } } catch (_: Exception) {}
                lastDownX = targetX
                lastDownY = targetY
            }
        }
        upLp?.let { lp ->
            val targetX = upX.coerceAtLeast(0)
            val targetY = upY.coerceAtLeast(-statusBarHeight())
            if (lastUpX != targetX || lastUpY != targetY) {
                lp.x = targetX
                lp.y = targetY
                try { upView?.let { wm.updateViewLayout(it, lp) } } catch (_: Exception) {}
                lastUpX = targetX
                lastUpY = targetY
            }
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
                        .putInt(xKey, lp.x)
                        .putInt(yKey, lp.y)
                        .apply()
                    try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
                    return true
                }
            }
            return false
        }
    }


    private fun textWidth(view: TextView?, fallback: Int): Int {
        if (view == null) return fallback
        val value = view.text ?: return fallback
        return kotlin.math.ceil(view.paint.measureText(value, 0, value.length).toDouble()).toInt() +
            view.paddingLeft + view.paddingRight
    }

    private fun textHeight(view: TextView?, fallback: Int): Int {
        if (view == null) return fallback
        val metrics = view.paint.fontMetricsInt
        return metrics.bottom - metrics.top + view.paddingTop + view.paddingBottom
    }

    private fun composeLabel(marker: String, speed: String, speedColor: Int, markerColor: Int): CharSequence {
        if (marker.isEmpty()) return speed
        val value = "$marker  $speed"
        return SpannableString(value).apply {
            setSpan(ForegroundColorSpan(markerColor), 0, marker.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(speedColor), marker.length + 2, value.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun arrowColor(prefs: android.content.SharedPreferences, isDown: Boolean, isWifi: Boolean?): Int {
        val fallbackKey = if (isDown) "floating_download_arrow_hsl" else "floating_upload_arrow_hsl"
        val networkKey = when (isWifi) {
            true -> if (isDown) "wifi_download_arrow_hsl" else "wifi_upload_arrow_hsl"
            false -> if (isDown) "mobile_download_arrow_hsl" else "mobile_upload_arrow_hsl"
            null -> null
        }
        val fallback = if (isDown) "#00FFFF" else "#00FF00"
        return parseColor(networkKey?.let { prefs.getString(it, null) } ?: prefs.getString(fallbackKey, fallback) ?: fallback)
    }

    private fun speedColor(prefs: android.content.SharedPreferences, isDown: Boolean, isWifi: Boolean?): Int {
        val fallbackKey = if (isDown) "floating_download_text_hsl" else "floating_upload_text_hsl"
        val networkKey = when (isWifi) {
            true -> if (isDown) "wifi_download_text_hsl" else "wifi_upload_text_hsl"
            false -> if (isDown) "mobile_download_text_hsl" else "mobile_upload_text_hsl"
            null -> null
        }
        val fallback = if (isDown) "#00FFFF" else "#00FF00"
        return parseColor(networkKey?.let { prefs.getString(it, null) } ?: prefs.getString(fallbackKey, fallback) ?: fallback)
    }

    private fun background(prefs: android.content.SharedPreferences): GradientDrawable {
        val opacity = prefs.getInt("floating_background_opacity", 80).coerceIn(0, 100)
        val base = parseColor(prefs.getString("floating_background_hsl", "#202124") ?: "#202124")
        val fill = Color.argb(opacity * 255 / 100, Color.red(base), Color.green(base), Color.blue(base))
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(12).toFloat()
            if (prefs.getBoolean("floating_border_enabled", false)) {
                setStroke(dp(1), parseColor(prefs.getString("floating_border_hsl", "#FFFFFF") ?: "#FFFFFF"))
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
        lastDownSignature = null; lastUpSignature = null; lastBackgroundSignature = null
        lastDownX = null; lastDownY = null; lastUpX = null; lastUpY = null
    }

    private fun statusBarHeight(): Int {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id != 0) context.resources.getDimensionPixelSize(id) else dp(24)
    }
    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()
}