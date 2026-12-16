package ir.rakhsh.dl.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeedLimitTest {

    @Test
    fun `background cap applies only outside the foreground`() {
        assertEquals(2_000L, effectiveSpeedLimit(2_000, 500, foreground = true))
        assertEquals(500L, effectiveSpeedLimit(2_000, 500, foreground = false))
    }

    @Test
    fun `zero background cap keeps the foreground limit`() {
        assertEquals(2_000L, effectiveSpeedLimit(2_000, 0, foreground = false))
        assertEquals(0L, effectiveSpeedLimit(0, 0, foreground = false))
    }

    @Test
    fun `background cap still works when foreground is unlimited`() {
        assertEquals(500L, effectiveSpeedLimit(0, 500, foreground = false))
    }

    @Test
    fun `never raises a stricter foreground cap`() {
        assertEquals(200L, effectiveSpeedLimit(200, 500, foreground = false))
    }
}
