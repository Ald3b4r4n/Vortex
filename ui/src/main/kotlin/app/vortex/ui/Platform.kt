package app.vortex.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import app.vortex.core.ReleaseAsset
import app.vortex.core.ReleaseInfo
import java.io.File

class PickedTorrent(val name: String, val bytes: ByteArray)

/** Recursos que dependem do sistema (arquivos, pastas, área de transferência, atualização). */
interface Platform {
    val appVersion: String
    val isDesktop: Boolean
    val supportsFolderPicker: Boolean

    suspend fun pickTorrentFile(): PickedTorrent?
    suspend fun pickFolder(initial: String): String?
    fun openFolder(path: String)
    fun clipboardText(): String?
    fun copyToClipboard(text: String)

    /** Erro que fechou o app na última vez (lido uma única vez), ou null. */
    fun takeCrashReport(): String? = null

    /** Imagem empacotada com o app (ex.: foto da tela Sobre). */
    fun imageResource(name: String): ImageBitmap?

    // ---- Atualização automática pelo GitHub Releases

    /** Pasta temporária dos downloads de atualização. */
    val updateDir: File

    /** Pacote desta plataforma na release, ou null quando a atualização é manual (ex.: versão portátil). */
    fun pickUpdateAsset(release: ReleaseInfo): ReleaseAsset?

    /** Conferências extras do arquivo baixado (pacote, assinatura). Lança exceção se inválido. */
    fun verifyUpdate(file: File) {}

    fun canInstallUpdates(): Boolean = true
    fun requestInstallPermission() {}

    /** Abre o instalador. No desktop o app se encerra para o instalador substituir os arquivos. */
    fun installUpdate(file: File)

    /** Itens extras na tela de configurações (ex.: associar links magnet no Windows). */
    @Composable
    fun ExtraSettings(state: AppState) {
    }
}
