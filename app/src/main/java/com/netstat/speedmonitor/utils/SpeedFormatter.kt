package com.netstat.speedmonitor.utils

object SpeedFormatter {

    private fun formatMax3Digits(value: Double): String {
        return when {
            value >= 100 -> String.format("%.0f", value)
            value >= 10 -> String.format("%.1f", value)
            else -> String.format("%.2f", value)
        }
    }

    fun format(bytesPerSecond: Double, unit: String, base: Int = 1000): String {
        val radix = if (base == 1024) 1024.0 else 1000.0
        return when (unit) {
            "bps" -> formatBps(bytesPerSecond * 8, true, radix)
            "Bps" -> formatBps(bytesPerSecond, false, radix)
            "kbps" -> "${formatMax3Digits(bytesPerSecond * 8 / radix)} Kbps"
            "KBps" -> "${formatMax3Digits(bytesPerSecond / radix)} KB/s"
            "mbps" -> "${formatMax3Digits(bytesPerSecond * 8 / (radix * radix))} Mbps"
            "MBps" -> "${formatMax3Digits(bytesPerSecond / (radix * radix))} MB/s"
            else -> formatAuto(bytesPerSecond, radix)
        }
    }

    private fun formatBps(value: Double, isBits: Boolean = true, radix: Double = 1000.0): String {
        val suffix = if (isBits) "bps" else "B/s"
        return when {
            value >= radix * radix * radix ->
                "${formatMax3Digits(value / (radix * radix * radix))} G$suffix"
            value >= radix * radix ->
                "${formatMax3Digits(value / (radix * radix))} M$suffix"
            value >= radix ->
                "${formatMax3Digits(value / radix)} K$suffix"
            else -> "${formatMax3Digits(value)} $suffix"
        }
    }

    private fun formatAuto(bytesPerSecond: Double, radix: Double): String {
        return when {
            bytesPerSecond >= radix * radix ->
                "${formatMax3Digits(bytesPerSecond / (radix * radix))} MB/s"
            bytesPerSecond >= radix ->
                "${formatMax3Digits(bytesPerSecond / radix)} KB/s"
            else -> "${formatMax3Digits(bytesPerSecond)} B/s"
        }
    }
}
