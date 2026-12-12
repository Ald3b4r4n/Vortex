package app.vortex.desktop

import java.io.File
import java.util.zip.ZipFile

/**
 * Extrai a biblioteca nativa do libtorrent (embutida nos JARs libtorrent4j-<so>)
 * para a pasta de dados do app e informa o caminho ao libtorrent4j.
 */
object NativeLoader {
    fun load(dataDir: File) {
        if (System.getProperty("libtorrent4j.jni.path").isNullOrBlank().not()) return
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val arch = System.getProperty("os.arch").orEmpty().lowercase()
        val fileName = when {
            "win" in os -> "libtorrent4j.dll"
            "mac" in os -> "libtorrent4j.dylib"
            else -> "libtorrent4j.so"
        }
        val archDirs = if ("aarch64" in arch || "arm64" in arch) listOf("arm64", "aarch64") else listOf("x86_64", "amd64", "x64")
        val bytes = fromResources(fileName, archDirs) ?: fromClasspathJars(fileName, archDirs) ?: return
        val target = File(dataDir, "native/${bytes.size}/$fileName")
        if (!target.exists() || target.length() != bytes.size.toLong()) {
            target.parentFile.mkdirs()
            target.writeBytes(bytes)
        }
        System.setProperty("libtorrent4j.jni.path", target.absolutePath)
    }

    private fun fromResources(fileName: String, archDirs: List<String>): ByteArray? {
        val cl = NativeLoader::class.java.classLoader
        val candidates = archDirs.map { "lib/$it/$fileName" } + "lib/$fileName"
        for (c in candidates) {
            cl.getResourceAsStream(c)?.use { return it.readBytes() }
        }
        return null
    }

    private fun fromClasspathJars(fileName: String, archDirs: List<String>): ByteArray? {
        val entries = System.getProperty("java.class.path").orEmpty().split(File.pathSeparator)
        var fallback: ByteArray? = null
        for (path in entries) {
            val f = File(path)
            if (!f.isFile || !f.name.endsWith(".jar")) continue
            runCatching {
                ZipFile(f).use { zip ->
                    val matches = zip.entries().asSequence().filter { it.name.endsWith("/$fileName") || it.name == fileName }.toList()
                    val best = matches.firstOrNull { e -> archDirs.any { "/$it/" in "/${e.name}" } }
                    if (best != null) return zip.getInputStream(best).use { it.readBytes() }
                    if (fallback == null && matches.isNotEmpty()) {
                        fallback = zip.getInputStream(matches.first()).use { it.readBytes() }
                    }
                }
            }
        }
        return fallback
    }
}
