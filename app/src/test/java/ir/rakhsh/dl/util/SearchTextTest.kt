package ir.rakhsh.dl.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTextTest {

    @Test
    fun `arabic letters and persian letters are the same word`() {
        assertTrue(SearchText.matches("فيلم آموزشي.mp4", "فیلم"))
        assertTrue(SearchText.matches("كتاب.pdf", "کتاب"))
    }

    @Test
    fun `persian and latin digits find each other`() {
        assertTrue(SearchText.matches("بخش ۳ فیلم.mp4", "3"))
        assertTrue(SearchText.matches("episode 12.mkv", "۱۲"))
    }

    @Test
    fun `every word must appear, in any order`() {
        val name = "سریال-قسمت-چهارم-کیفیت-بالا.mkv"
        assertTrue(SearchText.matches(name, "بالا قسمت"))
        assertFalse(SearchText.matches(name, "بالا نبود"))
    }

    @Test
    fun `zero width non-joiner does not split a word`() {
        assertTrue(SearchText.matches("می‌خواهم.zip", "میخواهم"))
        assertFalse(SearchText.matches("padding", "موجود"))
    }

    @Test
    fun `blank query matches everything`() {
        assertTrue(SearchText.matches("anything", " "))
    }
}
