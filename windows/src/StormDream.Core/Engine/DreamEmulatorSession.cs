// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Buffers.Binary;
using System.Diagnostics;
using System.IO.Compression;
using System.Net.Sockets;
using StormDream.Core.Audio;
using StormDream.Core.Configuration;
using StormDream.Core.Input;
using StormDream.Core.Library;
using StormDream.Core.Localization;
using StormDream.Core.Native;
using StormDream.Core.Paths;
using StormDream.Core.Subsystems;

namespace StormDream.Core.Engine;

public readonly record struct DreamFrameMetrics(
    int Width,
    int Height,
    float TargetFps,
    double MeasuredFps,
    double FrameTimeMs,
    float RumbleIntensity,
    int RewindAvailableFrames,
    string ActiveCore
);

/// <summary>
/// Thread-safe emulation session driving storm_dream_core.dll at 60.0988 Hz NTSC / 50.007 Hz PAL with Stopwatch pacing,
/// WinMM 48kHz audio output, XInput gamepad forwarding, 10 savestate slots, auto-SRAM flush,
/// IPS/UPS/BPS soft patching, rewind, run-ahead, fast-forward 1x..8x, FDS disk & Zapper peripherals.
/// </summary>
public sealed unsafe class DreamEmulatorSession : IDisposable
{
    public const double NominalGbaFps = 60.0988;
    public const int SavestateSlotCount = 10;

    private readonly object _coreLock = new();
    private readonly object _frameLock = new();
    private readonly WinMmAudioOutput _audioOut = new();
    private readonly XInputGamepadService _gamepad = new();
    private readonly short[] _audioScratch = new short[4096 * 2];

    private nint _ctx;
    private Thread? _runnerThread;
    private volatile bool _stopRequested;
    private volatile bool _isPaused;
    private volatile bool _isRunning;

    private uint _keyboardMask;
    private uint _keyboardMaskP2;
    private uint _overlayMask;
    private bool _overlayPlayer2Start;
    private uint _keyboardTurboMask;
    private uint _overlayTurboMask;
    private int _activeVirtualPort;
    private bool _swapP1P2Gamepad;
    private int _turboRateHz = 15;
    private bool _xInputXyAsTurbo = true;
    private string _rsLeftAction = "Rewind";
    private string _rsRightAction = "FastForward";
    private string _rsUpAction = "None";
    private string _rsDownAction = "None";
    private bool _rsFastForwardActive;
    private bool _rsQuickSaveLatch;
    private bool _rsQuickLoadLatch;
    private float _rewindSpeed = 1.0f;
    private int _rewindInterval = 2;
    private float _rewindStepAccum;
    private volatile bool _externalRewindHeld;
    private float _fastForwardMult = 1.0f;
    private bool _fastForwardActive;
    private volatile bool _muteAudioOnFastForward;

    private byte[] _frameBgra = new byte[240 * 160 * 4];
    private byte[] _prevFrameBgra = new byte[240 * 160 * 4];
    private int _frameWidth = 240;
    private int _frameHeight = 240;
    private float _targetFps = (float)NominalGbaFps;
    private long _frameCounter;
    private long _frameSeq;
    private long _lastFrameTicks;
    private long _framePeriodTicks = (long)Math.Round(Stopwatch.Frequency / NominalGbaFps);
    private double _measuredFps = NominalGbaFps;
    private double _lastFrameMs = 16.64;
    private float _lastRumble;
    private string _activeCoreName = "STORM CORE";
    private string _activeRomKey = string.Empty;
    private DreamRomRecord? _activeRom;
    private string _activeSramPath = string.Empty;
    private bool _sramLoaded;

    private bool _hardcoreMode;
    private RetroAchievementsService? _raService;
    private RaGameSessionInfo? _activeRaSession;
    private string _activeGameHash = string.Empty;
    private string _currentRichPresence = string.Empty;
    private Timer? _raPingTimer;
    private readonly Dictionary<uint, (int Value, int Target, string Formatted)> _measuredProgress = new();
    private readonly HashSet<uint> _primedAchievements = [];
    private readonly object _raStateLock = new();

    public bool IsRunning => _isRunning;
    public bool IsPaused => _isPaused;
    public bool IsFastForward => _fastForwardActive;
    public bool IsRewindActive => _externalRewindHeld && !_hardcoreMode;
    public float RewindSpeed => _rewindSpeed;
    public bool IsHardcoreMode => _hardcoreMode;
    public float FastForwardMultiplier => _fastForwardMult;
    public nint NativeContext => _ctx;
    public StormPlatform ActivePlatform { get; private set; } = StormPlatform.None;
    public StormHwFlags ActiveHardwareFlags { get; private set; } = StormHwFlags.None;
    public string ActiveRomKey => _activeRomKey;
    public DreamRomRecord? ActiveRom => _activeRom;
    public StormVideoFilter ResolveEffectiveVideoFilter(DreamAppSettings settings) => _activeRom?.OverrideVideoFilter ?? settings.VideoFilter;
    public DreamScaleMode ResolveEffectiveScaleMode(DreamAppSettings settings) => _activeRom?.OverrideScaleMode ?? settings.ScaleMode;
    public string LoadedRaHash { get; private set; } = string.Empty;
    public string CurrentRichPresence => _currentRichPresence;
    public XInputGamepadService Gamepad => _gamepad;

    public event Action<DreamFrameMetrics>? FrameCompleted;
    public event Action<string>? StatusMessage;
    public event Action<RaAchievementInfo, bool>? RaAchievementUnlocked;
    public event Action<uint, string, bool>? RaChallengePrimedChanged;
    public event Action<uint, string, int, int, string>? RaMeasuredProgressUpdated;
    public event Action<uint, string, int, string, StormRaEventType>? RaLeaderboardUpdated;
    public event Action<string>? RaRichPresenceUpdated;
    public event Action<RaGameSessionInfo, bool>? RaSessionActivated;

    public IReadOnlyDictionary<uint, (int Value, int Target, string Formatted)> GetMeasuredProgressSnapshot()
    {
        lock (_raStateLock) return new Dictionary<uint, (int, int, string)>(_measuredProgress);
    }

    public IReadOnlySet<uint> GetPrimedAchievementsSnapshot()
    {
        lock (_raStateLock) return new HashSet<uint>(_primedAchievements);
    }

    public DreamEmulatorSession()
    {
        if (NativeCoreBindings.IsAvailable)
        {
            _ctx = NativeCoreBindings.storm_dream_create();
        }
    }

