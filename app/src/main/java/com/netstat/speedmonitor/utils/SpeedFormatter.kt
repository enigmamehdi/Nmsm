package com.netstat.speedmonitor.utils

import java.util.Locale

object SpeedFormatter {
    fun format(
        bytesPerSecond: Double,
        unit: String,
        base: Int = 1000,
        measure: String = "bytes",
        decimalPlaces: Int = 2
    ): String {
        val radix = if (base == 1024) 1024.0 else 1000.0
        val isBits = measure == "bits"
        val rawValue = bytesPerSecond * if (isBits) 8.0 else 1.0
        val power = when (unit) {
            "kilo", "kbps", "KBps" -> 1
            "mega", "mbps", "MBps" -> 2
            "bps", "Bps" -> 0
            else -> {
                var p = 0
                var scaled = rawValue
                while (scaled >= radix && p < 3) {
                    scaled /= radix
                    p++
                }
                p
            }
        }
        val divisor = when (power) {
            1 -> radix
            2 -> radix * radix
            3 -> radix * radix * radix
            else -> 1.0
        }
        val prefix = when (power) {
            1 -> "K"
            2 -> "M"
            3 -> "G"
            else -> ""
        }
        val suffix = if (isBits) "bit/s" else "Byte/s"
        val digits = decimalPlaces.coerceIn(0, 3)
        val number = String.format(Locale.US, "%.${digits}f", rawValue / divisor)
        return "$number $prefix$suffix"
    }
}
