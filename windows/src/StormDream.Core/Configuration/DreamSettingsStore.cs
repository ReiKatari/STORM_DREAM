// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Text.Json;
using System.Text.Json.Serialization;
using System.Text.RegularExpressions;
using StormDream.Core.Native;
using StormDream.Core.Paths;

namespace StormDream.Core.Configuration;

public enum DreamcastConsoleSkin
{
    None = 0,
    PearlWhite = 1,
    SportsBlack = 2,
    AquaBlue = 3,
    CrimsonRed = 4,
    SeamanClear = 5,
    Rx78Edition = 6,
    SonicCobalt = 7,
    GoldEdition = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum VmuConsoleSkin
{
    None = 0,
    ClassicWhite = 1,
    EmeraldClear = 2,
    SonicBlue = 3,
    SakuraPink = 4,
    SmokeBlack = 5,
    CanaryYellow = 6,
    GoldEdition = 7,
    CyberCyan = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum NaomiConsoleSkin
{
    None = 0,
    UniversalWhite = 1,
    CyberBlue = 2,
    CrimsonBlast = 3,
    CarbonNet = 4,
    GdromSilver = 5,
    AmberCrt = 6,
    GoldEdition = 7,
    CrystalShell = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum Naomi2ConsoleSkin
{
    None = 0,
    DualIndigo = 1,
    TitaniumGray = 2,
    NeonLime = 3,
    Obsidian = 4,
    CrimsonV4 = 5,
    IceSilver = 6,
    GoldEdition = 7,
    CrystalPcb = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum AtomiswaveConsoleSkin
{
    None = 0,
    SammyOrange = 1,
    CobaltCab = 2,
    SnkCrimson = 3,
    GraphitePro = 4,
    MintJade = 5,
    ChromeSteel = 6,
    GoldEdition = 7,
    CrystalCart = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum HikaruConsoleSkin
{
    None = 0,
    StarSilver = 1,
    NavyDeluxe = 2,
    FlameRed = 3,
    EmeraldMesh = 4,
    MidnightRack = 5,
    ArcticWhite = 6,
    GoldEdition = 7,
    CrystalPcb = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum SystemSpConsoleSkin
{
    None = 0,
    AuroraChassis = 1,
    AmusementPink = 2,
    CobaltSteel = 3,
    SlateBlack = 4,
    LimePop = 5,
    PearlCabinet = 6,
    GoldEdition = 7,
    CrystalPcb = 8,
    StormAurora = 9,
    StormStyle = 10,
}

public enum OverlayBezelStyle
{
    None = 0,
    MinimalFrame = 1,
    ClassicBezel = 2,
    GlassDeck = 3,
    RetroPlastic = 4,
    StormNeonDeck = 5,
    CyberGrid = 6,
    ArcadeMarquee = 7,
}

public enum SystemBezelTheme
{
    None = 0,
    HardwareArt = 1,
    ClassicCartridge = 2,
    SuperBorder = 3,
    CyberArcade = 4,
    MuseumDark = 5,
    RetroMagazine = 6,
    CustomPng = 7,
}

public enum OverlayButtonStyle
{
    DreamcastSwirl = 0, SportsBlack = 1, VmuEmerald = 2, NaomiArcade = 3,
    AtomiswaveBlue = 4, HikaruGold = 5, StormNeon = 6, MatteDark = 7,
    CrystalGlass = 8, Cyberpunk = 9, Sakura = 10, CrimsonGold = 11,
    EmeraldMint = 12, MinimalBlack = 13, SmokedGlass = 14, StudioCyan = 15,
}

public enum DreamScaleMode
{
    AspectFit = 0,
    IntegerPixelPerfect = 1,
    StretchFill = 2,
}

public sealed class ScreenRectSettings
{
    public bool UseCustom { get; set; } = false;
    public int ScreenPreset { get; set; } = 0;
    public bool HideSkinInFullscreen { get; set; } = true;
    public float CenterX { get; set; } = 0.50f;
    public float CenterY { get; set; } = 0.46f;
    public float WidthFraction { get; set; } = 0.84f;
    public float HeightFraction { get; set; } = 0.80f;
    public int RotationDeg { get; set; } = 0;
}

public sealed class SystemOverlayProfile
{
    public OverlayBezelStyle OverlayLayout { get; set; } = OverlayBezelStyle.GlassDeck;
    public OverlayButtonStyle ButtonStyle { get; set; } = OverlayButtonStyle.StormNeon;
    public StormVideoFilter LcdFilter { get; set; } = StormVideoFilter.CrtScanlines;
    public string RetroArchShaderPath { get; set; } = string.Empty;
    public float Opacity { get; set; } = 0.88f;
    public float Scale { get; set; } = 1.0f;
    public bool ShowControlsDeck { get; set; } = true;
    public bool ShowPlatformActions { get; set; } = true;
    public bool SeparateABButtons { get; set; } = false;
    public int AbSpacingPercent { get; set; } = 128;
    public bool ShowTurboButtons { get; set; } = false;
    public SystemBezelTheme BezelTheme { get; set; } = SystemBezelTheme.None;
    public string CustomBezelPath { get; set; } = string.Empty;
    public int BezelDimmingPercent { get; set; } = 100;
    public ScreenRectSettings ScreenRect { get; set; } = new();
}

public sealed class DreamAppSettings
{
    // Appearance & Window
    public string Theme { get; set; } = "STORM MIDNIGHT";
    public string AccentName { get; set; } = "DefaultThemeAccent";
    public string TypographyName { get; set; } = "Inter";
    public string Language { get; set; } = "ru";
    public double UiScaleFactor { get; set; } = 0.0;
    public double WindowWidth { get; set; } = 1320;
    public double WindowHeight { get; set; } = 840;
    public bool WindowMaximized { get; set; } = false;
    public bool UiTactileAudioEnabled { get; set; } = true;
    public bool MinimizeToTrayOnClose { get; set; } = true;
    public bool AutoCheckUpdates { get; set; } = true;
    public string DefaultUpdateSource { get; set; } = "ask";
    [JsonIgnore]
    public int DefaultUpdateSourceSetting
    {
        get => string.Equals(DefaultUpdateSource, "github", StringComparison.OrdinalIgnoreCase)
            ? 2
            : (string.Equals(DefaultUpdateSource, "ask", StringComparison.OrdinalIgnoreCase) ? 0 : 1);
        set => DefaultUpdateSource = value switch
        {
            0 => "ask",
            2 => "github",
            _ => "storm",
        };
    }
    public bool AutoCheckGameUpdates { get; set; } = true;
    public string SkippedUpdateVersion { get; set; } = string.Empty;
    public bool Show3DBootSplash { get; set; } = false;
    public bool AutoFetchCovers { get; set; } = false;
    public bool ShowTranslateButton { get; set; } = false; // Hidden by default

    // Badges & Covers
    public bool ShowLibretroCovers { get; set; } = true;
    public bool ShowRaCovers { get; set; } = false;
    public bool ShowPlatformBadge { get; set; } = false;
    public bool ShowRegionBadge { get; set; } = true;
    public bool ShowHardwareBadges { get; set; } = true;
    public bool ShowRaBadge { get; set; } = true;
    public int UiBadgeDefaultsVersion { get; set; } = 0;

    public bool SgwDirectPlayEnabled { get; set; } = false;
    public List<string> CloudFavoriteUris { get; set; } = [];

    // Hardware Optimization & 5-Profile STORM COMPILER
    public StormOptimizationProfile OptimizationProfile { get; set; } = StormOptimizationProfile.Balanced;
    public bool EnableStormCompiler { get; set; } = true;
    public int StormCompilerMode { get; set; } = (int)StormDream.Core.Native.StormCompilerMode.Auto; // 0..5

    // Dreamcast / VMU / Naomi / Atomiswave / Hikaru / System SP Hardware & Peripherals
    public StormDreamRegion RegionMode { get; set; } = StormDreamRegion.Auto;
    public bool WidescreenHack { get; set; } = false;
    public bool PerPixelAlpha { get; set; } = false;
    public StormDreamCableType CableType { get; set; } = StormDreamCableType.Composite;
    public StormDreamVmuPalette VmuPalette { get; set; } = StormDreamVmuPalette.ClassicGreen;
    public bool EnableVmuAudio { get; set; } = true;
    public bool ShowVmuPip { get; set; } = true;
    public string BiosDcDir { get; set; } = string.Empty;
    public string VmuBiosPath { get; set; } = string.Empty;

    public int RunAheadFrames { get; set; } = 0;
    public bool RewindEnabled { get; set; } = true;
    public int RewindBufferMb { get; set; } = 32;
    public int RewindInterval { get; set; } = 2;
    public float RewindSpeed { get; set; } = 1.0f;
    public float FastForwardMultiplier { get; set; } = 3.0f;
    public bool ShowTouchControls { get; set; } = true;
    public bool HideTouchOnGamepad { get; set; } = true;
    public string FastForwardMode { get; set; } = "toggle";
    public bool ScreenViewLocked { get; set; } = false;

    // Video & Shaders
    public int GraphicsBackend { get; set; } = 1; // 0=OpenGL, 1=Vulkan
    public StormColorCorrectionMode ColorCorrectionMode { get; set; } = StormColorCorrectionMode.Disabled;
    public StormVideoFilter VideoFilter { get; set; } = StormVideoFilter.CrtScanlines;
    public int FsrSharpness { get; set; } = 65;
    public int FsrQualityMode { get; set; } = 1;
    public bool FrameGeneration { get; set; } = false;
    public int Depth3dMode { get; set; } = 0;
    public int Depth3dStrength { get; set; } = 50;
    public DreamScaleMode ScaleMode { get; set; } = DreamScaleMode.AspectFit;
    public int ResolutionScale { get; set; } = 1;
    public StormUpscaleMode UpscaleMode { get; set; } = StormUpscaleMode.None;
    public int CpuOverclockPct { get; set; } = 100;
    public int FrameSkip { get; set; } = 0;
    public bool ShowFpsOverlay { get; set; } = false;

    // Audio & 6-Channel Mixer
    public StormAudioHighpassMode AudioHighpassMode { get; set; } = StormAudioHighpassMode.Accurate;
    public StormAudioInterpMode AudioInterpMode { get; set; } = StormAudioInterpMode.Hermite;
    public float MasterVolume { get; set; } = 1.0f;
    public float[] ChannelVolumes { get; set; } = [1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f];
    public bool DynamicRateControl { get; set; } = true;
    public float DrcMaxSkew { get; set; } = 0.005f;
    public bool AudioMuted { get; set; } = false;
    public int AudioStereoPanorama { get; set; } = 0;
    public string TvCalibrationMode { get; set; } = "off";
    public bool TvCalibrationAsBackground { get; set; } = false;
    public bool MuteAudioOnFastForward { get; set; } = false;

    // Independent Per-System 3D Console Skins (OFF by default; 10 per platform = 70 total)
    public bool ConsoleSkinEnabled { get; set; } = false;
    public DreamcastConsoleSkin DreamcastConsoleSkin { get; set; } = DreamcastConsoleSkin.PearlWhite;
    public VmuConsoleSkin VmuConsoleSkin { get; set; } = VmuConsoleSkin.ClassicWhite;
    public NaomiConsoleSkin NaomiConsoleSkin { get; set; } = NaomiConsoleSkin.UniversalWhite;
    public Naomi2ConsoleSkin Naomi2ConsoleSkin { get; set; } = Naomi2ConsoleSkin.DualIndigo;
    public AtomiswaveConsoleSkin AtomiswaveConsoleSkin { get; set; } = AtomiswaveConsoleSkin.SammyOrange;
    public HikaruConsoleSkin HikaruConsoleSkin { get; set; } = HikaruConsoleSkin.StarSilver;
    public SystemSpConsoleSkin SystemSpConsoleSkin { get; set; } = SystemSpConsoleSkin.AuroraChassis;
    public bool SkinNightDimming { get; set; } = false;

    public SystemOverlayProfile DreamcastOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.ClassicBezel,
        ButtonStyle = OverlayButtonStyle.DreamcastSwirl,
        LcdFilter = StormVideoFilter.Nearest,
    };
    public SystemOverlayProfile VmuOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.GlassDeck,
        ButtonStyle = OverlayButtonStyle.VmuEmerald,
        LcdFilter = StormVideoFilter.LcdGrid,
    };
    public SystemOverlayProfile NaomiOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.ArcadeMarquee,
        ButtonStyle = OverlayButtonStyle.NaomiArcade,
        LcdFilter = StormVideoFilter.Nearest,
    };
    public SystemOverlayProfile Naomi2OverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.CyberGrid,
        ButtonStyle = OverlayButtonStyle.NaomiArcade,
        LcdFilter = StormVideoFilter.Nearest,
    };
    public SystemOverlayProfile AtomiswaveOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.RetroPlastic,
        ButtonStyle = OverlayButtonStyle.AtomiswaveBlue,
        LcdFilter = StormVideoFilter.Nearest,
    };
    public SystemOverlayProfile HikaruOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.StormNeonDeck,
        ButtonStyle = OverlayButtonStyle.HikaruGold,
        LcdFilter = StormVideoFilter.Nearest,
    };
    public SystemOverlayProfile SystemSpOverlayProfile { get; set; } = new()
    {
        OverlayLayout = OverlayBezelStyle.StormNeonDeck,
        ButtonStyle = OverlayButtonStyle.StormNeon,
        LcdFilter = StormVideoFilter.Nearest,
    };
    // Peripherals, Turbo & Right Stick
    public int TurboRateHz { get; set; } = 15;
    public bool XInputXYAsTurbo { get; set; } = true;
    public string RightStickLeftAction { get; set; } = "Rewind";
    public string RightStickRightAction { get; set; } = "FastForward";
    public string RightStickUpAction { get; set; } = "None";
    public string RightStickDownAction { get; set; } = "None";

