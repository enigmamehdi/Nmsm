package com.netstat.speedmonitor.utils

object SpeedFormatter {

    private fun formatMax3Digits(value: Double): String {
        return when {
            value >= 100 -> String.format("%.0f", value)
            value >= 10 -> String.format("%.1f", value)
            else -> String.format("%.2f", value)
        }
    }

    fun format(bytesPerSecond: Double, unit: String): String {
        return when (unit) {
            "bps" -> formatBps(bytesPerSecond * 8)
            "Bps" -> formatBps(bytesPerSecond, false)
            "kbps" -> "${formatMax3Digits(bytesPerSecond * 8 / 1_000)} Kbps"
            "KBps" -> "${formatMax3Digits(bytesPerSecond / 1_000)} KB/s"
            "mbps" -> "${formatMax3Digits(bytesPerSecond * 8 / 1_000_000)} Mbps"
            "MBps" -> "${formatMax3Digits(bytesPerSecond / 1_000_000)} MB/s"
            else -> formatAuto(bytesPerSecond)
        }
    }

    private fun formatBps(value: Double, isBits: Boolean = true): String {
        val suffix = if (isBits) "bps" else "B/s"
        return when {
            value >= 1_000_000_000 ->
                "${formatMax3Digits(value / 1_000_000_000)} G$suffix"
            value >= 1_000_000 ->
                "${formatMax3Digits(value / 1_000_000)} M$suffix"
            value >= 1_000 ->
                "${formatMax3Digits(value / 1_000)} K$suffix"
            else -> "${formatMax3Digits(value)} $suffix"
        }
    }

    private fun formatAuto(bytesPerSecond: Double): String {
        return when {
            bytesPerSecond >= 1_000_000 ->
                "${formatMax3Digits(bytesPerSecond / 1_000_000)} MB/s"
            bytesPerSecond >= 1_000 ->
                "${formatMax3Digits(bytesPerSecond / 1_000)} KB/s"
            else -> "${formatMax3Digits(bytesPerSecond)} B/s"
        }
    }
}
