package app.vortex.core

import java.io.File
import java.util.Properties
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.libtorrent4j.AddTorrentParams
import org.libtorrent4j.AlertListener
import org.libtorrent4j.InfoHash
import org.libtorrent4j.Priority
import org.libtorrent4j.SessionHandle
import org.libtorrent4j.SessionManager
import org.libtorrent4j.SessionParams
import org.libtorrent4j.SettingsPack
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.TorrentStatus
import org.libtorrent4j.Vectors
import org.libtorrent4j.alerts.AddTorrentAlert
import org.libtorrent4j.alerts.Alert
import org.libtorrent4j.alerts.AlertType
import org.libtorrent4j.alerts.FileErrorAlert
import org.libtorrent4j.alerts.MetadataReceivedAlert
import org.libtorrent4j.alerts.SaveResumeDataAlert
import org.libtorrent4j.alerts.SaveResumeDataFailedAlert
import org.libtorrent4j.alerts.TorrentErrorAlert
import org.libtorrent4j.alerts.TorrentFinishedAlert
import org.libtorrent4j.swig.error_code
import org.libtorrent4j.swig.libtorrent
import org.libtorrent4j.swig.settings_pack

/**
 * Motor de torrents do Vortex sobre o libtorrent (libtorrent4j).
 *
 * Mantém a lista de torrents como [StateFlow], persiste o estado de retomada
 * (resume data) em [dataDir] e restaura tudo na próxima abertura.
 */
