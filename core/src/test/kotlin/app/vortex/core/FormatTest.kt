package app.vortex.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FormatTest {
    @Test
    fun bytes() {
        assertEquals("512 B", Format.bytes(512))
        assertEquals("1,00 KB", Format.bytes(1024))
        assertEquals("1,50 MB", Format.bytes(1024L * 1024 * 3 / 2))
        assertEquals("10,0 GB", Format.bytes(10L * 1024 * 1024 * 1024))
    }

    @Test
    fun eta() {
        assertEquals("∞", Format.eta(-1))
        assertEquals("45s", Format.eta(45))
        assertEquals("2min 5s", Format.eta(125))
        assertEquals("1h 1min", Format.eta(3_660))
        assertEquals("2d 3h", Format.eta(2 * 86_400 + 3 * 3_600))
    }

    @Test
    fun magnet() {
        val hash = "0123456789abcdef0123456789abcdef01234567"
        assertEquals("magnet:?xt=urn:btih:$hash", Magnet.normalize(hash))
        assertTrue(Magnet.looksLikeMagnet("magnet:?xt=urn:btih:$hash&dn=x"))
        assertNull(Magnet.normalize("https://example.com"))
    }
}
