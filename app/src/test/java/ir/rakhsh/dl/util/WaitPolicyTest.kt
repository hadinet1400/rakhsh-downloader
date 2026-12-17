package ir.rakhsh.dl.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaitPolicyTest {

    @Test
    fun `charge only waits until the charger is connected`() {
        assertFalse(WaitPolicy.ready(wifiOnly = false, chargeOnly = true, unmetered = false, charging = false))
        assertTrue(WaitPolicy.ready(wifiOnly = false, chargeOnly = true, unmetered = false, charging = true))
    }

    @Test
    fun `wifi only waits until an unmetered network is available`() {
        assertFalse(WaitPolicy.ready(wifiOnly = true, chargeOnly = false, unmetered = false, charging = true))
        assertTrue(WaitPolicy.ready(wifiOnly = true, chargeOnly = false, unmetered = true, charging = false))
    }

    @Test
    fun `both waits must hold when both are on`() {
        assertFalse(WaitPolicy.ready(wifiOnly = true, chargeOnly = true, unmetered = true, charging = false))
        assertFalse(WaitPolicy.ready(wifiOnly = true, chargeOnly = true, unmetered = false, charging = true))
        assertTrue(WaitPolicy.ready(wifiOnly = true, chargeOnly = true, unmetered = true, charging = true))
    }

    @Test
    fun `no waits means always ready`() {
        assertTrue(WaitPolicy.ready(wifiOnly = false, chargeOnly = false, unmetered = false, charging = false))
    }
}