class TorrentEngine(
    private val dataDir: File,
    private val settingsStore: SettingsStore,
    private val clientVersion: String,
    /** No Android o I/O POSIX é mais estável que o mmap em armazenamento compartilhado. */
    private val posixDiskIo: Boolean = false,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val session = SessionManager(false)
    private val resumeDir = File(dataDir, "resume").apply { mkdirs() }
    private val metaFile = File(dataDir, "torrents.properties")

    private val _torrents = MutableStateFlow<List<TorrentItem>>(emptyList())
    val torrents: StateFlow<List<TorrentItem>> = _torrents.asStateFlow()

    private val _stats = MutableStateFlow(SessionStats())
    val stats: StateFlow<SessionStats> = _stats.asStateFlow()

    private val _events = MutableSharedFlow<EngineEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<EngineEvent> = _events.asSharedFlow()

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val addedAt = ConcurrentHashMap<String, Long>()
    private val errors = ConcurrentHashMap<String, String>()
    private val removed = ConcurrentHashMap.newKeySet<String>()
    private val seenIncomplete = ConcurrentHashMap.newKeySet<String>()
    private val pendingSequential = ConcurrentHashMap.newKeySet<String>()
    private val pendingResume = AtomicInteger(0)
    /** Fontes HTTP de cada torrent, guardadas por nós: o libtorrent troca as originais ao seguir redirecionamentos. */
    private val webSeeds = ConcurrentHashMap<String, List<String>>()
    private val webFetcher = WebSeedFetcher("Vortex/$clientVersion")
    private val rescuing = ConcurrentHashMap.newKeySet<String>()
    private val rescueFailures = ConcurrentHashMap<String, Int>()
    private val stalledSince = ConcurrentHashMap<String, Long>()
    private val lastDone = ConcurrentHashMap<String, Long>()
    private var loops: List<Job> = emptyList()

    @Volatile private var started = false

    private val handle: SessionHandle get() = SessionHandle(session.swig())

    private val listener = object : AlertListener {
        override fun types(): IntArray = intArrayOf(
            AlertType.ADD_TORRENT.swig(),
            AlertType.METADATA_RECEIVED.swig(),
            AlertType.TORRENT_FINISHED.swig(),
            AlertType.SAVE_RESUME_DATA.swig(),
            AlertType.SAVE_RESUME_DATA_FAILED.swig(),
            AlertType.TORRENT_ERROR.swig(),
            AlertType.FILE_ERROR.swig(),
        )

        override fun alert(alert: Alert<*>) {
            runCatching { onAlert(alert) }
        }
    }

    // ------------------------------------------------------------------ ciclo de vida

    @Synchronized
    fun start() {
        if (started) return
        started = true
        loadMeta()
        val params = SessionParams(buildSettingsPack(settingsStore.current))
        if (posixDiskIo) params.setPosixDiskIO()
        session.addListener(listener)
        session.start(params)
        restore()
        _running.value = true
        loops = listOf(
            scope.launch {
                while (isActive) {
                    runCatching { refresh() }
                    delay(1_000)
                }
            },
            scope.launch {
                while (isActive) {
                    delay(30_000)
                    runCatching { saveAllResume(onlyIfModified = true) }
                }
            },
            scope.launch {
                while (isActive) {
                    delay(10_000)
                    runCatching { rescueStalledPieces() }
                }
            },
        )
    }

    /** Salva o estado de todos os torrents (espera até [timeoutMs]) e encerra a sessão. */
    @Synchronized
    fun stop(timeoutMs: Long = 4_000) {
        if (!started) return
        loops.forEach { it.cancel() }
        runCatching { saveAllResume(onlyIfModified = false) }
        val deadline = System.currentTimeMillis() + timeoutMs
        while (pendingResume.get() > 0 && System.currentTimeMillis() < deadline) Thread.sleep(50)
        saveMeta()
        runCatching { session.removeListener(listener) }
        runCatching { session.stop() }
        scope.cancel()
        started = false
        _running.value = false
    }

    fun applySettings(settings: VortexSettings) {
        if (!started) return
        runCatching { session.applySettings(buildSettingsPack(settings)) }
    }

    private fun buildSettingsPack(s: VortexSettings): SettingsPack {
        val pack = SettingsPack()
            .downloadRateLimit(s.downloadLimitKb * 1024)
            .uploadRateLimit(s.uploadLimitKb * 1024)
            .activeDownloads(s.maxActiveDownloads)
            .activeSeeds(if (s.seedAfterFinish) 8 else 0)
            .activeLimit(s.maxActiveDownloads + 8)
            .connectionsLimit(400)
            .alertQueueSize(5_000)
            .listenInterfaces("0.0.0.0:${s.listenPort},[::]:${s.listenPort}")
        pack.setString(settings_pack.string_types.user_agent.swigValue(), "Vortex/$clientVersion libtorrent")
        pack.setBoolean(settings_pack.bool_types.enable_dht.swigValue(), true)
        pack.setBoolean(settings_pack.bool_types.enable_lsd.swigValue(), true)
        pack.setBoolean(settings_pack.bool_types.enable_upnp.swigValue(), true)
        pack.setBoolean(settings_pack.bool_types.enable_natpmp.swigValue(), true)
        return pack
    }

    // ------------------------------------------------------------------ adicionar

    fun addMagnet(
        input: String,
        saveDir: String = settingsStore.current.downloadDir,
        sequential: Boolean = settingsStore.current.sequentialByDefault,
    ): AddResult {
        val uri = Magnet.normalize(input) ?: return AddResult.Invalid("Link magnet inválido")
        val params = try {
            AddTorrentParams.parseMagnetUri(uri)
        } catch (e: Throwable) {
            return AddResult.Invalid("Link magnet inválido")
        }
        val id = params.infoHashes.key()
        findById(id)?.let { return AddResult.Duplicate(displayName(it, id)) }
        Magnet.webSeeds(uri).takeIf { it.isNotEmpty() }?.let { webSeeds[id] = it }
        return enqueue(params, id, saveDir, sequential)
    }

    fun previewTorrent(bytes: ByteArray): TorrentPreview? {
        val ti = parseTorrent(bytes) ?: return null
        val fs = ti.files()
        val files = (0 until fs.numFiles())
            .filterNot { fs.padFileAt(it) }
            .map { TorrentFileItem(it, fs.filePath(it), fs.fileSize(it), 0, true) }
        return TorrentPreview(ti.name(), ti.totalSize(), files, findById(ti.infoHashes().key()) != null)
    }

    fun addTorrentFile(
        bytes: ByteArray,
        saveDir: String = settingsStore.current.downloadDir,
        wantedFiles: Set<Int>? = null,
        sequential: Boolean = settingsStore.current.sequentialByDefault,
    ): AddResult {
        val ti = parseTorrent(bytes) ?: return AddResult.Invalid("Arquivo .torrent inválido")
        val id = ti.infoHashes().key()
        findById(id)?.let { return AddResult.Duplicate(ti.name()) }
        val params = AddTorrentParams()
        params.torrentInfo = ti
        // O libtorrent não carrega sozinho o "url-list" do .torrent: sem as fontes HTTP,
        // torrents como os do archive.org param quando nenhum par tem as últimas partes.
        val seeds = Bencode.webSeeds(bytes)
        if (seeds.isNotEmpty()) {
            params.urlSeeds = seeds
            webSeeds[id] = seeds
        }
        if (wantedFiles != null) {
            val priorities = Array(ti.numFiles()) { if (it in wantedFiles) Priority.DEFAULT else Priority.IGNORE }
            params.filePriorities(priorities)
        }
        return enqueue(params, id, saveDir, sequential)
    }

    private fun enqueue(params: AddTorrentParams, id: String, saveDir: String, sequential: Boolean): AddResult {
        if (!started) return AddResult.Invalid("O motor de torrents não está em execução")
        val dir = File(saveDir)
        if (!dir.exists() && !dir.mkdirs()) return AddResult.Invalid("Não foi possível criar a pasta $saveDir")
        params.savePath = dir.absolutePath
        var flags = params.flags.or_(TorrentFlags.AUTO_MANAGED).and_(TorrentFlags.PAUSED.inv())
        if (sequential) flags = flags.or_(TorrentFlags.SEQUENTIAL_DOWNLOAD)
        params.flags = flags
        removed.remove(id)
        errors.remove(id)
        addedAt.putIfAbsent(id, System.currentTimeMillis())
        if (sequential) pendingSequential += id
        saveMeta()
        handle.asyncAddTorrent(params)
        return AddResult.Added(id)
    }

    private fun parseTorrent(bytes: ByteArray): TorrentInfo? =
        runCatching { TorrentInfo.bdecode(bytes) }.getOrNull()?.takeIf { it.isValid }

    // ------------------------------------------------------------------ ações

    fun pause(id: String) = withHandle(id) { h ->
        h.unsetFlags(TorrentFlags.AUTO_MANAGED)
        h.pause()
        h.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
        pendingResume.incrementAndGet()
    }

    fun resume(id: String) = withHandle(id) { h ->
        errors.remove(id)
        h.setFlags(TorrentFlags.AUTO_MANAGED)
        h.resume()
    }

    fun pauseAll() = allHandles().forEach { pause(it.key()) }

    fun resumeAll() = allHandles().forEach { resume(it.key()) }

    fun remove(id: String, deleteFiles: Boolean) {
        val h = findById(id) ?: return
        removed += id
        runCatching {
            if (deleteFiles) session.remove(h, SessionHandle.DELETE_FILES) else session.remove(h)
        }
        File(resumeDir, "$id.resume").delete()
        addedAt.remove(id)
        webSeeds.remove(id)
        errors.remove(id)
        saveMeta()
        scope.launch { refresh() }
    }

    fun recheck(id: String) = withHandle(id) { h ->
        errors.remove(id)
        h.forceRecheck()
    }

    fun reannounce(id: String) = withHandle(id) { h -> h.forceReannounce() }

    fun setSequential(id: String, enabled: Boolean) = withHandle(id) { h ->
        if (enabled) h.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD) else h.unsetFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)
        scope.launch { refresh() }
    }

    fun files(id: String): List<TorrentFileItem> {
        val h = findById(id) ?: return emptyList()
        val ti = runCatching { h.torrentFile() }.getOrNull() ?: return emptyList()
        val fs = ti.files()
        val progress = runCatching { h.fileProgress(TorrentHandle.PIECE_GRANULARITY) }.getOrNull()
        val priorities = runCatching { h.filePriorities() }.getOrNull()
        return (0 until fs.numFiles())
            .filterNot { fs.padFileAt(it) }
            .map { i ->
                TorrentFileItem(
                    index = i,
                    path = fs.filePath(i),
                    size = fs.fileSize(i),
                    downloaded = progress?.getOrNull(i) ?: 0,
                    wanted = priorities?.getOrNull(i)?.let { it != Priority.IGNORE } ?: true,
                )
            }
    }

    fun setFileWanted(id: String, index: Int, wanted: Boolean) = withHandle(id) { h ->
        h.filePriority(index, if (wanted) Priority.DEFAULT else Priority.IGNORE)
    }

    fun setAllFilesWanted(id: String, wanted: Boolean) = withHandle(id) { h ->
        val n = runCatching { h.torrentFile()?.numFiles() }.getOrNull() ?: return@withHandle
        h.prioritizeFiles(Array(n) { if (wanted) Priority.DEFAULT else Priority.IGNORE })
    }

    fun magnetOf(id: String): String? = findById(id)?.let { runCatching { it.makeMagnetUri() }.getOrNull() }

    // ------------------------------------------------------------------ alertas

    private fun onAlert(alert: Alert<*>) {
        when (alert) {
            is AddTorrentAlert -> {
                val ec = alert.error()
                if (ec.isError) {
                    _events.tryEmit(EngineEvent.Error("Torrent", ec.message))
                    return
                }
                val h = alert.handle()
                val id = h.key()
                if (id in pendingSequential) {
                    pendingSequential -= id
                    h.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)
                }
                addedAt.putIfAbsent(id, System.currentTimeMillis())
                webSeeds[id]?.let { seeds ->
                    val current = runCatching { h.urlSeeds() }.getOrDefault(emptyList()).toSet()
                    seeds.filterNot { it in current }.forEach { runCatching { h.addUrlSeed(it) } }
                }
                requestResume(h)
                _events.tryEmit(EngineEvent.Added(displayName(h, id)))
                scope.launch { refresh() }
            }

            is MetadataReceivedAlert -> requestResume(alert.handle())

            is TorrentFinishedAlert -> {
                val h = alert.handle()
                val id = h.key()
                requestResume(h)
                if (seenIncomplete.remove(id)) {
                    if (!settingsStore.current.seedAfterFinish) {
                        h.unsetFlags(TorrentFlags.AUTO_MANAGED)
                        h.pause()
                    }
                    _events.tryEmit(EngineEvent.Finished(displayName(h, id)))
                }
            }

            is SaveResumeDataAlert -> {
                pendingResume.decrementAndGet()
                val h = alert.handle()
                val id = h.key()
                if (id in removed) return
                runCatching {
                    val data = AddTorrentParams.writeResumeDataBuf(alert.params())
                    val target = File(resumeDir, "$id.resume")
                    val tmp = File(resumeDir, "$id.resume.tmp")
                    tmp.writeBytes(data)
                    if (!tmp.renameTo(target)) {
                        target.delete()
                        tmp.renameTo(target)
                    }
                }
            }

            is SaveResumeDataFailedAlert -> pendingResume.decrementAndGet()

            is TorrentErrorAlert -> {
                val h = alert.handle()
                val id = h.key()
                val msg = alert.error().message.ifBlank { "Erro desconhecido" }
                errors[id] = msg
                _events.tryEmit(EngineEvent.Error(displayName(h, id), msg))
            }

            is FileErrorAlert -> {
                val h = alert.handle()
                val id = h.key()
                val msg = "${alert.error().message} (${alert.filename().substringAfterLast('/').substringAfterLast('\\')})"
                errors[id] = msg
                _events.tryEmit(EngineEvent.Error(displayName(h, id), msg))
            }
        }
    }

    private fun requestResume(h: TorrentHandle) {
        if (!h.isValid) return
        pendingResume.incrementAndGet()
        h.saveResumeData(TorrentHandle.SAVE_INFO_DICT)
    }

    private fun saveAllResume(onlyIfModified: Boolean) {
        for (h in allHandles()) {
            if (!h.isValid) continue
            if (onlyIfModified && !h.needSaveResumeData()) continue
            requestResume(h)
        }
    }

    private fun restore() {
        val files = resumeDir.listFiles { f -> f.isFile && f.name.endsWith(".resume") } ?: return
        for (f in files) {
            runCatching {
                val ec = error_code()
                val atp = libtorrent.read_resume_data_ex(Vectors.bytes2byte_vector(f.readBytes()), ec)
                if (ec.value() != 0) error(ec.message())
                handle.asyncAddTorrent(AddTorrentParams(atp))
            }.onFailure { f.renameTo(File(f.path + ".bad")) }
        }
    }

    // ------------------------------------------------------------------ resgate por HTTP

    /**
     * Se um download com fontes HTTP fica parado com partes que nenhum par tem,
     * busca essas partes direto por HTTP (ver [WebSeedFetcher]).
     */
    private fun rescueStalledPieces() {
        val now = System.currentTimeMillis()
        for (h in allHandles()) {
            val id = h.key()
            val seeds = webSeeds[id] ?: runCatching { h.urlSeeds() }.getOrNull()?.takeIf { it.isNotEmpty() }
            val st = h.status()
            val downloading = st.state() == TorrentStatus.State.DOWNLOADING && st.hasMetadata() &&
                !h.flags.and_(TorrentFlags.PAUSED).non_zero()
            if (seeds.isNullOrEmpty() || !downloading) {
                stalledSince.remove(id)
                lastDone.remove(id)
                continue
            }
            // "Parado" = nada novo baixado há 30s (a taxa exibida demora a cair).
            val done = st.totalWantedDone()
            if (lastDone.put(id, done) != done) stalledSince[id] = now
            val since = stalledSince.getOrPut(id) { now }
            if (now - since < 30_000 || id in rescuing) continue
            val ti = h.torrentFile() ?: continue
            val avail = runCatching { h.pieceAvailability() }.getOrNull() ?: continue
            val inQueue = runCatching { h.downloadQueue.map { it.pieceIndex() }.toSet() }.getOrDefault(emptySet())
            val pieces = (0 until ti.numPieces()).filter { p ->
                !h.havePiece(p) && avail.getOrElse(p) { 0 } == 0 && p !in inQueue &&
                    h.piecePriority(p) != Priority.IGNORE && (rescueFailures["$id:$p"] ?: 0) < 3
            }.take(16)
            if (pieces.isEmpty()) continue
            rescuing += id
            scope.launch(Dispatchers.IO) {
                try {
                    for (p in pieces) {
                        if (!h.isValid || id in removed) break
                        val data = webFetcher.fetchPiece(ti, p, seeds)
                        if (data == null) {
                            rescueFailures.merge("$id:$p", 1, Int::plus)
                            continue
                        }
                        // O libtorrent confere o hash; se não bater, a parte volta a faltar.
                        runCatching { h.addPiece(p, data) }
                        rescueFailures.merge("$id:$p", 1, Int::plus)
                    }
                } finally {
                    rescuing -= id
                    stalledSince[id] = System.currentTimeMillis()
                }
            }
        }
    }

    // ------------------------------------------------------------------ estado

    private fun refresh() {
        if (!started) return
        val items = allHandles().mapNotNull { h -> runCatching { toItem(h) }.getOrNull() }
            .sortedByDescending { it.addedAt }
        _torrents.value = items
        _stats.value = SessionStats(
            downloadRate = items.sumOf { it.downloadRate },
            uploadRate = items.sumOf { it.uploadRate },
            active = items.count { it.state == TorrentState.DOWNLOADING || it.state == TorrentState.METADATA },
            total = items.size,
            dhtNodes = runCatching { session.dhtNodes() }.getOrDefault(0),
        )
    }

    private fun toItem(h: TorrentHandle): TorrentItem {
        val st = h.status()
        val id = st.infoHashes.key()
        val flags = h.flags
        val paused = flags.and_(TorrentFlags.PAUSED).non_zero()
        val autoManaged = flags.and_(TorrentFlags.AUTO_MANAGED).non_zero()
        val sequential = flags.and_(TorrentFlags.SEQUENTIAL_DOWNLOAD).non_zero()
        val error = errors[id] ?: st.errorCode()?.takeIf { it.isError }?.message
        val hasMetadata = st.hasMetadata()
        val progress = if (hasMetadata) st.progress() else 0f

        val state = when {
            error != null -> TorrentState.ERROR
            paused && !autoManaged -> TorrentState.PAUSED
            st.state() == TorrentStatus.State.CHECKING_FILES ||
                st.state() == TorrentStatus.State.CHECKING_RESUME_DATA -> TorrentState.CHECKING
            paused -> TorrentState.QUEUED
            st.state() == TorrentStatus.State.DOWNLOADING_METADATA -> TorrentState.METADATA
            st.state() == TorrentStatus.State.DOWNLOADING -> TorrentState.DOWNLOADING
            st.isSeeding -> TorrentState.SEEDING
            else -> TorrentState.COMPLETED
        }
        if (state == TorrentState.DOWNLOADING || state == TorrentState.METADATA) seenIncomplete += id

        val wanted = st.totalWanted()
        val wantedDone = st.totalWantedDone()
        val downloadingNow = state == TorrentState.DOWNLOADING || state == TorrentState.METADATA
        val rate = if (downloadingNow) st.downloadPayloadRate().toLong() else 0L
        val eta = if (rate > 0 && wanted > wantedDone) (wanted - wantedDone) / rate else -1L
        val downloadedAll = maxOf(st.allTimeDownload(), wantedDone)
        val ratio = if (downloadedAll > 0) st.allTimeUpload().toFloat() / downloadedAll else 0f

        return TorrentItem(
            id = id,
            name = displayName(h, id),
            state = state,
            progress = progress,
            totalSize = if (hasMetadata) wanted else 0,
            downloaded = wantedDone,
            uploaded = st.allTimeUpload(),
            downloadRate = rate,
            uploadRate = if (state == TorrentState.PAUSED || state == TorrentState.ERROR) 0L else st.uploadPayloadRate().toLong(),
            peers = st.numPeers(),
            seeds = st.numSeeds(),
            etaSeconds = eta,
            ratio = ratio,
            savePath = h.savePath() ?: "",
            addedAt = addedAt[id] ?: (st.addedTime() * 1000),
            sequential = sequential,
            hasMetadata = hasMetadata,
            error = error,
        )
    }

    /** O status padrão não traz o nome; ele vem do próprio handle (ou do "dn" do magnet). */
    private fun displayName(h: TorrentHandle, id: String): String =
        runCatching { h.name }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: runCatching { h.torrentFile()?.name() }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "Torrent ${id.take(8)}…"

    // ------------------------------------------------------------------ utilitários

    private fun allHandles(): List<TorrentHandle> =
        if (!started) emptyList() else runCatching { handle.torrents() }.getOrDefault(emptyList()).filter { it.isValid }

    private fun findById(id: String): TorrentHandle? = allHandles().firstOrNull { it.key() == id }

    private inline fun withHandle(id: String, block: (TorrentHandle) -> Unit) {
        val h = findById(id) ?: return
        runCatching { block(h) }
    }

    private fun TorrentHandle.key(): String = status().infoHashes.key()

    /** Identificador estável: v1 quando existir (magnets btih), senão v2. */
    private fun InfoHash.key(): String = (if (hasV1()) v1 else best).toHex()

    private fun loadMeta() {
        if (!metaFile.isFile) return
        val p = Properties()
        runCatching { metaFile.inputStream().use { p.load(it) } }
        p.stringPropertyNames().forEach { k ->
            val v = p.getProperty(k)
            if (k.startsWith("ws.")) {
                webSeeds[k.removePrefix("ws.")] = v.split(' ').filter { it.isNotBlank() }
            } else {
                v.toLongOrNull()?.let { addedAt[k] = it }
            }
        }
    }

    @Synchronized
    private fun saveMeta() {
        val p = Properties()
        addedAt.forEach { (k, v) -> p[k] = v.toString() }
        webSeeds.forEach { (k, v) -> p["ws.$k"] = v.joinToString(" ") }
        runCatching { metaFile.outputStream().use { p.store(it, "Vortex") } }
    }
}
