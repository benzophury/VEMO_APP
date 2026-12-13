package dev.zlt.companion.data

/**
 * Pure hysteresis evaluator for low-battery notifications.
 *
 * Fires once when battery drops to or below [threshold] while discharging, and
 * re-arms only after the router starts charging or rises by [HYSTERESIS_MARGIN]
 * percentage points above [threshold].
 */
object BatteryMonitor {

    const val HYSTERESIS_MARGIN = 5

    data class Decision(
        val shouldNotify: Boolean,
        val nextNotifiedState: Boolean,
    )

    fun evaluate(
        percent: Int?,
        isCharging: Boolean,
        enabled: Boolean,
        threshold: Int,
        alreadyNotified: Boolean,
    ): Decision {
        if (!enabled) {
            return Decision(shouldNotify = false, nextNotifiedState = false)
        }
        if (percent == null) {
            return Decision(shouldNotify = false, nextNotifiedState = alreadyNotified)
        }
        if (isCharging) {
            return Decision(shouldNotify = false, nextNotifiedState = false)
        }
        if (percent <= threshold) {
            return Decision(shouldNotify = !alreadyNotified, nextNotifiedState = true)
        }
        val resetLevel = (threshold + HYSTERESIS_MARGIN).coerceAtMost(100)
        val nextNotified = if (percent >= resetLevel) false else alreadyNotified
        return Decision(shouldNotify = false, nextNotifiedState = nextNotified)
    }
}
