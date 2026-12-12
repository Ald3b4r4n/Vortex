package app.vortex.core

import java.io.File
import java.util.Properties

/** Configurações persistidas em um arquivo .properties simples. */
class SettingsStore(private val file: File) {
    private val props = Properties()

    init {
        runCatching { if (file.exists()) file.inputStream().use { props.load(it) } }
    }

    private fun str(key: String, def: String) = props.getProperty(key) ?: def
    private fun int(key: String, def: Int) = props.getProperty(key)?.toIntOrNull() ?: def
    private fun bool(key: String, def: Boolean) = props.getProperty(key)?.toBooleanStrictOrNull() ?: def

    @Synchronized
    private fun put(key: String, value: Any) {
        props.setProperty(key, value.toString())
        runCatching {
            file.parentFile?.mkdirs()
            file.outputStream().use { props.store(it, "Vortex settings") }
        }
    }

    /** Pasta de download escolhida ("" = padrão da plataforma). */
    var downloadDir: String
        get() = str("downloadDir", "")
        set(v) = put("downloadDir", v)

    /** Limite de download em KB/s (0 = ilimitado). */
    var downloadLimitKb: Int
        get() = int("downloadLimitKb", 0)
        set(v) = put("downloadLimitKb", v.coerceAtLeast(0))

    /** Limite de upload em KB/s (0 = ilimitado). */
    var uploadLimitKb: Int
        get() = int("uploadLimitKb", 0)
        set(v) = put("uploadLimitKb", v.coerceAtLeast(0))

    var maxActiveDownloads: Int
        get() = int("maxActiveDownloads", 4)
        set(v) = put("maxActiveDownloads", v.coerceIn(1, 20))

    /** "system", "dark" ou "light". */
    var themeMode: String
        get() = str("themeMode", "system")
        set(v) = put("themeMode", v)

    var autoCheckUpdates: Boolean
        get() = bool("autoCheckUpdates", true)
        set(v) = put("autoCheckUpdates", v)

    var seedAfterDownload: Boolean
        get() = bool("seedAfterDownload", true)
        set(v) = put("seedAfterDownload", v)
}