    public Dictionary<string, string> KeyBindings { get; set; } = new()
    {
        ["Up"] = "Up",
        ["Down"] = "Down",
        ["Left"] = "Left",
        ["Right"] = "Right",
        ["A"] = "X",
        ["B"] = "Z",
        ["TurboA"] = "V",
        ["TurboB"] = "B",
        ["Start"] = "Return",
        ["X"] = "A",
        ["Y"] = "S",
        ["L"] = "Q",
        ["R"] = "E",
        ["C"] = "D",
        ["Z"] = "W",
        ["DiscNext"] = "F7",
        ["Coin"] = "C",
        ["Test"] = "F10",
        ["Service"] = "F11",
        ["VmuMode"] = "O",
        ["VmuSleep"] = "P",
        ["Power"] = "Enter",
        ["FastForward"] = "Space",
        ["HoldFastForward"] = "Tab",
        ["OpenMenu"] = "F1",
        ["ToggleTouchControls"] = "F2",
        ["LockScreenView"] = "F3",
        ["Rewind"] = "R",
        ["QuickSave"] = "F5",
        ["QuickLoad"] = "F8",
    };

    public int ActiveVirtualPort { get; set; } = 0;
    public bool SwapP1P2Gamepad { get; set; } = false;
    public int GamepadDeadzonePercent { get; set; } = 15;