    public void ApplySettings(DreamAppSettings settings, bool hardcoreActive = false)
    {
        if (_ctx == nint.Zero || !NativeCoreBindings.IsAvailable) return;

        StormDreamConfig cfg = default;
        NativeCoreBindings.storm_dream_get_default_config(&cfg);

        cfg.compiler_mode = settings.EnableStormCompiler
            ? Math.Clamp(settings.StormCompilerMode, 0, 5)
            : (int)StormCompilerMode.Accuracy;
        cfg.region_mode = (int)settings.RegionMode;
        cfg.resolution_scale = Math.Clamp(settings.ResolutionScale, 1, 4);
        cfg.widescreen_hack = settings.WidescreenHack ? 1 : 0;
        cfg.per_pixel_alpha = settings.PerPixelAlpha ? 1 : 0;
        cfg.cable_type = (int)settings.CableType;
        cfg.vmu_palette = (int)settings.VmuPalette;
        cfg.enable_vmu_audio = settings.EnableVmuAudio ? 1 : 0;
        var effVideoFilter = _activeRom?.OverrideVideoFilter ?? settings.VideoFilter;
        cfg.fsr_mode = effVideoFilter == StormVideoFilter.Fsr3 ? 2 : (effVideoFilter == StormVideoFilter.Fsr1 ? 1 : 0);
        cfg.fsr_quality = Math.Clamp(settings.FsrQualityMode, 0, 5);
        if (!string.IsNullOrWhiteSpace(settings.BiosDcDir))
        {
            string trimmedBios = settings.BiosDcDir.TrimEnd('\\', '/');
            if (trimmedBios.EndsWith(Path.DirectorySeparatorChar + "dc", StringComparison.OrdinalIgnoreCase) ||
                trimmedBios.EndsWith("/dc", StringComparison.OrdinalIgnoreCase))
            {
                trimmedBios = trimmedBios.Length > 3 ? trimmedBios[..^3] : ".";
            }
            if (Directory.Exists(trimmedBios)) cfg.SetBiosDcDir(trimmedBios);
        }
        if (File.Exists(settings.VmuBiosPath)) cfg.SetVmuBiosPath(settings.VmuBiosPath);
        cfg.color_correction_mode = (int)settings.ColorCorrectionMode;
        cfg.video_filter = (int)effVideoFilter;
        cfg.audio_highpass_mode = (int)settings.AudioHighpassMode;
        cfg.audio_interp_mode = (int)settings.AudioInterpMode;
        for (int i = 0; i < 6; i++)
        {
            cfg.channel_volumes[i] = Math.Clamp(settings.ChannelVolumes[i], 0f, 1.5f);
        }
        cfg.master_volume = Math.Clamp(settings.MasterVolume, 0f, 2.0f);
        bool effHardcore = hardcoreActive || _hardcoreMode;
        cfg.run_ahead_frames = Math.Clamp(settings.RunAheadFrames, 0, 2);
        bool effRewindEnabled = _activeRom?.OverrideRewindEnabled ?? settings.RewindEnabled;
        cfg.rewind_enabled = (effRewindEnabled && !effHardcore) ? 1 : 0;
        cfg.rewind_buffer_mb = Math.Clamp(settings.RewindBufferMb, 4, 128);
        cfg.rewind_interval = Math.Clamp(settings.RewindInterval, 1, 10);
        _rewindSpeed = Math.Clamp(settings.RewindSpeed <= 0f ? 1.0f : settings.RewindSpeed, 0.5f, 4.0f);
        _activeVirtualPort = 0;
        _swapP1P2Gamepad = settings.SwapP1P2Gamepad;
        _gamepad.DeadzonePercent = Math.Clamp(settings.GamepadDeadzonePercent, 5, 45);
        cfg.dynamic_rate_control = settings.DynamicRateControl ? 1 : 0;
        cfg.drc_max_skew = Math.Clamp(settings.DrcMaxSkew, 0.001f, 0.05f);
        cfg.optimization_profile = (int)settings.OptimizationProfile;

        int effectiveOverclock = effHardcore ? 100 : Math.Clamp(settings.CpuOverclockPct, 50, 400);

        lock (_coreLock)
        {
            NativeCoreBindings.storm_dream_set_config(_ctx, &cfg);
            NativeCoreBindings.storm_dream_set_upscale(_ctx, Math.Clamp(settings.ResolutionScale, 1, 4), (int)settings.UpscaleMode);
            NativeCoreBindings.storm_dream_set_performance(_ctx, effectiveOverclock, Math.Clamp(settings.FrameSkip, 0, 4));
            RefreshVideoInfoLocked();
        }

        _muteAudioOnFastForward = settings.MuteAudioOnFastForward;
        _audioOut.IsMuted = settings.AudioMuted;
        _audioOut.Volume = 1.0f;
        _audioOut.StereoPanoramaLevel = Math.Clamp(settings.AudioStereoPanorama, 0, 12);
        _turboRateHz = Math.Clamp(settings.TurboRateHz, 5, 30);
        _xInputXyAsTurbo = settings.XInputXYAsTurbo;
        _rsLeftAction = string.IsNullOrWhiteSpace(settings.RightStickLeftAction) ? "Rewind" : settings.RightStickLeftAction;
        _rsRightAction = string.IsNullOrWhiteSpace(settings.RightStickRightAction) ? "FastForward" : settings.RightStickRightAction;
        _rsUpAction = string.IsNullOrWhiteSpace(settings.RightStickUpAction) ? "None" : settings.RightStickUpAction;
        _rsDownAction = string.IsNullOrWhiteSpace(settings.RightStickDownAction) ? "None" : settings.RightStickDownAction;
        float effFastForwardMult = _activeRom?.OverrideFastForwardMultiplier ?? settings.FastForwardMultiplier;
        _fastForwardMult = Math.Clamp(effFastForwardMult, 1f, 8f);
    }

    public bool LoadAndStartRom(
        DreamRomRecord rom,
        DreamAppSettings settings,
        DreamCheatService cheatService,
        RetroAchievementsService raService)
    {
        Stop();
        if (_ctx == nint.Zero || !File.Exists(rom.FilePath)) return false;

        _activeRom = rom;
        _raService = raService;
        _hardcoreMode = raService.IsEnabled && raService.IsHardcoreMode;
        LoadedRaHash = string.Empty;
        ApplySettings(settings, _hardcoreMode);

        int rc = -1;
        StormDreamRomInfo info = default;
        bool is7z = string.Equals(Path.GetExtension(rom.FilePath), ".7z", StringComparison.OrdinalIgnoreCase);
        bool isZip = is7z || string.Equals(Path.GetExtension(rom.FilePath), ".zip", StringComparison.OrdinalIgnoreCase);

        lock (_coreLock)
        {
            NativeCoreBindings.storm_dream_ra_clear_all(_ctx);
            NativeCoreBindings.storm_dream_set_hardcore_mode(_ctx, 0);

            if (isZip)
            {
                // First pass the archive directly so Flycast / StormVmuCore / Hikaru can load multi-ROM .zip/.7z intact
                rc = NativeCoreBindings.storm_dream_load_rom_file(_ctx, rom.FilePath);
                if (rc != 0)
                {
                    bool okArch = is7z
                        ? DreamRomLibrary.TryExtractRomFrom7z(rom.FilePath, out byte[] zipRomBytes, out string innerEntryName)
                        : DreamRomLibrary.TryExtractRomFromZip(rom.FilePath, out zipRomBytes, out innerEntryName);
                    if (!okArch) return false;
                    fixed (byte* p = zipRomBytes)
                    {
                        rc = NativeCoreBindings.storm_dream_load_rom_buffer(_ctx, p, (nuint)zipRomBytes.Length, innerEntryName);
                    }
                }
            }
            else
            {
                rc = NativeCoreBindings.storm_dream_load_rom_file(_ctx, rom.FilePath);
                if (rc != 0)
                {
                    byte[] raw = File.ReadAllBytes(rom.FilePath);
                    fixed (byte* p = raw)
                    {
                        rc = NativeCoreBindings.storm_dream_load_rom_buffer(_ctx, p, (nuint)raw.Length, rom.FilePath);
                    }
                }
            }
            if (rc != 0) return false;

            // Auto-apply matching .ips / .ups / .bps soft patch if present alongside ROM (pre-boot only, before Hardcore lock)
            TryAutoApplyAdjacentPatchLocked(rom.FilePath);

            NativeCoreBindings.storm_dream_set_hardcore_mode(_ctx, _hardcoreMode ? 1 : 0);

            NativeCoreBindings.storm_dream_get_rom_info(_ctx, &info);
            ActivePlatform = (StormPlatform)info.platform;
            ActiveHardwareFlags = (StormHwFlags)info.hw_flags;
            _gamepad.CurrentPlatform = ActivePlatform;
            string activeCore = info.GetActiveCore();
            _activeCoreName = string.IsNullOrWhiteSpace(activeCore) ? "STORM DREAM" : activeCore;
            _raService.SetActiveCore(_activeCoreName);

            string? loadedHash = NativeCoreBindings.GetLoadedRaHash(_ctx);
            LoadedRaHash = !string.IsNullOrWhiteSpace(loadedHash)
                ? loadedHash
                : raService.ComputeRomHash(rom.FilePath, ActivePlatform);
            _activeRomKey = !string.IsNullOrWhiteSpace(rom.FileName) ? rom.FileName : rom.GameCode;
            _activeSramPath = StormDreamPaths.GetSaveFilePath(_activeRomKey);

            if (File.Exists(_activeSramPath))
            {
                _sramLoaded = NativeCoreBindings.storm_dream_load_sram_file(_ctx, _activeSramPath) == 0;
            }
            else
            {
                _sramLoaded = false;
            }

            RefreshVideoInfoLocked();

            bool cheatsAllowed = !_hardcoreMode && raService.IsFeatureAllowedInCurrentMode("cheats");
            cheatService.LoadCheatsForRom(_activeRomKey);
            cheatService.ApplyToNative(_ctx, cheatsAllowed);
        }

        _frameCounter = 0;
        _isPaused = false;
        _fastForwardActive = false;
        _stopRequested = false;
        _isRunning = true;
        _audioOut.BeginHighResTimer();

        _runnerThread = new Thread(EmulationLoop)
        {
            IsBackground = true,
            Name = "STORM_DREAM_EmuLoop",
            Priority = ThreadPriority.AboveNormal
        };
        _runnerThread.Start();
        return true;
    }

