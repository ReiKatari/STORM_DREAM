package com.stormdream.emulator.ui.emulator

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.stormdream.emulator.data.DreamPrefs
import com.stormdream.emulator.model.GamepadAxisBinding
import com.stormdream.emulator.model.PhysicalAction
import kotlin.math.abs

/**
 * Pure, testable gamepad axis/trigger/button hotkey resolver with:
 * - Resting-baseline capture (prevents unipolar triggers resting at -1.0f from misfiring on capture)
 * - -1..+1 trigger normalization
 * - Cross-axis fallbacks (LTRIGGER <-> BRAKE <-> BUTTON_L2, RTRIGGER <-> GAS <-> BUTTON_R2, Z <-> RX, RZ <-> RY)
 * - Hysteresis edge-tracking (press >= 0.45f, release <= 0.25f)
 * - Cached binding table refreshed onResume
 */
object GamepadHotkeyHelper {
    const val PRESS_THRESHOLD = 0.45f
    const val RELEASE_THRESHOLD = 0.25f
    const val CAPTURE_DELTA_THRESHOLD = 0.55f

    val TRIGGER_AXES: IntArray = intArrayOf(
        MotionEvent.AXIS_LTRIGGER,
        MotionEvent.AXIS_BRAKE,
        MotionEvent.AXIS_RTRIGGER,
        MotionEvent.AXIS_GAS,
    )

    val ALL_CAPTURABLE_AXES: IntArray = intArrayOf(
        MotionEvent.AXIS_LTRIGGER,
        MotionEvent.AXIS_RTRIGGER,
        MotionEvent.AXIS_BRAKE,
        MotionEvent.AXIS_GAS,
        MotionEvent.AXIS_Z,
        MotionEvent.AXIS_RZ,
        MotionEvent.AXIS_RX,
        MotionEvent.AXIS_RY,
        MotionEvent.AXIS_HAT_X,
        MotionEvent.AXIS_HAT_Y,
        MotionEvent.AXIS_X,
        MotionEvent.AXIS_Y,
    )

    fun isTriggerAxis(axis: Int): Boolean =
        axis == MotionEvent.AXIS_LTRIGGER ||
            axis == MotionEvent.AXIS_BRAKE ||
            axis == MotionEvent.AXIS_RTRIGGER ||
            axis == MotionEvent.AXIS_GAS

    fun normalizeTriggerValue(raw: Float, baseline: Float): Float {
        // Handle triggers that rest at -1.0f and sweep to +1.0f as well as standard 0..1 triggers
        return if (baseline <= -0.5f) {
            ((raw + 1f) * 0.5f).coerceIn(0f, 1f)
        } else {
            (raw - baseline).coerceAtLeast(0f).coerceIn(0f, 1f)
        }
    }

    fun evaluateHysteresis(
        value: Float,
        positive: Boolean,
        wasActive: Boolean,
        pressThreshold: Float = PRESS_THRESHOLD,
        releaseThreshold: Float = RELEASE_THRESHOLD,
    ): Boolean {
        val signed = if (positive) value else -value
        return if (wasActive) signed >= releaseThreshold else signed >= pressThreshold
    }

    fun readAxisWithFallback(
        event: MotionEvent,
        axis: Int,
        baselines: Map<Int, Float>,
    ): Float {
        val primaryRaw = event.getAxisValue(axis)
        if (isTriggerAxis(axis)) {
            val basePrimary = baselines[axis] ?: 0f
            val normPrimary = normalizeTriggerValue(primaryRaw, basePrimary)
            val altAxis = when (axis) {
                MotionEvent.AXIS_LTRIGGER -> MotionEvent.AXIS_BRAKE
                MotionEvent.AXIS_BRAKE -> MotionEvent.AXIS_LTRIGGER
                MotionEvent.AXIS_RTRIGGER -> MotionEvent.AXIS_GAS
                MotionEvent.AXIS_GAS -> MotionEvent.AXIS_RTRIGGER
                else -> -1
            }
            if (altAxis >= 0) {
                val normAlt = normalizeTriggerValue(event.getAxisValue(altAxis), baselines[altAxis] ?: 0f)
                return maxOf(normPrimary, normAlt)
            }
            return normPrimary
        }

        val altStick = when (axis) {
            MotionEvent.AXIS_Z -> MotionEvent.AXIS_RX
            MotionEvent.AXIS_RX -> MotionEvent.AXIS_Z
            MotionEvent.AXIS_RZ -> MotionEvent.AXIS_RY
            MotionEvent.AXIS_RY -> MotionEvent.AXIS_RZ
            else -> -1
        }
        val adjPrimary = primaryRaw - (baselines[axis] ?: 0f)
        if (altStick >= 0 && abs(adjPrimary) < 0.08f) {
            val adjAlt = event.getAxisValue(altStick) - (baselines[altStick] ?: 0f)
            if (abs(adjAlt) > abs(adjPrimary)) return adjAlt
        }
        return adjPrimary
    }

