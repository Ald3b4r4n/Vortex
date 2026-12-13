package app.vortex.core

/**
 * Leitor bencode mínimo, usado para extrair do .torrent o que o libtorrent4j não expõe
 * (ex.: as fontes HTTP do "url-list").
 */
internal object Bencode {
    fun decode(bytes: ByteArray): Any? = runCatching { Reader(bytes).read() }.getOrNull()

    /** Fontes HTTP (web seeds, BEP 19) do .torrent; ignora entradas que não são URLs http(s). */
    fun webSeeds(torrent: ByteArray): List<String> {
        val root = decode(torrent) as? Map<*, *> ?: return emptyList()
        val raw = when (val v = root["url-list"]) {
            is ByteArray -> listOf(v)
            is List<*> -> v.filterIsInstance<ByteArray>()
            else -> emptyList()
        }
        return raw.map { String(it, Charsets.UTF_8).trim() }
            .filter { it.startsWith("http://", true) || it.startsWith("https://", true) }
            .distinct()
    }

    private class Reader(val b: ByteArray) {
        var i = 0
        fun read(): Any = when (b[i].toInt().toChar()) {
            'i' -> {
                val end = indexOf('e'.code.toByte(), i)
                val n = String(b, i + 1, end - i - 1).toLong()
                i = end + 1
                n
            }
            'l' -> {
                i++
                val list = mutableListOf<Any>()
                while (b[i] != 'e'.code.toByte()) list += read()
                i++
                list
            }
            'd' -> {
                i++
                val map = LinkedHashMap<String, Any>()
                while (b[i] != 'e'.code.toByte()) {
                    val key = String(read() as ByteArray, Charsets.UTF_8)
                    map[key] = read()
                }
                i++
                map
            }
            else -> {
                val colon = indexOf(':'.code.toByte(), i)
                val len = String(b, i, colon - i).toInt()
                val out = b.copyOfRange(colon + 1, colon + 1 + len)
                i = colon + 1 + len
                out
            }
        }

        private fun indexOf(c: Byte, from: Int): Int {
            var j = from
            while (b[j] != c) j++
            return j
        }
    }
}
