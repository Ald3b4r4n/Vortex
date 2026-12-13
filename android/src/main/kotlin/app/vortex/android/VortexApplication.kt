package app.vortex.android

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Environment
import app.vortex.core.SettingsStore
import app.vortex.core.TorrentEngine
import java.io.File
import kotlin.concurrent.thread

class VortexApplication : Application() {
    lateinit var settings: SettingsStore
        private set
    lateinit var engine: TorrentEngine
        private set

    override fun onCreate() {
        super.onCreate()
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        settings = SettingsStore(File(filesDir, "settings.properties"), File(downloads, "Vortex").absolutePath)
        // I/O POSIX: o mmap do libtorrent não se dá bem com o armazenamento compartilhado (FUSE).
        engine = TorrentEngine(filesDir, settings, BuildConfig.VERSION_NAME, posixDiskIo = true)
        createChannels()
        thread(name = "vortex-start") { engine.start() }
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ACTIVE, "Transferências", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Progresso dos downloads em andamento"
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_DONE, "Downloads concluídos", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Aviso quando um download termina"
            },
        )
    }

    companion object {
        const val CHANNEL_ACTIVE = "vortex.active"
        const val CHANNEL_DONE = "vortex.done"
    }
}
