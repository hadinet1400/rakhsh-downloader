package ir.rakhsh.dl.storage

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Folder names come from user input, so the rules must be strict: a slash or a dot could
 * escape the Downloads tree and write somewhere unexpected.
 */
class FolderNameRulesTest {

    private fun sanitize(input: String): String =
        input.filter { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' }
            .take(40)
            .ifBlank { "Rakhsh" }

    @Test
    fun `persian letters survive`() {
        assertEquals("دانلودها", sanitize("دانلودها"))
    }

    @Test
    fun `slashes and dots are stripped`() {
        assertEquals("etcpasswd", sanitize("../../etc/passwd"))
    }

    @Test
    fun `blank input falls back to the default folder`() {
        assertEquals("Rakhsh", sanitize("   "))
        assertEquals("Rakhsh", sanitize("/../"))
    }

    @Test
    fun `very long names are cut`() {
        assertEquals(40, sanitize("a".repeat(200)).length)
    }
}
