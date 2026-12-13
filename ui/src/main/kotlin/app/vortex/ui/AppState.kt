package app.vortex.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.vortex.core.AddResult
import app.vortex.core.EngineEvent
import app.vortex.core.Magnet
import app.vortex.core.SettingsStore
import app.vortex.core.TorrentEngine
import app.vortex.core.TorrentItem
import app.vortex.core.TorrentPreview
import app.vortex.core.TorrentState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Filter(val label: String) {
    ALL("Todos"),
    DOWNLOADING("Baixando"),
    COMPLETED("Concluídos"),
    PAUSED("Pausados"),
    ;

    fun matches(t: TorrentItem): Boolean = when (this) {
        ALL -> true
        DOWNLOADING -> t.isActive
        COMPLETED -> t.state == TorrentState.SEEDING || t.state == TorrentState.COMPLETED ||
            (t.isComplete && t.state != TorrentState.ERROR)
        PAUSED -> t.state == TorrentState.PAUSED || t.state == TorrentState.ERROR
    }
}

enum class Screen { TORRENTS, SETTINGS, ABOUT }

/** Pedido de adição em andamento (diálogo aberto). */
data class AddRequest(
    val magnet: String = "",
    val torrent: PickedTorrent? = null,
    val preview: TorrentPreview? = null,
    val startOnTorrentTab: Boolean = false,
)

class AppState(
    val engine: TorrentEngine,
    val settingsStore: SettingsStore,
    val platform: Platform,
    val scope: CoroutineScope,
) {
    var screen by mutableStateOf(Screen.TORRENTS)
    var filter by mutableStateOf(Filter.ALL)
    var query by mutableStateOf("")
    var selectedId by mutableStateOf<String?>(null)
    var addRequest by mutableStateOf<AddRequest?>(null)
    var confirmRemove by mutableStateOf<TorrentItem?>(null)
    var crashReport by mutableStateOf(runCatching { platform.takeCrashReport() }.getOrNull())
    val snackbar = SnackbarHostState()
    val updater = Updater(platform, scope)

    init {
        updater.cleanup()
        if (settingsStore.current.autoCheckUpdates) updater.check(silent = true)
        scope.launch { settingsStore.settings.drop(1).collect { engine.applySettings(it) } }
        scope.launch {
            engine.events.collect { e ->
                when (e) {
                    is EngineEvent.Finished -> message("Download concluído: ${e.name}")
                    is EngineEvent.Error -> message("${e.name}: ${e.message}", long = true)
                    is EngineEvent.Added -> Unit
                }
            }
        }
    }

    fun message(text: String, long: Boolean = false) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text, withDismissAction = true, duration = if (long) SnackbarDuration.Long else SnackbarDuration.Short)
        }
    }

    /** Trata o botão/gesto "voltar". Retorna true se consumiu. */
    fun onBack(): Boolean = when {
        addRequest != null -> { addRequest = null; true }
        confirmRemove != null -> { confirmRemove = null; true }
        selectedId != null -> { selectedId = null; true }
        screen == Screen.ABOUT -> { screen = Screen.SETTINGS; true }
        screen != Screen.TORRENTS -> { screen = Screen.TORRENTS; true }
        else -> false
    }

    fun openAddDialog() {
        val clip = runCatching { platform.clipboardText() }.getOrNull()
        addRequest = AddRequest(magnet = if (Magnet.looksLikeMagnet(clip)) clip!!.trim() else "")
    }

    /** Link magnet recebido de fora (intent, argumento, protocolo). */
    fun openMagnet(uri: String) {
        screen = Screen.TORRENTS
        addRequest = AddRequest(magnet = uri.trim())
    }

    /** Arquivo .torrent recebido de fora ou escolhido no seletor. */
    fun openTorrent(file: PickedTorrent) {
        screen = Screen.TORRENTS
        scope.launch {
            val preview = withContext(Dispatchers.IO) { engine.previewTorrent(file.bytes) }
            if (preview == null) {
                message("O arquivo ${file.name} não é um torrent válido")
            } else {
                addRequest = AddRequest(torrent = file, preview = preview, startOnTorrentTab = true)
            }
        }
    }

    fun pickTorrentFile() {
        scope.launch {
            val picked = runCatching { platform.pickTorrentFile() }.getOrNull() ?: return@launch
            openTorrent(picked)
        }
    }

    fun confirmAdd(request: AddRequest, saveDir: String, wanted: Set<Int>?, sequential: Boolean, useTorrent: Boolean) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                if (useTorrent && request.torrent != null) {
                    engine.addTorrentFile(request.torrent.bytes, saveDir, wanted, sequential)
                } else {
                    engine.addMagnet(request.magnet, saveDir, sequential)
                }
            }
            when (result) {
                is AddResult.Added -> {
                    addRequest = null
                    filter = Filter.ALL
                    message("Torrent adicionado")
                }
                is AddResult.Duplicate -> {
                    addRequest = null
                    message("\"${result.name}\" já está na lista")
                }
                is AddResult.Invalid -> message(result.reason)
            }
        }
    }

    fun togglePause(t: TorrentItem) {
        scope.launch(Dispatchers.IO) {
            if (t.state == TorrentState.PAUSED || t.state == TorrentState.ERROR) engine.resume(t.id) else engine.pause(t.id)
        }
    }

    fun remove(t: TorrentItem, deleteFiles: Boolean) {
        if (selectedId == t.id) selectedId = null
        confirmRemove = null
        scope.launch(Dispatchers.IO) { engine.remove(t.id, deleteFiles) }
        message(if (deleteFiles) "Torrent e arquivos removidos" else "Torrent removido")
    }

    fun copyMagnet(t: TorrentItem) {
        scope.launch {
            val magnet = withContext(Dispatchers.IO) { engine.magnetOf(t.id) }
            if (magnet != null) {
                platform.copyToClipboard(magnet)
                message("Link magnet copiado")
            }
        }
    }

    fun openFolder(t: TorrentItem) {
        runCatching { platform.openFolder(t.savePath) }.onFailure { message("Não foi possível abrir a pasta") }
    }
}