    public bool LoadRomBufferForTest(byte[] romBytes, string virtualName, StormCompilerMode compilerMode = StormCompilerMode.Auto)
    {
        if (_ctx == nint.Zero || romBytes.Length == 0) return false;
        lock (_coreLock)
        {
            StormDreamConfig cfg = default;
            NativeCoreBindings.storm_dream_get_default_config(&cfg);
            cfg.compiler_mode = (int)compilerMode;
            cfg.rewind_enabled = 1;
            NativeCoreBindings.storm_dream_set_config(_ctx, &cfg);

            int rc;
            fixed (byte* p = romBytes)
            {
                rc = NativeCoreBindings.storm_dream_load_rom_buffer(_ctx, p, (nuint)romBytes.Length, virtualName);
            }
            if (rc != 0) return false;

            StormDreamRomInfo info = default;
            NativeCoreBindings.storm_dream_get_rom_info(_ctx, &info);
            ActivePlatform = (StormPlatform)info.platform;
            _gamepad.CurrentPlatform = ActivePlatform;
            _activeCoreName = info.GetActiveCore();
            RefreshVideoInfoLocked();
            return true;
        }
    }

    public bool RunSingleFrameForTest(out int width, out int height)
    {
        width = _frameWidth;
        height = _frameHeight;
        if (_ctx == nint.Zero) return false;

        lock (_coreLock)
        {
            if (NativeCoreBindings.storm_dream_run_frame(_ctx) != 0) return false;
            RefreshVideoInfoLocked();
            CopyFrameLocked();
            width = _frameWidth;
            height = _frameHeight;
            return true;
        }
    }

    public void Stop()
    {
        StopRaPingTimer();
        _stopRequested = true;
        _isRunning = false;
        if (_runnerThread != null && _runnerThread.IsAlive)
        {
            _runnerThread.Join(1500);
        }
        _runnerThread = null;
        _activeRom = null;
        _gamepad.CurrentPlatform = StormPlatform.None;
        _gamepad.StopRumble();
        _audioOut.ResetQueue();
        _audioOut.EndHighResTimer();

        lock (_raStateLock)
        {
            _activeRaSession = null;
            _activeGameHash = string.Empty;
            _currentRichPresence = string.Empty;
            _measuredProgress.Clear();
            _primedAchievements.Clear();
        }
        LoadedRaHash = string.Empty;

        lock (_coreLock)
        {
            FlushSramLocked();
            if (_ctx != nint.Zero)
            {
                NativeCoreBindings.storm_dream_ra_clear_all(_ctx);
                NativeCoreBindings.storm_dream_unload_rom(_ctx);
            }
        }
    }

    public void SetPaused(bool paused)
    {
        _isPaused = paused;
        if (paused)
        {
            _gamepad.StopRumble();
            _audioOut.ResetQueue();
            lock (_coreLock)
            {
                FlushSramLocked();
            }
        }
    }

