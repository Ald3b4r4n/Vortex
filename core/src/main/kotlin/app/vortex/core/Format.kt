package app.vortex.core

import java.util.Locale

object Format {
    private val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")
    private val locale = Locale.forLanguageTag("pt-BR")

    fun bytes(value: Long): String {
        if (value < 1024) return "$value B"
        var v = value.toDouble()
        var i = 0
        while (v >= 1024 && i < units.lastIndex) {
            v /= 1024
            i++
        }
        val pattern = if (v >= 100) "%.0f %s" else if (v >= 10) "%.1f %s" else "%.2f %s"
        return String.format(locale, pattern, v, units[i])
    }

    fun speed(bytesPerSecond: Long): String = bytes(bytesPerSecond) + "/s"

    fun eta(seconds: Long): String {
        if (seconds <= 0 || seconds == Long.MAX_VALUE) return "∞"
        val d = seconds / 86_400
        val h = (seconds % 86_400) / 3_600
        val m = (seconds % 3_600) / 60
        val s = seconds % 60
        return when {
            d > 99 -> "∞"
            d > 0 -> "${d}d ${h}h"
            h > 0 -> "${h}h ${m}min"
            m > 0 -> "${m}min ${s}s"
            else -> "${s}s"
        }
    }

    fun percent(progress: Float): String {
        val p = (progress * 100).coerceIn(0f, 100f)
        return if (p >= 100f || p == 0f) "${p.toInt()}%" else String.format(locale, "%.1f%%", p)
    }

    fun ratio(r: Float): String = String.format(locale, "%.2f", r)
}

object Magnet {
    /** Fontes HTTP ("ws=") de um link magnet. */
    fun webSeeds(uri: String): List<String> =
        uri.substringAfter('?', "").split('&')
            .filter { it.startsWith("ws=") }
            .mapNotNull { runCatching { java.net.URLDecoder.decode(it.removePrefix("ws="), "UTF-8") }.getOrNull() }
            .filter { it.startsWith("http://", true) || it.startsWith("https://", true) }

    private val btih = Regex("^[0-9a-fA-F]{40}$")
    private val btihBase32 = Regex("^[A-Za-z2-7]{32}$")

    /** Aceita link magnet completo ou apenas o hash (hex de 40 ou base32 de 32 caracteres). */
    fun normalize(input: String): String? {
        val text = input.trim()
        if (text.startsWith("magnet:?", ignoreCase = true)) return text
        if (btih.matches(text) || btihBase32.matches(text)) return "magnet:?xt=urn:btih:$text"
        return null
    }

    fun looksLikeMagnet(input: String?): Boolean = input != null && normalize(input) != null
}
