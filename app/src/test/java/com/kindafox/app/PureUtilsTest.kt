package com.kindafox.app

import com.kindafox.app.util.PureUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PureUtilsTest {

    @Test
    fun slugify_normalisesNames() {
        assertEquals("my-cool-game", PureUtils.slugify("My Cool Game!"))
        assertEquals("app", PureUtils.slugify("   "))
        assertEquals("a-b", PureUtils.slugify("--A__B--"))
    }

    @Test
    fun zipSlipEntriesAreRejected() {
        val root = File("/tmp/kindafox-test-root")
        assertTrue(PureUtils.isSafeZipEntry(root, "index.html"))
        assertTrue(PureUtils.isSafeZipEntry(root, "assets/game.js"))
        assertFalse(PureUtils.isSafeZipEntry(root, "../evil.txt"))
        assertFalse(PureUtils.isSafeZipEntry(root, "assets/../../evil.txt"))
    }

    @Test
    fun backslashesAreNormalised() {
        assertEquals("assets/game.js", PureUtils.normalizeZipEntryName("assets\\game.js"))
    }

    @Test
    fun queryAndFragmentAreStripped() {
        assertEquals("index.html", PureUtils.stripQueryAndFragment("index.html?x=1#top"))
        assertEquals("/play.html", PureUtils.stripQueryAndFragment("/play.html#frag"))
    }

    @Test
    fun semverComparisonWorks() {
        assertTrue(PureUtils.isNewerVersion("v1.2.4", "1.2.3"))
        assertTrue(PureUtils.isNewerVersion("2.0.0", "1.9.9"))
        assertFalse(PureUtils.isNewerVersion("1.2.3", "1.2.3"))
        assertFalse(PureUtils.isNewerVersion("not-a-version", "1.2.3"))
        assertEquals(10203, PureUtils.versionCodeForSemver("v1.2.3"))
        assertEquals(null, PureUtils.versionCodeForSemver("release-one"))
    }

    @Test
    fun bomIsStripped() {
        assertEquals("{\"name\":\"2048\"}", PureUtils.stripBom("\uFEFF{\"name\":\"2048\"}"))
        assertEquals("abc", PureUtils.stripBom("abc"))
    }

    @Test
    fun mimeTypesCoverGameAssets() {
        assertEquals("text/html", PureUtils.mimeTypeForPath("index.html"))
        assertEquals("text/javascript", PureUtils.mimeTypeForPath("js/game.MJS"))
        assertEquals("application/wasm", PureUtils.mimeTypeForPath("game.wasm"))
        assertEquals("image/png", PureUtils.mimeTypeForPath("img/logo-128.png"))
        assertEquals("application/x-web-app-manifest+json", PureUtils.mimeTypeForPath("manifest.webapp"))
        assertEquals("application/octet-stream", PureUtils.mimeTypeForPath("data.bin"))
    }

    @Test
    fun byteRangeParsingWorks() {
        assertEquals(0L..99L, PureUtils.parseByteRange("bytes=0-99", 1000))
        assertEquals(500L..999L, PureUtils.parseByteRange("bytes=500-", 1000))
        assertEquals(900L..999L, PureUtils.parseByteRange("bytes=-100", 1000))
        assertEquals(990L..999L, PureUtils.parseByteRange("bytes=990-99999", 1000))
        assertEquals(null, PureUtils.parseByteRange("bytes=1000-", 1000))
        assertEquals(null, PureUtils.parseByteRange("bytes=0-10,20-30", 1000))
        assertEquals(null, PureUtils.parseByteRange(null, 1000))
    }

    @Test
    fun formatBytesUsesReadableUnits() {
        assertEquals("512 B", PureUtils.formatBytes(512))
        assertEquals("1.5 KB", PureUtils.formatBytes(1536))
    }
}
