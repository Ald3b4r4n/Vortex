package app.vortex.android

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.vortex.core.CrashLog
import app.vortex.core.Magnet
import app.vortex.core.ReleaseAsset
import app.vortex.core.ReleaseInfo
import app.vortex.ui.AppState
import app.vortex.ui.PickedTorrent
import app.vortex.ui.Platform
import app.vortex.ui.VortexApp
import app.vortex.ui.components.SectionTitle
import app.vortex.ui.components.VortexCard
import app.vortex.ui.screens.SettingRow
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext

sealed interface Incoming {
    data class MagnetLink(val uri: String) : Incoming
    data class TorrentFile(val file: PickedTorrent) : Incoming
}

class MainActivity : ComponentActivity() {
    private val incoming = Channel<Incoming>(Channel.UNLIMITED)
    private var pendingTorrent: CompletableDeferred<Uri?>? = null
    private var pendingFolder: CompletableDeferred<Uri?>? = null
    private var appState: AppState? = null

    private val torrentPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        pendingTorrent?.complete(uri)
    }
    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        pendingFolder?.complete(uri)
    }
    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    private val app get() = application as VortexApplication

    private val platform = object : Platform {
        override val appVersion: String = BuildConfig.VERSION_NAME
        override val isDesktop = false
        override val supportsFolderPicker = true

        override suspend fun pickTorrentFile(): PickedTorrent? {
            val deferred = CompletableDeferred<Uri?>()
            pendingTorrent = deferred
            torrentPicker.launch("*/*")
            val uri = deferred.await() ?: return null
            return withContext(Dispatchers.IO) { readTorrent(uri) }
        }

        override suspend fun pickFolder(initial: String): String? {
            val deferred = CompletableDeferred<Uri?>()
            pendingFolder = deferred
            folderPicker.launch(null)
            val uri = deferred.await() ?: return null
            val path = treeUriToPath(uri)
            if (path == null) {
                appState?.message("Escolha uma pasta do armazenamento interno", long = true)
                return null
            }
            if (!canWriteAnywhere() && !path.startsWith(downloadsDir().absolutePath)) {
                appState?.message("Para usar pastas fora de Downloads, permita o acesso a todos os arquivos em Ajustes", long = true)
            }
            return path
        }

        override fun openFolder(path: String) {
            val base = Environment.getExternalStorageDirectory().absolutePath
            val relative = path.removePrefix(base).trimStart('/')
            val docUri = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$relative")
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(docUri, DocumentsContract.Document.MIME_TYPE_DIR)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            runCatching { startActivity(intent) }.onFailure {
                appState?.message("Os arquivos estão em $path", long = true)
            }
        }

        override fun takeCrashReport(): String? =
            CrashLog.take((application as VortexApplication).crashFile) ?: nativeCrashReport()

        override fun imageResource(name: String): ImageBitmap? = runCatching {
            assets.open(name).use { BitmapFactory.decodeStream(it).asImageBitmap() }
        }.getOrNull()

        override val updateDir: File get() = File(cacheDir, "updates").apply { mkdirs() }

        override fun pickUpdateAsset(release: ReleaseInfo): ReleaseAsset? = release.asset { it.endsWith(".apk") }

        override fun verifyUpdate(file: File) = verifyApk(file)

        override fun canInstallUpdates(): Boolean = packageManager.canRequestPackageInstalls()

        override fun requestInstallPermission() {
            runCatching {
                startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            }
        }

        override fun installUpdate(file: File) {
            val uri = FileProvider.getUriForFile(this@MainActivity, "$packageName.files", file)
            startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }

        override fun clipboardText(): String? = runCatching {
            val cm = getSystemService(ClipboardManager::class.java)
            cm.primaryClip?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString()
        }.getOrNull()

        override fun copyToClipboard(text: String) {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("magnet", text))
        }

        @Composable
        override fun ExtraSettings(state: AppState) {
            if (Build.VERSION.SDK_INT < 30) return
            var granted by remember { mutableStateOf(canWriteAnywhere()) }
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = canWriteAnywhere() }
            Column {
                SectionTitle("Armazenamento")
                VortexCard(Modifier.fillMaxWidth()) {
                    SettingRow(
                        "Acesso a todas as pastas",
                        if (granted) {
                            "Permitido: você pode salvar em qualquer pasta."
                        } else {
                            "Sem esta permissão o Vortex salva apenas dentro de Downloads."
                        },
                    ) {
                        if (!granted) {
                            FilledTonalButton(onClick = {
                                runCatching {
                                    startActivity(
                                        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")),
                                    )
                                }
                            }) { Text("Permitir") }
                        }
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        TorrentService.start(this)
        requestPermissionsIfNeeded()
        handleIntent(intent)

        onBackPressedDispatcher.addCallback(this) {
            if (appState?.onBack() != true) {
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
                isEnabled = true
            }
        }

        setContent {
            val scope = rememberCoroutineScope()
            val state = remember { AppState(app.engine, app.settings, platform, scope).also { appState = it } }
            LaunchedEffect(Unit) {
                for (item in incoming) {
                    when (item) {
                        is Incoming.MagnetLink -> state.openMagnet(item.uri)
                        is Incoming.TorrentFile -> state.openTorrent(item.file)
                    }
                }
            }
            VortexApp(state)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val data = intent.data ?: return
                if (data.scheme.equals("magnet", true)) {
                    incoming.trySend(Incoming.MagnetLink(data.toString()))
                } else {
                    Thread {
                        readTorrent(data)?.let { incoming.trySend(Incoming.TorrentFile(it)) }
                    }.start()
                }
            }
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim() ?: return
                val magnet = Regex("magnet:\\?[^\\s]+").find(text)?.value ?: Magnet.normalize(text) ?: return
                incoming.trySend(Incoming.MagnetLink(magnet))
            }
        }
        intent.action = null
    }

    private fun readTorrent(uri: Uri): PickedTorrent? = runCatching {
        val name = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: uri.lastPathSegment ?: "arquivo.torrent"
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (bytes.size > 50 * 1024 * 1024) return null
        PickedTorrent(name, bytes)
    }.getOrNull()

    private fun requestPermissionsIfNeeded() {
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT <= 29) add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isNotEmpty()) permissionRequest.launch(needed.toTypedArray())
    }

    /**
     * Quedas no código nativo (libtorrent) não passam pelo tratador do Java:
     * o Android guarda o motivo, que mostramos uma vez.
     */
    private fun nativeCrashReport(): String? {
        if (Build.VERSION.SDK_INT < 30) return null
        return runCatching {
            val am = getSystemService(android.app.ActivityManager::class.java)
            val last = am.getHistoricalProcessExitReasons(packageName, 0, 1).firstOrNull() ?: return null
            val prefs = getSharedPreferences("crash", MODE_PRIVATE)
            if (last.timestamp <= prefs.getLong("seen", 0L)) return null
            prefs.edit().putLong("seen", last.timestamp).apply()
            val reason = when (last.reason) {
                android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "Falha no código nativo (libtorrent)"
                android.app.ApplicationExitInfo.REASON_CRASH -> "Erro não tratado"
                android.app.ApplicationExitInfo.REASON_ANR -> "O app parou de responder (ANR)"
                android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "Fechado por falta de memória"
                else -> return null
            }
            val time = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT).format(java.util.Date(last.timestamp))
            "Vortex ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · " +
                "${Build.MANUFACTURER} ${Build.MODEL}\n$time\n\n$reason\n${last.description.orEmpty()}\n" +
                "status=${last.status} importance=${last.importance} pss=${last.pss / 1024} MB rss=${last.rss / 1024} MB"
        }.getOrNull()
    }

    /** O APK baixado precisa ser deste app e ter a mesma assinatura do instalado. */
    private fun verifyApk(apk: File) {
        // Antes do Android 9 não há signingInfo; o próprio instalador recusa assinatura diferente.
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else 0
        val archive = packageManager.getPackageArchiveInfo(apk.path, flags)
            ?: run { apk.delete(); throw IOException("O arquivo baixado não é um APK válido") }
        if (archive.packageName != packageName) {
            apk.delete()
            throw IOException("O APK é de outro aplicativo")
        }
        val a = signatures(archive)
        val b = signatures(packageManager.getPackageInfo(packageName, flags))
        if (a.isNotEmpty() && b.isNotEmpty() && a != b) {
            apk.delete()
            throw IOException("Assinatura diferente da instalada: atualização recusada")
        }
    }

    private fun signatures(info: PackageInfo): Set<String> {
        if (Build.VERSION.SDK_INT < 28) return emptySet()
        val signing = info.signingInfo ?: return emptySet()
        val sigs = if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory
        return sigs.orEmpty().map { s ->
            MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    private fun downloadsDir(): File = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)

    private fun canWriteAnywhere(): Boolean =
        Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager()

    /** content://…/tree/primary:Download/Filmes -> /storage/emulated/0/Download/Filmes */
    private fun treeUriToPath(uri: Uri): String? {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return null
        val (volume, rel) = docId.split(':', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        if (!volume.equals("primary", true)) return null
        return File(Environment.getExternalStorageDirectory(), rel).absolutePath
    }
}
