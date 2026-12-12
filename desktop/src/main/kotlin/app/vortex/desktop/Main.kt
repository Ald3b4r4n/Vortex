package app.vortex.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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
import app.vortex.core.SettingsStore
import app.vortex.core.TorrentEngine
import app.vortex.ui.AppState
import app.vortex.ui.VortexApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.awt.Dimension
import java.io.File
import javax.swing.UIManager
import kotlin.system.exitProcess

private fun appDataDir(): File {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    val base = when {
        "win" in os -> System.getenv("APPDATA")?.let(::File) ?: File(System.getProperty("user.home"), "AppData/Roaming")
        "mac" in os -> File(System.getProperty("user.home"), "Library/Application Support")
        else -> System.getenv("XDG_DATA_HOME")?.let(::File) ?: File(System.getProperty("user.home"), ".local/share")
    }
    return File(base, "Vortex").apply { mkdirs() }
}

private fun appVersion(): String =
    System.getProperty("jpackage.app-version")
        ?: DesktopPlatform::class.java.`package`?.implementationVersion
        ?: "dev"

fun main(args: Array<String>) {
    runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }

    val dataDir = appDataDir()
    NativeLoader.load(dataDir)

    val settings = SettingsStore(File(dataDir, "settings.properties"))
    val engine = TorrentEngine(dataDir, settings)
    engine.start()

    val platform = DesktopPlatform(appVersion(), dataDir)
    val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val state = AppState(engine, settings, platform, uiScope)

    val icon = DesktopPlatform::class.java.getResourceAsStream("/vortex.png")?.use {
        BitmapPainter(org.jetbrains.skia.Image.makeFromEncoded(it.readBytes()).toComposeImageBitmap())
    }

    application(exitProcessOnExit = false) {
        val trayState = rememberTrayState()
        val windowState = rememberWindowState(
            size = DpSize(1180.dp, 760.dp),
            position = WindowPosition(Alignment.Center),
        )
        val quit: () -> Unit = {
            engine.shutdown()
            exitApplication()
        }

        if (icon != null) {
            Tray(
                icon = icon,
                state = trayState,
                tooltip = "Vortex",
                menu = {
                    Item("Adicionar torrent", onClick = { state.showAddDialog = true })
                    Item("Pausar todos", onClick = { engine.pauseAll() })
                    Item("Retomar todos", onClick = { engine.resumeAll() })
                    Separator()
                    Item("Sair", onClick = quit)
                },
            )
        }
        platform.onQuitForUpdate = quit
        platform.notifier = { name -> trayState.sendNotification(Notification("Download concluído", name)) }

        Window(
            onCloseRequest = quit,
            state = windowState,
            title = "Vortex",
            icon = icon,
        ) {
            remember {
                window.minimumSize = Dimension(400, 560)
                platform.window = window
                true
            }
            LaunchedEffect(Unit) {
                args.forEach { arg ->
                    when {
                        arg.startsWith("magnet:", ignoreCase = true) -> state.addMagnet(arg)
                        arg.endsWith(".torrent", ignoreCase = true) ->
                            runCatching { File(arg).readBytes() }.onSuccess { state.addTorrentBytes(it) }
                    }
                }
            }
            VortexApp(state)
        }
    }
    exitProcess(0)
}
