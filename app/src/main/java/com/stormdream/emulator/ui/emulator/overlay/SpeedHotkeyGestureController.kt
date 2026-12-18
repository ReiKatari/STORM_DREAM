package com.stormdream.emulator.ui.emulator.overlay

const val SPEED_HOTKEY_HOLD_THRESHOLD_MS = 260L
const val SPEED_HOTKEY_DOUBLE_TAP_WINDOW_MS = 450L

enum class SpeedHotkeyDownOutcome {
    STARTED,
    DOUBLE_TAP_RADIAL_OPENED,
}

enum class SpeedHotkeyReleaseOutcome {
    IGNORED,
    TAPPED_ON,
    TAPPED_OFF,
    HOLD_ENDED,
    RADIAL_RELEASED,
}

/**
 * Unified 3-gesture state machine for Fast Forward and Rewind hotkeys:
 * - Single short tap (< 260ms): Toggle ON / OFF
 * - Press-and-hold (>= 260ms): Momentary active while held, turns OFF on release (never opens radial wheel)
 * - Fast double-tap (<= 280ms): Restores pre-tap state cleanly and opens the Speed Radial Wheel
 */
class SpeedHotkeyGestureController(
    private val holdThresholdMs: Long = SPEED_HOTKEY_HOLD_THRESHOLD_MS,
    private val doubleTapWindowMs: Long = SPEED_HOTKEY_DOUBLE_TAP_WINDOW_MS,
) {
    var isPressed: Boolean = false
        private set
    var isHoldMomentaryActive: Boolean = false
        private set
    var radialOpenedThisGesture: Boolean = false
        private set

    private var pressDownMs: Long = -1L
    private var lastTapUpMs: Long = -1L
    private var preTapActiveState: Boolean = false
    private var hasPendingDoubleTapCandidate: Boolean = false

    fun onPressDown(
        nowMs: Long,
        currentActive: Boolean,
        onSetActive: (Boolean) -> Unit,
        onOpenRadialWheel: () -> Unit,
    ): SpeedHotkeyDownOutcome {
        isPressed = true
        pressDownMs = nowMs
        isHoldMomentaryActive = false
        radialOpenedThisGesture = false

        val isDoubleTap = hasPendingDoubleTapCandidate &&
            lastTapUpMs >= 0L &&
            (nowMs - lastTapUpMs) <= doubleTapWindowMs

        if (isDoubleTap) {
            hasPendingDoubleTapCandidate = false
            lastTapUpMs = -1L
            radialOpenedThisGesture = true
            onSetActive(preTapActiveState)
            onOpenRadialWheel()
            return SpeedHotkeyDownOutcome.DOUBLE_TAP_RADIAL_OPENED
        }

        hasPendingDoubleTapCandidate = false
        preTapActiveState = currentActive
        return SpeedHotkeyDownOutcome.STARTED
    }

    fun onHoldThresholdReached(
        nowMs: Long,
        onSetActive: (Boolean) -> Unit,
    ): Boolean {
        if (!isPressed || radialOpenedThisGesture || isHoldMomentaryActive) return false
        if ((nowMs - pressDownMs) < holdThresholdMs) return false
        isHoldMomentaryActive = true
        hasPendingDoubleTapCandidate = false
        lastTapUpMs = -1L
        onSetActive(true)
        return true
    }

    fun onRelease(
        nowMs: Long,
        currentActive: Boolean,
        onSetActive: (Boolean) -> Unit,
    ): SpeedHotkeyReleaseOutcome {
        if (!isPressed) return SpeedHotkeyReleaseOutcome.IGNORED
        isPressed = false

        if (radialOpenedThisGesture) {
            radialOpenedThisGesture = false
            isHoldMomentaryActive = false
            return SpeedHotkeyReleaseOutcome.RADIAL_RELEASED
        }

        val heldLongEnough = isHoldMomentaryActive || (nowMs - pressDownMs) >= holdThresholdMs
        if (heldLongEnough) {
            isHoldMomentaryActive = false
            hasPendingDoubleTapCandidate = false
            lastTapUpMs = -1L
            onSetActive(false)
            return SpeedHotkeyReleaseOutcome.HOLD_ENDED
        }

        preTapActiveState = currentActive
        val next = !currentActive
        onSetActive(next)
        lastTapUpMs = nowMs
        hasPendingDoubleTapCandidate = true
        return if (next) SpeedHotkeyReleaseOutcome.TAPPED_ON else SpeedHotkeyReleaseOutcome.TAPPED_OFF
    }

    fun onCancel(onSetActive: (Boolean) -> Unit) {
        val wasHold = isHoldMomentaryActive
        isPressed = false
        isHoldMomentaryActive = false
        radialOpenedThisGesture = false
        hasPendingDoubleTapCandidate = false
        lastTapUpMs = -1L
        if (wasHold) {
            onSetActive(false)
        }
    }

    fun reset() {
        isPressed = false
        isHoldMomentaryActive = false
        radialOpenedThisGesture = false
        pressDownMs = -1L
        lastTapUpMs = -1L
        preTapActiveState = false
        hasPendingDoubleTapCandidate = false
    }
}