    public Dictionary<string, string> KeyBindingsP2 { get; set; } = CreateDefaultKeyBindingsP2();
    public Dictionary<string, string> XInputHotkeyBindings { get; set; } = CreateDefaultXInputHotkeys();

    public static Dictionary<string, string> CreateDefaultKeyBindingsP2() => new()
    {
        ["Up"] = "I",
        ["Down"] = "K",
        ["Left"] = "J",
        ["Right"] = "L",
        ["A"] = "N",
        ["B"] = "M",
        ["X"] = "U",
        ["Y"] = "O",
        ["C"] = "OemComma",
        ["Z"] = "OemPeriod",
        ["L"] = "Y",
        ["R"] = "H",
        ["Start"] = "OemQuestion",
        ["Coin"] = "RightShift",
        ["Test"] = "None",
        ["Service"] = "None",
        ["VmuMode"] = "None",
        ["VmuSleep"] = "None",
    };

    public static Dictionary<string, string> CreateDefaultXInputHotkeys() => new()
    {
        ["Pause"] = "Start+Back",
        ["Rewind"] = "Back+LeftShoulder",
        ["FastForward"] = "Back+RightShoulder",
        ["QuickSave"] = "Back+Y",
        ["QuickLoad"] = "Back+A",
    };

    // RetroAchievements
    public string RetroAchievementsUsername { get; set; } = string.Empty;
    public string RetroAchievementsToken { get; set; } = string.Empty;
    public bool RetroAchievementsHardcoreMode { get; set; } = false;
    public bool RetroAchievementsEnabled { get; set; } = true;
    public bool RetroAchievementsRichPresence { get; set; } = true;
    public bool RetroAchievementsEncoreMode { get; set; } = false;
    public bool RetroAchievementsUnofficial { get; set; } = false;
    public bool RetroAchievementsNotifications { get; set; } = true;
    public bool RetroAchievementsLeaderboards { get; set; } = true;
    public bool RetroAchievementsShowLeaderboardPopups { get; set; } = true;
    public bool RetroAchievementsProgressIndicators { get; set; } = true;
    public bool RetroAchievementsChallengeIndicators { get; set; } = true;
    public int RetroAchievementsPoints { get; set; } = 0;
    public int RetroAchievementsSoftcorePoints { get; set; } = 0;
    public int RetroAchievementsRank { get; set; } = 0;

