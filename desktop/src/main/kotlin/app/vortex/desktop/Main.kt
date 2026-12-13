package app.vortex.desktop

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import app.vortex.core.EngineEvent
import app.vortex.core.CrashLog
import app.vortex.core.Magnet
import app.vortex.core.ReleaseAsset
import app.vortex.core.ReleaseInfo
import app.vortex.core.SettingsStore
import app.vortex.core.TorrentEngine
import app.vortex.ui.AppState
import app.vortex.ui.PickedTorrent
import app.vortex.ui.Platform
import app.vortex.ui.VortexApp
import app.vortex.ui.components.SectionTitle
import app.vortex.ui.components.VortexCard
import app.vortex.ui.screens.SettingRow
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.io.File
import javax.imageio.ImageIO
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.UIManager
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withContext

private val incoming = Channel<String>(Channel.UNLIMITED)

class DesktopPlatform : Platform {
    override val appVersion: String = BuildInfo.VERSION
    override val isDesktop = true
    override val supportsFolderPicker = true
    var frame: Frame? = null
    var onQuit: () -> Unit = {}

    override fun imageResource(name: String): ImageBitmap? = runCatching {
        DesktopPlatform::class.java.getResourceAsStream("/$name")?.use { ImageIO.read(it).toComposeImageBitmap() }
    }.getOrNull()

    override fun takeCrashReport(): String? = CrashLog.take(File(Paths.dataDir, "last-crash.txt"))

    override val updateDir: File get() = File(Paths.dataDir, "updates").apply { mkdirs() }

    /** Só a versão instalada no Windows se atualiza sozinha (o instalador substitui a instalação). */
    override fun pickUpdateAsset(release: ReleaseInfo): ReleaseAsset? =
        if (Paths.isWindows && MagnetAssociation.appExe != null) release.asset { it.endsWith("-windows-setup.exe") } else null

    override fun installUpdate(file: File) {
        ProcessBuilder(file.absolutePath).directory(file.parentFile).start()
        onQuit()
    }

    override suspend fun pickTorrentFile(): PickedTorrent? = withContext(Dispatchers.Main) {
        val dialog = FileDialog(frame, "Abrir arquivo .torrent", FileDialog.LOAD)
        dialog.file = "*.torrent"
        dialog.setFilenameFilter { _, name -> name.endsWith(".torrent", ignoreCase = true) }
        dialog.isVisible = true
        val name = dialog.file ?: return@withContext null
        val file = File(dialog.directory, name)
        withContext(Dispatchers.IO) { runCatching { PickedTorrent(file.name, file.readBytes()) }.getOrNull() }
    }

    override suspend fun pickFolder(initial: String): String? = withContext(Dispatchers.Main) {
        val chooser = JFileChooser(File(initial).takeIf { it.isDirectory } ?: File(System.getProperty("user.home")))
        chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        chooser.dialogTitle = "Escolher pasta de downloads"
        chooser.approveButtonText = "Selecionar"
        if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) chooser.selectedFile.absolutePath else null
    }

    override fun openFolder(path: String) {
        thread {
            val dir = File(path).takeIf { it.exists() } ?: File(path).parentFile
            if (Paths.isWindows) {
                ProcessBuilder("explorer.exe", dir.absolutePath).start()
            } else {
                Desktop.getDesktop().open(dir)
            }
        }
    }

    override fun clipboardText(): String? = runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
    }.getOrNull()

    override fun copyToClipboard(text: String) {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
    }

    @Composable
    override fun ExtraSettings(state: AppState) {
        if (!Paths.isWindows) return
        Column {
            SectionTitle("Integração com o Windows")
            VortexCard(Modifier.fillMaxWidth()) {
                SettingRow(
                    "Abrir links magnet com o Vortex",
                    if (MagnetAssociation.appExe != null) {
                        "Links magnet do navegador passam a abrir direto no Vortex."
                    } else {
                        "Disponível na versão instalada do Vortex."
                    },
                ) {
                    FilledTonalButton(
                        enabled = MagnetAssociation.appExe != null,
                        onClick = {
                            MagnetAssociation.register()
                                .onSuccess { state.message("Vortex definido para links magnet") }
                                .onFailure { state.message("Falha ao registrar: ${it.message}", long = true) }
                        },
                    ) { Text("Associar") }
                }
            }
        }
    }
}

