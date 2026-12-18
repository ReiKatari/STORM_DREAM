// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Runtime.InteropServices;
using StormDream.Core.Native;

namespace StormDream.Core.Input;

public readonly record struct GamepadPollResult(
    uint ButtonMask,
    uint TurboMask,
    float LeftThumbX,
    float LeftThumbY,
    float RightThumbX,
    float RightThumbY,
    byte LeftTrigger = 0,
    byte RightTrigger = 0);

/// <summary>
/// NativeAOT-compatible XInput gamepad reader and force-feedback driver mapping Xbox / XInput
/// controller 0 to STORM DREAM button masks and cartridge rumble motors.
/// </summary>
public sealed unsafe class XInputGamepadService
{
    private const int Deadzone = 8000;

    private const ushort XINPUT_GAMEPAD_DPAD_UP = 0x0001;
    private const ushort XINPUT_GAMEPAD_DPAD_DOWN = 0x0002;
    private const ushort XINPUT_GAMEPAD_DPAD_LEFT = 0x0004;
    private const ushort XINPUT_GAMEPAD_DPAD_RIGHT = 0x0008;
    private const ushort XINPUT_GAMEPAD_START = 0x0010;
    private const ushort XINPUT_GAMEPAD_BACK = 0x0020;
    private const ushort XINPUT_GAMEPAD_LEFT_THUMB = 0x0040;
    private const ushort XINPUT_GAMEPAD_RIGHT_THUMB = 0x0080;
    private const ushort XINPUT_GAMEPAD_LEFT_SHOULDER = 0x0100;
    private const ushort XINPUT_GAMEPAD_RIGHT_SHOULDER = 0x0200;
    private const ushort XINPUT_GAMEPAD_A = 0x1000;
    private const ushort XINPUT_GAMEPAD_B = 0x2000;
    private const ushort XINPUT_GAMEPAD_X = 0x4000;
    private const ushort XINPUT_GAMEPAD_Y = 0x8000;

