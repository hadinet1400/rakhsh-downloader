package ir.rakhsh.dl.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun `the right pin matches its own hash`() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("123456", salt)
        assertTrue(PinHasher.verify("123456", salt, hash))
    }

    @Test
    fun `a wrong pin is rejected`() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("123456", salt)
        assertFalse(PinHasher.verify("123457", salt, hash))
        assertFalse(PinHasher.verify("", salt, hash))
    }

    @Test
    fun `the same pin with a different salt has a different hash`() {
        val first = PinHasher.hash("123456", PinHasher.newSalt())
        val second = PinHasher.hash("123456", PinHasher.newSalt())
        assertNotEquals(first, second)
    }

    @Test
    fun `salts are long and never repeat`() {
        val a = PinHasher.newSalt()
        val b = PinHasher.newSalt()
        assertNotEquals(a, b)
        assertTrue(a.length >= 32)
    }

    @Test
    fun `a corrupted salt is treated as a mismatch, not a crash`() {
        val hash = PinHasher.hash("123456", PinHasher.newSalt())
        assertFalse(PinHasher.verify("123456", "zz", hash))
    }
}
