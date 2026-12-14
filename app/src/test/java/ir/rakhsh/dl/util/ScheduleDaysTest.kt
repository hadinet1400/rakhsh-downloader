package ir.rakhsh.dl.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleDaysTest {

    @Test
    fun `every day is allowed when all seven are on`() {
        val days = setOf(1, 2, 3, 4, 5, 6, 7)
        (1..7).forEach { day ->
            assertTrue(SchedulePolicy.isDayAllowed(days, 1, 7, day, 3))
        }
    }

    @Test
    fun `a plain window only runs on its own days`() {
        val days = setOf(1, 3)
        assertTrue(SchedulePolicy.isDayAllowed(days, 1, 7, 1, 3))
        assertFalse(SchedulePolicy.isDayAllowed(days, 1, 7, 2, 3))
    }

    @Test
    fun `the hours after midnight belong to the night that started`() {
        // Only Friday (5) is allowed, window 22:00–06:00.
        val days = setOf(5)
        assertTrue(SchedulePolicy.isDayAllowed(days, 22, 6, 5, 23))
        // 02:00 on Saturday (6) is still Friday's night.
        assertTrue(SchedulePolicy.isDayAllowed(days, 22, 6, 6, 2))
        // 08:00 on Saturday is not.
        assertFalse(SchedulePolicy.isDayAllowed(days, 22, 6, 6, 8))
    }

    @Test
    fun `monday handles the wrap from sunday night`() {
        val days = setOf(7)
        assertTrue(SchedulePolicy.isDayAllowed(days, 22, 6, 1, 2))
    }
}