    [StructLayout(LayoutKind.Sequential)]
    private struct XINPUT_GAMEPAD
    {
        public ushort wButtons;
        public byte bLeftTrigger;
        public byte bRightTrigger;
        public short sThumbLX;
        public short sThumbLY;
        public short sThumbRX;
        public short sThumbRY;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct XINPUT_STATE
    {
        public uint dwPacketNumber;
        public XINPUT_GAMEPAD Gamepad;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct XINPUT_VIBRATION
    {
        public ushort wLeftMotorSpeed;
        public ushort wRightMotorSpeed;
    }

    public int DeadzonePercent { get; set; } = 15;

    private readonly delegate* unmanaged[Stdcall]<uint, XINPUT_STATE*, uint> _xInputGetState;
    private readonly delegate* unmanaged[Stdcall]<uint, XINPUT_VIBRATION*, uint> _xInputSetState;
    private readonly ushort[] _lastMotors = new ushort[4];
    private readonly bool[] _connectedPlayers = new bool[4];

    public bool IsSupported => _xInputGetState != null;
    public bool IsConnected => _connectedPlayers[0];
    public bool IsPlayer2Connected => _connectedPlayers[1];
    public int ConnectedCount
    {
        get
        {
            int c = 0;
            for (int i = 0; i < _connectedPlayers.Length; i++) if (_connectedPlayers[i]) c++;
            return c;
        }
    }
    public bool IsPlayerConnected(int playerIndex) => (uint)playerIndex < 4u && _connectedPlayers[playerIndex];
    public StormPlatform CurrentPlatform { get; set; } = StormPlatform.None;

    public XInputGamepadService()
    {
        if (!OperatingSystem.IsWindows()) return;

        nint lib = nint.Zero;
        if (!NativeLibrary.TryLoad("xinput1_4.dll", out lib) &&
            !NativeLibrary.TryLoad("xinput9_1_0.dll", out lib) &&
            !NativeLibrary.TryLoad("xinput1_3.dll", out lib))
        {
            return;
        }

        if (NativeLibrary.TryGetExport(lib, "XInputGetState", out nint getProc))
        {
            _xInputGetState = (delegate* unmanaged[Stdcall]<uint, XINPUT_STATE*, uint>)getProc;
        }

        if (NativeLibrary.TryGetExport(lib, "XInputSetState", out nint setProc))
        {
            _xInputSetState = (delegate* unmanaged[Stdcall]<uint, XINPUT_VIBRATION*, uint>)setProc;
        }
    }

    /// <summary>
    /// Reads XInput player 0..3 full state including turbo buttons, both analog sticks, and raw button bits.
    /// </summary>
    public GamepadPollResult PollPlayerState(int playerIndex, bool xyAsTurbo, out ushort rawButtons)
    {
        rawButtons = 0;
        if (_xInputGetState == null || (uint)playerIndex >= 4u)
        {
            if ((uint)playerIndex < 4u) _connectedPlayers[playerIndex] = false;
            return default;
        }

        XINPUT_STATE state = default;
        if (_xInputGetState((uint)playerIndex, &state) != 0)
        {
            _connectedPlayers[playerIndex] = false;
            return default;
        }

        _connectedPlayers[playerIndex] = true;
        int dzThreshold = Math.Clamp((int)Math.Round(32767.0 * Math.Clamp(DeadzonePercent, 5, 45) / 100.0), 1600, 16000);
        float dzNorm = dzThreshold / 32767f;
        float lxRaw = Math.Clamp(state.Gamepad.sThumbLX / 32767f, -1f, 1f);
        float lyRaw = Math.Clamp(state.Gamepad.sThumbLY / 32767f, -1f, 1f);
        float rxRaw = Math.Clamp(state.Gamepad.sThumbRX / 32767f, -1f, 1f);
        float ryRaw = Math.Clamp(state.Gamepad.sThumbRY / 32767f, -1f, 1f);
        float lx = Math.Abs(lxRaw) >= dzNorm ? lxRaw : 0f;
        float ly = Math.Abs(lyRaw) >= dzNorm ? lyRaw : 0f;
        float rx = Math.Abs(rxRaw) >= dzNorm ? rxRaw : 0f;
        float ry = Math.Abs(ryRaw) >= dzNorm ? ryRaw : 0f;

        ushort b = state.Gamepad.wButtons;
        rawButtons = b;
        uint mask = 0;
        uint turboMask = 0;

        bool isArcade = CurrentPlatform is StormPlatform.Naomi or StormPlatform.Naomi2
            or StormPlatform.Atomiswave or StormPlatform.Hikaru or StormPlatform.SystemSp;

        // Dreamcast / 6-button Arcade layout: A, B, X, Y + LB/RB (C/Z on Arcade, L/R on DC) + LT/RT (L/R)
        if ((b & XINPUT_GAMEPAD_A) != 0) mask |= (uint)StormKeyMask.A;
        if ((b & XINPUT_GAMEPAD_B) != 0) mask |= (uint)StormKeyMask.B;
        if ((b & XINPUT_GAMEPAD_X) != 0)
        {
            if (xyAsTurbo) turboMask |= (uint)StormKeyMask.A;
            else mask |= (uint)StormKeyMask.X;
        }
        if ((b & XINPUT_GAMEPAD_Y) != 0)
        {
            if (xyAsTurbo) turboMask |= (uint)StormKeyMask.B;
            else mask |= (uint)StormKeyMask.Y;
        }
        if ((b & XINPUT_GAMEPAD_BACK) != 0)
        {
            mask |= (uint)(CurrentPlatform == StormPlatform.Dreamcast ? StormKeyMask.DiscNext : StormKeyMask.Coin);
        }
        if ((b & XINPUT_GAMEPAD_LEFT_THUMB) != 0) mask |= (uint)StormKeyMask.Test;
        if ((b & XINPUT_GAMEPAD_RIGHT_THUMB) != 0) mask |= (uint)StormKeyMask.Service;

        if ((b & XINPUT_GAMEPAD_DPAD_RIGHT) != 0 || (CurrentPlatform != StormPlatform.Dreamcast && state.Gamepad.sThumbLX > dzThreshold)) mask |= (uint)StormKeyMask.Right;
        if ((b & XINPUT_GAMEPAD_DPAD_LEFT) != 0 || (CurrentPlatform != StormPlatform.Dreamcast && state.Gamepad.sThumbLX < -dzThreshold)) mask |= (uint)StormKeyMask.Left;
        if ((b & XINPUT_GAMEPAD_DPAD_UP) != 0 || (CurrentPlatform != StormPlatform.Dreamcast && state.Gamepad.sThumbLY > dzThreshold)) mask |= (uint)StormKeyMask.Up;
        if ((b & XINPUT_GAMEPAD_DPAD_DOWN) != 0 || (CurrentPlatform != StormPlatform.Dreamcast && state.Gamepad.sThumbLY < -dzThreshold)) mask |= (uint)StormKeyMask.Down;

        if ((b & XINPUT_GAMEPAD_START) != 0) mask |= (uint)StormKeyMask.Start;
        if (isArcade)
        {
            if ((b & XINPUT_GAMEPAD_LEFT_SHOULDER) != 0) mask |= (uint)StormKeyMask.C;
            if ((b & XINPUT_GAMEPAD_RIGHT_SHOULDER) != 0) mask |= (uint)StormKeyMask.Z;
            if (state.Gamepad.bLeftTrigger > 80) mask |= (uint)StormKeyMask.L;
            if (state.Gamepad.bRightTrigger > 80) mask |= (uint)StormKeyMask.R;
        }
        else if (CurrentPlatform == StormPlatform.Vmu)
        {
            if ((b & XINPUT_GAMEPAD_LEFT_SHOULDER) != 0 || state.Gamepad.bLeftTrigger > 80) mask |= (uint)StormKeyMask.VmuMode;
            if ((b & XINPUT_GAMEPAD_RIGHT_SHOULDER) != 0 || state.Gamepad.bRightTrigger > 80) mask |= (uint)StormKeyMask.VmuSleep;
        }
        else
        {
            if ((b & XINPUT_GAMEPAD_LEFT_SHOULDER) != 0 || state.Gamepad.bLeftTrigger > 80) mask |= (uint)StormKeyMask.L;
            if ((b & XINPUT_GAMEPAD_RIGHT_SHOULDER) != 0 || state.Gamepad.bRightTrigger > 80) mask |= (uint)StormKeyMask.R;
        }

        return new GamepadPollResult(mask, turboMask, lx, ly, rx, ry, state.Gamepad.bLeftTrigger, state.Gamepad.bRightTrigger);
    }

    public GamepadPollResult PollFullState(bool xyAsTurbo) => PollPlayerState(0, xyAsTurbo, out _);

    public void RefreshConnectionStates()
    {
        if (_xInputGetState == null)
        {
            Array.Clear(_connectedPlayers, 0, _connectedPlayers.Length);
            return;
        }
        XINPUT_STATE tmp = default;
        for (uint i = 0; i < 4; i++)
        {
            _connectedPlayers[i] = _xInputGetState(i, &tmp) == 0;
        }
    }

    public static bool IsXInputComboActive(string? binding, ushort rawButtons, byte leftTrigger, byte rightTrigger)
    {
        if (string.IsNullOrWhiteSpace(binding) || binding == "None") return false;
        var parts = binding.Split('+', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries);
        if (parts.Length == 0) return false;
        foreach (string tok in parts)
        {
            bool pressed = tok.ToUpperInvariant() switch
            {
                "START" => (rawButtons & XINPUT_GAMEPAD_START) != 0,
                "BACK" or "SELECT" => (rawButtons & XINPUT_GAMEPAD_BACK) != 0,
                "L3" or "LEFTTHUMB" => (rawButtons & XINPUT_GAMEPAD_LEFT_THUMB) != 0,
                "R3" or "RIGHTTHUMB" => (rawButtons & XINPUT_GAMEPAD_RIGHT_THUMB) != 0,
                "LB" or "LEFTSHOULDER" => (rawButtons & XINPUT_GAMEPAD_LEFT_SHOULDER) != 0,
                "RB" or "RIGHTSHOULDER" => (rawButtons & XINPUT_GAMEPAD_RIGHT_SHOULDER) != 0,
                "A" => (rawButtons & XINPUT_GAMEPAD_A) != 0,
                "B" => (rawButtons & XINPUT_GAMEPAD_B) != 0,
                "X" => (rawButtons & XINPUT_GAMEPAD_X) != 0,
                "Y" => (rawButtons & XINPUT_GAMEPAD_Y) != 0,
                "LT" or "LEFTTRIGGER" => leftTrigger > 85,
                "RT" or "RIGHTTRIGGER" => rightTrigger > 85,
                "UP" or "DPADUP" => (rawButtons & XINPUT_GAMEPAD_DPAD_UP) != 0,
                "DOWN" or "DPADDOWN" => (rawButtons & XINPUT_GAMEPAD_DPAD_DOWN) != 0,
                "LEFT" or "DPADLEFT" => (rawButtons & XINPUT_GAMEPAD_DPAD_LEFT) != 0,
                "RIGHT" or "DPADRIGHT" => (rawButtons & XINPUT_GAMEPAD_DPAD_RIGHT) != 0,
                _ => false,
            };
            if (!pressed) return false;
        }
        return true;
    }

    /// <summary>
    /// Reads XInput player 0 state and returns active-high STORM_KEY_* button bits.
    /// </summary>
    public uint PollButtonMask(out float thumbX, out float thumbY)
    {
        var full = PollFullState(xyAsTurbo: false);
        thumbX = full.LeftThumbX;
        thumbY = full.LeftThumbY;
        return full.ButtonMask;
    }

    public void SetPlayerRumble(int playerIndex, float intensity0To1)
    {
        if (_xInputSetState == null || (uint)playerIndex >= 4u) return;
        ushort motor = (ushort)Math.Clamp((int)(Math.Clamp(intensity0To1, 0f, 1f) * 65535f), 0, 65535);
        if (motor == _lastMotors[playerIndex]) return;
        _lastMotors[playerIndex] = motor;

        var vib = new XINPUT_VIBRATION
        {
            wLeftMotorSpeed = motor,
            wRightMotorSpeed = (ushort)(motor * 3 / 4)
        };
        _xInputSetState((uint)playerIndex, &vib);
    }

    public void SetRumble(float intensity0To1) => SetPlayerRumble(0, intensity0To1);

    public void StopRumble()
    {
        for (int i = 0; i < 4; i++) SetPlayerRumble(i, 0f);
    }
}
