// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Diagnostics;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Interactivity;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormDream.Core.Configuration;
using StormDream.Core.Engine;
using StormDream.Core.Localization;
using StormDream.Core.Native;
using StormDream.Core.Paths;
using StormDream.Core.Subsystems;
using StormDream.UI.Common;

namespace StormDream.UI.Views.Emulation;

/// <summary>
/// Single-screen NES / Famicom / FDS / Dendy / Arcade / NESmaker emulation viewport with WriteableBitmap rendering,
/// SkiaSharp 3D console skin frame, per-system interactive button overlay, Zapper lightgun, FDS disk controls,
/// keyboard + XInput + touch/pointer merging, and quick-action HUD bar.
/// </summary>
public class SingleScreenSessionView : Grid
{
    private readonly Border _hudBar;
    private readonly TextBlock _statsText;
    private readonly TextBlock _ffText;
    private readonly Button _ffBtn;
    private readonly TextBlock _skinLabel;
    private readonly Button _skinBtn;
    private readonly TextBlock _ovLabel;
    private readonly Button _ovBtn;
    private readonly TextBlock _rwLabel;
    private readonly Button _rwBtn;
    private readonly TextBlock _fsLabel;
    private readonly Button _fsBtn;
    private readonly TextBlock _svLabel;
    private readonly Button _svBtn;
    private readonly TextBlock _ldLabel;
    private readonly Button _ldBtn;
    private readonly TextBlock _ssLabel;
    private readonly Button _ssBtn;
    private readonly TextBlock _psLabel;
    private readonly Button _psBtn;
    private readonly TextBlock _exLabel;
    private readonly Button _exBtn;
    private readonly TextBlock _shakeLabel;
    private readonly Button _shakeBtn;
    private readonly Button _trBtn;
    private readonly List<TextBlock> _collapsibleHudLabels = [];
    private readonly SpeedHotkeyGestureHandler _rwGesture = new();
    private readonly SpeedHotkeyGestureHandler _ffGesture = new();
    private readonly Stopwatch _gestureClock = Stopwatch.StartNew();
    private readonly DispatcherTimer _rwHoldTimer;
    private readonly DispatcherTimer _ffHoldTimer;
    private readonly Grid _speedWheelOverlay;
    private readonly Border _speedWheelCard;
    private bool _lastRwGlowActive;
    private bool _lastFfGlowActive;
    private readonly Grid _stageHost;
    private readonly Image _chassisImage;
    private readonly SkiaLcdViewportControl _lcdViewport;
    private readonly Image _overlayImage;
    private readonly Border _fpsHudOverlay;
    private readonly TextBlock _fpsHudText;
    private readonly Border _fsExitBanner;
    private readonly TextBlock _fsExitBannerLabel;
    private readonly Dream3DBootOverlay _bootSplash;
    private readonly EmulationPauseOverlay _pauseOverlay;
    private readonly DispatcherTimer _uiTimer;
    private readonly DispatcherTimer _shakePulseTimer;
    private bool _fgLoopActive;
    private bool _fgLoopScheduled;

    // Live RetroAchievements HUD overlays
    private readonly Border _raBannerCard;
    private readonly TextBlock _raBannerTitle;
    private readonly TextBlock _raBannerSub;
    private readonly DispatcherTimer _raBannerTimer;

    private readonly Border _raToastCard;
    private readonly TextBlock _raToastBadge;
    private readonly TextBlock _raToastTitle;
    private readonly TextBlock _raToastDesc;
    private readonly DispatcherTimer _raToastTimer;

    private readonly Border _raChallengePill;
    private readonly TextBlock _raChallengeText;
    private readonly Border _raMeasuredPill;
    private readonly TextBlock _raMeasuredText;
    private readonly DispatcherTimer _raMeasuredTimer;
    private readonly Border _raLeaderboardPill;
    private readonly TextBlock _raLeaderboardText;
    private readonly DispatcherTimer _raLeaderboardTimer;

    private int _lcdW;
    private int _lcdH;
    private Rect _lastViewportRect;

    private StormPlatform _lastSkinPlatform = StormPlatform.None;
    private string _lastSkinKey = string.Empty;
    private uint _lastOverlayMask = uint.MaxValue;
    private string _lastOverlayKey = string.Empty;
    private List<OverlayHitbox> _hitboxes = [];
    private uint _keyboardMask;
    private uint _keyboardMaskP2;
    private uint _pointerOverlayMask;
    private bool _pointerPlayer2Start;
    private uint _keyboardTurboMask;
    private uint _pointerOverlayTurboMask;
    private uint _hudShakeMask;
    private int _activeSlot;
    private bool _isPointerDownOnOverlay;
    private bool _prevXiPause;
    private bool _prevXiRewind;
    private bool _prevXiFf;
    private bool _prevXiSave;
    private bool _prevXiLoad;
    private bool _lastGamepadConnected;

    public SingleScreenSessionView()
    {
        Background = Brushes.Black;
        Focusable = true;
        RowDefinitions = new RowDefinitions("Auto,*");

        // Top HUD Bar (responsive WrapPanel + collapsible labels below 1060px)
        _hudBar = new Border
        {
            MinHeight = 38,
            Background = new SolidColorBrush(Color.FromArgb(230, 12, 16, 28)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(55, 255, 255, 255)),
            BorderThickness = new Thickness(0, 0, 0, 1),
            Padding = new Thickness(10, 4)
        };
        var hudGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };

        var actionsWrap = new WrapPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        var skinBtn = CreateHudPill(AuroraIconKind.ShaderPrism, DreamLoc.T("HudSkinBtn"), Color.Parse("#8BAC0F"), CyclePlatformSkin);
        _skinBtn = skinBtn.Btn;
        _skinLabel = skinBtn.Label;
        actionsWrap.Children.Add(skinBtn.Btn);

        var ovBtn = CreateHudPill(AuroraIconKind.DualScreenLayout, DreamLoc.T("HudOverlayBtn"), Color.Parse("#7B42F6"), ToggleControlsDeck);
        _ovBtn = ovBtn.Btn;
        _ovLabel = ovBtn.Label;
        _collapsibleHudLabels.Add(ovBtn.Label);
        actionsWrap.Children.Add(ovBtn.Btn);

        var rwBtn = CreateHudPill(AuroraIconKind.RewindVortex, DreamLoc.T("HudRewindBtn"), Color.Parse("#38BDF8"), null);
        _rwBtn = rwBtn.Btn;
        _rwLabel = rwBtn.Label;
        _collapsibleHudLabels.Add(rwBtn.Label);
        actionsWrap.Children.Add(rwBtn.Btn);

        var ffPair = CreateHudPill(AuroraIconKind.FastForwardBolt, DreamLoc.Format("HudFastForwardFmt", 1.0f), Color.Parse("#F59E0B"), null);
        _ffBtn = ffPair.Btn;
        _ffText = ffPair.Label;
        actionsWrap.Children.Add(ffPair.Btn);