    // Library
    public List<string> RomDirectories { get; set; } = [];
    public List<string> FavoriteRoms { get; set; } = [];
    public List<string> RecentRoms { get; set; } = [];

    public SystemOverlayProfile GetOverlayProfileForPlatform(StormPlatform platform) => platform switch
    {
        StormPlatform.Vmu => VmuOverlayProfile,
        StormPlatform.Naomi => NaomiOverlayProfile,
        StormPlatform.Naomi2 => Naomi2OverlayProfile,
        StormPlatform.Atomiswave => AtomiswaveOverlayProfile,
        StormPlatform.Hikaru => HikaruOverlayProfile,
        StormPlatform.SystemSp => SystemSpOverlayProfile,
        _ => DreamcastOverlayProfile,
    };

    public string GetActiveSkinName(StormPlatform platform) => platform switch
    {
        StormPlatform.Vmu => VmuConsoleSkin.ToString(),
        StormPlatform.Naomi => NaomiConsoleSkin.ToString(),
        StormPlatform.Naomi2 => Naomi2ConsoleSkin.ToString(),
        StormPlatform.Atomiswave => AtomiswaveConsoleSkin.ToString(),
        StormPlatform.Hikaru => HikaruConsoleSkin.ToString(),
        StormPlatform.SystemSp => SystemSpConsoleSkin.ToString(),
        _ => DreamcastConsoleSkin.ToString(),
    };
}

