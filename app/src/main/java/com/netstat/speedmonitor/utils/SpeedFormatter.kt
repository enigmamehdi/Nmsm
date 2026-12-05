package com.netstat.speedmonitor.utils

import java.util.Locale

object SpeedFormatter {
    fun format(bytesPerSecond: Double, base: Int = 1000, measure: String = "bytes"): String {
        if (!bytesPerSecond.isFinite() || bytesPerSecond <= 0.0) {
            return if (measure == "bits") "0 b/s" else "0 B/s"
        }
        val radix = if (base == 1024) 1024.0 else 1000.0
        val isBits = measure == "bits"
        val rawValue = bytesPerSecond * if (isBits) 8.0 else 1.0
        var divisor = 1.0
        var power = 0
        var scaled = rawValue
        while (scaled >= radix && power < 3) {
            scaled /= radix
            divisor *= radix
            power++
        }
        val prefix = when (power) {
            1 -> "K"
            2 -> "M"
            3 -> "G"
            else -> ""
        }
        val digits = if (bytesPerSecond >= radix * radix) 2 else 0
        val number = String.format(Locale.US, "%.${digits}f", rawValue / divisor)
        return "$number $prefix${if (isBits) "b/s" else "B/s"}"
    }
}