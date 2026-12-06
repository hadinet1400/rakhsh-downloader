package ir.rakhsh.dl.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SchedulePolicyTest {

    @Test
    fun `a daytime window includes its start hour and excludes its end hour`() {
        assertTrue(SchedulePolicy.isWithinWindow(9, 17, 9))
        assertTrue(SchedulePolicy.isWithinWindow(9, 17, 16))
        assertFalse(SchedulePolicy.isWithinWindow(9, 17, 17))
        assertFalse(SchedulePolicy.isWithinWindow(9, 17, 8))
    }

    @Test
    fun `a window across midnight wraps correctly`() {
        assertTrue(SchedulePolicy.isWithinWindow(22, 6, 23))
        assertTrue(SchedulePolicy.isWithinWindow(22, 6, 0))
        assertTrue(SchedulePolicy.isWithinWindow(22, 6, 5))
        assertFalse(SchedulePolicy.isWithinWindow(22, 6, 6))
        assertFalse(SchedulePolicy.isWithinWindow(22, 6, 12))
    }

    @Test
    fun `equal start and end means always allowed`() {
        assertTrue(SchedulePolicy.isWithinWindow(3, 3, 3))
        assertTrue(SchedulePolicy.isWithinWindow(3, 3, 15))
    }

    @Test
    fun `out of range hours are clamped instead of crashing`() {
        assertTrue(SchedulePolicy.isWithinWindow(-5, 30, 12))
    }
}
