package app.vortex.core

import java.util.Locale

private val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024 && unit < units.size - 1) {
        value /= 1024
        unit++
    }
    val pattern = if (value >= 100) "%.0f" else "%.1f"
    return String.format(Locale.ROOT, pattern, value).replace('.', ',') + " " + units[unit]
}

fun formatSpeed(bytesPerSecond: Long): String = formatBytes(bytesPerSecond) + "/s"

fun formatEta(seconds: Long): String {
    if (seconds < 0) return "∞"
    if (seconds == 0L) return "—"
    val d = seconds / 86400
    val h = (seconds % 86400) / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return when {
        d > 0 -> "${d}d ${h}h"
        h > 0 -> "${h}h ${m.toString().padStart(2, '0')}m"
        m > 0 -> "${m}m ${s.toString().padStart(2, '0')}s"
        else -> "${s}s"
    }
}

fun formatPercent(progress: Float): String {
    val p = (progress * 100).coerceIn(0f, 100f)
    return if (p >= 100f) "100%" else String.format(Locale.ROOT, "%.1f%%", p).replace('.', ',')
}

fun formatRatio(ratio: Float): String = String.format(Locale.ROOT, "%.2f", ratio).replace('.', ',')
