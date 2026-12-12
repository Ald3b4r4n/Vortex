package app.vortex.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.vortex.Platform
import app.vortex.REPO_SLUG
import app.vortex.core.UpdateInfo
import app.vortex.core.Updater
import app.vortex.core.EngineEvent
import app.vortex.core.SettingsStore
import app.vortex.core.TorrentEngine
import app.vortex.core.TorrentItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class Screen { TORRENTS, SETTINGS, ABOUT }

enum class Filter(val label: String) {
    ALL("Todos"),
    ACTIVE("Baixando"),
    DONE("Concluídos"),
    STOPPED("Pausados"),
}

/** Estado da interface, compartilhado entre desktop e Android. */
class AppState(
    val engine: TorrentEngine,
    val settings: SettingsStore,
    val platform: Platform,
    private val scope: CoroutineScope,
) {
    var screen by mutableStateOf(Screen.TORRENTS)
    var filter by mutableStateOf(Filter.ALL)
    var query by mutableStateOf("")
    var selectedId by mutableStateOf<String?>(null)
    var showAddDialog by mutableStateOf(false)
    var pendingRemoval by mutableStateOf<TorrentItem?>(null)
    var themeMode by mutableStateOf(settings.themeMode)
    var downloadDir by mutableStateOf(resolveDownloadDir().absolutePath)

    val snackbar = SnackbarHostState()

    // ------------------------------------------------------------ atualizações
    var availableUpdate by mutableStateOf<UpdateInfo?>(null)
    var showUpdateDialog by mutableStateOf(false)
    var updateProgress by mutableStateOf<Float?>(null)
    var checkingUpdate by mutableStateOf(false)
    var autoCheckUpdates by mutableStateOf(settings.autoCheckUpdates)
    private val updater = platform.updateAssetSuffix?.let { Updater(REPO_SLUG, it) }
    val updatesSupported: Boolean get() = updater != null

    fun checkForUpdates(manual: Boolean) {
        val u = updater ?: return
        if (checkingUpdate) return
        checkingUpdate = true
        scope.launch {
            val info = withContext(Dispatchers.IO) { runCatching { u.check(platform.versionName) }.getOrNull() }
            checkingUpdate = false
            if (info != null) {
                availableUpdate = info
                showUpdateDialog = true
            } else if (manual) {
                message("Você já está na versão mais recente (${platform.versionName})")
            }
        }
    }

    fun installAvailableUpdate() {
        val u = updater ?: return
        val info = availableUpdate ?: return
        if (updateProgress != null) return
        updateProgress = 0f
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { u.download(info, platform.updateCacheDir) { p -> updateProgress = p } }
            }
            result.onSuccess { file ->
                updateProgress = null
                showUpdateDialog = false
                platform.installUpdate(file)
            }.onFailure {
                updateProgress = null
                message(it.message ?: "Falha ao baixar a atualização")
            }
        }
    }

    fun setAutoUpdates(enabled: Boolean) {
        settings.autoCheckUpdates = enabled
        autoCheckUpdates = enabled
    }

    init {
        if (settings.autoCheckUpdates) {
            scope.launch {
                delay(4000)
                checkForUpdates(manual = false)
            }
        }
    }

    init {
        scope.launch {
            engine.events.collect { ev ->
                when (ev) {
                    is EngineEvent.Finished -> {
                        platform.notifyFinished(ev.name)
                        snackbar.showSnackbar("Download concluído: ${ev.name}")
                    }
                    is EngineEvent.Failure -> snackbar.showSnackbar(ev.message, duration = SnackbarDuration.Long)
                }
            }
        }
    }

    fun resolveDownloadDir(): File =
        settings.downloadDir.takeIf { it.isNotBlank() }?.let(::File) ?: platform.defaultDownloadDir

    fun message(text: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }

    fun addMagnet(uri: String): Boolean {
        val result = engine.addMagnet(uri.trim(), resolveDownloadDir())
        result.onSuccess { message("Torrent adicionado") }
            .onFailure { message(it.message ?: "Não foi possível adicionar o link") }
        return result.isSuccess
    }

    fun addTorrentBytes(bytes: ByteArray): Boolean {
        val result = engine.addTorrentFile(bytes, resolveDownloadDir())
        result.onSuccess { message("Adicionado: $it") }
            .onFailure { message(it.message ?: "Arquivo .torrent inválido") }
        return result.isSuccess
    }

    fun pickTorrentFile() {
        platform.pickTorrentFile { _, bytes ->
            if (addTorrentBytes(bytes)) showAddDialog = false
        }
    }

    fun changeDownloadDir() {
        platform.pickDownloadDir(downloadDir) { path ->
            settings.downloadDir = path
            downloadDir = resolveDownloadDir().absolutePath
            message("Novos downloads irão para $path")
        }
    }

    fun updateTheme(mode: String) {
        settings.themeMode = mode
        themeMode = mode
    }

    fun applyLimits(downKb: Int, upKb: Int, maxActive: Int, seed: Boolean) {
        settings.downloadLimitKb = downKb
        settings.uploadLimitKb = upKb
        settings.maxActiveDownloads = maxActive
        settings.seedAfterDownload = seed
        engine.applyLimits()
        message("Configurações salvas")
    }

    fun toggle(item: TorrentItem) {
        if (item.isStopped) engine.resume(item.id) else engine.pause(item.id)
    }

    fun confirmRemove(deleteFiles: Boolean) {
        val item = pendingRemoval ?: return
        engine.remove(item.id, deleteFiles)
        if (selectedId == item.id) selectedId = null
        pendingRemoval = null
        message(if (deleteFiles) "Torrent e arquivos removidos" else "Torrent removido")
    }

    fun filtered(all: List<TorrentItem>): List<TorrentItem> {
        val q = query.trim()
        return all.filter { t ->
            val byFilter = when (filter) {
                Filter.ALL -> true
                Filter.ACTIVE -> !t.isDone && !t.isStopped
                Filter.DONE -> t.isDone
                Filter.STOPPED -> t.isStopped
            }
            byFilter && (q.isEmpty() || t.name.contains(q, ignoreCase = true))
        }
    }

    val canGoBack: Boolean
        get() = showUpdateDialog || showAddDialog || pendingRemoval != null || selectedId != null || screen != Screen.TORRENTS

    fun goBack() {
        when {
            showUpdateDialog -> showUpdateDialog = false
            showAddDialog -> showAddDialog = false
            pendingRemoval != null -> pendingRemoval = null
            selectedId != null -> selectedId = null
            screen != Screen.TORRENTS -> screen = Screen.TORRENTS
        }
    }
}
