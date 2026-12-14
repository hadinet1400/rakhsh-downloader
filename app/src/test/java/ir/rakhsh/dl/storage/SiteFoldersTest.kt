package ir.rakhsh.dl.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SiteFoldersTest {

    @Test
    fun `a rule matches the host and its subdomains`() {
        val rules = listOf(SiteFolderRule("example.com", "Example"))
        assertEquals("Example", SiteFolders.folderFor(rules, "example.com"))
        assertEquals("Example", SiteFolders.folderFor(rules, "cdn.example.com"))
        assertNull(SiteFolders.folderFor(rules, "example.org"))
    }

    @Test
    fun `the most specific rule wins`() {
        val rules = listOf(
            SiteFolderRule("example.com", "General"),
            SiteFolderRule("cdn.example.com", "CDN"),
        )
        assertEquals("CDN", SiteFolders.folderFor(rules, "cdn.example.com"))
        assertEquals("General", SiteFolders.folderFor(rules, "www.example.com"))
    }

    @Test
    fun `rules survive a round trip through json`() {
        val rules = listOf(
            SiteFolderRule("a.com", "A"),
            SiteFolderRule("b.com", "B"),
        )
        assertEquals(rules, SiteFolders.parse(SiteFolders.encode(rules)))
    }

    @Test
    fun `folder names are cleaned the same way as the main folder`() {
        assertEquals("My-Folder", SiteFolders.sanitizeFolder("  My Folder!  "))
        assertEquals("", SiteFolders.sanitizeFolder("///"))
    }

    @Test
    fun `a broken json string is not a crash`() {
        assertEquals(emptyList<SiteFolderRule>(), SiteFolders.parse("{not json"))
    }
}