    fun matchesKeyCodeWithTriggerFallback(mappedCode: Int, keyCode: Int): Boolean {
        if (mappedCode == 0) return false
        if (!GamepadAxisBinding.isAxis(mappedCode)) {
            return mappedCode == keyCode
        }
        val axis = GamepadAxisBinding.axisCode(mappedCode)
        return when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_L2 -> axis == MotionEvent.AXIS_LTRIGGER || axis == MotionEvent.AXIS_BRAKE
            KeyEvent.KEYCODE_BUTTON_R2 -> axis == MotionEvent.AXIS_RTRIGGER || axis == MotionEvent.AXIS_GAS
            else -> false
        }
    }

    fun matchesAxisWithKeyFallback(mappedCode: Int, axis: Int): Boolean {
        if (mappedCode == 0) return false
        if (GamepadAxisBinding.isAxis(mappedCode)) {
            return GamepadAxisBinding.axisCode(mappedCode) == axis
        }
        return when (mappedCode) {
            KeyEvent.KEYCODE_BUTTON_L2 -> axis == MotionEvent.AXIS_LTRIGGER || axis == MotionEvent.AXIS_BRAKE
            KeyEvent.KEYCODE_BUTTON_R2 -> axis == MotionEvent.AXIS_RTRIGGER || axis == MotionEvent.AXIS_GAS
            else -> false
        }
    }

    fun isGamepadOrJoystick(source: Int): Boolean =
        (source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD

    fun isPhysicalGamepadProperties(
        isVirtual: Boolean,
        sources: Int,
        deviceName: String?,
        hasGamepadKeys: Boolean,
    ): Boolean {
        if (isVirtual) return false
        val name = deviceName.orEmpty()
        if (name.contains("fingerprint", ignoreCase = true) ||
            name.contains("fpc", ignoreCase = true) ||
            name.contains("goodix", ignoreCase = true) ||
            name.contains("uinput", ignoreCase = true)
        ) {
            return false
        }
        val hasGamepadSource = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        val hasJoystickSource = (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        return hasGamepadSource || (hasJoystickSource && hasGamepadKeys)
    }

    fun isPhysicalGamepadDevice(device: InputDevice?): Boolean {
        if (device == null) return false
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1 && !device.isEnabled) {
            return false
        }
        val hasKeys = device.hasKeys(
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_X,
            KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_L1,
            KeyEvent.KEYCODE_BUTTON_R1,
            KeyEvent.KEYCODE_BUTTON_START,
            KeyEvent.KEYCODE_BUTTON_SELECT,
            KeyEvent.KEYCODE_BUTTON_1,
        ).any { it }
        return isPhysicalGamepadProperties(
            isVirtual = device.isVirtual,
            sources = device.sources,
            deviceName = device.name,
            hasGamepadKeys = hasKeys,
        )
    }

    fun captureBindingFromMotion(
        event: MotionEvent,
        baselines: MutableMap<Int, Float>,
    ): Int? {
        if (!isGamepadOrJoystick(event.source)) return null
        if (baselines.isEmpty()) {
            for (axis in ALL_CAPTURABLE_AXES) {
                baselines[axis] = event.getAxisValue(axis)
            }
            return null
        }
        // Check triggers first (normalized 0..1 delta from resting baseline)
        for (axis in TRIGGER_AXES) {
            val norm = normalizeTriggerValue(event.getAxisValue(axis), baselines[axis] ?: 0f)
            if (norm >= CAPTURE_DELTA_THRESHOLD) {
                return GamepadAxisBinding.encode(axis, positive = true)
            }
        }
        // Check sticks and hats (delta from resting baseline)
        for (axis in ALL_CAPTURABLE_AXES) {
            if (isTriggerAxis(axis)) continue
            val delta = event.getAxisValue(axis) - (baselines[axis] ?: 0f)
            if (abs(delta) >= CAPTURE_DELTA_THRESHOLD) {
                return GamepadAxisBinding.encode(axis, positive = delta > 0f)
            }
        }
        return null
    }

    fun snapshotBindings(player: Int = 0): Map<PhysicalAction, Int> =
        PhysicalAction.entries.associateWith { DreamPrefs.getKeyCodeForAction(it, player) }
}