public sealed class DreamRomRecord
{
    public string FilePath { get; set; } = string.Empty;
    public string FileName { get; set; } = string.Empty;
    public StormPlatform Platform { get; set; } = StormPlatform.Dreamcast;
    public string Title { get; set; } = string.Empty;
    public string GameCode { get; set; } = string.Empty;
    public string Maker { get; set; } = string.Empty;
    public string Region { get; set; } = "WW";
    public uint Crc32 { get; set; }
    public string Md5 { get; set; } = string.Empty;
    public uint RomSize { get; set; }
    public StormHwFlags HardwareFlags { get; set; } = StormHwFlags.None;
    public int DiscIndex { get; set; } = 1;
    public int DiscCount { get; set; } = 1;
    public bool VmuAttached { get; set; } = true;
    public string ActiveCoreHint { get; set; } = string.Empty;
    public string RaHash { get; set; } = string.Empty;
    public int RaGameId { get; set; }
    public string? CoverLocalPath { get; set; }
    public bool IsFavorite { get; set; }
    public int PlayCount { get; set; }
    public long PlayTimeSeconds { get; set; }
    public DateTime? LastPlayedUtc { get; set; }

    // SGW Direct Play Cloud Fields
    public bool IsCloudSgw { get; set; }
    public int SgwGameId { get; set; }
    public int SgwReleaseId { get; set; }
    public string SgwDownloadUrl { get; set; } = string.Empty;
    public List<string> SgwFallbackUrls { get; set; } = [];
    public string SgwCoverUrl { get; set; } = string.Empty;
    public bool SgwIsStormTeam { get; set; }
    public string SgwTranslator { get; set; } = string.Empty;
    public string SgwVersion { get; set; } = string.Empty;
    public StormVideoFilter? OverrideVideoFilter { get; set; }
    public DreamScaleMode? OverrideScaleMode { get; set; }
    public float? OverrideFastForwardMultiplier { get; set; }
    public bool? OverrideRewindEnabled { get; set; }

