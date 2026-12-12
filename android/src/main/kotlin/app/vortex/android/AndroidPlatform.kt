package app.vortex.android

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import app.vortex.Platform
import java.io.File

class AndroidPlatform(private val activity: ComponentActivity) : Platform {
    private val app = activity.application as VortexApplication
    private var pendingTorrent: ((String, ByteArray) -> Unit)? = null
    private var pendingDir: ((String) -> Unit)? = null

    private val openDocument = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val cb = pendingTorrent
        pendingTorrent = null
        if (uri != null && cb != null) {
            readUri(uri)?.let { cb(uri.lastPathSegment ?: "arquivo.torrent", it) }
        }
    }

    private val legacyPermission = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) deliverPublicDir()
    }

    private val manageStorage = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (hasStorageAccess()) deliverPublicDir()
    }

    val notificationPermission = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private var pendingApk: File? = null
    private val unknownSources = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val apk = pendingApk
        if (apk != null && canInstall()) {
            pendingApk = null
            launchInstaller(apk)
        }
    }

    override val updateAssetSuffix: String = "-android.apk"
    override val updateCacheDir: File get() = File(activity.cacheDir, "updates")

    private fun canInstall(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || activity.packageManager.canRequestPackageInstalls()

    override fun installUpdate(file: File) {
        if (canInstall()) {
            launchInstaller(file)
        } else {
            pendingApk = file
            unknownSources.launch(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}"))
            )
        }
    }

    private fun launchInstaller(file: File) {
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { activity.startActivity(intent) }
    }

    override val isDesktop = false
    override val versionName: String = BuildConfig.VERSION_NAME
    override val canOpenFolder = false

    override val defaultDownloadDir: File
        get() = if (hasStorageAccess()) app.publicDownloadDir else app.privateDownloadDir

    override val downloadDirHint: String
        get() = if (hasStorageAccess()) "Os arquivos ficam visíveis no app Arquivos, em Download/Vortex."
        else "Sem permissão de arquivos, os downloads ficam na pasta privada do app. Toque abaixo para salvar em Download/Vortex."

    fun hasStorageAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(activity, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                    PackageManager.PERMISSION_GRANTED
        }

    fun readUri(uri: Uri): ByteArray? = runCatching {
        activity.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    }.getOrNull()

    override fun openFolder(path: String) = Unit

    override fun openUrl(url: String) {
        runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    override fun pickTorrentFile(onResult: (name: String, bytes: ByteArray) -> Unit) {
        pendingTorrent = onResult
        openDocument.launch(arrayOf("application/x-bittorrent", "application/octet-stream", "*/*"))
    }

    override fun pickDownloadDir(current: String, onResult: (String) -> Unit) {
        pendingDir = onResult
        when {
            hasStorageAccess() -> deliverPublicDir()
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                val intent = Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:${activity.packageName}"),
                )
                runCatching { manageStorage.launch(intent) }
                    .onFailure { manageStorage.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
            }
            else -> legacyPermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    private fun deliverPublicDir() {
        val dir = app.publicDownloadDir
        dir.mkdirs()
        pendingDir?.invoke(dir.absolutePath)
        pendingDir = null
    }

    override fun notifyFinished(name: String) {
        val nm = activity.getSystemService(NotificationManager::class.java)
        val n = NotificationCompat.Builder(activity, TorrentService.CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_stat_vortex)
            .setContentTitle("Download concluído")
            .setContentText(name)
            .setColor(0xFF22D3EE.toInt())
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(name.hashCode(), n) }
    }
}
