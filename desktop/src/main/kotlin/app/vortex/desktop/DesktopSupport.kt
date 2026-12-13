package app.vortex.desktop

import java.io.File
import java.io.PrintWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

object Paths {
    private val os = System.getProperty("os.name").lowercase()
    val isWindows = "windows" in os
    val isMac = "mac" in os
    private val home = File(System.getProperty("user.home"))

    val dataDir: File by lazy {
        val dir = when {
            isWindows -> File(System.getenv("APPDATA") ?: home.path, "Vortex")
            isMac -> File(home, "Library/Application Support/Vortex")
            else -> File(System.getenv("XDG_DATA_HOME") ?: File(home, ".local/share").path, "vortex")
        }
        dir.apply { mkdirs() }
    }

    val defaultDownloads: String by lazy {
        val downloads = File(home, "Downloads").takeIf { it.isDirectory } ?: home
        File(downloads, "Vortex").absolutePath
    }
}

/** Extrai a biblioteca nativa do libtorrent do classpath e aponta o libtorrent4j para ela. */
object NativeLoader {
    fun load() {
        val arch = System.getProperty("os.arch").lowercase()
        val isArm = arch.contains("aarch64") || arch.contains("arm64")
        val (resource, fileName) = when {
            Paths.isWindows -> "lib/x86_64/libtorrent4j.dll" to "libtorrent4j.dll"
            Paths.isMac -> (if (isArm) "lib/arm64/libtorrent4j.dylib" else "lib/x86_64/libtorrent4j.dylib") to "libtorrent4j.dylib"
            else -> (if (isArm) "lib/arm/libtorrent4j.so" else "lib/x86_64/libtorrent4j.so") to "libtorrent4j.so"
        }
        val url = NativeLoader::class.java.classLoader.getResource(resource)
            ?: error("Biblioteca nativa do libtorrent não encontrada ($resource)")
        val dir = File(Paths.dataDir, "native/${BuildInfo.VERSION}").apply { mkdirs() }
        val target = File(dir, fileName)
        val size = url.openConnection().contentLengthLong
        if (!target.isFile || target.length() != size) {
            val tmp = File(dir, "$fileName.tmp")
            url.openStream().use { input -> tmp.outputStream().use { input.copyTo(it) } }
            target.delete()
            tmp.renameTo(target)
        }
        // Remove versões antigas extraídas.
        File(Paths.dataDir, "native").listFiles()?.filter { it.isDirectory && it.name != BuildInfo.VERSION }?.forEach { it.deleteRecursively() }
        System.setProperty("libtorrent4j.jni.path", target.absolutePath)
    }
}

/**
 * Garante uma única instância: a primeira abre um socket local; as seguintes
 * enviam seus argumentos (magnets / .torrent) para ela e encerram.
 */
class SingleInstance(private val port: Int = 47_391) {
    private var server: ServerSocket? = null

    /** Retorna true se esta é a instância principal. */
    fun acquire(args: List<String>): Boolean {
        return try {
            server = ServerSocket(port, 10, InetAddress.getLoopbackAddress())
            true
        } catch (_: Exception) {
            runCatching {
                Socket(InetAddress.getLoopbackAddress(), port).use { s ->
                    PrintWriter(s.getOutputStream().bufferedWriter(Charsets.UTF_8), true).use { w ->
                        w.println("VORTEX")
                        if (args.isEmpty()) w.println("--show") else args.forEach { w.println(it) }
                    }
                }
            }
            false
        }
    }

    fun listen(onMessage: (String) -> Unit) {
        val s = server ?: return
        thread(isDaemon = true, name = "vortex-instance") {
            while (!s.isClosed) {
                runCatching {
                    s.accept().use { client ->
                        val lines = client.getInputStream().bufferedReader(Charsets.UTF_8).readLines()
                        if (lines.firstOrNull() == "VORTEX") lines.drop(1).filter { it.isNotBlank() }.forEach(onMessage)
                    }
                }
            }
        }
    }

    fun release() = runCatching { server?.close() }
}

/** Registra o Vortex como aplicativo para links magnet (Windows, usuário atual). */
object MagnetAssociation {
    val appExe: String? get() = System.getProperty("jpackage.app-path")?.takeIf { it.endsWith(".exe", true) && File(it).isFile }

    fun register(): Result<Unit> = runCatching {
        val exe = appExe ?: error("Disponível apenas na versão instalada")
        val base = "HKCU\\Software\\Classes\\magnet"
        reg("add", base, "/ve", "/d", "URL:Magnet Protocol", "/f")
        reg("add", base, "/v", "URL Protocol", "/d", "", "/f")
        reg("add", "$base\\DefaultIcon", "/ve", "/d", "\"$exe\",0", "/f")
        reg("add", "$base\\shell\\open\\command", "/ve", "/d", "\"$exe\" \"%1\"", "/f")
    }

    private fun reg(vararg args: String) {
        val p = ProcessBuilder(listOf("reg") + args).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText()
        if (p.waitFor() != 0) error(out.trim())
    }
}