    [JsonIgnore]
    public string Crc32Hex => $"{Crc32:X8}";

    [JsonIgnore]
    public string PlatformShortName => Platform.GetDisplayName();

    [JsonIgnore]
    public string RegionBadgeCode => (Region ?? string.Empty).Trim().ToUpperInvariant() switch
    {
        "USA" or "US" or "U" => "USA",
        "EUROPE" or "EUR" or "EU" or "E" => "EUR",
        "JAPAN" or "JPN" or "JP" or "J" => "JPN",
        "RUSSIA" or "RUS" or "RU" or "R" => "RUS",
        "KOREA" or "KOR" or "KR" => "KOR",
        "CHINA" or "CHN" or "CN" => "CHN",
        "GERMANY" or "GER" or "DE" => "GER",
        "FRANCE" or "FRA" or "FR" => "FRA",
        "ITALY" or "ITA" or "IT" => "ITA",
        "SPAIN" or "SPA" or "ES" => "SPA",
        "AUSTRALIA" or "AUS" or "AU" => "AUS",
        "TAIWAN" or "TWN" or "TW" => "TWN",
        _ => "WW",
    };

    private static readonly Regex s_yearTagRegex = new(@"\s*[\(\[]\s*(?:19|20)\d{2}\b.*", RegexOptions.Compiled);
    private static readonly Regex s_metaTagRegex = new(@"\s*[\(\[].*", RegexOptions.Compiled);

    public string GetDisplayTitle()
    {
        string? arcadeTitle = ArcadeTitleResolver.ResolveOrNull(FileName);
        if (!string.IsNullOrWhiteSpace(arcadeTitle)) return arcadeTitle;
        string fileTitle = Path.GetFileNameWithoutExtension(FileName);
        if (!string.IsNullOrWhiteSpace(fileTitle)) return fileTitle;
        return !string.IsNullOrWhiteSpace(Title) ? Title : GameCode;
    }

    public string GetCleanTitleBeforeYear()
    {
        string raw = GetDisplayTitle();
        if (string.IsNullOrWhiteSpace(raw)) return raw;
        string cleaned = s_yearTagRegex.IsMatch(raw)
            ? s_yearTagRegex.Replace(raw, string.Empty)
            : s_metaTagRegex.Replace(raw, string.Empty);
        cleaned = cleaned.Trim().TrimEnd('-', '_').Trim();
        return string.IsNullOrWhiteSpace(cleaned) ? raw : cleaned;
    }
}

public sealed class DreamCheatEntry
{
    public string Name { get; set; } = string.Empty;
    public string Code { get; set; } = string.Empty;
    public bool Enabled { get; set; } = true;
}

public sealed class RetroAchievementsQueueItem
{
    public string ItemType { get; set; } = "achievement";
    public int AchievementId { get; set; }
    public int LeaderboardId { get; set; }
    public int Score { get; set; }
    public bool Hardcore { get; set; }
    public string GameHash { get; set; } = string.Empty;
    public string Username { get; set; } = string.Empty;
    public DateTime TimestampUtc { get; set; } = DateTime.UtcNow;
}

[JsonSourceGenerationOptions(WriteIndented = true)]
[JsonSerializable(typeof(DreamAppSettings))]
[JsonSerializable(typeof(SystemOverlayProfile))]
[JsonSerializable(typeof(ScreenRectSettings))]
[JsonSerializable(typeof(DreamcastConsoleSkin))]
[JsonSerializable(typeof(VmuConsoleSkin))]
[JsonSerializable(typeof(NaomiConsoleSkin))]
[JsonSerializable(typeof(Naomi2ConsoleSkin))]
[JsonSerializable(typeof(AtomiswaveConsoleSkin))]
[JsonSerializable(typeof(HikaruConsoleSkin))]
[JsonSerializable(typeof(SystemSpConsoleSkin))]
[JsonSerializable(typeof(OverlayButtonStyle))]
[JsonSerializable(typeof(List<DreamRomRecord>))]
[JsonSerializable(typeof(List<DreamCheatEntry>))]
[JsonSerializable(typeof(List<RetroAchievementsQueueItem>))]
internal partial class DreamJsonContext : JsonSerializerContext
{
}

