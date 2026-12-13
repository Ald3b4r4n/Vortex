package app.vortex.core

import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import org.libtorrent4j.TorrentInfo

/**
 * Baixa uma parte (piece) inteira direto das fontes HTTP do torrent (BEP 19).
 *
 * O libtorrent trata cada redirecionamento como uma fonte que só tem aquele arquivo,
 * então uma parte que atravessa vários arquivos (comum no fim dos torrents do
 * archive.org) nunca fica completa em fonte nenhuma e o download trava em 99,9%.
 * Aqui cada trecho é pedido ao seu arquivo, seguindo redirecionamentos, e a parte
 * montada volta ao libtorrent, que confere o hash.
 */
internal class WebSeedFetcher(private val userAgent: String) {

    fun fetchPiece(ti: TorrentInfo, piece: Int, seeds: List<String>): ByteArray? {
        for (seed in seeds) {
            val data = runCatching { fetchFrom(ti, piece, seed) }.getOrNull()
            if (data != null) return data
        }
        return null
    }

    private fun fetchFrom(ti: TorrentInfo, piece: Int, seed: String): ByteArray {
        val fs = ti.files()
        val size = ti.pieceSize(piece)
        val start = piece.toLong() * ti.pieceLength()
        val end = start + size
        val out = ByteArray(size)
        val multiFile = fs.numFiles() > 1 || fs.filePath(0).contains('/') || fs.filePath(0).contains('\\')
        for (i in 0 until fs.numFiles()) {
            val fOff = fs.fileOffset(i)
            val fEnd = fOff + fs.fileSize(i)
            if (fEnd <= start || fOff >= end) continue
            val from = maxOf(start, fOff)
            val to = minOf(end, fEnd)
            val dest = (from - start).toInt()
            val len = (to - from).toInt()
            if (fs.padFileAt(i)) continue // arquivos de preenchimento são zeros
            val url = fileUrl(seed, fs.filePath(i), ti.name(), multiFile)
            readRange(url, from - fOff, len, out, dest)
        }
        return out
    }

    private fun fileUrl(seed: String, path: String, name: String, multiFile: Boolean): String {
        if (!multiFile) return if (seed.endsWith("/")) seed + encode(name) else seed
        val base = if (seed.endsWith("/")) seed else "$seed/"
        return base + path.split('/', '\\').filter { it.isNotEmpty() }.joinToString("/") { encode(it) }
    }

    private fun encode(segment: String) = URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

    private fun readRange(url: String, offset: Long, len: Int, out: ByteArray, dest: Int) {
        var current = url
        repeat(8) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false // segue manualmente, inclusive http -> https
                connectTimeout = 20_000
                readTimeout = 60_000
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Range", "bytes=$offset-${offset + len - 1}")
            }
            try {
                when (val code = conn.responseCode) {
                    in 300..399 -> {
                        val loc = conn.getHeaderField("Location") ?: throw IOException("Redirecionamento sem destino")
                        current = URI(current).resolve(loc).toString()
                        return@repeat
                    }
                    206 -> conn.inputStream.use { readFully(it, out, dest, len) }
                    200 -> conn.inputStream.use { input ->
                        skipFully(input, offset)
                        readFully(input, out, dest, len)
                    }
                    else -> throw IOException("HTTP $code em $current")
                }
                return
            } finally {
                conn.disconnect()
            }
        }
        throw IOException("Redirecionamentos demais em $url")
    }

    private fun readFully(input: InputStream, out: ByteArray, dest: Int, len: Int) {
        var done = 0
        while (done < len) {
            val n = input.read(out, dest + done, len - done)
            if (n < 0) throw IOException("Resposta incompleta")
            done += n
        }
    }

    private fun skipFully(input: InputStream, count: Long) {
        var left = count
        while (left > 0) {
            val n = input.skip(left)
            if (n <= 0) {
                if (input.read() < 0) throw IOException("Resposta incompleta")
                left--
            } else {
                left -= n
            }
        }
    }
}
