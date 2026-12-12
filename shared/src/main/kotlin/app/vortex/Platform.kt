package app.vortex

import java.io.File

/** Recursos específicos de cada plataforma (desktop / Android). */
interface Platform {
    val isDesktop: Boolean
    val versionName: String
    val defaultDownloadDir: File
    val canOpenFolder: Boolean
    val downloadDirHint: String?

    fun openFolder(path: String)
    fun openUrl(url: String)
    fun pickTorrentFile(onResult: (name: String, bytes: ByteArray) -> Unit)
    fun pickDownloadDir(current: String, onResult: (String) -> Unit)
    fun notifyFinished(name: String) {}
}

const val REPO_URL = "https://github.com/Ald3b4r4n/Vortex"