public static class DreamSettingsStore
{
    public static DreamAppSettings Load()
    {
        StormDreamPaths.EnsureDirectories();
        string path = StormDreamPaths.SettingsFilePath;
        if (File.Exists(path))
        {
            try
            {
                string json = File.ReadAllText(path);
                var loaded = JsonSerializer.Deserialize(json, DreamJsonContext.Default.DreamAppSettings);
                if (loaded != null)
                {
                    Normalize(loaded);
                    MigrateBadgeDefaultsIfNeeded(loaded);
                    return loaded;
                }
            }
            catch (Exception ex)
            {
                Console.Error.WriteLine($"[DreamSettingsStore] Notice: Failed reading settings.json: {ex.Message}");
            }
        }

        var fresh = new DreamAppSettings();
        Normalize(fresh);
        MigrateBadgeDefaultsIfNeeded(fresh);
        return fresh;
    }

    private static void MigrateBadgeDefaultsIfNeeded(DreamAppSettings settings)
    {
        if (settings.UiBadgeDefaultsVersion < 2)
        {
            settings.ShowPlatformBadge = false;
            settings.ShowRegionBadge = true;
            settings.ShowHardwareBadges = true;
            settings.ShowRaBadge = true;
            settings.UiBadgeDefaultsVersion = 2;
            Save(settings);
        }
    }

    public static void Save(DreamAppSettings settings)
    {
        try
        {
            Normalize(settings);
            StormDreamPaths.EnsureDirectories();
            string json = JsonSerializer.Serialize(settings, DreamJsonContext.Default.DreamAppSettings);
            File.WriteAllText(StormDreamPaths.SettingsFilePath, json);
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[DreamSettingsStore] Warning: Failed saving settings.json: {ex.Message}");
        }
    }

