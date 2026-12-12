package app.vortex.desktop

import app.vortex.Platform
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.net.URI
import javax.swing.JFileChooser

class DesktopPlatform(private val version: String, dataDir: File) : Platform {
    var window: Frame? = null
    var notifier: ((String) -> Unit)? = null
    var onQuitForUpdate: (() -> Unit)? = null
    private val os = System.getProperty("os.name").orEmpty().lowercase()

    override val updateAssetSuffix: String? = when {
        version == "dev" -> null
        "win" in os -> "-windows-setup.exe"
        "linux" in os -> "-linux-amd64.deb"
        else -> null
    }
    override val updateCacheDir: File = File(dataDir, "updates")

    override fun installUpdate(file: File) {
        if ("win" in os) {
            runCatching { ProcessBuilder(file.absolutePath).start() }
                .onSuccess { onQuitForUpdate?.invoke() }
                .onFailure { openFolder(file.parent) }
        } else {
            Thread { runCatching { Desktop.getDesktop().open(file) }.onFailure { openFolder(file.parent) } }.start()
        }
    }

    override val isDesktop = true
    override val versionName = version
    override val defaultDownloadDir: File = File(System.getProperty("user.home"), "Downloads${File.separator}Vortex")
    override val canOpenFolder = Desktop.isDesktopSupported()
    override val downloadDirHint: String? = null

    override fun openFolder(path: String) {
        Thread {
            runCatching {
                val f = File(path)
                f.mkdirs()
                Desktop.getDesktop().open(f)
            }
        }.start()
    }

    override fun openUrl(url: String) {
        Thread { runCatching { Desktop.getDesktop().browse(URI(url)) } }.start()
    }

    override fun pickTorrentFile(onResult: (name: String, bytes: ByteArray) -> Unit) {
        val dialog = FileDialog(window, "Abrir arquivo .torrent", FileDialog.LOAD)
        dialog.file = "*.torrent"
        dialog.setFilenameFilter { _, name -> name.endsWith(".torrent", ignoreCase = true) }
        dialog.isVisible = true
        val name = dialog.file ?: return
        val file = File(dialog.directory, name)
        runCatching { file.readBytes() }.onSuccess { onResult(name, it) }
    }

    override fun pickDownloadDir(current: String, onResult: (String) -> Unit) {
        val chooser = JFileChooser(File(current).takeIf { it.exists() } ?: defaultDownloadDir.parentFile)
        chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        chooser.dialogTitle = "Escolher pasta de downloads"
        if (chooser.showOpenDialog(window) == JFileChooser.APPROVE_OPTION) {
            onResult(chooser.selectedFile.absolutePath)
        }
    }

    override fun notifyFinished(name: String) {
        notifier?.invoke(name)
    }
}