/** Converte argumento recebido (linha de comando / outra instância) em ação na interface. */
private fun dispatchArg(state: AppState, arg: String) {
    val a = arg.trim().removeSurrounding("\"")
    when {
        a == "--show" -> Unit
        Magnet.looksLikeMagnet(a) && a.startsWith("magnet:", true) -> state.openMagnet(a)
        a.endsWith(".torrent", true) && File(a).isFile -> state.openTorrent(PickedTorrent(File(a).name, File(a).readBytes()))
    }
}

@OptIn(ExperimentalComposeUiApi::class)
fun main(args: Array<String>) {
    val instance = SingleInstance()
    if (!instance.acquire(args.toList())) return
    args.forEach { incoming.trySend(it) }
    CrashLog.install(
        File(Paths.dataDir, "last-crash.txt"),
        "Vortex ${BuildInfo.VERSION} · ${System.getProperty("os.name")} ${System.getProperty("os.version")} · Java ${System.getProperty("java.version")}",
    )

    runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
    NativeLoader.load()

    val settings = SettingsStore(File(Paths.dataDir, "settings.properties"), Paths.defaultDownloads)
    val engine = TorrentEngine(Paths.dataDir, settings, BuildInfo.VERSION)
    engine.start()
    Runtime.getRuntime().addShutdownHook(Thread { runCatching { engine.stop(2_000) } })

    val icon = BitmapPainter(ImageIO.read(DesktopPlatform::class.java.getResourceAsStream("/vortex.png")).toComposeImageBitmap())
    val platform = DesktopPlatform()

    application(exitProcessOnExit = true) {
        val scope = rememberCoroutineScope()
        val state = remember { AppState(engine, settings, platform, scope) }
        val windowState = rememberWindowState(size = DpSize(1280.dp, 820.dp), position = WindowPosition.PlatformDefault)
        val trayState = rememberTrayState()

        fun quit() {
            instance.release()
            engine.stop()
            exitApplication()
        }
        platform.onQuit = { quit() }

        LaunchedEffect(Unit) {
            instance.listen { incoming.trySend(it) }
            for (arg in incoming) {
                runCatching { dispatchArg(state, arg) }
                SwingUtilities.invokeLater {
                    platform.frame?.let { f ->
                        if (f.state == Frame.ICONIFIED) f.state = Frame.NORMAL
                        f.toFront()
                        f.requestFocus()
                    }
                }
            }
        }
        LaunchedEffect(Unit) {
            engine.events.collect { e ->
                if (e is EngineEvent.Finished && settings.current.notifyOnFinish) {
                    trayState.sendNotification(Notification("Download concluído", e.name, Notification.Type.Info))
                }
            }
        }

        Tray(
            icon = icon,
            state = trayState,
            tooltip = "Vortex",
            onAction = { platform.frame?.let { it.state = Frame.NORMAL; it.toFront() } },
            menu = {
                Item("Abrir Vortex", onClick = { platform.frame?.let { it.state = Frame.NORMAL; it.toFront() } })
                Item("Pausar tudo", onClick = { engine.pauseAll() })
                Item("Retomar tudo", onClick = { engine.resumeAll() })
                Separator()
                Item("Sair", onClick = { quit() })
            },
        )

        Window(
            onCloseRequest = { quit() },
            state = windowState,
            title = "Vortex",
            icon = icon,
            onKeyEvent = { false },
        ) {
            DisposableEffect(Unit) {
                platform.frame = window
                window.minimumSize = java.awt.Dimension(420, 600)
                onDispose { platform.frame = null }
            }
            val dropTarget = remember {
                object : DragAndDropTarget {
                    override fun onDrop(event: DragAndDropEvent): Boolean {
                        val t = event.awtTransferable
                        return runCatching {
                            when {
                                t.isDataFlavorSupported(DataFlavor.javaFileListFlavor) -> {
                                    @Suppress("UNCHECKED_CAST")
                                    val files = t.getTransferData(DataFlavor.javaFileListFlavor) as List<File>
                                    files.filter { it.name.endsWith(".torrent", true) }.forEach { incoming.trySend(it.absolutePath) }
                                    true
                                }
                                t.isDataFlavorSupported(DataFlavor.stringFlavor) -> {
                                    val text = (t.getTransferData(DataFlavor.stringFlavor) as String).trim()
                                    if (Magnet.looksLikeMagnet(text)) state.openMagnet(Magnet.normalize(text)!!)
                                    true
                                }
                                else -> false
                            }
                        }.getOrDefault(false)
                    }
                }
            }
            Box(Modifier.fillMaxSize().dragAndDropTarget(shouldStartDragAndDrop = { true }, target = dropTarget)) {
                VortexApp(state)
            }
        }
    }
}
