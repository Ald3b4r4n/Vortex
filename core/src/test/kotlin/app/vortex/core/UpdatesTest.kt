package app.vortex.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class UpdatesTest {
    private val sample = """
        {"url":"x","html_url":"https://github.com/Ald3b4r4n/Vortex/releases/tag/v2.1.0",
         "tag_name":"v2.1.0","name":"Vortex 2.1.0",
         "author":{"login":"a","name":"nested-should-not-match"},
         "body":"## Novidades\n- \"Updater\" é novo",
         "assets":[
           {"name":"Vortex-2.1.0-android.apk","size":19428983,"uploader":{"name":"x"},
            "browser_download_url":"https://e/Vortex-2.1.0-android.apk"},
           {"name":"SHA256SUMS.txt","size":300,"browser_download_url":"https://e/SHA256SUMS.txt"}
         ]}
    """.trimIndent()

    @Test
    fun parsesRelease() {
        val r = assertNotNull(ReleaseClient("Ald3b4r4n/Vortex", "test").parse(sample))
        assertEquals(SemVer(2, 1, 0), r.version)
        assertEquals("https://github.com/Ald3b4r4n/Vortex/releases/tag/v2.1.0", r.pageUrl)
        assertEquals(2, r.assets.size)
        assertEquals(19428983L, r.assets[0].size)
        assertTrue(r.notes.contains("\"Updater\" é novo"))
        assertNotNull(r.asset { it.endsWith(".apk") })
    }

    @Test
    fun semver() {
        assertTrue(SemVer.parse("v2.0.1")!! > SemVer.parse("2.0.0-debug")!!)
        assertEquals(SemVer(1, 2, 0), SemVer.parse("1.2"))
    }
}

class WebSeedsTest {
    @Test
    fun readsUrlListFromTorrent() {
        val torrent = "d8:announce3:abc8:url-listl29:https://archive.org/download/10:/27/items/e4:infod4:name1:xee".toByteArray()
        assertEquals(listOf("https://archive.org/download/"), Bencode.webSeeds(torrent))
        assertEquals(listOf("http://a/b"), Bencode.webSeeds("d8:url-list10:http://a/be".toByteArray()))
    }

    @Test
    fun readsWebSeedsFromMagnet() {
        val m = "magnet:?xt=urn:btih:08ada5a7a6183aae1e09d831df6748d566095a10&ws=https%3A%2F%2Fexample.org%2Ff%2F&dn=x"
        assertEquals(listOf("https://example.org/f/"), Magnet.webSeeds(m))
    }
}