        _rwHoldTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(SpeedHotkeyGestureHandler.HoldThresholdMs + 4) };
        _rwHoldTimer.Tick += (_, _) =>
        {
            _rwHoldTimer.Stop();
            _rwGesture.OnHoldThresholdReached(_gestureClock.ElapsedMilliseconds, SetRewindActiveFromHotkey);
        };
        _ffHoldTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(SpeedHotkeyGestureHandler.HoldThresholdMs + 4) };
        _ffHoldTimer.Tick += (_, _) =>
        {
            _ffHoldTimer.Stop();
            _ffGesture.OnHoldThresholdReached(_gestureClock.ElapsedMilliseconds, SetFastForwardActiveFromHotkey);
        };

        WireSpeedHotkeyGestures(
            _rwBtn,
            _rwGesture,
            _rwHoldTimer,
            () => StormDreamUiState.Instance.Emulator.IsRewindActive,
            SetRewindActiveFromHotkey,
            () => OpenSpeedRadialWheel(isRewind: true));

        WireSpeedHotkeyGestures(
            _ffBtn,
            _ffGesture,
            _ffHoldTimer,
            () => StormDreamUiState.Instance.Emulator.IsFastForward,
            SetFastForwardActiveFromHotkey,
            () => OpenSpeedRadialWheel(isRewind: false));

        var fdsBtn = CreateHudPill(AuroraIconKind.SaveSlotRibbon, DreamLoc.T("HudDiscNextBtn"), Color.Parse("#D97706"), TriggerSwapDisc);
        _shakeBtn = fdsBtn.Btn;
        _shakeLabel = fdsBtn.Label;
        _shakeBtn.IsVisible = false;
        _collapsibleHudLabels.Add(fdsBtn.Label);
        actionsWrap.Children.Add(fdsBtn.Btn);

        var fsBtn = CreateHudPill(AuroraIconKind.FullScreenExpand, DreamLoc.T("HudFullscreenBtn"), Color.Parse("#06B6D4"), () => StormDreamUiState.Instance.RequestToggleFullscreen());
        _fsBtn = fsBtn.Btn;
        _fsLabel = fsBtn.Label;
        _collapsibleHudLabels.Add(fsBtn.Label);
        actionsWrap.Children.Add(fsBtn.Btn);

        var svBtn = CreateHudPill(AuroraIconKind.SaveSlotRibbon, DreamLoc.T("HudSaveStateBtn"), Color.Parse("#10B981"), () => PerformQuickSave(_activeSlot));
        _svBtn = svBtn.Btn;
        _svLabel = svBtn.Label;
        _collapsibleHudLabels.Add(svBtn.Label);
        actionsWrap.Children.Add(svBtn.Btn);

        var ldBtn = CreateHudPill(AuroraIconKind.LoadSlotArrow, DreamLoc.T("HudLoadStateBtn"), Color.Parse("#38BDF8"), () => PerformQuickLoad(_activeSlot));
        _ldBtn = ldBtn.Btn;
        _ldLabel = ldBtn.Label;
        _collapsibleHudLabels.Add(ldBtn.Label);
        actionsWrap.Children.Add(ldBtn.Btn);

        var ssBtn = CreateHudPill(AuroraIconKind.ScreenshotCamera, DreamLoc.T("HudScreenshotBtn"), Color.Parse("#EC4899"), TakeScreenshot);
        _ssBtn = ssBtn.Btn;
        _ssLabel = ssBtn.Label;
        _collapsibleHudLabels.Add(ssBtn.Label);
        actionsWrap.Children.Add(ssBtn.Btn);

        var psBtn = CreateHudPill(AuroraIconKind.PauseTwin, DreamLoc.T("HudPauseBtn"), Color.Parse("#F59E0B"), TogglePauseMenu);
        _psBtn = psBtn.Btn;
        _psLabel = psBtn.Label;
        _collapsibleHudLabels.Add(psBtn.Label);
        actionsWrap.Children.Add(psBtn.Btn);

        var trBtn = CreateHudPill(AuroraIconKind.AiTranslatorSpark, DreamLoc.T("HudTranslateBtn"), Color.Parse("#A855F7"), () =>
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.T("HudTranslateReady")));
        _trBtn = trBtn.Btn;
        _trBtn.IsVisible = StormDreamUiState.Instance.Settings.ShowTranslateButton;
        _collapsibleHudLabels.Add(trBtn.Label);
        actionsWrap.Children.Add(trBtn.Btn);

        var exBtn = CreateHudPill(AuroraIconKind.StopOctagon, DreamLoc.T("HudExitBtn"), Color.Parse("#EF4444"), () => StormDreamUiState.Instance.StopEmulation());
        _exBtn = exBtn.Btn;
        _exLabel = exBtn.Label;
        _collapsibleHudLabels.Add(exBtn.Label);
        actionsWrap.Children.Add(exBtn.Btn);

        hudGrid.Children.Add(actionsWrap);

        _statsText = new TextBlock
        {
            Text = "59.7 FPS",
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = new SolidColorBrush(Color.Parse("#CBD5E1")),
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Center
        };
        hudGrid.Children.Add(_statsText);
        Grid.SetColumn(_statsText, 1);

        _hudBar.Child = hudGrid;
        Children.Add(_hudBar);

        PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty && Bounds.Width > 0)
            {
                bool compact = Bounds.Width < 1060;
                foreach (var lbl in _collapsibleHudLabels) lbl.IsVisible = !compact;
            }
        };

        // Stage Viewport
        _stageHost = new Grid { ClipToBounds = true, Background = new SolidColorBrush(Color.Parse("#070911")) };
        _chassisImage = new Image { Stretch = Stretch.Fill, IsHitTestVisible = false };
        _lcdViewport = new SkiaLcdViewportControl
        {
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Top,
            IsHitTestVisible = false
        };
        _overlayImage = new Image { Stretch = Stretch.Fill, Cursor = new Cursor(StandardCursorType.Hand) };

        _overlayImage.PointerPressed += OnOverlayPointerPressed;
        _overlayImage.PointerMoved += OnOverlayPointerMoved;
        _overlayImage.PointerReleased += OnOverlayPointerReleased;
        _overlayImage.PointerCaptureLost += (_, _) => ReleaseOverlayButtons();

        _stageHost.Children.Add(_chassisImage);
        _stageHost.Children.Add(_lcdViewport);
        _stageHost.Children.Add(_overlayImage);

        // Toggleable FPS / Frame-Time HUD Overlay (F3 + Settings.ShowFpsOverlay)
        _fpsHudText = new TextBlock
        {
            Text = "59.7 FPS  |  16.7 ms",
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            FontFamily = new FontFamily("Consolas, Cascadia Mono, monospace"),
            Foreground = new SolidColorBrush(Color.Parse("#38BDF8"))
        };
        _fpsHudOverlay = new Border
        {
            IsVisible = StormDreamUiState.Instance.Settings.ShowFpsOverlay,
            IsHitTestVisible = false,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(14, 14, 0, 0),
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(205, 10, 14, 24)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(95, 56, 189, 248)),
            BorderThickness = new Thickness(1),
            Child = _fpsHudText
        };
        _stageHost.Children.Add(_fpsHudOverlay);

        // Fullscreen Top-Center Hover-Reveal Exit Banner (STORM DS Parity #15)
        _fsExitBannerLabel = new TextBlock
        {
            Text = DreamLoc.T("HudExitFullscreenBanner"),
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = Brushes.White,
            VerticalAlignment = VerticalAlignment.Center
        };
        var fsExitRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        fsExitRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.FullScreenExpand, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        fsExitRow.Children.Add(_fsExitBannerLabel);
        _fsExitBanner = new Border
        {
            IsVisible = false,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(0, 12, 0, 0),
            Padding = new Thickness(16, 8),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(Color.FromArgb(232, 12, 16, 28)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(140, 56, 189, 248)),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = fsExitRow
        };
        _fsExitBanner.PointerPressed += (_, e) =>
        {
            e.Handled = true;
            AuroraTactileFeedbackService.Instance.PlayClick();
            _fsExitBanner.IsVisible = false;
            StormDreamUiState.Instance.RequestToggleFullscreen();
        };
        _stageHost.Children.Add(_fsExitBanner);

        _stageHost.AddHandler(PointerMovedEvent, OnStagePointerMoved, RoutingStrategies.Tunnel);
        _stageHost.PointerExited += (_, _) => _fsExitBanner.IsVisible = false;

        // Live RetroAchievements HUD Layer
        var raHudLayer = new Grid { IsHitTestVisible = false, Margin = new Thickness(14) };

        _raBannerTitle = new TextBlock { FontSize = 13, FontWeight = FontWeight.Black, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center };
        _raBannerSub = new TextBlock { FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#E2E8F0")), HorizontalAlignment = HorizontalAlignment.Center };
        _raBannerCard = new Border
        {
            IsVisible = false,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Top,
            Padding = new Thickness(18, 9),
            CornerRadius = new CornerRadius(12),
            Background = new SolidColorBrush(Color.FromArgb(230, 11, 15, 25)),
            BorderThickness = new Thickness(1.5),
            Child = new StackPanel
            {
                Spacing = 2,
                Children = { _raBannerTitle, _raBannerSub }
            }
        };
        raHudLayer.Children.Add(_raBannerCard);

        _raToastBadge = new TextBlock { FontSize = 10, FontWeight = FontWeight.Black };
        _raToastTitle = new TextBlock { FontSize = 12.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, TextWrapping = TextWrapping.Wrap };
        _raToastDesc = new TextBlock { FontSize = 11, Foreground = new SolidColorBrush(Color.Parse("#CBD5E1")), TextWrapping = TextWrapping.Wrap };
        _raToastCard = new Border
        {
            IsVisible = false,
            MaxWidth = 340,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Top,
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(12),
            Background = new SolidColorBrush(Color.FromArgb(236, 15, 23, 42)),
            BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
            BorderThickness = new Thickness(1.5),
            Child = new StackPanel
            {
                Spacing = 3,
                Children =
                {
                    new StackPanel
                    {
                        Orientation = Orientation.Horizontal,
                        Spacing = 6,
                        Children =
                        {
                            new AuroraVectorIcon { Kind = AuroraIconKind.TrophyCrown, Size = 15, VerticalAlignment = VerticalAlignment.Center },
                            _raToastBadge
                        }
                    },
                    _raToastTitle,
                    _raToastDesc
                }
            }
        };
        raHudLayer.Children.Add(_raToastCard);

        var statusBottomStack = new StackPanel
        {
            Spacing = 6,
            HorizontalAlignment = HorizontalAlignment.Left,
            VerticalAlignment = VerticalAlignment.Bottom
        };

        _raChallengeText = new TextBlock { FontSize = 11, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(Color.Parse("#FDE047")) };
        _raChallengePill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 30, 27, 15)),
            BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
            BorderThickness = new Thickness(1),
            Child = _raChallengeText
        };
        statusBottomStack.Children.Add(_raChallengePill);

        _raMeasuredText = new TextBlock { FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#BAE6FD")) };
        _raMeasuredPill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 12, 24, 38)),
            BorderBrush = new SolidColorBrush(Color.Parse("#38BDF8")),
            BorderThickness = new Thickness(1),
            Child = _raMeasuredText
        };
        statusBottomStack.Children.Add(_raMeasuredPill);

        _raLeaderboardText = new TextBlock { FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = new SolidColorBrush(Color.Parse("#DDD6FE")) };
        _raLeaderboardPill = new Border
        {
            IsVisible = false,
            Padding = new Thickness(10, 5),
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(220, 24, 16, 42)),
            BorderBrush = new SolidColorBrush(Color.Parse("#A855F7")),
            BorderThickness = new Thickness(1),
            Child = _raLeaderboardText
        };
        statusBottomStack.Children.Add(_raLeaderboardPill);

        raHudLayer.Children.Add(statusBottomStack);
        _stageHost.Children.Add(raHudLayer);

        _raBannerTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raBannerTimer.Tick += (_, _) => { _raBannerTimer.Stop(); _raBannerCard.IsVisible = false; };

        _raToastTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4.5) };
        _raToastTimer.Tick += (_, _) => { _raToastTimer.Stop(); _raToastCard.IsVisible = false; };

        _raMeasuredTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raMeasuredTimer.Tick += (_, _) => { _raMeasuredTimer.Stop(); _raMeasuredPill.IsVisible = false; };

        _raLeaderboardTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(4) };
        _raLeaderboardTimer.Tick += (_, _) => { _raLeaderboardTimer.Stop(); _raLeaderboardPill.IsVisible = false; };

        _stageHost.PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty) InvalidateStageVisuals(force: true);
        };
        Children.Add(_stageHost);
        Grid.SetRow(_stageHost, 1);

        // 3D Boot Splash
        _bootSplash = new Dream3DBootOverlay();
        Children.Add(_bootSplash);
        Grid.SetRowSpan(_bootSplash, 2);

        // Pause Overlay
        _pauseOverlay = new EmulationPauseOverlay { IsVisible = false };
        _pauseOverlay.ResumeRequested += () => SetPauseOverlay(false);
        _pauseOverlay.StopRequested += () => StormDreamUiState.Instance.StopEmulation();
        _pauseOverlay.SaveSlotRequested += PerformQuickSave;
        _pauseOverlay.LoadSlotRequested += PerformQuickLoad;
        _pauseOverlay.RewindRequested += PerformRewind;
        _pauseOverlay.ResetRequested += () =>
        {
            StormDreamUiState.Instance.Emulator.Reset();
            SetPauseOverlay(false);
        };
        Children.Add(_pauseOverlay);
        Grid.SetRowSpan(_pauseOverlay, 2);

        _speedWheelCard = new Border
        {
            Width = 248,
            Height = 248,
            CornerRadius = new CornerRadius(124),
            Background = new SolidColorBrush(Color.FromArgb(242, 10, 15, 28)),
            BorderThickness = new Thickness(2),
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        _speedWheelOverlay = new Grid
        {
            IsVisible = false,
            Background = new SolidColorBrush(Color.FromArgb(128, 4, 7, 14)),
            Children = { _speedWheelCard }
        };
        _speedWheelOverlay.PointerPressed += (_, e) =>
        {
            if (e.Source == _speedWheelOverlay)
            {
                _speedWheelOverlay.IsVisible = false;
                e.Handled = true;
            }
        };
        Children.Add(_speedWheelOverlay);
        Grid.SetRowSpan(_speedWheelOverlay, 2);

        _uiTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(16) };
        _uiTimer.Tick += OnUiTick;

        _shakePulseTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(220) };
        _shakePulseTimer.Tick += (_, _) =>
        {
            _shakePulseTimer.Stop();
            _hudShakeMask = 0;
            PushMasks();
        };

        StormDreamUiState.Instance.EmulationStarted += OnEmulationStarted;
        StormDreamUiState.Instance.EmulationStopped += OnEmulationStopped;
        DreamLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(RefreshLocalization);
        StormDreamUiState.Instance.SettingsSaved += () => Dispatcher.UIThread.Post(() =>
        {
            _fpsHudOverlay.IsVisible = StormDreamUiState.Instance.Settings.ShowFpsOverlay;
            _trBtn.IsVisible = StormDreamUiState.Instance.Settings.ShowTranslateButton;
            UpdateHardcoreHudButtons();
            EnsureFrameGenLoop();
        });
        StormDreamUiState.Instance.SkinOrOverlayChanged += () =>
        {
            _trBtn.IsVisible = StormDreamUiState.Instance.Settings.ShowTranslateButton;
            InvalidateStageVisuals(force: true);
            EnsureFrameGenLoop();
        };
        StormDreamUiState.Instance.FullscreenChanged += fs =>
        {
            _hudBar.IsVisible = !fs;
            if (!fs) _fsExitBanner.IsVisible = false;
            InvalidateStageVisuals(force: true);
        };

        var emu = StormDreamUiState.Instance.Emulator;
        emu.RaSessionActivated += (session, hardcore) => Dispatcher.UIThread.Post(() =>
        {
            UpdateHardcoreHudButtons();
            ShowStartupBanner(session, hardcore);
        });
        emu.RaAchievementUnlocked += (ach, hardcore) => Dispatcher.UIThread.Post(() => ShowUnlockToast(ach, hardcore));
        emu.RaChallengePrimedChanged += (_, title, isPrimed) => Dispatcher.UIThread.Post(() => UpdateChallengePill(title, isPrimed));
        emu.RaMeasuredProgressUpdated += (_, title, val, target, fmt) => Dispatcher.UIThread.Post(() => ShowMeasuredPill(title, val, target, fmt));
        emu.RaLeaderboardUpdated += (_, title, score, fmt, type) => Dispatcher.UIThread.Post(() => UpdateLeaderboardPill(title, score, fmt, type));

        KeyDown += OnViewKeyDown;
        KeyUp += OnViewKeyUp;
        LostFocus += (_, _) =>
        {
            _keyboardMask = 0;
            _keyboardMaskP2 = 0;
            _pointerOverlayMask = 0;
            _pointerPlayer2Start = false;
            _hudShakeMask = 0;
            _shakePulseTimer.Stop();
            StormDreamUiState.Instance.Emulator.SetRewindHeld(false);
            PushMasks();
        };
    }

    private void OnEmulationStarted(DreamRomRecord rom)
    {
        _pauseOverlay.IsVisible = false;
        _keyboardMask = 0;
        _keyboardMaskP2 = 0;
        _pointerOverlayMask = 0;
        _pointerPlayer2Start = false;
        _hudShakeMask = 0;
        StormDreamUiState.Instance.Emulator.SetRewindHeld(false);
        _shakePulseTimer.Stop();
        _shakeBtn.IsVisible = rom.Platform == StormPlatform.Dreamcast;
        _trBtn.IsVisible = StormDreamUiState.Instance.Settings.ShowTranslateButton;
        _fpsHudOverlay.IsVisible = StormDreamUiState.Instance.Settings.ShowFpsOverlay;
        _fsExitBanner.IsVisible = false;
        _speedWheelOverlay.IsVisible = false;
        UpdateFastForwardLabel();
        UpdateSpeedHotkeyButtonGlows(force: true);
        _raBannerCard.IsVisible = false;
        _raToastCard.IsVisible = false;
        _raChallengePill.IsVisible = false;
        _raMeasuredPill.IsVisible = false;
        _raLeaderboardPill.IsVisible = false;
        UpdateHardcoreHudButtons();
        InvalidateStageVisuals(force: true);
        if (StormDreamUiState.Instance.Settings.Show3DBootSplash)
        {
            _bootSplash.PlayForPlatform(rom.Platform, "STORM CORE");
        }
        if (!_uiTimer.IsEnabled) _uiTimer.Start();
        EnsureFrameGenLoop();
        Focus();
    }

    private void OnEmulationStopped()
    {
        _fgLoopActive = false;
        _fgLoopScheduled = false;
        StormDreamUiState.Instance.Emulator.SetRewindHeld(false);
        _uiTimer.Stop();
        _shakePulseTimer.Stop();
        _hudShakeMask = 0;
        _fsExitBanner.IsVisible = false;
        _fpsHudOverlay.IsVisible = false;
        _lcdViewport.ResetHistory();
        _raBannerTimer.Stop();
        _raToastTimer.Stop();
        _raMeasuredTimer.Stop();
        _raLeaderboardTimer.Stop();
        _raBannerCard.IsVisible = false;
        _raToastCard.IsVisible = false;
        _raChallengePill.IsVisible = false;
        _raMeasuredPill.IsVisible = false;
        _raLeaderboardPill.IsVisible = false;
        _bootSplash.Dismiss();
        _pauseOverlay.IsVisible = false;
        _speedWheelOverlay.IsVisible = false;
        _rwHoldTimer.Stop();
        _ffHoldTimer.Stop();
        _rwGesture.OnCancel(SetRewindActiveFromHotkey);
        _ffGesture.OnCancel(SetFastForwardActiveFromHotkey);
    }

    private void RefreshLocalization()
    {
        ToolTip.SetTip(_skinBtn, DreamLoc.T("HudSkinBtn"));
        if (!StormDreamUiState.Instance.IsEmulationActive)
        {
            _skinLabel.Text = DreamLoc.T("HudSkinBtn");
        }
        else
        {
            var plat = StormDreamUiState.Instance.Emulator.ActivePlatform;
            if (plat == StormPlatform.None) plat = StormPlatform.Dreamcast;
            var palette = DreamConsoleSkinRenderer.ResolvePalette(plat, StormDreamUiState.Instance.Settings);
            _skinLabel.Text = palette.DisplayName == "None" ? DreamLoc.T("SkinNoneLabel") : palette.DisplayName;
        }

        _ovLabel.Text = DreamLoc.T("HudOverlayBtn");
        ToolTip.SetTip(_ovBtn, _ovLabel.Text);
        _rwLabel.Text = DreamLoc.T("HudRewindBtn");
        UpdateFastForwardLabel();
        _fsLabel.Text = DreamLoc.T("HudFullscreenBtn");
        ToolTip.SetTip(_fsBtn, _fsLabel.Text);
        _svLabel.Text = DreamLoc.T("HudSaveStateBtn");
        ToolTip.SetTip(_svBtn, _svLabel.Text);
        _ldLabel.Text = DreamLoc.T("HudLoadStateBtn");
        _ssLabel.Text = DreamLoc.T("HudScreenshotBtn");
        ToolTip.SetTip(_ssBtn, _ssLabel.Text);
        _psLabel.Text = DreamLoc.T("HudPauseBtn");
        ToolTip.SetTip(_psBtn, _psLabel.Text);
        _exLabel.Text = DreamLoc.T("HudExitBtn");
        ToolTip.SetTip(_exBtn, _exLabel.Text);
        _shakeLabel.Text = DreamLoc.T("HudFdsFlipBtn");
        ToolTip.SetTip(_shakeBtn, _shakeLabel.Text);
        _fsExitBannerLabel.Text = DreamLoc.T("HudExitFullscreenBanner");
        UpdateHardcoreHudButtons();
    }

    private void UpdateFastForwardLabel()
    {
        var emu = StormDreamUiState.Instance.Emulator;
        string txt = DreamLoc.Format("HudFastForwardFmt", emu.IsFastForward ? emu.FastForwardMultiplier : 1.0f);
        _ffText.Text = txt;
        ToolTip.SetTip(_ffBtn, txt);
    }

    private void UpdateHardcoreHudButtons()
    {
        bool hc = StormDreamUiState.Instance.Emulator.IsHardcoreMode;
        _rwBtn.IsEnabled = !hc;
        _rwBtn.Opacity = hc ? 0.42 : 1.0;
        ToolTip.SetTip(_rwBtn, hc ? DreamLoc.T("CoreRewindHardcoreBlocked") : DreamLoc.T("HudRewindBtn"));

        _ldBtn.IsEnabled = !hc;
        _ldBtn.Opacity = hc ? 0.42 : 1.0;
        ToolTip.SetTip(_ldBtn, hc ? DreamLoc.T("CoreLoadHardcoreBlocked") : DreamLoc.T("HudLoadStateBtn"));
    }

    private void ShowStartupBanner(RaGameSessionInfo session, bool hardcore)
    {
        Color accent = hardcore ? Color.Parse("#FACC15") : Color.Parse("#38BDF8");
        _raBannerCard.BorderBrush = new SolidColorBrush(accent);
        _raBannerTitle.Foreground = new SolidColorBrush(accent);
        _raBannerTitle.Text = hardcore ? DreamLoc.T("RaBannerHardcore") : DreamLoc.T("RaBannerCasual");
        _raBannerSub.Text = $"{session.GameTitle}  |  {session.UnlockedCount} / {session.TotalCount}";
        _raBannerCard.IsVisible = true;
        _raBannerTimer.Stop();
        _raBannerTimer.Start();
    }

    private void ShowUnlockToast(RaAchievementInfo ach, bool hardcore)
    {
        if (!StormDreamUiState.Instance.Settings.RetroAchievementsNotifications) return;
        Color accent = hardcore ? Color.Parse("#FACC15") : Color.Parse("#38BDF8");
        _raToastCard.BorderBrush = new SolidColorBrush(accent);
        _raToastBadge.Foreground = new SolidColorBrush(accent);
        string modeTag = hardcore ? DreamLoc.T("RaBadgeHardcore") : DreamLoc.T("RaBadgeCasual");
        _raToastBadge.Text = DreamLoc.Format("RaTrophyUnlockedFmt", modeTag, ach.Points);
        _raToastTitle.Text = ach.Title;
        _raToastDesc.Text = ach.Description;
        _raToastCard.IsVisible = true;
        _raToastTimer.Stop();
        _raToastTimer.Start();
        AuroraTactileFeedbackService.Instance.PlayAchievementChime();
    }

    private void UpdateChallengePill(string title, bool isPrimed)
    {
        if (!StormDreamUiState.Instance.Settings.RetroAchievementsChallengeIndicators)
        {
            _raChallengePill.IsVisible = false;
            return;
        }
        var primed = StormDreamUiState.Instance.Emulator.GetPrimedAchievementsSnapshot();
        if (primed.Count == 0 && !isPrimed)
        {
            _raChallengePill.IsVisible = false;
            return;
        }
        _raChallengeText.Text = primed.Count > 1
            ? DreamLoc.Format("RaChallengeManyFmt", primed.Count, title)
            : DreamLoc.Format("RaChallengeSingleFmt", title);
        _raChallengePill.IsVisible = true;
    }

    private void ShowMeasuredPill(string title, int val, int target, string fmt)
    {
        if (!StormDreamUiState.Instance.Settings.RetroAchievementsProgressIndicators) return;
        string progress = !string.IsNullOrWhiteSpace(fmt) ? fmt : $"{val}/{target}";
        _raMeasuredText.Text = $"{title}: {progress}";
        _raMeasuredPill.IsVisible = true;
        _raMeasuredTimer.Stop();
        _raMeasuredTimer.Start();
    }

    private void UpdateLeaderboardPill(string title, int score, string fmt, StormRaEventType type)
    {
        if (!StormDreamUiState.Instance.Settings.RetroAchievementsShowLeaderboardPopups) return;
        string valText = !string.IsNullOrWhiteSpace(fmt) ? fmt : score.ToString();
        _raLeaderboardText.Text = type switch
        {
            StormRaEventType.LeaderboardStarted => DreamLoc.Format("RaLbBannerFmt", title),
            StormRaEventType.LeaderboardUpdated => $"{title}: {valText}",
            StormRaEventType.LeaderboardTriggered => DreamLoc.Format("RaLbSubmittedFmt", title, valText),
            StormRaEventType.LeaderboardCanceled => DreamLoc.Format("RaLbCanceledFmt", title),
            _ => $"{title}: {valText}",
        };
        _raLeaderboardPill.IsVisible = true;
        _raLeaderboardTimer.Stop();
        if (type is StormRaEventType.LeaderboardTriggered or StormRaEventType.LeaderboardCanceled)
        {
            _raLeaderboardTimer.Start();
        }
    }

    private void OnUiTick(object? sender, EventArgs e)
    {
        if (!StormDreamUiState.Instance.IsEmulationActive || StormDreamUiState.Instance.IsPaused) return;

        var emu = StormDreamUiState.Instance.Emulator;
        emu.PollRaEvents();

        if (ShouldRunFgLoop())
        {
            EnsureFrameGenLoop();
        }
        else
        {
            _fgLoopActive = false;
        }

        if (!_fgLoopActive && !_fgLoopScheduled)
        {
            PushFrameToViewport();
        }

        var gp = emu.Gamepad.PollPlayerState(0, StormDreamUiState.Instance.Settings.XInputXYAsTurbo, out ushort rawXiButtons);
        var gp2 = emu.Gamepad.PollPlayerState(1, StormDreamUiState.Instance.Settings.XInputXYAsTurbo, out ushort rawXi2Buttons);
        var xiHotkeys = StormDreamUiState.Instance.Settings.XInputHotkeyBindings;
        bool xiPause = IsAnyXInputHotkey(xiHotkeys, "Pause", rawXiButtons, gp.LeftTrigger, gp.RightTrigger, rawXi2Buttons, gp2.LeftTrigger, gp2.RightTrigger);
        bool xiRewind = IsAnyXInputHotkey(xiHotkeys, "Rewind", rawXiButtons, gp.LeftTrigger, gp.RightTrigger, rawXi2Buttons, gp2.LeftTrigger, gp2.RightTrigger);
        bool xiFf = IsAnyXInputHotkey(xiHotkeys, "FastForward", rawXiButtons, gp.LeftTrigger, gp.RightTrigger, rawXi2Buttons, gp2.LeftTrigger, gp2.RightTrigger);
        bool xiSave = IsAnyXInputHotkey(xiHotkeys, "QuickSave", rawXiButtons, gp.LeftTrigger, gp.RightTrigger, rawXi2Buttons, gp2.LeftTrigger, gp2.RightTrigger);
        bool xiLoad = IsAnyXInputHotkey(xiHotkeys, "QuickLoad", rawXiButtons, gp.LeftTrigger, gp.RightTrigger, rawXi2Buttons, gp2.LeftTrigger, gp2.RightTrigger);

        if (xiPause && !_prevXiPause) TogglePauseMenu();
        if (xiRewind != _prevXiRewind) emu.SetRewindHeld(xiRewind);
        if (xiFf && !_prevXiFf) ToggleFastForward();
        if (xiSave && !_prevXiSave) PerformQuickSave(_activeSlot);
        if (xiLoad && !_prevXiLoad) PerformQuickLoad(_activeSlot);
        _prevXiPause = xiPause;
        _prevXiRewind = xiRewind;
        _prevXiFf = xiFf;
        _prevXiSave = xiSave;
        _prevXiLoad = xiLoad;

        bool gpConnected = emu.Gamepad.IsConnected || emu.Gamepad.IsPlayer2Connected;
        uint gpMask = gp.ButtonMask;
        uint visualMask = _keyboardMask | _pointerOverlayMask | _hudShakeMask | gpMask;
        if (visualMask != _lastOverlayMask || gpConnected != _lastGamepadConnected)
        {
            _lastGamepadConnected = gpConnected;
            _lastOverlayMask = visualMask;
            RefreshOverlayBitmapOnly(visualMask);
        }

        var metrics = StormDreamUiState.Instance.LastMetrics;
        if (metrics.Width > 0)
        {
            string rumbleTxt = metrics.RumbleIntensity > 0.05f ? DreamLoc.T("HudRumbleSuffix") : string.Empty;
            string fgTxt = StormDreamUiState.Instance.Settings.FrameGeneration ? " | FG 120" : string.Empty;
            _statsText.Text = $"{metrics.MeasuredFps:0.0} FPS{fgTxt} | {metrics.ActiveCore} ({metrics.Width}x{metrics.Height}){rumbleTxt}";
            if (_fpsHudOverlay.IsVisible)
            {
                _fpsHudText.Text = $"{metrics.MeasuredFps:0.0} FPS{fgTxt}  |  {metrics.FrameTimeMs:0.0} ms  |  {metrics.ActiveCore}";
            }
        }
        UpdateSpeedHotkeyButtonGlows();
    }

    private static bool ShouldRunFgLoop()
    {
        var st = StormDreamUiState.Instance;
        return st.Settings.FrameGeneration &&
               st.IsEmulationActive &&
               !st.IsPaused &&
               st.Emulator.IsRunning &&
               !st.Emulator.IsPaused;
    }

    private void EnsureFrameGenLoop()
    {
        if (!ShouldRunFgLoop())
        {
            _fgLoopActive = false;
            return;
        }

        if (_fgLoopScheduled) return;
        if (TopLevel.GetTopLevel(this) == null) return;

        _fgLoopActive = true;
        ScheduleNextFgFrame();
    }

    private void ScheduleNextFgFrame()
    {
        if (_fgLoopScheduled) return;
        if (!ShouldRunFgLoop())
        {
            _fgLoopActive = false;
            return;
        }

        var top = TopLevel.GetTopLevel(this);
        if (top == null)
        {
            _fgLoopActive = false;
            return;
        }

        _fgLoopScheduled = true;
        top.RequestAnimationFrame(_ =>
        {
            _fgLoopScheduled = false;
            if (!ShouldRunFgLoop())
            {
                _fgLoopActive = false;
                return;
            }

            _fgLoopActive = true;
            PushFrameToViewport();
            ScheduleNextFgFrame();
        });
    }

    private void PushFrameToViewport()
    {
        var emu = StormDreamUiState.Instance.Emulator;
        var settings = StormDreamUiState.Instance.Settings;
        var effectiveFilter = emu.ResolveEffectiveVideoFilter(settings);

        var plat = emu.ActivePlatform == StormPlatform.None ? StormPlatform.Dreamcast : emu.ActivePlatform;
        var activeProf = settings.GetOverlayProfileForPlatform(plat);
        _lcdViewport.UpdateFromSession(
            emu,
            effectiveFilter,
            settings.FsrSharpness,
            settings.FsrQualityMode,
            settings.FrameGeneration,
            settings.Depth3dMode,
            settings.Depth3dStrength,
            activeProf.RetroArchShaderPath);

        if (_lcdViewport.SourceWidth > 0 && _lcdViewport.SourceHeight > 0 &&
            (_lcdW != _lcdViewport.SourceWidth || _lcdH != _lcdViewport.SourceHeight))
        {
            _lcdW = _lcdViewport.SourceWidth;
            _lcdH = _lcdViewport.SourceHeight;
            InvalidateStageVisuals(force: true);
        }
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        _fgLoopActive = false;
        _fgLoopScheduled = false;
        base.OnDetachedFromVisualTree(e);
    }

    private void InvalidateStageVisuals(bool force)
    {
        int w = (int)Math.Round(_stageHost.Bounds.Width);
        int h = (int)Math.Round(_stageHost.Bounds.Height);
        if (w < 64 || h < 64) return;

        var settings = StormDreamUiState.Instance.Settings;
        var plat = StormDreamUiState.Instance.Emulator.ActivePlatform;
        if (plat == StormPlatform.None) plat = StormPlatform.Dreamcast;
        _shakeBtn.IsVisible = plat == StormPlatform.Dreamcast;

        int natW = _lcdW > 0 ? _lcdW : 256;
        int natH = _lcdH > 0 ? _lcdH : 240;

        var palette = DreamConsoleSkinRenderer.ResolvePalette(plat, settings);
        _skinLabel.Text = palette.DisplayName == "None" ? DreamLoc.T("SkinNoneLabel") : palette.DisplayName;

        var vp = DreamConsoleSkinRenderer.ComputeScreenViewport(w, h, natW, natH, plat, settings);
        _lastViewportRect = vp;
        var activeProf = settings.GetOverlayProfileForPlatform(plat);
        int rot = activeProf.ScreenRect?.RotationDeg ?? 0;
        bool rotSwap = rot == 90 || rot == 270;
        double imgW = rotSwap ? vp.Height : vp.Width;
        double imgH = rotSwap ? vp.Width : vp.Height;
        double imgX = vp.X + (vp.Width - imgW) * 0.5;
        double imgY = vp.Y + (vp.Height - imgH) * 0.5;

        _lcdViewport.Width = imgW;
        _lcdViewport.Height = imgH;
        _lcdViewport.Margin = new Thickness(imgX, imgY, 0, 0);
        _lcdViewport.RenderTransformOrigin = new RelativePoint(0.5, 0.5, RelativeUnit.Relative);
        _lcdViewport.RenderTransform = rot != 0 ? new RotateTransform(rot) : null;
        _lcdViewport.InvalidateVisual();

        var prof = settings.GetOverlayProfileForPlatform(plat);
        bool hideSkin = DreamConsoleSkinRenderer.ShouldHideSkinForScreen(plat, settings);
        bool showBezel = hideSkin &&
                         prof.BezelTheme != SystemBezelTheme.None &&
                         (prof.ScreenRect?.ScreenPreset ?? 0) != 2 &&
                         !(StormDreamUiState.Instance.IsFullscreen && (prof.ScreenRect?.HideSkinInFullscreen ?? true));

        _chassisImage.IsVisible = !hideSkin || showBezel;
        string skinKey = $"{w}x{h}|{plat}|{settings.ConsoleSkinEnabled}|{palette.DisplayName}|{settings.SkinNightDimming}|{hideSkin}|{showBezel}|{prof.BezelTheme}|{prof.CustomBezelPath}|{prof.BezelDimmingPercent}|{vp.X},{vp.Y},{vp.Width},{vp.Height}";
        if ((!hideSkin || showBezel) && (force || skinKey != _lastSkinKey || _lastSkinPlatform != plat))
        {
            _lastSkinKey = skinKey;
            _lastSkinPlatform = plat;
            _chassisImage.Source = !hideSkin
                ? DreamConsoleSkinRenderer.RenderChassisBitmap(w, h, vp, plat, palette, settings.SkinNightDimming)
                : DreamBezelRenderer.RenderBezelBitmap(w, h, vp, plat, prof);
        }

        string ovKey = $"{w}x{h}|{plat}|{prof.OverlayLayout}|{prof.ButtonStyle}|{prof.Opacity:0.00}|{prof.Scale:0.00}|{prof.ShowControlsDeck}|{prof.ShowPlatformActions}|{prof.ShowTurboButtons}|{prof.SeparateABButtons}|{prof.AbSpacingPercent}|{prof.BezelTheme}|{vp.X},{vp.Y}";
        if (force || ovKey != _lastOverlayKey)
        {
            _lastOverlayKey = ovKey;
            _hitboxes = DreamOverlayRenderer.ComputeHitboxes(w, h, prof, plat);
            RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
        }
    }

    private void RefreshOverlayBitmapOnly(uint pressedMask)
    {
        int w = (int)Math.Round(_stageHost.Bounds.Width);
        int h = (int)Math.Round(_stageHost.Bounds.Height);
        if (w < 64 || h < 64) return;

        var settings = StormDreamUiState.Instance.Settings;
        var plat = StormDreamUiState.Instance.Emulator.ActivePlatform;
        if (plat == StormPlatform.None) plat = StormPlatform.Dreamcast;
        var prof = settings.GetOverlayProfileForPlatform(plat);
        var vp = _lastViewportRect.Width > 0
            ? _lastViewportRect
            : new Rect(_lcdViewport.Margin.Left, _lcdViewport.Margin.Top, _lcdViewport.Width, _lcdViewport.Height);
        var gp = StormDreamUiState.Instance.Emulator.Gamepad;
        bool hideForGamepad = settings.HideTouchOnGamepad && (gp.IsConnected || gp.IsPlayer2Connected);
        _overlayImage.Source = DreamOverlayRenderer.RenderOverlayBitmap(w, h, vp, plat, prof, pressedMask, _pointerOverlayTurboMask, hideControlsDeck: !settings.ShowTouchControls || hideForGamepad);
    }

    private void OnOverlayPointerPressed(object? sender, PointerPressedEventArgs e)
    {
        Focus();
        var s = StormDreamUiState.Instance.Settings;
        var gp = StormDreamUiState.Instance.Emulator.Gamepad;
        if (!s.ShowTouchControls || (s.HideTouchOnGamepad && (gp.IsConnected || gp.IsPlayer2Connected)))
        {
            return;
        }
        _isPointerDownOnOverlay = true;
        e.Pointer.Capture(_overlayImage);
        Point pos = e.GetPosition(_overlayImage);
        UpdatePointerHit(pos);
        UpdateZapperPointer(pos, pressed: true);
    }

    private void OnOverlayPointerMoved(object? sender, PointerEventArgs e)
    {
        if (_isPointerDownOnOverlay)
        {
            Point pos = e.GetPosition(_overlayImage);
            UpdatePointerHit(pos);
            UpdateZapperPointer(pos, pressed: true);
        }
    }

    private void OnOverlayPointerReleased(object? sender, PointerReleasedEventArgs e)
    {
        if (e.Pointer.Captured == _overlayImage)
        {
            e.Pointer.Capture(null);
        }
        UpdateZapperPointer(e.GetPosition(_overlayImage), pressed: false);
        ReleaseOverlayButtons();
    }

    private void UpdateZapperPointer(Point p, bool pressed) { }

    private static bool IsAnyXInputHotkey(
        Dictionary<string, string> map,
        string action,
        ushort b0, byte lt0, byte rt0,
        ushort b1, byte lt1, byte rt1)
    {
        if (!map.TryGetValue(action, out string? binding) || string.IsNullOrWhiteSpace(binding)) return false;
        return StormDream.Core.Input.XInputGamepadService.IsXInputComboActive(binding, b0, lt0, rt0) ||
               StormDream.Core.Input.XInputGamepadService.IsXInputComboActive(binding, b1, lt1, rt1);
    }

    private void ReleaseOverlayButtons()
    {
        _isPointerDownOnOverlay = false;
        _pointerOverlayMask = 0;
        _pointerOverlayTurboMask = 0;
        _pointerPlayer2Start = false;
        PushMasks();
        RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
    }

    private void UpdatePointerHit(Point p)
    {
        uint mask = 0;
        uint turboMask = 0;
        bool p2Start = false;
        foreach (var hb in _hitboxes)
        {
            if (hb.Bounds.Contains(p))
            {
                if (hb.TargetPlayer == 1 && hb.Key == StormKeyMask.Start) p2Start = true;
                else if (hb.IsTurbo) turboMask |= (uint)hb.Key;
                else mask |= (uint)hb.Key;
            }
        }
        if (mask != _pointerOverlayMask || turboMask != _pointerOverlayTurboMask || p2Start != _pointerPlayer2Start)
        {
            _pointerOverlayMask = mask;
            _pointerOverlayTurboMask = turboMask;
            _pointerPlayer2Start = p2Start;
            PushMasks();
            RefreshOverlayBitmapOnly(_lastOverlayMask == uint.MaxValue ? 0 : _lastOverlayMask);
        }
    }

    private void OnStagePointerMoved(object? sender, PointerEventArgs e)
    {
        if (!StormDreamUiState.Instance.IsFullscreen)
        {
            if (_fsExitBanner.IsVisible) _fsExitBanner.IsVisible = false;
            return;
        }

        Point pos = e.GetPosition(_stageHost);
        if (pos.Y <= 54)
        {
            if (!_fsExitBanner.IsVisible) _fsExitBanner.IsVisible = true;
        }
        else if (pos.Y > 74 && _fsExitBanner.IsVisible)
        {
            _fsExitBanner.IsVisible = false;
        }
    }

    private void PushMasks()
    {
        var emu = StormDreamUiState.Instance.Emulator;
        emu.SetKeyboardMask(_keyboardMask);
        emu.SetKeyboardMaskP2(_keyboardMaskP2);
        emu.SetOverlayMask(_pointerOverlayMask | _hudShakeMask);
        emu.SetPlayer2TouchStart(_pointerPlayer2Start);
        emu.SetKeyboardTurboMask(_keyboardTurboMask);
        emu.SetOverlayTurboMask(_pointerOverlayTurboMask);
    }

    private void TriggerSwapDisc()
    {
        StormDreamUiState.Instance.Emulator.SwapNextDisc(0);
        StormDreamUiState.Instance.NotifyStatus(DreamLoc.T("HudDiscNextDone"));
        Focus();
    }

    private void OnViewKeyDown(object? sender, KeyEventArgs e)
    {
        if (e.Source is TextBox || TopLevel.GetTopLevel(this)?.FocusManager?.GetFocusedElement() is TextBox)
        {
            return;
        }

        var settings = StormDreamUiState.Instance.Settings;
        if (e.Key == Key.Escape || MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Pause", Key.P))
        {
            TogglePauseMenu();
            e.Handled = true;
            return;
        }
        if (_pauseOverlay.IsVisible)
        {
            return;
        }

        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "ShowFps", Key.F3))
        {
            settings.ShowFpsOverlay = !settings.ShowFpsOverlay;
            _fpsHudOverlay.IsVisible = settings.ShowFpsOverlay;
            StormDreamUiState.Instance.SaveSettings();
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.T(settings.ShowFpsOverlay ? "HudFpsOverlayOn" : "HudFpsOverlayOff"));
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "QuickSave", Key.F5))
        {
            PerformQuickSave(_activeSlot);
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "SlotPrev", Key.F6))
        {
            _activeSlot = (_activeSlot + DreamEmulatorSession.SavestateSlotCount - 1) % DreamEmulatorSession.SavestateSlotCount;
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.Format("HudSlotSelectedFmt", _activeSlot + 1));
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "SlotNext", Key.F7))
        {
            _activeSlot = (_activeSlot + 1) % DreamEmulatorSession.SavestateSlotCount;
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.Format("HudSlotSelectedFmt", _activeSlot + 1));
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "QuickLoad", Key.F8))
        {
            PerformQuickLoad(_activeSlot);
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Reset", Key.F9))
        {
            StormDreamUiState.Instance.Emulator.Reset();
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Screenshot", Key.F12))
        {
            TakeScreenshot();
            e.Handled = true;
            return;
        }
        if (MatchesBindingOrDefault(e.Key, settings.KeyBindings, "Mute", Key.M))
        {
            settings.AudioMuted = !settings.AudioMuted;
            StormDreamUiState.Instance.SaveSettings();
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.T(settings.AudioMuted ? "HudAudioMuted" : "HudAudioUnmuted"));
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "VolumeUp") ||
            ((e.KeyModifiers & KeyModifiers.Control) == 0 && e.Key is Key.VolumeUp or Key.OemPlus or Key.Add))
        {
            settings.MasterVolume = Math.Clamp((float)Math.Round(settings.MasterVolume + 0.1f, 2), 0.0f, 2.0f);
            settings.AudioMuted = false;
            StormDreamUiState.Instance.SaveSettings();
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.Format("HudVolumeFmt", (int)Math.Round(settings.MasterVolume * 100)));
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "VolumeDown") ||
            ((e.KeyModifiers & KeyModifiers.Control) == 0 && e.Key is Key.VolumeDown or Key.OemMinus or Key.Subtract))
        {
            settings.MasterVolume = Math.Clamp((float)Math.Round(settings.MasterVolume - 0.1f, 2), 0.0f, 2.0f);
            StormDreamUiState.Instance.SaveSettings();
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.Format("HudVolumeFmt", (int)Math.Round(settings.MasterVolume * 100)));
            e.Handled = true;
            return;
        }

        if (MatchesBinding(e.Key, settings.KeyBindings, "OpenMenu"))
        {
            TogglePauseMenu();
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "ToggleTouchControls"))
        {
            settings.ShowTouchControls = !settings.ShowTouchControls;
            RefreshOverlayBitmapOnly(0);
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "LockScreenView"))
        {
            settings.ScreenViewLocked = !settings.ScreenViewLocked;
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "HoldFastForward"))
        {
            var emu = StormDreamUiState.Instance.Emulator;
            if (!emu.IsFastForward) { emu.SetFastForward(true, settings.FastForwardMultiplier); UpdateFastForwardLabel(); }
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "FastForward"))
        {
            var emu = StormDreamUiState.Instance.Emulator;
            if (string.Equals(settings.FastForwardMode, "hold", StringComparison.OrdinalIgnoreCase))
            {
                if (!emu.IsFastForward) { emu.SetFastForward(true, settings.FastForwardMultiplier); UpdateFastForwardLabel(); }
            }
            else
            {
                ToggleFastForward();
            }
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "Rewind"))
        {
            StormDreamUiState.Instance.Emulator.SetRewindHeld(true);
            e.Handled = true;
            return;
        }

        uint bit = MapKeyToMask(e.Key, settings.KeyBindings);
        uint bitP2 = MapKeyToMask(e.Key, settings.KeyBindingsP2);
        uint turboBit = MapKeyToTurboMask(e.Key, settings.KeyBindings);
        if (bit != 0 || bitP2 != 0 || turboBit != 0)
        {
            _keyboardMask |= bit;
            _keyboardMaskP2 |= bitP2;
            _keyboardTurboMask |= turboBit;
            PushMasks();
            e.Handled = true;
        }
    }

    private void OnViewKeyUp(object? sender, KeyEventArgs e)
    {
        if (_pauseOverlay.IsVisible || e.Source is TextBox || TopLevel.GetTopLevel(this)?.FocusManager?.GetFocusedElement() is TextBox)
        {
            return;
        }
        var settings = StormDreamUiState.Instance.Settings;
        if (MatchesBinding(e.Key, settings.KeyBindings, "HoldFastForward"))
        {
            StormDreamUiState.Instance.Emulator.SetFastForward(false, 1.0f);
            UpdateFastForwardLabel();
            e.Handled = true;
            return;
        }
        if (MatchesBinding(e.Key, settings.KeyBindings, "FastForward") &&
            string.Equals(settings.FastForwardMode, "hold", StringComparison.OrdinalIgnoreCase))
        {
            StormDreamUiState.Instance.Emulator.SetFastForward(false, 1.0f);
            UpdateFastForwardLabel();
            e.Handled = true;
            return;
        }

        if (MatchesBinding(e.Key, settings.KeyBindings, "Rewind"))
        {
            StormDreamUiState.Instance.Emulator.SetRewindHeld(false);
            e.Handled = true;
            return;
        }

        uint bit = MapKeyToMask(e.Key, settings.KeyBindings);
        uint bitP2 = MapKeyToMask(e.Key, settings.KeyBindingsP2);
        uint turboBit = MapKeyToTurboMask(e.Key, settings.KeyBindings);
        if (bit != 0 || bitP2 != 0 || turboBit != 0)
        {
            _keyboardMask &= ~bit;
            _keyboardMaskP2 &= ~bitP2;
            _keyboardTurboMask &= ~turboBit;
            PushMasks();
            e.Handled = true;
        }
    }

    private static uint MapKeyToTurboMask(Key key, Dictionary<string, string> map)
    {
        if (MatchesBinding(key, map, "TurboA")) return (uint)StormKeyMask.A;
        if (MatchesBinding(key, map, "TurboB")) return (uint)StormKeyMask.B;
        return 0;
    }

    private static bool MatchesBinding(Key key, Dictionary<string, string> map, string action)
    {
        return map.TryGetValue(action, out string? name) &&
               Enum.TryParse<Key>(name, true, out var parsed) &&
               parsed == key;
    }

    private static bool MatchesBindingOrDefault(Key key, Dictionary<string, string> map, string action, Key fallback)
    {
        if (map.TryGetValue(action, out string? name) && Enum.TryParse<Key>(name, true, out var parsed))
        {
            return parsed == key;
        }
        return key == fallback;
    }

    private static uint MapKeyToMask(Key key, Dictionary<string, string> map)
    {
        if (MatchesBinding(key, map, "Up")) return (uint)StormKeyMask.Up;
        if (MatchesBinding(key, map, "Down")) return (uint)StormKeyMask.Down;
        if (MatchesBinding(key, map, "Left")) return (uint)StormKeyMask.Left;
        if (MatchesBinding(key, map, "Right")) return (uint)StormKeyMask.Right;
        if (MatchesBinding(key, map, "A")) return (uint)StormKeyMask.A;
        if (MatchesBinding(key, map, "B")) return (uint)StormKeyMask.B;
        if (MatchesBinding(key, map, "X")) return (uint)StormKeyMask.X;
        if (MatchesBinding(key, map, "Y")) return (uint)StormKeyMask.Y;
        if (MatchesBinding(key, map, "C")) return (uint)StormKeyMask.C;
        if (MatchesBinding(key, map, "Z")) return (uint)StormKeyMask.Z;
        if (MatchesBinding(key, map, "L")) return (uint)StormKeyMask.L;
        if (MatchesBinding(key, map, "R")) return (uint)StormKeyMask.R;
        if (MatchesBinding(key, map, "Start")) return (uint)StormKeyMask.Start;
        if (MatchesBinding(key, map, "DiscNext")) return (uint)StormKeyMask.DiscNext;
        if (MatchesBinding(key, map, "Coin")) return (uint)StormKeyMask.Coin;
        if (MatchesBinding(key, map, "Test")) return (uint)StormKeyMask.Test;
        if (MatchesBinding(key, map, "Service")) return (uint)StormKeyMask.Service;
        if (MatchesBinding(key, map, "VmuMode")) return (uint)StormKeyMask.VmuMode;
        if (MatchesBinding(key, map, "VmuSleep")) return (uint)StormKeyMask.VmuSleep;
        if (MatchesBinding(key, map, "Power")) return (uint)StormKeyMask.Power;
        return 0;
    }

    private void CyclePlatformSkin()
    {
        var s = StormDreamUiState.Instance.Settings;
        var plat = StormDreamUiState.Instance.Emulator.ActivePlatform;
        if (!s.ConsoleSkinEnabled)
        {
            s.ConsoleSkinEnabled = true;
            if (plat == StormPlatform.Vmu && s.VmuConsoleSkin == VmuConsoleSkin.None) s.VmuConsoleSkin = VmuConsoleSkin.ClassicWhite;
            else if (plat == StormPlatform.Naomi && s.NaomiConsoleSkin == NaomiConsoleSkin.None) s.NaomiConsoleSkin = NaomiConsoleSkin.UniversalWhite;
            else if (plat == StormPlatform.Naomi2 && s.Naomi2ConsoleSkin == Naomi2ConsoleSkin.None) s.Naomi2ConsoleSkin = Naomi2ConsoleSkin.DualIndigo;
            else if (plat == StormPlatform.Atomiswave && s.AtomiswaveConsoleSkin == AtomiswaveConsoleSkin.None) s.AtomiswaveConsoleSkin = AtomiswaveConsoleSkin.SammyOrange;
            else if (plat == StormPlatform.Hikaru && s.HikaruConsoleSkin == HikaruConsoleSkin.None) s.HikaruConsoleSkin = HikaruConsoleSkin.StarSilver;
            else if (plat == StormPlatform.SystemSp && s.SystemSpConsoleSkin == SystemSpConsoleSkin.None) s.SystemSpConsoleSkin = SystemSpConsoleSkin.AuroraChassis;
            else if (s.DreamcastConsoleSkin == DreamcastConsoleSkin.None) s.DreamcastConsoleSkin = DreamcastConsoleSkin.PearlWhite;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            Focus();
            return;
        }

        bool turnedOff = false;
        switch (plat)
        {
            case StormPlatform.Vmu:
                s.VmuConsoleSkin = (VmuConsoleSkin)(((int)s.VmuConsoleSkin + 1) % Enum.GetValues<VmuConsoleSkin>().Length);
                turnedOff = s.VmuConsoleSkin == VmuConsoleSkin.None;
                break;
            case StormPlatform.Naomi:
                s.NaomiConsoleSkin = (NaomiConsoleSkin)(((int)s.NaomiConsoleSkin + 1) % Enum.GetValues<NaomiConsoleSkin>().Length);
                turnedOff = s.NaomiConsoleSkin == NaomiConsoleSkin.None;
                break;
            case StormPlatform.Naomi2:
                s.Naomi2ConsoleSkin = (Naomi2ConsoleSkin)(((int)s.Naomi2ConsoleSkin + 1) % Enum.GetValues<Naomi2ConsoleSkin>().Length);
                turnedOff = s.Naomi2ConsoleSkin == Naomi2ConsoleSkin.None;
                break;
            case StormPlatform.Atomiswave:
                s.AtomiswaveConsoleSkin = (AtomiswaveConsoleSkin)(((int)s.AtomiswaveConsoleSkin + 1) % Enum.GetValues<AtomiswaveConsoleSkin>().Length);
                turnedOff = s.AtomiswaveConsoleSkin == AtomiswaveConsoleSkin.None;
                break;
            case StormPlatform.Hikaru:
                s.HikaruConsoleSkin = (HikaruConsoleSkin)(((int)s.HikaruConsoleSkin + 1) % Enum.GetValues<HikaruConsoleSkin>().Length);
                turnedOff = s.HikaruConsoleSkin == HikaruConsoleSkin.None;
                break;
            case StormPlatform.SystemSp:
                s.SystemSpConsoleSkin = (SystemSpConsoleSkin)(((int)s.SystemSpConsoleSkin + 1) % Enum.GetValues<SystemSpConsoleSkin>().Length);
                turnedOff = s.SystemSpConsoleSkin == SystemSpConsoleSkin.None;
                break;
            default:
                s.DreamcastConsoleSkin = (DreamcastConsoleSkin)(((int)s.DreamcastConsoleSkin + 1) % Enum.GetValues<DreamcastConsoleSkin>().Length);
                turnedOff = s.DreamcastConsoleSkin == DreamcastConsoleSkin.None;
                break;
        }
        if (turnedOff) s.ConsoleSkinEnabled = false;
        StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        Focus();
    }

    private void ToggleControlsDeck()
    {
        var plat = StormDreamUiState.Instance.Emulator.ActivePlatform;
        if (plat == StormPlatform.None) plat = StormPlatform.Dreamcast;
        var prof = StormDreamUiState.Instance.Settings.GetOverlayProfileForPlatform(plat);
        prof.ShowControlsDeck = !prof.ShowControlsDeck;
        StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        Focus();
    }

    private void ToggleFastForward()
    {
        var emu = StormDreamUiState.Instance.Emulator;
        SetFastForwardActiveFromHotkey(!emu.IsFastForward);
        Focus();
    }

    private void SetFastForwardActiveFromHotkey(bool active)
    {
        var emu = StormDreamUiState.Instance.Emulator;
        float mult = StormDreamUiState.Instance.Settings.FastForwardMultiplier;
        emu.SetFastForward(active, mult);
        UpdateFastForwardLabel();
        UpdateSpeedHotkeyButtonGlows(force: true);
    }

    private void SetRewindActiveFromHotkey(bool active)
    {
        var emu = StormDreamUiState.Instance.Emulator;
        if (active && (emu.IsHardcoreMode ||
            !StormDreamUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("rewind")))
        {
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.T("CoreRewindHardcoreBlocked"));
            emu.SetRewindHeld(false);
            UpdateSpeedHotkeyButtonGlows(force: true);
            return;
        }
        emu.SetRewindHeld(active);
        UpdateSpeedHotkeyButtonGlows(force: true);
    }

    private void UpdateSpeedHotkeyButtonGlows(bool force = false)
    {
        var emu = StormDreamUiState.Instance.Emulator;
        bool rw = emu.IsRewindActive;
        bool ff = emu.IsFastForward;
        if (force || rw != _lastRwGlowActive)
        {
            _lastRwGlowActive = rw;
            Color rwAccent = Color.Parse("#38BDF8");
            _rwBtn.Background = new SolidColorBrush(Color.FromArgb(rw ? (byte)110 : (byte)40, rwAccent.R, rwAccent.G, rwAccent.B));
            _rwBtn.BorderBrush = new SolidColorBrush(Color.FromArgb(rw ? (byte)245 : (byte)100, rwAccent.R, rwAccent.G, rwAccent.B));
            _rwBtn.BorderThickness = new Thickness(rw ? 1.8 : 1.0);
        }
        if (force || ff != _lastFfGlowActive)
        {
            _lastFfGlowActive = ff;
            Color ffAccent = Color.Parse("#F59E0B");
            _ffBtn.Background = new SolidColorBrush(Color.FromArgb(ff ? (byte)110 : (byte)40, ffAccent.R, ffAccent.G, ffAccent.B));
            _ffBtn.BorderBrush = new SolidColorBrush(Color.FromArgb(ff ? (byte)245 : (byte)100, ffAccent.R, ffAccent.G, ffAccent.B));
            _ffBtn.BorderThickness = new Thickness(ff ? 1.8 : 1.0);
            UpdateFastForwardLabel();
        }
    }

    private void WireSpeedHotkeyGestures(
        Button btn,
        SpeedHotkeyGestureHandler handler,
        DispatcherTimer holdTimer,
        Func<bool> getActive,
        Action<bool> setActive,
        Action openWheel)
    {
        btn.AddHandler(PointerPressedEvent, (_, e) =>
        {
            if (!btn.IsEnabled) return;
            if (!e.GetCurrentPoint(btn).Properties.IsLeftButtonPressed) return;
            AuroraTactileFeedbackService.Instance.PlayClick();
            holdTimer.Stop();
            var outcome = handler.OnPressDown(_gestureClock.ElapsedMilliseconds, getActive(), setActive, openWheel);
            if (outcome == SpeedHotkeyDownOutcome.Started)
            {
                holdTimer.Start();
            }
        }, RoutingStrategies.Tunnel);

        btn.AddHandler(PointerReleasedEvent, (_, _) =>
        {
            holdTimer.Stop();
            handler.OnRelease(_gestureClock.ElapsedMilliseconds, getActive(), setActive);
            Focus();
        }, RoutingStrategies.Tunnel);

        btn.PointerCaptureLost += (_, _) =>
        {
            holdTimer.Stop();
            handler.OnCancel(setActive);
        };
    }

    private void OpenSpeedRadialWheel(bool isRewind)
    {
        var s = StormDreamUiState.Instance.Settings;
        float[] presets = isRewind ? [0.5f, 1.0f, 2.0f, 3.0f, 4.0f] : [1.5f, 2.0f, 3.0f, 4.0f, 6.0f, 8.0f];
        float cur = isRewind ? s.RewindSpeed : s.FastForwardMultiplier;
        Color accent = isRewind ? Color.Parse("#38BDF8") : Color.Parse("#F59E0B");
        _speedWheelCard.BorderBrush = new SolidColorBrush(accent);

        var wheelCanvas = new Canvas { Width = 244, Height = 244 };
        const double cx = 122.0;
        const double cy = 122.0;
        const double orbitR = 78.0;

        for (int i = 0; i < presets.Length; i++)
        {
            float val = presets[i];
            double angleRad = (-90.0 + i * (360.0 / presets.Length)) * Math.PI / 180.0;
            double bx = cx + Math.Cos(angleRad) * orbitR - 27.0;
            double by = cy + Math.Sin(angleRad) * orbitR - 17.0;
            bool isSelected = Math.Abs(val - cur) < 0.2f;
            string lbl = (val % 1f == 0f) ? $"{(int)Math.Round(val)}x" : $"{val:0.0}x";

            var sectorBtn = new Border
            {
                Width = 54,
                Height = 34,
                CornerRadius = new CornerRadius(17),
                Cursor = new Cursor(StandardCursorType.Hand),
                Background = new SolidColorBrush(isSelected
                    ? Color.FromArgb(140, accent.R, accent.G, accent.B)
                    : Color.FromArgb(200, 22, 34, 52)),
                BorderBrush = new SolidColorBrush(isSelected ? accent : Color.FromArgb(90, 255, 255, 255)),
                BorderThickness = new Thickness(isSelected ? 1.8 : 1.0),
                Child = new TextBlock
                {
                    Text = lbl,
                    FontSize = 12,
                    FontWeight = isSelected ? FontWeight.Black : FontWeight.SemiBold,
                    Foreground = Brushes.White,
                    HorizontalAlignment = HorizontalAlignment.Center,
                    VerticalAlignment = VerticalAlignment.Center
                }
            };
            sectorBtn.PointerPressed += (_, e) =>
            {
                e.Handled = true;
                AuroraTactileFeedbackService.Instance.PlayClick();
                if (isRewind)
                {
                    s.RewindSpeed = val;
                    StormDreamUiState.Instance.Emulator.SetRewindSpeed(val);
                }
                else
                {
                    s.FastForwardMultiplier = val;
                    if (StormDreamUiState.Instance.Emulator.IsFastForward)
                    {
                        StormDreamUiState.Instance.Emulator.SetFastForward(true, val);
                    }
                    UpdateFastForwardLabel();
                }
                StormDreamUiState.Instance.SaveSettings();
                _speedWheelOverlay.IsVisible = false;
                Focus();
            };
            Canvas.SetLeft(sectorBtn, bx);
            Canvas.SetTop(sectorBtn, by);
            wheelCanvas.Children.Add(sectorBtn);
        }

        string hubTitle = isRewind ? DreamLoc.T("HudRewindBtn") : DreamLoc.T("SetFastForwardLabel").TrimEnd(':');
        string hubVal = (cur % 1f == 0f) ? $"{(int)Math.Round(cur)}x" : $"{cur:0.0}x";
        var hub = new Border
        {
            Width = 86,
            Height = 86,
            CornerRadius = new CornerRadius(43),
            Background = new SolidColorBrush(Color.FromArgb(245, 10, 17, 29)),
            BorderBrush = new SolidColorBrush(accent),
            BorderThickness = new Thickness(1.8),
            Child = new StackPanel
            {
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center,
                Spacing = 2,
                Children =
                {
                    new TextBlock { Text = hubVal, FontSize = 15, FontWeight = FontWeight.Black, Foreground = new SolidColorBrush(accent), HorizontalAlignment = HorizontalAlignment.Center },
                    new TextBlock { Text = hubTitle, FontSize = 9.5, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(Color.Parse("#CBD5E1")), HorizontalAlignment = HorizontalAlignment.Center, MaxWidth = 76, TextTrimming = TextTrimming.CharacterEllipsis }
                }
            }
        };
        Canvas.SetLeft(hub, cx - 43.0);
        Canvas.SetTop(hub, cy - 43.0);
        wheelCanvas.Children.Add(hub);

        _speedWheelCard.Child = wheelCanvas;
        _speedWheelOverlay.IsVisible = true;
    }

    private void TogglePauseMenu() => SetPauseOverlay(!_pauseOverlay.IsVisible);

    private void SetPauseOverlay(bool open)
    {
        _pauseOverlay.IsVisible = open;
        if (open)
        {
            _speedWheelOverlay.IsVisible = false;
            _keyboardMask = 0;
            _keyboardMaskP2 = 0;
            _pointerOverlayMask = 0;
            _pointerPlayer2Start = false;
            StormDreamUiState.Instance.Emulator.SetRewindHeld(false);
            UpdateSpeedHotkeyButtonGlows(force: true);
            PushMasks();
        }
        StormDreamUiState.Instance.SetPaused(open);
        if (open)
        {
            _fgLoopActive = false;
            _pauseOverlay.RefreshOnOpen();
        }
        else
        {
            EnsureFrameGenLoop();
            Focus();
        }
    }

    private void PerformQuickSave(int slot)
    {
        _activeSlot = slot;
        var emu = StormDreamUiState.Instance.Emulator;
        if (emu.SaveState(slot))
        {
            byte[] snap = [];
            emu.CopyCurrentFrameBgra(ref snap, out int w, out int h);
            if (snap.Length > 0)
            {
                string thumbPath = StormDreamPaths.GetSaveStateThumbnailPath(emu.ActiveRomKey, slot);
                BitmapHelper.SaveBgraPng(snap, w, h, thumbPath);
            }
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
        }
    }

    private void PerformQuickLoad(int slot)
    {
        if (StormDreamUiState.Instance.Emulator.IsHardcoreMode ||
            !StormDreamUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("loadstate"))
        {
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.T("CoreLoadHardcoreBlocked"));
            return;
        }
        _activeSlot = slot;
        if (StormDreamUiState.Instance.Emulator.LoadState(slot))
        {
            PushFrameToViewport();
            if (_pauseOverlay.IsVisible)
            {
                SetPauseOverlay(false);
            }
            AuroraTactileFeedbackService.Instance.PlayClick();
        }
    }

    private void PerformRewind()
    {
        if (StormDreamUiState.Instance.Emulator.IsHardcoreMode ||
            !StormDreamUiState.Instance.RetroAchievements.IsFeatureAllowedInCurrentMode("rewind"))
        {
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.T("CoreRewindHardcoreBlocked"));
            return;
        }
        if (StormDreamUiState.Instance.Emulator.RewindStep())
        {
            PushFrameToViewport();
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.T("HudRewindDone"));
        }
    }

    private void TakeScreenshot()
    {
        try
        {
            byte[] snap = [];
            int bytes = StormDreamUiState.Instance.Emulator.CopyCurrentFrameBgra(ref snap, out int w, out int h);
            if (bytes <= 0) return;
            string key = StormDreamPaths.SanitizeFileKey(StormDreamUiState.Instance.Emulator.ActiveRomKey);
            string file = Path.Combine(StormDreamPaths.ScreenshotsDirectory, $"{key}_{DateTime.Now:yyyyMMdd_HHmmss}.png");
            BitmapHelper.SaveBgraPng(snap, w, h, file);
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.Format("HudScreenshotSavedFmt", Path.GetFileName(file)));
        }
        catch (Exception ex)
        {
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.Format("HudScreenshotErrFmt", ex.Message));
        }
    }

    private static (TextBlock Label, Button Btn) CreateHudPill(AuroraIconKind icon, string text, Color accent, Action? onClick)
    {
        var btn = new Button
        {
            Height = 28,
            Margin = new Thickness(0, 2, 6, 2),
            Padding = new Thickness(8, 2),
            Background = new SolidColorBrush(Color.FromArgb(40, accent.R, accent.G, accent.B)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(100, accent.R, accent.G, accent.B)),
            BorderThickness = new Thickness(1),
            CornerRadius = new CornerRadius(7),
            Cursor = new Cursor(StandardCursorType.Hand),
            VerticalAlignment = VerticalAlignment.Center
        };
        ToolTip.SetTip(btn, text);
        var s = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 5, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 13, VerticalAlignment = VerticalAlignment.Center });
        var tb = new TextBlock { Text = text, FontSize = 11, FontWeight = FontWeight.Medium, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(tb);
        btn.Content = s;
        if (onClick != null)
        {
            btn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                onClick();
            };
        }
        return (tb, btn);
    }
}
