package ir.rakhsh.dl.ui.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserLinksTest {

    @Test
    fun `stream manifests win over plain video`() {
        assertEquals(LinkKind.HLS, classifyLink("https://cdn.example.com/live/index.m3u8?token=1"))
        assertEquals(LinkKind.DASH, classifyLink("https://cdn.example.com/movie/manifest.mpd"))
    }

    @Test
    fun `media and archives are classified by extension`() {
        assertEquals(LinkKind.VIDEO, classifyLink("https://a.com/v.mp4"))
        assertEquals(LinkKind.AUDIO, classifyLink("https://a.com/song.mp3"))
        assertEquals(LinkKind.IMAGE, classifyLink("https://a.com/pic.jpg"))
        assertEquals(LinkKind.ARCHIVE, classifyLink("https://a.com/pack.7z"))
        assertEquals(LinkKind.APP, classifyLink("https://a.com/app.apk"))
        assertEquals(LinkKind.DOCUMENT, classifyLink("https://a.com/book.pdf"))
    }

    @Test
    fun `pages and other schemes are ignored`() {
        assertNull(classifyLink("https://a.com/article.html"))
        assertNull(classifyLink("https://a.com/"))
        assertNull(classifyLink("ftp://a.com/file.mp4"))
        assertNull(classifyLink("blob:https://a.com/1234"))
    }

    @Test
    fun `file detection survives query strings and fragments`() {
        assertTrue(looksLikeFile("https://a.com/dl/file.zip?sig=abc#page"))
        assertTrue(looksLikeFile("https://a.com/live.m3u8"))
        assertFalse(looksLikeFile("https://a.com/watch?v=1"))
    }

    @Test
    fun `the detected name is the decoded last segment`() {
        val link = DetectedLink("https://a.com/videos/%D9%81%DB%8C%D9%84%D9%85.mp4?x=1", LinkKind.VIDEO)
        assertEquals("فیلم.mp4", link.name)
    }
}
