package app.vortex.android

import android.app.Application
import android.os.Environment
import app.vortex.core.SettingsStore
import app.vortex.core.TorrentEngine
import java.io.File

class VortexApplication : Application() {
    lateinit var settings: SettingsStore
        private set

    private var _engine: TorrentEngine? = null

    val engine: TorrentEngine
        @Synchronized get() {
            val current = _engine
            if (current != null && current.isRunning) return current
            val created = TorrentEngine(filesDir, settings)
            created.start()
            _engine = created
            return created
        }

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(File(filesDir, "settings.properties"))
    }

    /** Pasta pública Download/Vortex (requer acesso a arquivos). */
    val publicDownloadDir: File
        get() = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Vortex")

    val privateDownloadDir: File
        get() = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(filesDir, "downloads")

    @Synchronized
    fun shutdownEngine() {
        _engine?.shutdown()
        _engine = null
    }
}
