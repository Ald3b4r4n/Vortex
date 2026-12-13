package app.vortex.core

import java.io.File
import java.util.Properties
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, DARK, LIGHT }

data class VortexSettings(
    val downloadDir: String,
    /** KiB/s; 0 = sem limite. */
    val downloadLimitKb: Int = 0,
    /** KiB/s; 0 = sem limite. */
    val uploadLimitKb: Int = 0,
    val maxActiveDownloads: Int = 4,
    val seedAfterFinish: Boolean = true,
    val sequentialByDefault: Boolean = false,
    val notifyOnFinish: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val listenPort: Int = 6881,
    val autoCheckUpdates: Boolean = true,
)

/** Configurações persistidas num arquivo .properties simples. */
class SettingsStore(private val file: File, defaultDownloadDir: String) {
    private val defaults = VortexSettings(downloadDir = defaultDownloadDir)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<VortexSettings> = _settings.asStateFlow()
    val current: VortexSettings get() = _settings.value

    fun update(transform: (VortexSettings) -> VortexSettings) {
        val next = sanitize(transform(_settings.value))
        _settings.value = next
        save(next)
    }

    private fun sanitize(s: VortexSettings) = s.copy(
        downloadDir = s.downloadDir.ifBlank { defaults.downloadDir },
        downloadLimitKb = s.downloadLimitKb.coerceIn(0, 1_000_000),
        uploadLimitKb = s.uploadLimitKb.coerceIn(0, 1_000_000),
        maxActiveDownloads = s.maxActiveDownloads.coerceIn(1, 20),
        listenPort = s.listenPort.coerceIn(1024, 65535),
    )

    private fun load(): VortexSettings {
        if (!file.isFile) return defaults
        val p = Properties()
        runCatching { file.inputStream().use { p.load(it) } }.onFailure { return defaults }
        fun int(key: String, def: Int) = p.getProperty(key)?.toIntOrNull() ?: def
        fun bool(key: String, def: Boolean) = p.getProperty(key)?.toBooleanStrictOrNull() ?: def
        return sanitize(
            VortexSettings(
                downloadDir = p.getProperty("downloadDir") ?: defaults.downloadDir,
                downloadLimitKb = int("downloadLimitKb", defaults.downloadLimitKb),
                uploadLimitKb = int("uploadLimitKb", defaults.uploadLimitKb),
                maxActiveDownloads = int("maxActiveDownloads", defaults.maxActiveDownloads),
                seedAfterFinish = bool("seedAfterFinish", defaults.seedAfterFinish),
                sequentialByDefault = bool("sequentialByDefault", defaults.sequentialByDefault),
                notifyOnFinish = bool("notifyOnFinish", defaults.notifyOnFinish),
                theme = runCatching { ThemeMode.valueOf(p.getProperty("theme") ?: "") }.getOrDefault(defaults.theme),
                listenPort = int("listenPort", defaults.listenPort),
                autoCheckUpdates = bool("autoCheckUpdates", defaults.autoCheckUpdates),
            ),
        )
    }

    private fun save(s: VortexSettings) {
        val p = Properties()
        p["downloadDir"] = s.downloadDir
        p["downloadLimitKb"] = s.downloadLimitKb.toString()
        p["uploadLimitKb"] = s.uploadLimitKb.toString()
        p["maxActiveDownloads"] = s.maxActiveDownloads.toString()
        p["seedAfterFinish"] = s.seedAfterFinish.toString()
        p["sequentialByDefault"] = s.sequentialByDefault.toString()
        p["notifyOnFinish"] = s.notifyOnFinish.toString()
        p["theme"] = s.theme.name
        p["listenPort"] = s.listenPort.toString()
        p["autoCheckUpdates"] = s.autoCheckUpdates.toString()
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.outputStream().use { p.store(it, "Vortex") }
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        }
    }
}
