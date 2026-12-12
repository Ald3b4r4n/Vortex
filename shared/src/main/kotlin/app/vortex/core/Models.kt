package app.vortex.core

enum class TorrentState(val label: String) {
    METADATA("Obtendo metadados"),
    CHECKING("Verificando"),
    DOWNLOADING("Baixando"),
    SEEDING("Semeando"),
    COMPLETED("Concluído"),
    PAUSED("Pausado"),
    QUEUED("Na fila"),
    ERROR("Erro"),
}

data class TorrentItem(
    val id: String,
    val name: String,
    val state: TorrentState,
    val progress: Float,
    val downRate: Long,
    val upRate: Long,
    val totalWanted: Long,
    val totalDone: Long,
    val uploaded: Long,
    val downloaded: Long,
    val peers: Int,
    val seeds: Int,
    val etaSeconds: Long,
    val savePath: String,
    val addedTime: Long,
    val sequential: Boolean,
    val error: String?,
) {
    val isActive: Boolean
        get() = state == TorrentState.DOWNLOADING || state == TorrentState.METADATA ||
                state == TorrentState.CHECKING
    val isDone: Boolean
        get() = state == TorrentState.SEEDING || state == TorrentState.COMPLETED || progress >= 1f
    val isStopped: Boolean
        get() = state == TorrentState.PAUSED || state == TorrentState.QUEUED
    val ratio: Float
        get() = if (downloaded > 0) uploaded.toFloat() / downloaded else 0f
}

data class FileItem(val index: Int, val path: String, val size: Long, val done: Long) {
    val progress: Float get() = if (size > 0) (done.toFloat() / size).coerceIn(0f, 1f) else 1f
}

data class GlobalStats(
    val downRate: Long = 0,
    val upRate: Long = 0,
    val dhtNodes: Long = 0,
    val active: Int = 0,
    val total: Int = 0,
)

sealed interface EngineEvent {
    data class Finished(val name: String) : EngineEvent
    data class Failure(val message: String) : EngineEvent
}
