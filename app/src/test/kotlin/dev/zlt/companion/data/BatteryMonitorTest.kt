package dev.zlt.companion.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryMonitorTest {

    @Test
    fun `notifies once when discharging at or below threshold`() {
        val first = BatteryMonitor.evaluate(
            percent = 20,
            isCharging = false,
            enabled = true,
            threshold = 20,
            alreadyNotified = false,
        )
        assertTrue(first.shouldNotify)
        assertTrue(first.nextNotifiedState)

        val second = BatteryMonitor.evaluate(
            percent = 19,
            isCharging = false,
            enabled = true,
            threshold = 20,
            alreadyNotified = first.nextNotifiedState,
        )
        assertFalse(second.shouldNotify)
        assertTrue(second.nextNotifiedState)
    }

    @Test
    fun `does not notify while charging and resets hysteresis`() {
        val decision = BatteryMonitor.evaluate(
            percent = 15,
            isCharging = true,
            enabled = true,
            threshold = 20,
            alreadyNotified = true,
        )
        assertFalse(decision.shouldNotify)
        assertFalse(decision.nextNotifiedState)
    }

    @Test
    fun `requires hysteresis margin above threshold before re-arming`() {
        val slightRise = BatteryMonitor.evaluate(
            percent = 22,
            isCharging = false,
            enabled = true,
            threshold = 20,
            alreadyNotified = true,
        )
        assertFalse(slightRise.shouldNotify)
        assertTrue(slightRise.nextNotifiedState)

        val aboveMargin = BatteryMonitor.evaluate(
            percent = 25,
            isCharging = false,
            enabled = true,
            threshold = 20,
            alreadyNotified = slightRise.nextNotifiedState,
        )
        assertFalse(aboveMargin.shouldNotify)
        assertFalse(aboveMargin.nextNotifiedState)
    }

    @Test
    fun `disabled or missing battery never notifies`() {
        val disabled = BatteryMonitor.evaluate(
            percent = 10,
            isCharging = false,
            enabled = false,
            threshold = 20,
            alreadyNotified = true,
        )
        assertFalse(disabled.shouldNotify)
        assertFalse(disabled.nextNotifiedState)

        val missing = BatteryMonitor.evaluate(
            percent = null,
            isCharging = false,
            enabled = true,
            threshold = 20,
            alreadyNotified = false,
        )
        assertFalse(missing.shouldNotify)
        assertFalse(missing.nextNotifiedState)
    }

    @Test
    fun `RouterStatus parses battery_pers bars over bogus battery_vol_percent`() {
        val fromBars = RouterStatus.from(
            data = mapOf(
                "network_type" to "LTE",
                "battery_pers" to "3",
                "battery_vol_percent" to "100",
                "battery_charging" to "0",
            ),
            authed = true,
            note = null,
        )
        assertEquals(3, fromBars.batteryBars)
        assertEquals(75, fromBars.batteryPercent)
        assertFalse(fromBars.isCharging)

        val fallbackOnly = RouterStatus.from(
            data = mapOf(
                "network_type" to "LTE",
                "battery_vol_percent" to "42",
                "battery_charging" to "1",
            ),
            authed = true,
            note = null,
        )
        assertNull(fallbackOnly.batteryBars)
        assertEquals(42, fallbackOnly.batteryPercent)
        assertTrue(fallbackOnly.isCharging)

        val empty = RouterStatus.from(
            data = mapOf("network_type" to "LTE"),
            authed = true,
            note = null,
        )
        assertNull(empty.batteryBars)
        assertNull(empty.batteryPercent)
        assertFalse(empty.isCharging)
    }
}