    private static void Normalize(DreamAppSettings s)
    {
        string biosRootDefault = Path.Combine(AppContext.BaseDirectory, "assets", "bios");
        string trimmedBios = s.BiosDcDir.TrimEnd('\\', '/');
        if (string.IsNullOrWhiteSpace(trimmedBios) ||
            trimmedBios.EndsWith(Path.DirectorySeparatorChar + "dc", StringComparison.OrdinalIgnoreCase) ||
            trimmedBios.EndsWith("/dc", StringComparison.OrdinalIgnoreCase))
        {
            if (Directory.Exists(biosRootDefault))
            {
                s.BiosDcDir = biosRootDefault;
            }
            else if (!string.IsNullOrWhiteSpace(trimmedBios) && trimmedBios.Length > 3)
            {
                s.BiosDcDir = trimmedBios[..^3];
            }
        }
        string vmuDefault = Path.Combine(AppContext.BaseDirectory, "assets", "bios", "vmu_bios.bin");
        if (string.IsNullOrWhiteSpace(s.VmuBiosPath) && File.Exists(vmuDefault)) s.VmuBiosPath = vmuDefault;
        if (s.ChannelVolumes == null || s.ChannelVolumes.Length != 6)
        {
            s.ChannelVolumes = [1.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.0f];
        }
                s.DreamcastOverlayProfile ??= new SystemOverlayProfile();
        s.VmuOverlayProfile ??= new SystemOverlayProfile();
        s.NaomiOverlayProfile ??= new SystemOverlayProfile();
        s.Naomi2OverlayProfile ??= new SystemOverlayProfile();
        s.AtomiswaveOverlayProfile ??= new SystemOverlayProfile();
        s.HikaruOverlayProfile ??= new SystemOverlayProfile();
        s.SystemSpOverlayProfile ??= new SystemOverlayProfile();
        foreach (var plat in new[] { StormPlatform.Dreamcast, StormPlatform.Vmu, StormPlatform.Naomi, StormPlatform.Naomi2, StormPlatform.Atomiswave, StormPlatform.Hikaru, StormPlatform.SystemSp })
        {
            s.GetOverlayProfileForPlatform(plat).ScreenRect ??= new ScreenRectSettings();
        }
        s.GraphicsBackend = Math.Clamp(s.GraphicsBackend, 0, 1);
        s.ResolutionScale = Math.Clamp(s.ResolutionScale, 1, 4);
        s.FsrSharpness = Math.Clamp(s.FsrSharpness, 0, 100);
        s.FsrQualityMode = Math.Clamp(s.FsrQualityMode, 0, 3);
        s.Depth3dMode = Math.Clamp(s.Depth3dMode, 0, 3);
        s.Depth3dStrength = s.Depth3dStrength <= 37 ? 25 : s.Depth3dStrength <= 62 ? 50 : s.Depth3dStrength <= 87 ? 75 : 100;
        s.CpuOverclockPct = Math.Clamp(s.CpuOverclockPct, 50, 400);
        s.FrameSkip = Math.Clamp(s.FrameSkip, 0, 4);
        s.StormCompilerMode = s.EnableStormCompiler ? Math.Clamp(s.StormCompilerMode, 0, 5) : (int)StormCompilerMode.Accuracy;
        s.KeyBindings ??= new Dictionary<string, string>();
        s.KeyBindings.TryAdd("L", "Q");
        s.KeyBindings.TryAdd("R", "E");
        s.KeyBindings.TryAdd("X", "A");
        s.KeyBindings.TryAdd("Y", "S");
        s.KeyBindings.TryAdd("C", "D");
        s.KeyBindings.TryAdd("Z", "W");
        s.KeyBindings.TryAdd("DiscNext", "F7");
        s.KeyBindings.TryAdd("Coin", "C");
        s.KeyBindings.TryAdd("Test", "F10");
        s.KeyBindings.TryAdd("Service", "F11");
        s.KeyBindings.TryAdd("VmuMode", "O");
        s.KeyBindings.TryAdd("VmuSleep", "P");
        s.KeyBindings.TryAdd("Power", "Enter");
        s.KeyBindings.TryAdd("TurboA", "V");
        s.KeyBindings.TryAdd("TurboB", "B");
        s.KeyBindings.TryAdd("QuickSave", "F5");
        s.KeyBindings.TryAdd("QuickLoad", "F8");
        s.KeyBindingsP2 ??= new Dictionary<string, string>();
        foreach (var kv in DreamAppSettings.CreateDefaultKeyBindingsP2())
        {
            s.KeyBindingsP2.TryAdd(kv.Key, kv.Value);
        }
        s.XInputHotkeyBindings ??= new Dictionary<string, string>();
        foreach (var kv in DreamAppSettings.CreateDefaultXInputHotkeys())
        {
            s.XInputHotkeyBindings.TryAdd(kv.Key, kv.Value);
        }
        s.RewindSpeed = Math.Clamp(s.RewindSpeed <= 0f ? 1.0f : s.RewindSpeed, 0.5f, 4.0f);
        s.ActiveVirtualPort = 0;
        s.GamepadDeadzonePercent = Math.Clamp(s.GamepadDeadzonePercent, 0, 35);
        s.CloudFavoriteUris ??= [];
        s.TurboRateHz = Math.Clamp(s.TurboRateHz, 5, 30);
        if (string.IsNullOrWhiteSpace(s.RightStickLeftAction)) s.RightStickLeftAction = "Rewind";
        if (string.IsNullOrWhiteSpace(s.RightStickRightAction)) s.RightStickRightAction = "FastForward";
        if (string.IsNullOrWhiteSpace(s.RightStickUpAction)) s.RightStickUpAction = "None";
        if (string.IsNullOrWhiteSpace(s.RightStickDownAction)) s.RightStickDownAction = "None";
        s.AudioStereoPanorama = Math.Clamp(s.AudioStereoPanorama, 0, 12);
        s.TvCalibrationMode = string.IsNullOrWhiteSpace(s.TvCalibrationMode) ? "off" : s.TvCalibrationMode.Trim().ToLowerInvariant();
        s.RomDirectories ??= [];
        s.FavoriteRoms ??= [];
        s.RecentRoms ??= [];
        s.DefaultUpdateSource = string.Equals(s.DefaultUpdateSource, "github", StringComparison.OrdinalIgnoreCase)
            ? "github"
            : (string.Equals(s.DefaultUpdateSource, "ask", StringComparison.OrdinalIgnoreCase) ? "ask" : "storm");
    }
}