    public void Reset()
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero && _isRunning)
            {
                FlushSramLocked();
                NativeCoreBindings.storm_dream_reset(_ctx);
                NativeCoreBindings.storm_dream_ra_reset(_ctx);
            }
        }
        lock (_raStateLock)
        {
            _measuredProgress.Clear();
            _primedAchievements.Clear();
        }
        StatusMessage?.Invoke(DreamLoc.T("CoreConsoleReset"));
    }

    public void SetKeyboardMask(uint mask) => _keyboardMask = mask;
    public void SetKeyboardMaskP2(uint mask) => _keyboardMaskP2 = mask;
    public void SetOverlayMask(uint mask) => _overlayMask = mask;
    public void SetPlayer2TouchStart(bool pressed) => _overlayPlayer2Start = pressed;
    public void SetKeyboardTurboMask(uint mask) => _keyboardTurboMask = mask;
    public void SetOverlayTurboMask(uint mask) => _overlayTurboMask = mask;
    public void SetRewindSpeed(float speed) => _rewindSpeed = Math.Clamp(speed <= 0f ? 1.0f : speed, 0.5f, 4.0f);

    public void SetRewindHeld(bool held)
    {
        if (held && _hardcoreMode)
        {
            _externalRewindHeld = false;
            return;
        }
        if (held)
        {
            if (_ctx != nint.Zero && NativeCoreBindings.storm_dream_rewind_available_frames(_ctx) <= 0)
            {
                _externalRewindHeld = false;
                return;
            }
            if (_fastForwardActive)
            {
                SetFastForward(false, _fastForwardMult);
            }
        }
        _externalRewindHeld = held;
    }

    public void SetFastForward(bool enabled, float multiplier = 3.0f)
    {
        if (_hardcoreMode && enabled && multiplier < 1.0f)
        {
            StatusMessage?.Invoke(DreamLoc.T("CoreSlowdownHardcoreBlocked"));
            multiplier = 1.0f;
            enabled = false;
        }
        if (enabled && _externalRewindHeld)
        {
            _externalRewindHeld = false;
        }
        _fastForwardActive = enabled;
        _fastForwardMult = _hardcoreMode
            ? Math.Clamp(multiplier, 1.0f, 8.0f)
            : Math.Clamp(multiplier, 0.25f, 8.0f);
        lock (_coreLock)
        {
            if (_ctx != nint.Zero)
            {
                NativeCoreBindings.storm_dream_set_fast_forward(_ctx, enabled ? _fastForwardMult : 1.0f);
            }
        }
    }

    public bool StepFrame()
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(DreamLoc.T("CoreStepHardcoreBlocked"));
            return false;
        }
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            int rc = NativeCoreBindings.storm_dream_run_frame(_ctx);
            if (rc == 0)
            {
                CopyFrameLocked();
                return true;
            }
            return false;
        }
    }

    public void SwapNextDisc(int discIndex = -1) { lock (_coreLock) { if (_ctx != nint.Zero) NativeCoreBindings.storm_dream_disc_swap(_ctx, discIndex); } }
    public void InsertCoin(int slot = 0) { lock (_coreLock) { if (_ctx != nint.Zero) NativeCoreBindings.storm_dream_insert_coin(_ctx, slot); } }
    public void SetJvsService(bool testPressed, bool servicePressed) { lock (_coreLock) { if (_ctx != nint.Zero) NativeCoreBindings.storm_dream_set_jvs_service(_ctx, testPressed ? 1 : 0, servicePressed ? 1 : 0); } }
    public void SetPlayerAnalog(int player, float x, float y, byte lt = 0, byte rt = 0)
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero)
            {
                short sx = (short)Math.Clamp((int)Math.Round(x * 32767f), -32768, 32767);
                short sy = (short)Math.Clamp((int)Math.Round(y * 32767f), -32768, 32767);
                NativeCoreBindings.storm_dream_set_player_analog(_ctx, player, sx, sy, lt, rt);
            }
        }
    }

    public bool ApplyPatchFile(string patchPath)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(DreamLoc.T("CorePatchHardcoreBlocked"));
            return false;
        }
        if (string.IsNullOrWhiteSpace(patchPath) || !File.Exists(patchPath)) return false;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            int rc = NativeCoreBindings.storm_dream_apply_patch_file(_ctx, patchPath);
            if (rc == 0)
            {
                RefreshVideoInfoLocked();
                StatusMessage?.Invoke(DreamLoc.Format("CorePatchAppliedFmt", Path.GetFileName(patchPath)));
                return true;
            }
            return false;
        }
    }

    public bool SaveState(int slot)
    {
        if (slot < 0 || slot >= SavestateSlotCount || string.IsNullOrWhiteSpace(_activeRomKey)) return false;
        Directory.CreateDirectory(StormDreamPaths.StatesDirectory);
        string path = StormDreamPaths.GetSaveStateFilePath(_activeRomKey, slot);
        bool ok;
        byte[]? raProg = null;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            ok = NativeCoreBindings.storm_dream_save_state_file(_ctx, path) == 0;
            FlushSramLocked();
            if (ok)
            {
                if (!_hardcoreMode)
                {
                    raProg = NativeCoreBindings.SerializeRaProgress(_ctx);
                }
                CopyFrameLocked();
                try
                {
                    string thumbPath = StormDreamPaths.GetSaveStateThumbnailPath(_activeRomKey, slot);
                    lock (_frameLock)
                    {
                        if (_frameBgra.Length >= _frameWidth * _frameHeight * 4 && _frameWidth > 0 && _frameHeight > 0)
                        {
                            WriteBgraPng(thumbPath, _frameBgra, _frameWidth, _frameHeight);
                        }
                    }
                }
                catch
                {
                }
            }
        }
        if (ok && !_hardcoreMode && raProg is { Length: > 0 })
        {
            try { File.WriteAllBytes(path + ".raprog", raProg); } catch { }
        }
        if (ok) StatusMessage?.Invoke(DreamLoc.Format("CoreStateSavedFmt", slot + 1));
        return ok;
    }

    public bool LoadState(int slot)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(DreamLoc.T("CoreLoadHardcoreBlocked"));
            return false;
        }
        if (slot < 0 || slot >= SavestateSlotCount || string.IsNullOrWhiteSpace(_activeRomKey)) return false;
        string path = StormDreamPaths.GetSaveStateFilePath(_activeRomKey, slot);
        if (!File.Exists(path)) return false;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            bool ok = NativeCoreBindings.storm_dream_load_state_file(_ctx, path) == 0;
            if (ok)
            {
                string progPath = path + ".raprog";
                if (File.Exists(progPath))
                {
                    try
                    {
                        byte[] progBytes = File.ReadAllBytes(progPath);
                        NativeCoreBindings.DeserializeRaProgress(_ctx, progBytes);
                    }
                    catch { }
                }
                CopyFrameLocked();
                StatusMessage?.Invoke(DreamLoc.Format("CoreStateLoadedFmt", slot + 1));
            }
            return ok;
        }
    }

    public bool RewindStep()
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(DreamLoc.T("CoreRewindHardcoreBlocked"));
            return false;
        }
        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return false;
            NativeCoreBindings.storm_dream_flush_rewind_audio(_ctx);
            _audioOut.ResetQueue();
            if (NativeCoreBindings.storm_dream_rewind_step(_ctx) == 0)
            {
                CopyFrameLocked();
                return true;
            }
            return false;
        }
    }

    public int GetRewindAvailableFrames()
    {
        lock (_coreLock)
        {
            return _ctx != nint.Zero ? NativeCoreBindings.storm_dream_rewind_available_frames(_ctx) : 0;
        }
    }

    public int CopyCurrentFrameBgra(ref byte[] dst, out int width, out int height)
    {
        lock (_frameLock)
        {
            width = _frameWidth;
            height = _frameHeight;
            int need = width * height * 4;
            if (dst.Length != need) dst = new byte[need];
            Buffer.BlockCopy(_frameBgra, 0, dst, 0, Math.Min(need, _frameBgra.Length));
            return need;
        }
    }

    public bool CopyFramePairBgra(ref byte[] prevDst, ref byte[] currDst, out int width, out int height, out long seq, out float progress)
    {
        lock (_frameLock)
        {
            width = _frameWidth;
            height = _frameHeight;
            seq = _frameSeq;
            int need = width * height * 4;
            if (need <= 0 || _frameBgra.Length < need || _frameSeq <= 0)
            {
                progress = 0f;
                return false;
            }

            if (currDst.Length != need) currDst = new byte[need];
            if (prevDst.Length != need) prevDst = new byte[need];

            Buffer.BlockCopy(_frameBgra, 0, currDst, 0, need);
            if (_prevFrameBgra.Length >= need)
            {
                Buffer.BlockCopy(_prevFrameBgra, 0, prevDst, 0, need);
            }
            else
            {
                Buffer.BlockCopy(_frameBgra, 0, prevDst, 0, need);
            }

            if (_isPaused || _fastForwardActive || !_isRunning)
            {
                progress = 0f;
            }
            else
            {
                long now = Stopwatch.GetTimestamp();
                long period = Math.Max(1L, _framePeriodTicks);
                progress = Math.Clamp((float)((now - _lastFrameTicks) / (double)period), 0f, 1f);
            }
            return true;
        }
    }

    private static void ApplyRightStickAction(
        string action,
        ref bool rsRewind,
        ref bool rsFf,
        ref bool rsQuickSave,
        ref bool rsQuickLoad,
        ref uint rsKeyMask,
        ref uint rsTurboMask)
    {
        switch (action)
        {
            case "Rewind": rsRewind = true; break;
            case "FastForward": rsFf = true; break;
            case "QuickSave": rsQuickSave = true; break;
            case "QuickLoad": rsQuickLoad = true; break;
            case "TurboA": rsTurboMask |= (uint)StormKeyMask.A; break;
            case "TurboB": rsTurboMask |= (uint)StormKeyMask.B; break;
            case "TurboL": rsTurboMask |= (uint)StormKeyMask.L; break;
            case "TurboR": rsTurboMask |= (uint)StormKeyMask.R; break;
            case "A": rsKeyMask |= (uint)StormKeyMask.A; break;
            case "B": rsKeyMask |= (uint)StormKeyMask.B; break;
            case "X": rsKeyMask |= (uint)StormKeyMask.X; break;
            case "Y": rsKeyMask |= (uint)StormKeyMask.Y; break;
            case "C": rsKeyMask |= (uint)StormKeyMask.C; break;
            case "Z": rsKeyMask |= (uint)StormKeyMask.Z; break;
            case "L": rsKeyMask |= (uint)StormKeyMask.L; break;
            case "R": rsKeyMask |= (uint)StormKeyMask.R; break;
            case "Coin": rsKeyMask |= (uint)StormKeyMask.Coin; break;
            case "Test": rsKeyMask |= (uint)StormKeyMask.Test; break;
            case "Service": rsKeyMask |= (uint)StormKeyMask.Service; break;
            case "VmuMode": rsKeyMask |= (uint)StormKeyMask.VmuMode; break;
            case "VmuSleep": rsKeyMask |= (uint)StormKeyMask.VmuSleep; break;
            case "DiscNext": rsKeyMask |= (uint)StormKeyMask.DiscNext; break;
            case "Start": rsKeyMask |= (uint)StormKeyMask.Start; break;
        }
    }

    private void EmulationLoop()
    {
        var sw = Stopwatch.StartNew();
        double nextFrameDueSec = sw.Elapsed.TotalSeconds;
        long fpsSampleStartTicks = sw.ElapsedTicks;
        int fpsSampleFrames = 0;
        int sramFlushTick = 0;
        bool wasRewinding = false;

        while (!_stopRequested)
        {
            if (_isPaused)
            {
                Thread.Sleep(16);
                nextFrameDueSec = sw.Elapsed.TotalSeconds;
                continue;
            }

            double frameStartMs = sw.Elapsed.TotalMilliseconds;
            var gp0 = _gamepad.PollPlayerState(0, _xInputXyAsTurbo, out _);
            var gp1 = _gamepad.PollPlayerState(1, _xInputXyAsTurbo, out _);
            var gpPrimary = _swapP1P2Gamepad ? gp1 : gp0;
            var gpSecondary = _swapP1P2Gamepad ? gp0 : gp1;
            float stickX = gpPrimary.LeftThumbX;
            float stickY = gpPrimary.LeftThumbY;

            bool rsRewind = false;
            bool rsFf = false;
            bool rsQuickSave = false;
            bool rsQuickLoad = false;
            uint rsKeyMask = 0;
            uint rsTurboMask = 0;

            if ((Math.Abs(gpPrimary.RightThumbX) > 0.45f || Math.Abs(gpPrimary.RightThumbY) > 0.45f))
            {
                if (gpPrimary.RightThumbX < -0.45f) ApplyRightStickAction(_rsLeftAction, ref rsRewind, ref rsFf, ref rsQuickSave, ref rsQuickLoad, ref rsKeyMask, ref rsTurboMask);
                if (gpPrimary.RightThumbX > 0.45f) ApplyRightStickAction(_rsRightAction, ref rsRewind, ref rsFf, ref rsQuickSave, ref rsQuickLoad, ref rsKeyMask, ref rsTurboMask);
                if (gpPrimary.RightThumbY > 0.45f) ApplyRightStickAction(_rsUpAction, ref rsRewind, ref rsFf, ref rsQuickSave, ref rsQuickLoad, ref rsKeyMask, ref rsTurboMask);
                if (gpPrimary.RightThumbY < -0.45f) ApplyRightStickAction(_rsDownAction, ref rsRewind, ref rsFf, ref rsQuickSave, ref rsQuickLoad, ref rsKeyMask, ref rsTurboMask);
            }

            if (rsQuickSave && !_rsQuickSaveLatch) SaveState(0);
            _rsQuickSaveLatch = rsQuickSave;

            if (rsQuickLoad && !_rsQuickLoadLatch) LoadState(0);
            _rsQuickLoadLatch = rsQuickLoad;

            if (rsFf && !_rsFastForwardActive)
            {
                SetFastForward(true, Math.Max(_fastForwardMult, 2.0f));
                _rsFastForwardActive = true;
            }
            else if (!rsFf && _rsFastForwardActive)
            {
                SetFastForward(false, _fastForwardMult);
                _rsFastForwardActive = false;
            }

            int steps = _fastForwardActive ? Math.Clamp((int)Math.Round(_fastForwardMult), 2, 8) : 1;
            double turboPeriodMs = 1000.0 / Math.Clamp(_turboRateHz, 5, 30);
            uint virtTurboSources = _keyboardTurboMask | _overlayTurboMask | rsTurboMask;
            bool virtTurboOn = virtTurboSources != 0 && ((sw.Elapsed.TotalMilliseconds % turboPeriodMs) < (turboPeriodMs * 0.5));
            uint virtMask = _keyboardMask | _overlayMask | rsKeyMask | (virtTurboOn ? virtTurboSources : 0u);

            bool p0TurboOn = gpPrimary.TurboMask != 0 && ((sw.Elapsed.TotalMilliseconds % turboPeriodMs) < (turboPeriodMs * 0.5));
            bool p1TurboOn = gpSecondary.TurboMask != 0 && ((sw.Elapsed.TotalMilliseconds % turboPeriodMs) < (turboPeriodMs * 0.5));
            uint maskP0 = gpPrimary.ButtonMask | (p0TurboOn ? gpPrimary.TurboMask : 0u) | virtMask;
            uint maskP1 = gpSecondary.ButtonMask | (p1TurboOn ? gpSecondary.TurboMask : 0u) | _keyboardMaskP2 | (_overlayPlayer2Start ? (uint)StormKeyMask.Start : 0u);

            int rwAvail = 0;
            float rumble = 0f;

            lock (_coreLock)
            {
                if (_ctx == nint.Zero || _stopRequested) break;

                if ((rsRewind || _externalRewindHeld) && !_hardcoreMode)
                {
                    if (!wasRewinding)
                    {
                        wasRewinding = true;
                        _rewindStepAccum = 1.0f;
                        NativeCoreBindings.storm_dream_set_rewind_active(_ctx, 1);
                        NativeCoreBindings.storm_dream_flush_rewind_audio(_ctx);
                        _audioOut.ResetQueue();
                    }
                    else
                    {
                        float rwM = Math.Clamp(_rewindSpeed, 0.5f, 4.0f);
                        float rwRate = rwM <= 0.55f ? 0.10f
                            : rwM <= 1.05f ? 0.25f
                            : rwM <= 1.55f ? 0.50f
                            : rwM <= 2.05f ? 1.00f
                            : rwM <= 3.05f ? 2.00f
                            : 3.50f;
                        _rewindStepAccum += rwRate / Math.Max(1, _rewindInterval);
                    }
                    bool bufferEmpty = false;
                    while (_rewindStepAccum >= 1.0f)
                    {
                        _rewindStepAccum -= 1.0f;
                        if (NativeCoreBindings.storm_dream_rewind_step(_ctx) == 0)
                        {
                            CopyFrameLocked();
                        }
                        else
                        {
                            _rewindStepAccum = 0f;
                            bufferEmpty = true;
                            break;
                        }
                    }
                    rumble = 0f;
                    _lastRumble = 0f;
                    rwAvail = NativeCoreBindings.storm_dream_rewind_available_frames(_ctx);
                    if ((bufferEmpty || rwAvail <= 0) && _externalRewindHeld)
                    {
                        _externalRewindHeld = false;
                        wasRewinding = false;
                        _rewindStepAccum = 0f;
                        NativeCoreBindings.storm_dream_set_rewind_active(_ctx, 0);
                    }
                }
                else
                {
                    if (wasRewinding)
                    {
                        wasRewinding = false;
                        _rewindStepAccum = 0f;
                        NativeCoreBindings.storm_dream_set_rewind_active(_ctx, 0);
                    }
                    NativeCoreBindings.storm_dream_set_player_keys(_ctx, 0, maskP0);
                    NativeCoreBindings.storm_dream_set_player_keys(_ctx, 1, maskP1);
                    short ax0 = (short)Math.Clamp((int)Math.Round(stickX * 32767f), -32768, 32767);
                    short ay0 = (short)Math.Clamp((int)Math.Round(-stickY * 32767f), -32768, 32767);
                    NativeCoreBindings.storm_dream_set_player_analog(_ctx, 0, ax0, ay0, gpPrimary.LeftTrigger, gpPrimary.RightTrigger);
                    short ax1 = (short)Math.Clamp((int)Math.Round(gpSecondary.LeftThumbX * 32767f), -32768, 32767);
                    short ay1 = (short)Math.Clamp((int)Math.Round(-gpSecondary.LeftThumbY * 32767f), -32768, 32767);
                    NativeCoreBindings.storm_dream_set_player_analog(_ctx, 1, ax1, ay1, gpSecondary.LeftTrigger, gpSecondary.RightTrigger);

                    for (int s = 0; s < steps; s++)
                    {
                        NativeCoreBindings.storm_dream_run_frame(_ctx);
                    }

                    NativeCoreBindings.storm_dream_set_audio_buffer_level(_ctx, _audioOut.GetQueueFillRatio());
                    fixed (short* aPtr = _audioScratch)
                    {
                        bool submitAudio = !_fastForwardActive || (!_muteAudioOnFastForward && steps <= 4);
                        while (true)
                        {
                            int gotFrames = NativeCoreBindings.storm_dream_read_audio(_ctx, aPtr, 4096);
                            if (gotFrames <= 0) break;
                            if (submitAudio)
                            {
                                _audioOut.SubmitSamples(_audioScratch.AsSpan(0, gotFrames * 2), gotFrames);
                            }
                            if (gotFrames < 4096) break;
                        }
                    }

                    CopyFrameLocked();
                    rumble = 0f;
                    _lastRumble = 0f;

                    rwAvail = NativeCoreBindings.storm_dream_rewind_available_frames(_ctx);

                    sramFlushTick++;
                    if (sramFlushTick >= 180)
                    {
                        sramFlushTick = 0;
                        FlushSramLocked();
                    }
                }
            }

            _frameCounter++;
            fpsSampleFrames++;
            _lastFrameMs = sw.Elapsed.TotalMilliseconds - frameStartMs;

            double elapsedFpsWindow = (double)(sw.ElapsedTicks - fpsSampleStartTicks) / Stopwatch.Frequency;
            if (elapsedFpsWindow >= 0.5)
            {
                _measuredFps = fpsSampleFrames / elapsedFpsWindow;
                fpsSampleFrames = 0;
                fpsSampleStartTicks = sw.ElapsedTicks;
            }

            FrameCompleted?.Invoke(new DreamFrameMetrics(
                _frameWidth,
                _frameHeight,
                _targetFps,
                _measuredFps,
                _lastFrameMs,
                rumble,
                rwAvail,
                _activeCoreName));

            // High-precision Stopwatch 59.7275 Hz frame pacing
            double stepPeriod = 1.0 / Math.Max(30.0, _targetFps);
            nextFrameDueSec += stepPeriod;
            double now = sw.Elapsed.TotalSeconds;
            if (now - nextFrameDueSec > 0.1)
            {
                nextFrameDueSec = now;
            }

            while (true)
            {
                double rem = nextFrameDueSec - sw.Elapsed.TotalSeconds;
                if (rem <= 0 || _stopRequested) break;
                if (rem > 0.0025)
                {
                    Thread.Sleep(1);
                }
                else
                {
                    Thread.SpinWait(64);
                }
            }
        }
    }


    public void SetPlayerKeys(int player0To3, uint mask)
    {
        lock (_coreLock)
        {
            if (_ctx != nint.Zero) NativeCoreBindings.storm_dream_set_player_keys(_ctx, player0To3, mask);
        }
    }

    private static void WriteRgbaPng(string path, uint[] rgbaPixels, int w, int h)
    {
        WritePngCore(path, w, h, (raw, y) =>
        {
            int rowOff = y * (1 + w * 4);
            raw[rowOff] = 0; // filter None
            for (int x = 0; x < w; x++)
            {
                uint px = rgbaPixels[y * w + x];
                int o = rowOff + 1 + x * 4;
                raw[o] = (byte)(px & 0xFF);
                raw[o + 1] = (byte)((px >> 8) & 0xFF);
                raw[o + 2] = (byte)((px >> 16) & 0xFF);
                raw[o + 3] = (byte)((px >> 24) & 0xFF);
            }
        });
    }

    private static void WriteBgraPng(string path, byte[] bgraPixels, int w, int h)
    {
        WritePngCore(path, w, h, (raw, y) =>
        {
            int rowOff = y * (1 + w * 4);
            raw[rowOff] = 0;
            for (int x = 0; x < w; x++)
            {
                int srcOff = (y * w + x) * 4;
                int o = rowOff + 1 + x * 4;
                raw[o] = bgraPixels[srcOff + 2];     // R
                raw[o + 1] = bgraPixels[srcOff + 1]; // G
                raw[o + 2] = bgraPixels[srcOff];     // B
                raw[o + 3] = bgraPixels[srcOff + 3]; // A
            }
        });
    }

    private static void WritePngCore(string path, int w, int h, Action<byte[], int> fillRow)
    {
        using var fs = File.Create(path);
        fs.Write([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]);

        byte[] ihdr = new byte[13];
        BinaryPrimitives.WriteInt32BigEndian(ihdr.AsSpan(0, 4), w);
        BinaryPrimitives.WriteInt32BigEndian(ihdr.AsSpan(4, 4), h);
        ihdr[8] = 8; // bit depth
        ihdr[9] = 6; // RGBA
        WritePngChunk(fs, "IHDR", ihdr);

        byte[] raw = new byte[h * (1 + w * 4)];
        for (int y = 0; y < h; y++)
        {
            fillRow(raw, y);
        }
        using var compMs = new MemoryStream();
        using (var zs = new ZLibStream(compMs, CompressionLevel.Fastest, leaveOpen: true))
        {
            zs.Write(raw, 0, raw.Length);
        }
        WritePngChunk(fs, "IDAT", compMs.ToArray());
        WritePngChunk(fs, "IEND", []);
    }

    private static void WritePngChunk(Stream s, string type, byte[] data)
    {
        Span<byte> len = stackalloc byte[4];
        BinaryPrimitives.WriteInt32BigEndian(len, data.Length);
        s.Write(len);
        byte[] t = System.Text.Encoding.ASCII.GetBytes(type);
        s.Write(t);
        if (data.Length > 0) s.Write(data);
        uint crc = 0xFFFFFFFFu;
        crc = UpdateCrc32(crc, t);
        crc = UpdateCrc32(crc, data);
        crc ^= 0xFFFFFFFFu;
        Span<byte> cb = stackalloc byte[4];
        BinaryPrimitives.WriteUInt32BigEndian(cb, crc);
        s.Write(cb);
    }

    private static uint UpdateCrc32(uint crc, ReadOnlySpan<byte> buf)
    {
        foreach (byte b in buf)
        {
            crc ^= b;
            for (int k = 0; k < 8; k++)
            {
                crc = (crc & 1) != 0 ? (crc >> 1) ^ 0xEDB88320u : (crc >> 1);
            }
        }
        return crc;
    }

    public int MemSearchReset(StormMemoryRegion region, int valueSizeBytes)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(DreamLoc.T("CoreRamHardcoreBlocked"));
            return 0;
        }
        lock (_coreLock)
        {
            return _ctx != nint.Zero ? NativeCoreBindings.storm_dream_mem_search_reset(_ctx, (int)region, valueSizeBytes) : 0;
        }
    }

    public int MemSearchFilter(StormSearchCmp cmpOp, uint targetValue)
    {
        if (_hardcoreMode) return 0;
        lock (_coreLock)
        {
            return _ctx != nint.Zero ? NativeCoreBindings.storm_dream_mem_search_filter(_ctx, (int)cmpOp, targetValue) : 0;
        }
    }

    public List<(uint Offset, uint Value)> MemSearchGetResults(int maxResults = 64)
    {
        var list = new List<(uint, uint)>();
        if (_hardcoreMode) return list;
        lock (_coreLock)
        {
            if (_ctx == nint.Zero) return list;
            int cap = Math.Clamp(maxResults, 1, 256);
            uint* addrs = stackalloc uint[cap];
            uint* vals = stackalloc uint[cap];
            int count = NativeCoreBindings.storm_dream_mem_search_get_results(_ctx, addrs, vals, cap);
            for (int i = 0; i < count; i++) list.Add((addrs[i], vals[i]));
        }
        return list;
    }

    public bool WriteMemoryValue(StormMemoryRegion region, uint offset, uint value, int sizeBytes)
    {
        if (_hardcoreMode)
        {
            StatusMessage?.Invoke(DreamLoc.T("CoreWriteRamHardcoreBlocked"));
            return false;
        }
        lock (_coreLock)
        {
            if (_ctx == nint.Zero) return false;
            int sz = Math.Clamp(sizeBytes, 1, 4);
            byte* buf = stackalloc byte[4];
            buf[0] = (byte)(value & 0xFF);
            buf[1] = (byte)((value >> 8) & 0xFF);
            buf[2] = (byte)((value >> 16) & 0xFF);
            buf[3] = (byte)((value >> 24) & 0xFF);
            return NativeCoreBindings.storm_dream_write_memory(_ctx, (int)region, offset, buf, (nuint)sz) == 0;
        }
    }

    public void SetHardcoreMode(bool enabled, DreamAppSettings settings, DreamCheatService cheatService, RetroAchievementsService raService)
    {
        _raService = raService;
        bool wasHardcore = _hardcoreMode;
        _hardcoreMode = enabled && raService.IsEnabled;
        raService.IsHardcoreMode = enabled;
        settings.RetroAchievementsHardcoreMode = enabled;

        if (_ctx == nint.Zero || !NativeCoreBindings.IsAvailable)
        {
            return;
        }

        if (_hardcoreMode)
        {
            bool needsReset = false;
            lock (_coreLock)
            {
                if (_isRunning)
                {
                    NativeCoreBindings.storm_dream_cheats_clear(_ctx);
                    if (_fastForwardActive && _fastForwardMult < 1.0f)
                    {
                        _fastForwardActive = false;
                        _fastForwardMult = 1.0f;
                        NativeCoreBindings.storm_dream_set_fast_forward(_ctx, 1.0f);
                    }
                }
                int rc = NativeCoreBindings.storm_dream_set_hardcore_mode(_ctx, 1);
                needsReset = _isRunning && (rc == 1 || !wasHardcore);
                if (needsReset)
                {
                    FlushSramLocked();
                    NativeCoreBindings.storm_dream_reset(_ctx);
                    NativeCoreBindings.storm_dream_ra_reset(_ctx);
                }
            }
            ApplySettings(settings, hardcoreActive: true);
            if (needsReset)
            {
                lock (_raStateLock)
                {
                    _measuredProgress.Clear();
                    _primedAchievements.Clear();
                }
                if (_activeRaSession != null && !string.IsNullOrWhiteSpace(_activeGameHash))
                {
                    _ = ActivateRaSessionAsync(_activeRaSession, _activeGameHash);
                }
                StatusMessage?.Invoke(DreamLoc.T("CoreHardcoreActivated"));
            }
        }
        else
        {
            lock (_coreLock)
            {
                NativeCoreBindings.storm_dream_set_hardcore_mode(_ctx, 0);
                if (_isRunning)
                {
                    cheatService.ApplyToNative(_ctx, cheatsAllowed: true);
                }
            }
            ApplySettings(settings, hardcoreActive: false);
            if (_activeRaSession != null && !string.IsNullOrWhiteSpace(_activeGameHash))
            {
                _ = ActivateRaSessionAsync(_activeRaSession, _activeGameHash);
            }
            if (wasHardcore && _isRunning)
            {
                StatusMessage?.Invoke(DreamLoc.T("CoreSwitchedCasual"));
            }
        }
    }

    public Task ActivateRaSessionAsync(RaGameSessionInfo session, string gameHash, CancellationToken ct = default)
    {
        var raService = _raService;
        if (_ctx == nint.Zero || !_isRunning || raService == null || !raService.IsEnabled)
        {
            return Task.CompletedTask;
        }

        bool hardcore = _hardcoreMode;
        lock (_raStateLock)
        {
            _activeRaSession = session;
            _activeGameHash = gameHash;
            _measuredProgress.Clear();
            _primedAchievements.Clear();
            _currentRichPresence = string.Empty;
        }

        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return Task.CompletedTask;
            NativeCoreBindings.storm_dream_ra_clear_all(_ctx);
            NativeCoreBindings.storm_dream_set_hardcore_mode(_ctx, hardcore ? 1 : 0);

            foreach (var ach in session.Achievements)
            {
                bool isCore = ach.Flags == 3 || ach.Flags == 0;
                if (!isCore && (hardcore || !raService.IsUnofficialEnabled)) continue;

                bool alreadyEarned = hardcore ? ach.UnlockedHardcore : (ach.Unlocked || ach.UnlockedHardcore);
                if (alreadyEarned && !raService.IsEncoreMode) continue;
                if (string.IsNullOrWhiteSpace(ach.MemAddr)) continue;

                NativeCoreBindings.storm_dream_ra_activate_achievement(_ctx, (uint)ach.Id, ach.MemAddr);
            }

            if (hardcore || raService.LeaderboardsEnabled)
            {
                foreach (var lb in session.Leaderboards)
                {
                    if (string.IsNullOrWhiteSpace(lb.Mem)) continue;
                    NativeCoreBindings.storm_dream_ra_activate_leaderboard(_ctx, (uint)lb.Id, lb.Mem, lb.Format);
                }
            }

            if ((hardcore || raService.IsRichPresenceEnabled) && !string.IsNullOrWhiteSpace(session.RichPresencePatch))
            {
                NativeCoreBindings.storm_dream_ra_activate_rich_presence(_ctx, session.RichPresencePatch);
            }
        }

        return raService.StartSessionAsync(session.GameId, gameHash, hardcore, ct).ContinueWith(_ =>
        {
            RaSessionActivated?.Invoke(session, hardcore);
            StartRaPingTimer();
        }, TaskScheduler.Default);
    }

    public void PollRaEvents()
    {
        if (_ctx == nint.Zero || !_isRunning || _isPaused || _raService == null || !_raService.IsEnabled) return;

        List<StormDreamRaEvent>? events = null;
        string? rpSnapshot = null;

        lock (_coreLock)
        {
            if (_ctx == nint.Zero || !_isRunning) return;
            for (int i = 0; i < 32; i++)
            {
                if (!NativeCoreBindings.PollRaEvent(_ctx, out var ev)) break;
                events ??= [];
                events.Add(ev);
            }

            if ((_frameCounter % 120) == 0)
            {
                string rp = NativeCoreBindings.GetRichPresence(_ctx);
                if (!string.Equals(rp, _currentRichPresence, StringComparison.Ordinal))
                {
                    _currentRichPresence = rp;
                    rpSnapshot = rp;
                }
            }
        }

        if (rpSnapshot != null)
        {
            RaRichPresenceUpdated?.Invoke(rpSnapshot);
        }

        if (events == null) return;

        RaGameSessionInfo? session;
        string gameHash;
        lock (_raStateLock)
        {
            session = _activeRaSession;
            gameHash = _activeGameHash;
        }

        foreach (var ev in events)
        {
            var type = (StormRaEventType)ev.type;
            string fmt = ev.GetFormatted();
            switch (type)
            {
                case StormRaEventType.AchievementTriggered:
                {
                    var ach = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)
                        ?? new RaAchievementInfo((int)ev.id, DreamLoc.Format("CoreAchFallbackFmt", ev.id), string.Empty, 0, string.Empty, string.Empty, false, false);
                    bool hc = _hardcoreMode;
                    if (hc && ach.Flags != 3 && ach.Flags != 0) break;
                    bool alreadyEarned = hc ? ach.UnlockedHardcore : (ach.Unlocked || ach.UnlockedHardcore);
                    lock (_raStateLock)
                    {
                        _primedAchievements.Remove(ev.id);
                    }
                    RaChallengePrimedChanged?.Invoke(ev.id, ach.Title, false);
                    RaAchievementUnlocked?.Invoke(ach, hc);
                    if (!alreadyEarned)
                    {
                        _ = Task.Run(() => _raService.AwardAchievementAsync((int)ev.id, hc, gameHash));
                    }
                    break;
                }
                case StormRaEventType.AchievementPrimed:
                {
                    string title = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)?.Title ?? DreamLoc.Format("CoreChallengeFallbackFmt", ev.id);
                    lock (_raStateLock) _primedAchievements.Add(ev.id);
                    RaChallengePrimedChanged?.Invoke(ev.id, title, true);
                    break;
                }
                case StormRaEventType.AchievementUnprimed:
                case StormRaEventType.AchievementReset:
                {
                    string title = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)?.Title ?? DreamLoc.Format("CoreChallengeFallbackFmt", ev.id);
                    lock (_raStateLock) _primedAchievements.Remove(ev.id);
                    RaChallengePrimedChanged?.Invoke(ev.id, title, false);
                    break;
                }
                case StormRaEventType.AchievementMeasured:
                {
                    string title = session?.Achievements.FirstOrDefault(a => a.Id == (int)ev.id)?.Title ?? DreamLoc.Format("CoreAchFallbackFmt", ev.id);
                    lock (_raStateLock)
                    {
                        _measuredProgress[ev.id] = (ev.value, ev.target, fmt);
                    }
                    RaMeasuredProgressUpdated?.Invoke(ev.id, title, ev.value, ev.target, fmt);
                    break;
                }
                case StormRaEventType.LeaderboardStarted:
                case StormRaEventType.LeaderboardUpdated:
                case StormRaEventType.LeaderboardCanceled:
                case StormRaEventType.LeaderboardTriggered:
                {
                    string title = session?.Leaderboards.FirstOrDefault(l => l.Id == (int)ev.id)?.Title ?? DreamLoc.Format("CoreLbFallbackFmt", ev.id);
                    RaLeaderboardUpdated?.Invoke(ev.id, title, ev.value, fmt, type);
                    if (type == StormRaEventType.LeaderboardTriggered && _hardcoreMode)
                    {
                        int score = ev.value;
                        uint lbId = ev.id;
                        _ = Task.Run(() => _raService.SubmitLeaderboardAsync((int)lbId, score, gameHash, true));
                    }
                    break;
                }
            }
        }
    }

    private void StartRaPingTimer()
    {
        StopRaPingTimer();
        _raPingTimer = new Timer(_ => _ = SendRaPingTickAsync(), null, TimeSpan.FromSeconds(5), TimeSpan.FromMinutes(2));
    }

    private void StopRaPingTimer()
    {
        _raPingTimer?.Dispose();
        _raPingTimer = null;
    }

    private Task SendRaPingTickAsync()
    {
        var raService = _raService;
        if (!_isRunning || raService == null || !raService.IsLoggedIn) return Task.CompletedTask;
        RaGameSessionInfo? session;
        string gameHash;
        lock (_raStateLock)
        {
            session = _activeRaSession;
            gameHash = _activeGameHash;
        }
        if (session == null || session.GameId <= 0) return Task.CompletedTask;

        string rp = string.Empty;
        lock (_coreLock)
        {
            if (_ctx != nint.Zero && _isRunning)
            {
                rp = NativeCoreBindings.GetRichPresence(_ctx);
                _currentRichPresence = rp;
            }
        }
        if (!string.IsNullOrEmpty(rp)) RaRichPresenceUpdated?.Invoke(rp);
        return raService.SendPingAsync(session.GameId, gameHash, rp, _hardcoreMode);
    }

    private void RefreshVideoInfoLocked()
    {
        if (_ctx == nint.Zero) return;
        int w = 0, h = 0;
        float fps = 0f;
        if (NativeCoreBindings.storm_dream_get_video_info(_ctx, &w, &h, &fps) == 0 && w > 0 && h > 0)
        {
            int upW = w, upH = h;
            NativeCoreBindings.storm_dream_get_upscaled_size(_ctx, &upW, &upH);
            if (upW > 0 && upH > 0) { w = upW; h = upH; }
            lock (_frameLock)
            {
                _frameWidth = w;
                _frameHeight = h;
                _targetFps = fps > 10f ? fps : (float)NominalGbaFps;
                _framePeriodTicks = (long)Math.Round(Stopwatch.Frequency / Math.Max(30.0, _targetFps));
                int bytes = w * h * 4;
                if (_frameBgra.Length != bytes)
                {
                    _frameBgra = new byte[bytes];
                    _prevFrameBgra = new byte[bytes];
                    _frameSeq = 0;
                }
                else if (_prevFrameBgra.Length != bytes)
                {
                    _prevFrameBgra = new byte[bytes];
                }
            }
        }
    }

    private void CopyFrameLocked()
    {
        if (_ctx == nint.Zero) return;
        int upW = 0, upH = 0;
        NativeCoreBindings.storm_dream_get_upscaled_size(_ctx, &upW, &upH);
        lock (_frameLock)
        {
            int w = upW > 0 ? upW : _frameWidth;
            int h = upH > 0 ? upH : _frameHeight;
            _frameWidth = w;
            _frameHeight = h;
            int need = w * h * 4;
            if (_frameBgra.Length == need)
            {
                if (_prevFrameBgra.Length != need)
                {
                    _prevFrameBgra = new byte[need];
                }
                if (_frameSeq > 0)
                {
                    (_prevFrameBgra, _frameBgra) = (_frameBgra, _prevFrameBgra);
                }
            }
            else
            {
                _frameBgra = new byte[need];
                _prevFrameBgra = new byte[need];
                _frameSeq = 0;
            }
            fixed (byte* dst = _frameBgra)
            {
                int outW = w, outH = h;
                NativeCoreBindings.storm_dream_copy_upscaled_frame(_ctx, (uint*)dst, w, (int)StormPixelFormat.Bgra8888, &outW, &outH);
            }
            if (_frameSeq == 0)
            {
                Buffer.BlockCopy(_frameBgra, 0, _prevFrameBgra, 0, need);
            }
            _frameSeq++;
            _lastFrameTicks = Stopwatch.GetTimestamp();
        }
    }

    private void FlushSramLocked()
    {
        if (_ctx == nint.Zero || string.IsNullOrWhiteSpace(_activeSramPath)) return;
        if (NativeCoreBindings.storm_dream_is_sram_dirty(_ctx) != 0 || !_sramLoaded)
        {
            Directory.CreateDirectory(StormDreamPaths.SavesDirectory);
            if (NativeCoreBindings.storm_dream_save_sram_file(_ctx, _activeSramPath) == 0)
            {
                _sramLoaded = true;
            }
        }
    }

    private void TryAutoApplyAdjacentPatchLocked(string romPath)
    {
        string dir = Path.GetDirectoryName(romPath) ?? string.Empty;
        string stem = Path.GetFileNameWithoutExtension(romPath);
        string[] exts = [".bps", ".ups", ".ips"];
        foreach (string ext in exts)
        {
            string candidate = Path.Combine(dir, stem + ext);
            if (File.Exists(candidate))
            {
                NativeCoreBindings.storm_dream_apply_patch_file(_ctx, candidate);
                return;
            }
        }
    }

    public void Dispose()
    {
        Stop();
        _audioOut.Dispose();
        lock (_coreLock)
        {
            if (_ctx != nint.Zero)
            {
                NativeCoreBindings.storm_dream_destroy(_ctx);
                _ctx = nint.Zero;
            }
        }
    }
}
