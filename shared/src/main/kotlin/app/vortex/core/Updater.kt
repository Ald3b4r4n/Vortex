package app.vortex.core

import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val version: String,
    val notes: String,
    val pageUrl: String,
    val assetName: String,
    val assetUrl: String,
    val assetSize: Long,
)

/**
 * Verifica a última versão publicada nas Releases do GitHub e baixa o instalador
 * adequado à plataforma (APK no Android, setup .exe no Windows, .deb no Linux).
 */
class Updater(private val repo: String, private val assetSuffix: String) {

    fun latest(): UpdateInfo? {
        val json = httpGet("https://api.github.com/repos/$repo/releases/latest") ?: return null
        @Suppress("UNCHECKED_CAST")
        val root = MiniJson.parse(json) as? Map<String, Any?> ?: return null
        val tag = (root["tag_name"] as? String)?.removePrefix("v") ?: return null
        @Suppress("UNCHECKED_CAST")
        val assets = root["assets"] as? List<Map<String, Any?>> ?: emptyList()
        val asset = assets.firstOrNull { (it["name"] as? String)?.endsWith(assetSuffix, ignoreCase = true) == true }
            ?: return null
        return UpdateInfo(
            version = tag,
            notes = (root["body"] as? String).orEmpty(),
            pageUrl = root["html_url"] as? String ?: "https://github.com/$repo/releases/latest",
            assetName = asset["name"] as String,
            assetUrl = asset["browser_download_url"] as String,
            assetSize = (asset["size"] as? Number)?.toLong() ?: -1L,
        )
    }

    /** Retorna a atualização somente se for mais nova que [currentVersion]. */
    fun check(currentVersion: String): UpdateInfo? {
        val info = latest() ?: return null
        return if (isNewer(info.version, currentVersion)) info else null
    }

    fun download(info: UpdateInfo, dir: File, onProgress: (Float) -> Unit): File {
        dir.mkdirs()
        val target = File(dir, info.assetName)
        val tmp = File(dir, info.assetName + ".part")
        var url = URL(info.assetUrl)
        var conn: HttpURLConnection
        var redirects = 0
        while (true) {
            conn = url.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.setRequestProperty("User-Agent", "Vortex-Updater")
            val code = conn.responseCode
            if (code in 300..399 && redirects < 6) {
                url = URL(url, conn.getHeaderField("Location"))
                conn.disconnect()
                redirects++
                continue
            }
            check(code == 200) { "Falha no download (HTTP $code)" }
            break
        }
        val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.assetSize
        conn.inputStream.use { input ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var read = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    read += n
                    if (total > 0) onProgress((read.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        target.delete()
        check(tmp.renameTo(target)) { "Não foi possível salvar a atualização" }
        onProgress(1f)
        return target
    }

    private fun httpGet(u: String): String? = runCatching {
        val conn = URL(u).openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 15000
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.setRequestProperty("User-Agent", "Vortex-Updater")
        if (conn.responseCode != 200) null else conn.inputStream.bufferedReader().use { it.readText() }
    }.getOrNull()

    companion object {
        fun isNewer(candidate: String, current: String): Boolean {
            val a = parts(candidate)
            val b = parts(current) ?: return false
            if (a == null) return false
            for (i in 0 until maxOf(a.size, b.size)) {
                val x = a.getOrElse(i) { 0 }
                val y = b.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return false
        }

        private fun parts(v: String): List<Int>? {
            val p = v.removePrefix("v").split('.', '-').mapNotNull { it.toIntOrNull() }
            return p.takeIf { it.isNotEmpty() }
        }
    }
}
