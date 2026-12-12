package app.vortex.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.libtorrent4j.AddTorrentParams
import org.libtorrent4j.AlertListener
import org.libtorrent4j.SessionHandle
import org.libtorrent4j.SessionManager
import org.libtorrent4j.SessionParams
import org.libtorrent4j.SettingsPack
import org.libtorrent4j.Sha1Hash
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.TorrentStatus
import org.libtorrent4j.Vectors
import org.libtorrent4j.alerts.AddTorrentAlert
import org.libtorrent4j.alerts.Alert
import org.libtorrent4j.alerts.AlertType
import org.libtorrent4j.alerts.MetadataReceivedAlert
import org.libtorrent4j.alerts.SaveResumeDataAlert
import org.libtorrent4j.alerts.TorrentErrorAlert
import org.libtorrent4j.alerts.TorrentFinishedAlert
import org.libtorrent4j.swig.error_code
import org.libtorrent4j.swig.libtorrent
import org.libtorrent4j.swig.torrent_flags_t
import java.io.File
import java.util.Collections

/**
 * Motor de torrents baseado no libtorrent (via libtorrent4j).
 * Mantém o estado em StateFlows para a interface observar.
 */
class TorrentEngine(dataDir: File, private val settings: SettingsStore) {

    private val session = SessionManager(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val resumeDir = File(dataDir, "resume").apply { mkdirs() }
    private val removed: MutableSet<String> = Collections.synchronizedSet(HashSet())

    private val _torrents = MutableStateFlow<List<TorrentItem>>(emptyList())
    val torrents: StateFlow<List<TorrentItem>> = _torrents.asStateFlow()

    private val _stats = MutableStateFlow(GlobalStats())
    val stats: StateFlow<GlobalStats> = _stats.asStateFlow()

    private val _events = MutableSharedFlow<EngineEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<EngineEvent> = _events

    @Volatile
    var isRunning: Boolean = false
        private set

    fun start() {
        if (isRunning) return
        isRunning = true

        session.addListener(object : AlertListener {
            override fun types(): IntArray? = null

            override fun alert(alert: Alert<*>) {
                runCatching { onAlert(alert) }
            }
        })

        val sp = SettingsPack()
        sp.downloadRateLimit(settings.downloadLimitKb * 1024)
        sp.uploadRateLimit(settings.uploadLimitKb * 1024)
        sp.activeDownloads(settings.maxActiveDownloads)
        session.start(SessionParams(sp))

        restoreTorrents()

        scope.launch {
            var tick = 0
            while (isActive) {
                runCatching { refresh() }
                if (++tick % 60 == 0) runCatching { saveAllResumeData(onlyIfNeeded = true) }
                delay(1000)
            }
        }
    }

    // ---------------------------------------------------------------- alerts

    private fun onAlert(alert: Alert<*>) {
        when (alert.type()) {
            AlertType.ADD_TORRENT -> {
                val a = alert as AddTorrentAlert
                if (a.error().isError) {
                    _events.tryEmit(EngineEvent.Failure("Falha ao adicionar: ${a.error().message}"))
                } else {
                    val th = a.handle()
                    removed.remove(th.infoHash().toHex())
                    th.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
                }
            }

            AlertType.METADATA_RECEIVED -> {
                (alert as MetadataReceivedAlert).handle().saveResumeData(TorrentHandle.SAVE_INFO_DICT)
            }

            AlertType.TORRENT_FINISHED -> {
                val th = (alert as TorrentFinishedAlert).handle()
                val st = th.status()
                // Ignora torrents que já estavam completos ao serem restaurados.
                if (st.totalPayloadDownload() > 0) {
                    _events.tryEmit(EngineEvent.Finished(displayName(th, st)))
                }
                if (!settings.seedAfterDownload) {
                    th.unsetFlags(TorrentFlags.AUTO_MANAGED)
                    th.pause()
                }
                th.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
            }

            AlertType.TORRENT_ERROR -> {
                val a = alert as TorrentErrorAlert
                val name = runCatching { a.handle().name }.getOrNull() ?: "torrent"
                _events.tryEmit(EngineEvent.Failure("Erro em $name: ${a.error().message}"))
            }

            AlertType.SAVE_RESUME_DATA -> {
                val a = alert as SaveResumeDataAlert
                val id = a.handle().infoHash().toHex()
                if (!removed.contains(id)) {
                    val bytes = AddTorrentParams.writeResumeDataBuf(a.params())
                    val tmp = File(resumeDir, "$id.tmp")
                    tmp.writeBytes(bytes)
                    val target = File(resumeDir, "$id.resume")
                    if (!tmp.renameTo(target)) {
                        target.writeBytes(bytes)
                        tmp.delete()
                    }
                }
            }

            else -> Unit
        }
    }

    private fun restoreTorrents() {
        val files = resumeDir.listFiles { f -> f.extension == "resume" } ?: return
        for (f in files) {
            runCatching {
                val ec = error_code()
                val params = libtorrent.read_resume_data_ex(Vectors.bytes2byte_vector(f.readBytes()), ec)
                if (ec.value() == 0) {
                    session.swig()?.async_add_torrent(params)
                } else {
                    f.delete()
                }
            }
        }
    }

    // --------------------------------------------------------------- polling

    private fun handles(): List<TorrentHandle> {
        val s = session.swig() ?: return emptyList()
        return SessionHandle(s).torrents().filter { it.isValid }
    }

    private fun displayName(th: TorrentHandle, st: TorrentStatus): String {
        val n = st.name()
        if (!n.isNullOrBlank()) return n
        val hn = runCatching { th.name }.getOrNull()
        return if (!hn.isNullOrBlank()) hn else th.infoHash().toHex()
    }

    private fun hasFlag(flags: torrent_flags_t, flag: torrent_flags_t) = flags.and_(flag).non_zero()

    private fun toItem(th: TorrentHandle): TorrentItem {
        val st = th.status()
        val flags = st.flags()
        val paused = hasFlag(flags, TorrentFlags.PAUSED)
        val autoManaged = hasFlag(flags, TorrentFlags.AUTO_MANAGED)
        val err = st.errorCode()
        val state = when {
            err.isError -> TorrentState.ERROR
            paused && autoManaged -> TorrentState.QUEUED
            paused -> TorrentState.PAUSED
            else -> when (st.state()) {
                TorrentStatus.State.CHECKING_FILES,
                TorrentStatus.State.CHECKING_RESUME_DATA -> TorrentState.CHECKING
                TorrentStatus.State.DOWNLOADING_METADATA -> TorrentState.METADATA
                TorrentStatus.State.SEEDING -> TorrentState.SEEDING
                TorrentStatus.State.FINISHED -> TorrentState.COMPLETED
                else -> TorrentState.DOWNLOADING
            }
        }
        val wanted = st.totalWanted()
        val done = st.totalWantedDone()
        val rate = st.downloadPayloadRate().toLong()
        val eta = when {
            wanted > 0 && done >= wanted -> 0L
            rate > 0 -> (wanted - done) / rate
            else -> -1L
        }
        return TorrentItem(
            id = th.infoHash().toHex(),
            name = displayName(th, st),
            state = state,
            progress = if (state == TorrentState.METADATA) 0f else st.progress(),
            downRate = rate,
            upRate = st.uploadPayloadRate().toLong(),
            totalWanted = wanted,
            totalDone = done,
            uploaded = st.allTimeUpload(),
            downloaded = st.allTimeDownload(),
            peers = st.numPeers(),
            seeds = st.numSeeds(),
            etaSeconds = eta,
            savePath = runCatching { th.savePath() }.getOrDefault(""),
            addedTime = st.addedTime(),
            sequential = hasFlag(flags, TorrentFlags.SEQUENTIAL_DOWNLOAD),
            error = if (err.isError) err.message else null,
        )
    }

    private fun refresh() {
        if (!isRunning) return
        val items = handles().mapNotNull { th ->
            if (removed.contains(th.infoHash().toHex())) null else runCatching { toItem(th) }.getOrNull()
        }.sortedByDescending { it.addedTime }
        _torrents.value = items
        _stats.value = GlobalStats(
            downRate = session.downloadRate(),
            upRate = session.uploadRate(),
            dhtNodes = session.dhtNodes(),
            active = items.count { it.isActive },
            total = items.size,
        )
    }

    // --------------------------------------------------------------- actions

    private fun find(id: String): TorrentHandle? =
        runCatching { session.find(Sha1Hash.parseHex(id)) }.getOrNull()

    fun addMagnet(uri: String, saveDir: File): Result<Unit> = runCatching {
        require(uri.startsWith("magnet:?", ignoreCase = true)) { "Link magnet inválido" }
        saveDir.mkdirs()
        val params = AddTorrentParams.parseMagnetUri(uri)
        val id = params.infoHashes.best.toHex()
        check(find(id) == null) { "Este torrent já está na lista" }
        session.download(uri, saveDir, torrent_flags_t())
        scope.launch { delay(300); refresh() }
        Unit
    }

    fun addTorrentFile(bytes: ByteArray, saveDir: File): Result<String> = runCatching {
        val ti = TorrentInfo(bytes)
        check(find(ti.infoHash().toHex()) == null) { "Este torrent já está na lista" }
        saveDir.mkdirs()
        session.download(ti, saveDir)
        scope.launch { delay(300); refresh() }
        ti.name()
    }

    fun pause(id: String) {
        val th = find(id) ?: return
        th.unsetFlags(TorrentFlags.AUTO_MANAGED)
        th.pause()
        th.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
        scope.launch { delay(200); refresh() }
    }

    fun resume(id: String) {
        val th = find(id) ?: return
        th.setFlags(TorrentFlags.AUTO_MANAGED)
        th.resume()
        th.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
        scope.launch { delay(200); refresh() }
    }

    fun pauseAll() = _torrents.value.filter { !it.isStopped }.forEach { pause(it.id) }
    fun resumeAll() = _torrents.value.filter { it.isStopped }.forEach { resume(it.id) }

    fun remove(id: String, deleteFiles: Boolean) {
        removed.add(id)
        val th = find(id)
        if (th != null) {
            if (deleteFiles) session.remove(th, SessionHandle.DELETE_FILES) else session.remove(th)
        }
        File(resumeDir, "$id.resume").delete()
        _torrents.value = _torrents.value.filterNot { it.id == id }
    }

    fun recheck(id: String) {
        find(id)?.forceRecheck()
    }

    fun reannounce(id: String) {
        find(id)?.forceReannounce()
    }

    fun setSequential(id: String, enabled: Boolean) {
        val th = find(id) ?: return
        if (enabled) th.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD) else th.unsetFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)
        th.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
        scope.launch { delay(200); refresh() }
    }

    fun magnetLink(id: String): String? = runCatching { find(id)?.makeMagnetUri() }.getOrNull()

    fun files(id: String): List<FileItem> {
        val th = find(id) ?: return emptyList()
        val ti = th.torrentFile() ?: return emptyList()
        val fs = ti.files()
        val progress = th.fileProgress()
        return (0 until fs.numFiles()).map { i ->
            FileItem(
                index = i,
                path = fs.filePath(i),
                size = fs.fileSize(i),
                done = progress.getOrElse(i) { 0L },
            )
        }
    }

    fun applyLimits() {
        session.downloadRateLimit(settings.downloadLimitKb * 1024)
        session.uploadRateLimit(settings.uploadLimitKb * 1024)
        session.maxActiveDownloads(settings.maxActiveDownloads)
    }

    private fun saveAllResumeData(onlyIfNeeded: Boolean) {
        for (th in handles()) {
            if (!onlyIfNeeded || th.needSaveResumeData()) {
                th.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
            }
        }
    }

    /** Salva o estado e encerra a sessão. Bloqueia por alguns instantes. */
    fun shutdown() {
        if (!isRunning) return
        runCatching { saveAllResumeData(onlyIfNeeded = false) }
        Thread.sleep(1500)
        isRunning = false
        scope.cancel()
        runCatching { session.stop() }
    }
}
