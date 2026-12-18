// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

namespace StormDream.UI.Common;

public enum SpeedHotkeyDownOutcome
{
    Started = 0,
    DoubleTapRadialOpened = 1,
}

public enum SpeedHotkeyReleaseOutcome
{
    Ignored = 0,
    TappedOn = 1,
    TappedOff = 2,
    HoldEnded = 3,
    RadialReleased = 4,
}

/// <summary>
/// Unified 3-gesture controller for Fast-Forward &amp; Rewind hotkeys on Windows:
/// - Single short tap (&lt; 260ms): Toggle ON/OFF
/// - Press-and-hold (&gt;= 260ms): Momentary active while held, turns OFF on release (no radial wheel)
/// - Fast double-tap (&lt;= 280ms): Restores pre-tap state cleanly and opens Circular Speed Radial Wheel
/// </summary>
public sealed class SpeedHotkeyGestureHandler
{
    public const long HoldThresholdMs = 260L;
    public const long DoubleTapWindowMs = 280L;

    private long _pressDownMs = -1L;
    private long _lastTapUpMs = -1L;
    private bool _preTapActiveState;
    private bool _hasPendingDoubleTapCandidate;

    public bool IsPressed { get; private set; }
    public bool IsHoldMomentaryActive { get; private set; }
    public bool RadialOpenedThisGesture { get; private set; }

    public SpeedHotkeyDownOutcome OnPressDown(
        long nowMs,
        bool currentActive,
        Action<bool> onSetActive,
        Action onOpenRadialWheel)
    {
        IsPressed = true;
        _pressDownMs = nowMs;
        IsHoldMomentaryActive = false;
        RadialOpenedThisGesture = false;

        bool isDoubleTap = _hasPendingDoubleTapCandidate &&
            _lastTapUpMs >= 0L &&
            (nowMs - _lastTapUpMs) <= DoubleTapWindowMs;

        if (isDoubleTap)
        {
            _hasPendingDoubleTapCandidate = false;
            _lastTapUpMs = -1L;
            RadialOpenedThisGesture = true;
            onSetActive(_preTapActiveState);
            onOpenRadialWheel();
            return SpeedHotkeyDownOutcome.DoubleTapRadialOpened;
        }

        _hasPendingDoubleTapCandidate = false;
        _preTapActiveState = currentActive;
        return SpeedHotkeyDownOutcome.Started;
    }

    public bool OnHoldThresholdReached(long nowMs, Action<bool> onSetActive)
    {
        if (!IsPressed || RadialOpenedThisGesture || IsHoldMomentaryActive) return false;
        if ((nowMs - _pressDownMs) < HoldThresholdMs) return false;
        IsHoldMomentaryActive = true;
        _hasPendingDoubleTapCandidate = false;
        _lastTapUpMs = -1L;
        onSetActive(true);
        return true;
    }

    public SpeedHotkeyReleaseOutcome OnRelease(long nowMs, bool currentActive, Action<bool> onSetActive)
    {
        if (!IsPressed) return SpeedHotkeyReleaseOutcome.Ignored;
        IsPressed = false;

        if (RadialOpenedThisGesture)
        {
            RadialOpenedThisGesture = false;
            IsHoldMomentaryActive = false;
            return SpeedHotkeyReleaseOutcome.RadialReleased;
        }

        bool heldLongEnough = IsHoldMomentaryActive || (nowMs - _pressDownMs) >= HoldThresholdMs;
        if (heldLongEnough)
        {
            IsHoldMomentaryActive = false;
            _hasPendingDoubleTapCandidate = false;
            _lastTapUpMs = -1L;
            onSetActive(false);
            return SpeedHotkeyReleaseOutcome.HoldEnded;
        }

        _preTapActiveState = currentActive;
        bool next = !currentActive;
        onSetActive(next);
        _lastTapUpMs = nowMs;
        _hasPendingDoubleTapCandidate = true;
        return next ? SpeedHotkeyReleaseOutcome.TappedOn : SpeedHotkeyReleaseOutcome.TappedOff;
    }

    public void OnCancel(Action<bool> onSetActive)
    {
        bool wasHold = IsHoldMomentaryActive;
        IsPressed = false;
        IsHoldMomentaryActive = false;
        RadialOpenedThisGesture = false;
        _hasPendingDoubleTapCandidate = false;
        _lastTapUpMs = -1L;
        if (wasHold)
        {
            onSetActive(false);
        }
    }
}
