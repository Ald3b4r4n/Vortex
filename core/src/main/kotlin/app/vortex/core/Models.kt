package app.vortex.core

/** Estado de um torrent, já traduzido do libtorrent para o que a interface mostra. */
enum class TorrentState {
    METADATA,
    CHECKING,
    QUEUED,
    DOWNLOADING,
    SEEDING,
    COMPLETED,
    PAUSED,
    ERROR,
}

data class TorrentItem(
    val id: String,
    val name: String,
    val state: TorrentState,
    val progress: Float,
    val totalSize: Long,
    val downloaded: Long,
    val uploaded: Long,
    val downloadRate: Long,
    val uploadRate: Long,
    val peers: Int,
    val seeds: Int,
    val etaSeconds: Long,
    val ratio: Float,
    val savePath: String,
    val addedAt: Long,
    val sequential: Boolean,
    val hasMetadata: Boolean,
    val error: String?,
) {
    val isComplete: Boolean get() = hasMetadata && progress >= 0.9999f
    val isActive: Boolean get() = state == TorrentState.DOWNLOADING || state == TorrentState.METADATA ||
        state == TorrentState.CHECKING || state == TorrentState.QUEUED
    val isPaused: Boolean get() = state == TorrentState.PAUSED
}

data class TorrentFileItem(
    val index: Int,
    val path: String,
    val size: Long,
    val downloaded: Long,
    val wanted: Boolean,
) {
    val progress: Float get() = if (size <= 0) 1f else (downloaded.toDouble() / size).toFloat().coerceIn(0f, 1f)
    val name: String get() = path.substringAfterLast('/').substringAfterLast('\\')
}

data class TorrentPreview(
    val name: String,
    val totalSize: Long,
    val files: List<TorrentFileItem>,
    val alreadyAdded: Boolean,
)

data class SessionStats(
    val downloadRate: Long = 0,
    val uploadRate: Long = 0,
    val active: Int = 0,
    val total: Int = 0,
    val dhtNodes: Long = 0,
)

sealed interface AddResult {
    data class Added(val id: String) : AddResult
    data class Duplicate(val name: String) : AddResult
    data class Invalid(val reason: String) : AddResult
}

sealed interface EngineEvent {
    data class Added(val name: String) : EngineEvent
    data class Finished(val name: String) : EngineEvent
    data class Error(val name: String, val message: String) : EngineEvent
}
