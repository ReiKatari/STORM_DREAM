// Copyright (c) 2026 STORM TEAM. All rights reserved.

// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Diagnostics;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Input.Platform;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using Storm.AuroraFluid.Kit.Themes;
using StormDream.Core.Configuration;
using StormDream.Core.Engine;
using StormDream.Core.Localization;
using StormDream.Core.Native;
using StormDream.Core.Paths;
using StormDream.UI.Common;
using StormDream.UI.Views.Emulation;

namespace StormDream.UI.Views.Settings;

/// <summary>
/// Full Settings View covering Unified Core (BIOS + ROM Folders + Run-Ahead + Rewind),
/// Video (7-mode Color Correction + 28 DMG Palettes + Pokemon Mini Palettes + SGB Borders + LCD Ghosting + Filters),
/// Audio (48kHz + High-Pass + Hermite + DRC + 6-Channel Mixer),
/// Per-System 3D Skins & Overlays, Input (Keyboard with theme-aware 3D keycaps + XInput),
/// RetroAchievements, and 9 STORM Themes / 13 Accents / 10 Fonts / 11 Languages / Dual-Mirror Updater.
/// </summary>
public class SettingsView : Grid
{
    private readonly AuroraSearchBox _searchBox;
    private readonly ScrollViewer _tabsScroll;
    private readonly StackPanel _tabsRail;
    private readonly AuroraGlassCard _glassCard;
    private readonly ContentControl _contentPresenter;
    private readonly TextBlock _savedFeedbackText;
    private readonly TextBlock _savePillLabel;
    private readonly DispatcherTimer _saveDebounceTimer;
    private readonly List<(int Index, AuroraIconKind Icon, string Title, Border Button)> _tabButtons = [];

    private int _activeTabIndex;
    private string _filterQuery = string.Empty;
    private string? _listeningActionKey;
    private int _inputTargetPlayer;
    private StormPlatform _selectedSkinsTabPlatform = StormPlatform.Dreamcast;
    private bool _pendingDebouncedBanner;
    private bool _isCompactLayout;
    private bool _isWideInputCols = true;
    private string _lastRefreshSignature = string.Empty;
    private UniformGrid? _inputBindingsGrid;

    private string _mpFeedback = string.Empty;
    private bool _pendingHardcoreConfirm;
    private bool _fsr3BlockedNotice;
    private TextBlock? _videoRendererTitle;
    private ScrollViewer? _activeTabScroll;

    public void FocusSearchBox() => _searchBox.Focus();

    public SettingsView()
    {
        Focusable = true;
        Margin = new Thickness(16, 8, 16, 12);
        RowDefinitions = new RowDefinitions("Auto,*");
        ColumnDefinitions = new ColumnDefinitions("268,*");

        _saveDebounceTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(250) };
        _saveDebounceTimer.Tick += (_, _) =>
        {
            _saveDebounceTimer.Stop();
            CommitSave(_pendingDebouncedBanner);
            _pendingDebouncedBanner = false;
        };

        var topHeader = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            ColumnSpacing = 14,
            Margin = new Thickness(0, 0, 0, 10)
        };

        _searchBox = new AuroraSearchBox
        {
            PlaceholderText = DreamLoc.T("SearchSettingsPlaceholder"),
            HotkeyHint = "Ctrl+F",
            Height = 36,
            HorizontalAlignment = HorizontalAlignment.Stretch
        };
        _searchBox.TextChanged += (_, _) =>
        {
            _filterQuery = _searchBox.Text ?? string.Empty;
            LoadTab(_activeTabIndex);
        };
        topHeader.Children.Add(_searchBox);

        var topRight = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 12,
            HorizontalAlignment = HorizontalAlignment.Right,
            VerticalAlignment = VerticalAlignment.Center
        };
        _savedFeedbackText = new TextBlock
        {
            Text = string.Empty,
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = GetSuccessTextBrush(),
            VerticalAlignment = VerticalAlignment.Center,
            IsVisible = false
        };
        topRight.Children.Add(_savedFeedbackText);

        var savePill = new Border
        {
            Height = 36,
            CornerRadius = new CornerRadius(8),
            Background = new SolidColorBrush(Color.FromArgb(40, 16, 185, 129)),
            BorderBrush = new SolidColorBrush(Color.Parse("#10B981")),
            BorderThickness = new Thickness(1),
            Padding = new Thickness(14, 0),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var spStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        spStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.CheckSuccess, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        _savePillLabel = new TextBlock
        {
            Text = DreamLoc.T("SaveSettingsBtn"),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = GetSuccessTextBrush(),
            VerticalAlignment = VerticalAlignment.Center
        };
        spStack.Children.Add(_savePillLabel);
        savePill.Child = spStack;
        savePill.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayAchievementChime();
            CommitSave(showBanner: true);
        };
        topRight.Children.Add(savePill);
        topHeader.Children.Add(topRight);
        Grid.SetColumn(topRight, 1);

        Children.Add(topHeader);

        Grid.SetColumnSpan(topHeader, 2);

        _tabsScroll = new ScrollViewer
        {
            Padding = new Thickness(0, 0, 10, 0),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled,
            VerticalScrollBarVisibility = ScrollBarVisibility.Auto
        };
        _tabsRail = new StackPanel { Spacing = 4, Orientation = Orientation.Vertical };
        AddTabHeader(0, AuroraIconKind.VulkanFlame, "TabVideo");
        AddTabHeader(1, AuroraIconKind.AudioWaveDsp, "TabAudio");
        AddTabHeader(2, AuroraIconKind.GamepadController, "TabInput");
        AddTabHeader(3, AuroraIconKind.DualScreenLayout, "TabSkins");
        AddTabHeader(4, AuroraIconKind.SettingsCore, "TabCoreOpt");
        AddTabHeader(5, AuroraIconKind.LanMesh, "TabMultiplayer");
        AddTabHeader(6, AuroraIconKind.TrophyCrown, "TabRA");
        AddTabHeader(7, AuroraIconKind.ThemePalette, "TabThemes");
        _tabsScroll.Content = _tabsRail;
        Children.Add(_tabsScroll);
        Grid.SetRow(_tabsScroll, 1);

        _glassCard = new AuroraGlassCard { SpotlightEnabled = true, Margin = new Thickness(6, 0, 0, 0) };
        _contentPresenter = new ContentControl();
        _glassCard.Content = _contentPresenter;
        Children.Add(_glassCard);
        Grid.SetRow(_glassCard, 1);
        Grid.SetColumn(_glassCard, 1);

        KeyDown += OnKeyCaptureKeyDown;
        SizeChanged += (_, e) => UpdateResponsiveLayout(e.NewSize.Width);
        DreamLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(() => RefreshTabLabelsAndContent(force: false));
        StormThemeBrushes.BindTheme(this, () => RefreshTabLabelsAndContent(force: false));
        SkiaLcdViewportControl.RendererInfoDetected += info =>
        {
            if (_videoRendererTitle != null)
            {
                _videoRendererTitle.Text = $"{DreamLoc.T("GpuRendererLabel")} {info}";
            }
        };
    }

    private static IBrush GetSuccessTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#34D399") : Color.Parse("#047857"));

    private static IBrush GetDangerTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#F87171") : Color.Parse("#DC2626"));

    private static IBrush GetWarningTextBrush()

        => new SolidColorBrush(StormThemeBrushes.IsDark ? Color.Parse("#FBBF24") : Color.Parse("#B45309"));

    private void UpdateResponsiveLayout(double width)
    {
        if (width <= 0) return;

        bool compact = width < 640;
        string railCols = width < 780 ? "230,*" : "268,*";
        if (compact != _isCompactLayout)
        {
            _isCompactLayout = compact;
            if (compact)
            {
                RowDefinitions = new RowDefinitions("Auto,Auto,*");
                ColumnDefinitions = new ColumnDefinitions("*,Auto");
                _tabsRail.Orientation = Orientation.Vertical;
                _tabsRail.Spacing = 4;
                _tabsScroll.MaxHeight = 200;
                _tabsScroll.Padding = new Thickness(0, 0, 0, 8);
                _tabsScroll.HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled;
                _tabsScroll.VerticalScrollBarVisibility = ScrollBarVisibility.Auto;
                Grid.SetRow(_tabsScroll, 1);
                Grid.SetColumn(_tabsScroll, 0);
                Grid.SetColumnSpan(_tabsScroll, 2);

                _glassCard.Margin = new Thickness(0, 4, 0, 0);
                Grid.SetRow(_glassCard, 2);
                Grid.SetColumn(_glassCard, 0);
                Grid.SetColumnSpan(_glassCard, 2);
            }
            else
            {
                RowDefinitions = new RowDefinitions("Auto,*");
                ColumnDefinitions = new ColumnDefinitions(railCols);
                _tabsRail.Orientation = Orientation.Vertical;
                _tabsRail.Spacing = 4;
                _tabsScroll.MaxHeight = double.PositiveInfinity;
                _tabsScroll.Padding = new Thickness(0, 0, 10, 0);
                _tabsScroll.HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled;
                _tabsScroll.VerticalScrollBarVisibility = ScrollBarVisibility.Auto;
                Grid.SetRow(_tabsScroll, 1);
                Grid.SetColumn(_tabsScroll, 0);
                Grid.SetColumnSpan(_tabsScroll, 1);

                _glassCard.Margin = new Thickness(6, 0, 0, 0);
                Grid.SetRow(_glassCard, 1);
                Grid.SetColumn(_glassCard, 1);
                Grid.SetColumnSpan(_glassCard, 1);
            }
        }
        else if (!compact)
        {
            ColumnDefinitions = new ColumnDefinitions(railCols);
        }

        bool wideInput = width >= 900;
        if (wideInput != _isWideInputCols)
        {
            _isWideInputCols = wideInput;
            if (_inputBindingsGrid != null)
            {
                _inputBindingsGrid.Columns = wideInput ? 2 : 1;
            }
        }
    }

    private void CommitSave(bool showBanner = false)
    {
        _saveDebounceTimer.Stop();
        _pendingDebouncedBanner = false;
        StormDreamUiState.Instance.SaveSettings(showBanner);
        _savedFeedbackText.Foreground = GetSuccessTextBrush();
        _savedFeedbackText.Text = DreamLoc.T("SettingsSavedMsg");
        _savedFeedbackText.IsVisible = true;
        DispatcherTimer.RunOnce(() => _savedFeedbackText.IsVisible = false, TimeSpan.FromSeconds(2));
    }

    private void ScheduleDebouncedSave(bool showBanner = false)
    {
        _pendingDebouncedBanner = _pendingDebouncedBanner || showBanner;
        _saveDebounceTimer.Stop();
        _saveDebounceTimer.Start();
    }

    private void RefreshTabLabelsAndContent(bool force)
    {
        var theme = AuroraThemeManager.Instance.CurrentTheme;
        string signature = $"{theme.Id}|{AuroraThemeManager.Instance.CurrentAccentOverride}|{AuroraThemeManager.Instance.CurrentTypography}|{DreamLoc.CurrentLanguage}";
        if (!force && string.Equals(_lastRefreshSignature, signature, StringComparison.Ordinal))
        {
            return;
        }
        _lastRefreshSignature = signature;

        _searchBox.PlaceholderText = DreamLoc.T("SearchSettingsPlaceholder");
        _savePillLabel.Text = DreamLoc.T("SaveSettingsBtn");
        _savePillLabel.Foreground = GetSuccessTextBrush();
        _savedFeedbackText.Foreground = GetSuccessTextBrush();

        foreach (var item in _tabButtons)
        {
            if (item.Button.Child is Grid g && g.Children.Count > 1 && g.Children[1] is TextBlock tb)
            {
                tb.Text = DreamLoc.T(item.Title);
            }
        }
        LoadTab(_activeTabIndex, preserveScroll: true);
    }

    public void OpenTab(int index)
    {
        if (index is < 0 or > 7) return;
        _fsr3BlockedNotice = false;
        LoadTab(index, preserveScroll: false);
    }

    private void ReloadActiveTabPreservingScroll()
    {
        LoadTab(_activeTabIndex, preserveScroll: true);
    }

    private void AddTabHeader(int idx, AuroraIconKind icon, string title)
    {
        var btn = new Border
        {
            Height = 44,
            CornerRadius = new CornerRadius(10),
            Padding = new Thickness(10, 0),
            Background = Brushes.Transparent,
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var row = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*") };
        row.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 18, VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(0, 0, 10, 0) });
        var tb = new TextBlock { Text = DreamLoc.T(title), FontSize = 12, FontWeight = FontWeight.Medium, VerticalAlignment = VerticalAlignment.Center };
        row.Children.Add(tb);
        Grid.SetColumn(tb, 1);
        btn.Child = row;
        btn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            if (_saveDebounceTimer.IsEnabled)
            {
                CommitSave(false);
            }
            LoadTab(idx);
        };
        _tabsRail.Children.Add(btn);
        _tabButtons.Add((idx, icon, title, btn));
    }

    private void LoadTab(int index, bool preserveScroll = false)
    {
        Vector savedOffset = preserveScroll && _activeTabScroll != null ? _activeTabScroll.Offset : default;
        _activeTabIndex = index;
        _inputBindingsGrid = null;
        var primary = StormThemeBrushes.AccentPrimaryColor;

        foreach (var item in _tabButtons)
        {
            bool sel = item.Index == index;
            item.Button.Background = sel ? new SolidColorBrush(Color.FromArgb(50, primary.R, primary.G, primary.B)) : Brushes.Transparent;
            item.Button.BorderBrush = sel ? new SolidColorBrush(primary) : Brushes.Transparent;
            item.Button.BorderThickness = new Thickness(sel ? 1 : 0);
            if (item.Button.Child is Grid g && g.Children.Count > 1 && g.Children[1] is TextBlock tb)
            {
                tb.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.SecondaryText;
            }
        }

        var scroll = new ScrollViewer { Padding = new Thickness(18, 16, 22, 16), HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled };
        _activeTabScroll = scroll;
        var container = new StackPanel { Spacing = 12 };
        string q = _filterQuery.Trim();

        if (q.Length >= 2)
        {
            var all = new StackPanel { Spacing = 12 };
            BuildVideoTab(all);
            BuildAudioTab(all);
            BuildInputTab(all);
            BuildSkinsSummaryTab(all);
            BuildCoreTab(all);
            BuildCoversBadgesTab(all);
            BuildMultiplayerTab(all);
            BuildRaTab(all);
            BuildThemesTab(all);
            foreach (var c in all.Children.ToList())
            {
                if (ControlContainsText(c, q))
                {
                    all.Children.Remove(c);
                    container.Children.Add(c);
                }
            }
            if (container.Children.Count == 0)
            {
                container.Children.Add(new TextBlock { Text = DreamLoc.Format("SetSearchNotFoundFmt", q), FontSize = 12, Foreground = StormThemeBrushes.SecondaryText });
            }
        }
        else
        {
            switch (index)
            {
                case 0: BuildVideoTab(container); break;
                case 1: BuildAudioTab(container); break;
                case 2: BuildInputTab(container); break;
                case 3: BuildSkinsSummaryTab(container); break;
                case 4:
                    BuildCoreTab(container);
                    BuildCoversBadgesTab(container);
                    break;
                case 5: BuildMultiplayerTab(container); break;
                case 6: BuildRaTab(container); break;
                case 7: BuildThemesTab(container); break;
            }
        }

        scroll.Content = container;
        _contentPresenter.Content = scroll;
        if (preserveScroll && savedOffset != default)
        {
            Dispatcher.UIThread.Post(() =>
            {
                if (_activeTabScroll == scroll)
                {
                    scroll.Offset = savedOffset;
                }
            }, DispatcherPriority.Loaded);
        }
    }

    private static bool ControlContainsText(Control control, string query)
    {
        if (control is TextBlock tb && tb.Text?.Contains(query, StringComparison.OrdinalIgnoreCase) == true) return true;
        if (control is AuroraNeonCheckBox cb && cb.Label?.Contains(query, StringComparison.OrdinalIgnoreCase) == true) return true;
        if (control is Panel p) return p.Children.Any(c => ControlContainsText(c, query));
        if (control is Border b && b.Child is Control bc) return ControlContainsText(bc, query);
        if (control is ContentControl cc && cc.Content is Control c2) return ControlContainsText(c2, query);
        return false;
    }

    private void BuildCoreTab(StackPanel p)
    {
        var s = StormDreamUiState.Instance.Settings;
        var caps = NativeCoreBindings.GetCompilerStats(StormDreamUiState.Instance.Emulator.NativeContext);
        string coreBrand = string.IsNullOrWhiteSpace(caps.GetCoreName()) ? "STORM CORE" : caps.GetCoreName();
        string compBrand = string.IsNullOrWhiteSpace(caps.GetCompilerName()) ? "STORM COMPILER" : caps.GetCompilerName();
        string simdBackend = string.IsNullOrWhiteSpace(caps.GetSimdBackend()) ? "SSE2" : caps.GetSimdBackend();

        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecStormCoreCompiler")));
        var coreStatusCard = new Border
        {
            Padding = new Thickness(12, 9),
            Margin = new Thickness(0, 0, 0, 8),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var coreStatusStack = new StackPanel { Spacing = 3 };
        coreStatusStack.Children.Add(new TextBlock
        {
            Text = $"{coreBrand} | {compBrand} ({simdBackend})",
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        });
        coreStatusStack.Children.Add(new TextBlock
        {
            Text = caps.fastmem_hits > 0
                ? $"FastMem: {caps.fastmem_hits} | Zero-Copy: {caps.zero_copy_frames} | Frame: {caps.avg_frame_time_us:0.1} us"
                : DreamLoc.Format("SetCpuCoresInfoFmt", Environment.ProcessorCount, Environment.Is64BitOperatingSystem, Environment.ProcessorCount <= 4 ? DreamLoc.T("OptLite") : DreamLoc.T("OptBalanced")),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        coreStatusCard.Child = coreStatusStack;
        p.Children.Add(coreStatusCard);

        Grid? compilerCombo = null;
        p.Children.Add(CreateCheck(DreamLoc.T("SetEnableStormCompiler"), s.EnableStormCompiler, v =>
        {
            s.EnableStormCompiler = v;
            if (v && s.StormCompilerMode == 0) s.StormCompilerMode = 5;
            if (compilerCombo != null)
            {
                compilerCombo.IsEnabled = v;
                compilerCombo.Opacity = v ? 1.0 : 0.5;
            }
        }));
        int[] compilerProfileValues = [5, 4, 1, 2, 3, 0];
        int initialCompilerIdx = !s.EnableStormCompiler
            ? 1
            : Array.IndexOf(compilerProfileValues, Math.Clamp(s.StormCompilerMode, 0, 5));
        if (initialCompilerIdx < 0) initialCompilerIdx = 0;
        compilerCombo = CreateComboWithDesc(
            DreamLoc.T("SetStormCompilerModeLabel"),
            [
                DreamLoc.T("StormCompilerModeAuto"),
                DreamLoc.T("StormCompilerModeCompatibility"),
                DreamLoc.T("StormCompilerModeBalanced"),
                DreamLoc.T("StormCompilerModePerformance"),
                DreamLoc.T("StormCompilerModeUltra"),
                DreamLoc.T("StormCompilerModeLowLatency")
            ],
            [
                DreamLoc.T("StormCompilerModeAutoDesc"),
                DreamLoc.T("StormCompilerModeCompatibilityDesc"),
                DreamLoc.T("StormCompilerModeBalancedDesc"),
                DreamLoc.T("StormCompilerModePerformanceDesc"),
                DreamLoc.T("StormCompilerModeUltraDesc"),
                DreamLoc.T("StormCompilerModeLowLatencyDesc")
            ],
            initialCompilerIdx,
            i =>
            {
                int chosen = compilerProfileValues[Math.Clamp(i, 0, compilerProfileValues.Length - 1)];
                s.EnableStormCompiler = chosen != 4 || s.EnableStormCompiler;
                s.StormCompilerMode = chosen;
            });
        compilerCombo.IsEnabled = s.EnableStormCompiler;
        compilerCombo.Opacity = s.EnableStormCompiler ? 1.0 : 0.5;
        p.Children.Add(compilerCombo);

        p.Children.Add(CreateSectionTitle(DreamLoc.T("OptProfileTitle")));
        p.Children.Add(CreateComboWithDesc(DreamLoc.T("OptProfileTitle") + ":",
        [
            DreamLoc.T("OptLite"),
            DreamLoc.T("OptBalanced"),
            DreamLoc.T("OptPerformance"),
            DreamLoc.T("OptAccuracy")
        ],
        [
            DreamLoc.T("OptLiteDesc"),
            DreamLoc.T("OptBalancedDesc"),
            DreamLoc.T("OptPerformanceDesc"),
            DreamLoc.T("OptAccuracyDesc")
        ],
        (int)s.OptimizationProfile, i =>
        {
            s.OptimizationProfile = (StormOptimizationProfile)i;
            if (s.OptimizationProfile != StormOptimizationProfile.Lite) _fsr3BlockedNotice = false;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite)
            {
                s.ResolutionScale = 1;
                s.UpscaleMode = StormUpscaleMode.None;
                s.RewindEnabled = false;
                s.RunAheadFrames = 0;
                s.FrameGeneration = false;
                if (s.VideoFilter == StormVideoFilter.Fsr3) s.VideoFilter = StormVideoFilter.Bilinear;
                foreach (var ov in new[] { s.DreamcastOverlayProfile, s.VmuOverlayProfile, s.NaomiOverlayProfile, s.Naomi2OverlayProfile, s.AtomiswaveOverlayProfile, s.HikaruOverlayProfile, s.SystemSpOverlayProfile })
                    if (ov.LcdFilter == StormVideoFilter.Fsr3) ov.LcdFilter = StormVideoFilter.Bilinear;
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.Balanced)
            {
                s.RewindEnabled = true;
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.Performance)
            {
                s.RewindEnabled = true;
                s.RunAheadFrames = Math.Max(s.RunAheadFrames, 1);
            }
            else if (s.OptimizationProfile == StormOptimizationProfile.HighAccuracy)
            {
                s.AudioInterpMode = StormAudioInterpMode.Hermite;
                s.AudioHighpassMode = StormAudioHighpassMode.Accurate;
                s.RewindBufferMb = Math.Max(s.RewindBufferMb, 24);
            }
        }, reloadAfter: true));

        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecPerformanceTiming")));
        bool hcCore = StormDreamUiState.Instance.IsEmulationActive && StormDreamUiState.Instance.Emulator.IsHardcoreMode;
        var ocSlider = CreateSlider(hcCore ? DreamLoc.T("SetCpuOverclockHardcore") : DreamLoc.T("SetCpuOverclockLabel"), 50, 400, hcCore ? 100 : s.CpuOverclockPct, "%", v =>
        {
            if (!hcCore) s.CpuOverclockPct = Math.Clamp((int)v, 50, 400);
        }, v => Math.Clamp(Math.Round(v / 25.0) * 25.0, 50, 400));
        if (hcCore)
        {
            ocSlider.IsEnabled = false;
            ocSlider.Opacity = 0.5;
        }
        p.Children.Add(ocSlider);
        p.Children.Add(CreateCombo(DreamLoc.T("SetFrameSkipLabel"), [DreamLoc.T("SetFrameSkip0"), DreamLoc.T("SetFrameSkip1"), DreamLoc.T("SetFrameSkip2"), DreamLoc.T("SetFrameSkip3"), DreamLoc.T("SetFrameSkip4")], Math.Clamp(s.FrameSkip, 0, 4), i => s.FrameSkip = i));
        p.Children.Add(CreateSlider(DreamLoc.T("SetRunAheadLabel"), 0, 2, s.RunAheadFrames, DreamLoc.T("UnitFrames"), v => s.RunAheadFrames = (int)v));
        var rwCheck = CreateCheck(hcCore ? DreamLoc.T("SetRewindBlocked") : DreamLoc.T("SetRewindEnable"), hcCore ? false : s.RewindEnabled, v => { if (!hcCore) s.RewindEnabled = v; });
        if (hcCore)
        {
            rwCheck.IsEnabled = false;
            rwCheck.Opacity = 0.5;
        }
        p.Children.Add(rwCheck);
        p.Children.Add(CreateSlider(DreamLoc.T("SetRewindBufLabel"), 8, 64, s.RewindBufferMb, DreamLoc.T("UnitMb"), v => s.RewindBufferMb = (int)v));
        p.Children.Add(CreateCheck(DreamLoc.T("SetShowTouchTitle"), s.ShowTouchControls, v => { s.ShowTouchControls = v; StormDreamUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCheck(DreamLoc.T("SetHideTouchGamepadTitle"), s.HideTouchOnGamepad, v => { s.HideTouchOnGamepad = v; StormDreamUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateCheck(DreamLoc.T("KeyLockScreenView"), s.ScreenViewLocked, v => { s.ScreenViewLocked = v; StormDreamUiState.Instance.NotifySkinOrOverlayChanged(); }));
        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecCoreBios")));
        p.Children.Add(CreateCombo(DreamLoc.T("SetDreamRegionLabel"), [DreamLoc.T("RegionAuto"), "Japan", "USA", "Europe"], Math.Clamp((int)s.RegionMode, 0, 3), i => s.RegionMode = (StormDreamRegion)i));
        p.Children.Add(CreateCombo(DreamLoc.T("SetDreamCable"), ["VGA 480p", "RGB SCART", "Composite"], Math.Clamp((int)s.CableType, 0, 2), i => s.CableType = (StormDreamCableType)i));
        p.Children.Add(CreateCheck(DreamLoc.T("SetDreamWidescreen"), s.WidescreenHack, v => s.WidescreenHack = v));
        p.Children.Add(CreateCheck(DreamLoc.T("SetDreamPerPixel"), s.PerPixelAlpha, v => s.PerPixelAlpha = v));
        p.Children.Add(CreateCheck(DreamLoc.T("SetDreamVmuPip"), s.ShowVmuPip, v => s.ShowVmuPip = v));
        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecBiosFiles")));
        p.Children.Add(CreatePathRow(DreamLoc.T("SetBiosDcDir"), s.BiosDcDir, ["*.bin", "*.zip"], t => { s.BiosDcDir = t; ScheduleDebouncedSave(); }, tImmediate => { s.BiosDcDir = tImmediate; CommitSave(); }));
        p.Children.Add(CreatePathRow(DreamLoc.T("SetBiosVmu"), s.VmuBiosPath, ["*.bin", "*.zip"], t => { s.VmuBiosPath = t; ScheduleDebouncedSave(); }, tImmediate => { s.VmuBiosPath = tImmediate; CommitSave(); }));
    }

    private Border BuildRomFoldersCard(DreamAppSettings s)
    {
        var card = new Border
        {
            Padding = new Thickness(12, 10),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.CardSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var col = new StackPanel { Spacing = 8 };
        col.Children.Add(new TextBlock
        {
            Text = $"{DreamLoc.T("RomFoldersDesc")} ({StormDreamPaths.RomsDirectory})",
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });

        if (s.RomDirectories.Count == 0)
        {
            col.Children.Add(new TextBlock
            {
                Text = DreamLoc.T("RomFoldersEmpty"),
                FontSize = 11.5,
                Foreground = StormThemeBrushes.SecondaryText
            });
        }
        else
        {
            foreach (string dir in s.RomDirectories.ToList())
            {
                string captured = dir;
                var row = new Border
                {
                    Padding = new Thickness(10, 6),
                    CornerRadius = new CornerRadius(8),
                    Background = StormThemeBrushes.RowSurface,
                    BorderBrush = StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1)
                };
                var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
                rg.Children.Add(new TextBlock
                {
                    Text = captured,
                    FontSize = 11.5,
                    Foreground = StormThemeBrushes.PrimaryText,
                    VerticalAlignment = VerticalAlignment.Center,
                    TextTrimming = TextTrimming.CharacterEllipsis,
                    Margin = new Thickness(0, 0, 10, 0)
                });
                var removeBtn = new AuroraVolumetricButton
                {
                    Height = 28,
                    Padding = new Thickness(10, 0)
                };
                removeBtn.Content = new TextBlock
                {
                    Text = DreamLoc.T("BtnRemoveFolder"),
                    FontSize = 11,
                    FontWeight = FontWeight.SemiBold,
                    Foreground = StormThemeBrushes.PrimaryText,
                    VerticalAlignment = VerticalAlignment.Center
                };
                removeBtn.Click += (_, _) =>
                {
                    s.RomDirectories.RemoveAll(d => string.Equals(d, captured, StringComparison.OrdinalIgnoreCase));
                    CommitSave();
                    _ = StormDreamUiState.Instance.Library.RescanAsync(s.RomDirectories);
                    LoadTab(_activeTabIndex);
                };
                rg.Children.Add(removeBtn);
                Grid.SetColumn(removeBtn, 1);
                row.Child = rg;
                col.Children.Add(row);
            }
        }

        var actions = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 2, 0, 0) };
        var addBtn = new AuroraVolumetricButton
        {
            Height = 32,
            Padding = new Thickness(12, 0),
            Margin = new Thickness(0, 0, 8, 4)
        };
        addBtn.Content = new TextBlock
        {
            Text = DreamLoc.T("BtnAddFolder"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        addBtn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var folders = await top.StorageProvider.OpenFolderPickerAsync(new FolderPickerOpenOptions
            {
                Title = DreamLoc.T("MenuScanFolder"),
                AllowMultiple = false
            });
            string? folder = folders.Count > 0 ? folders[0].TryGetLocalPath() : null;
            if (!string.IsNullOrWhiteSpace(folder) && Directory.Exists(folder))
            {
                if (!s.RomDirectories.Contains(folder, StringComparer.OrdinalIgnoreCase))
                {
                    s.RomDirectories.Add(folder);
                    CommitSave();
                    _ = StormDreamUiState.Instance.Library.RescanAsync(s.RomDirectories);
                    LoadTab(_activeTabIndex);
                }
            }
        };
        actions.Children.Add(addBtn);

        var rescanBtn = new AuroraVolumetricButton
        {
            Height = 32,
            Padding = new Thickness(12, 0),
            Margin = new Thickness(0, 0, 0, 4)
        };
        rescanBtn.Content = new TextBlock
        {
            Text = DreamLoc.T("MenuRescanLibrary"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        rescanBtn.Click += (_, _) =>
        {
            _ = StormDreamUiState.Instance.Library.RescanAsync(s.RomDirectories);
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.T("MenuRescanLibrary"));
        };
        actions.Children.Add(rescanBtn);
        col.Children.Add(actions);

        card.Child = col;
        return card;
    }

    private void BuildVideoTab(StackPanel p)
    {
        var s = StormDreamUiState.Instance.Settings;

        var gpuCard = new Border
        {
            Padding = new Thickness(12, 9),
            Margin = new Thickness(0, 0, 0, 8),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var gpuRow = new StackPanel { Spacing = 3 };
        var rendererTitle = new TextBlock
        {
            Text = $"{DreamLoc.T("GpuRendererLabel")} {SkiaLcdViewportControl.ActiveRendererInfo}",
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        };
        _videoRendererTitle = rendererTitle;
        var (vkVer, glVer) = SkiaLcdViewportControl.ProbeGraphicsApiVersions();
        var probe = new SkiaRendererProbeControl();
        gpuRow.Children.Add(rendererTitle);
        gpuRow.Children.Add(new TextBlock
        {
            Text = string.Format(DreamLoc.T("RendererApiInfoFormat"), vkVer, glVer),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        gpuRow.Children.Add(probe);
        gpuCard.Child = gpuRow;
        p.Children.Add(gpuCard);

        p.Children.Add(CreateComboWithDesc(
            DreamLoc.T("GpuRendererLabel"),
            ["OpenGL", "Vulkan"],
            [DreamLoc.T("RendererOpenGlDesc"), DreamLoc.T("RendererVulkanDesc")],
            Math.Clamp(s.GraphicsBackend, 0, 1),
            i => s.GraphicsBackend = Math.Clamp(i, 0, 1)));

        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecVidScale")));
        p.Children.Add(CreateCombo(DreamLoc.T("SetVidInternalScale"),
        [
            DreamLoc.T("SetScale1xLong"),
            DreamLoc.T("SetScale2xLong"),
            DreamLoc.T("SetScale3xLong"),
            DreamLoc.T("SetScale4xLong")
        ], Math.Clamp(s.ResolutionScale - 1, 0, 3), i =>
        {
            s.ResolutionScale = i + 1;
            if (s.ResolutionScale > 1 && s.UpscaleMode == StormUpscaleMode.None)
            {
                s.UpscaleMode = StormUpscaleMode.Xbrz;
            }
        }, reloadAfter: true));

        p.Children.Add(CreateCombo(DreamLoc.T("UpscalingAlgorithmLabel"),
        [
            DreamLoc.T("SetUpscalerNearestDesc"),
            DreamLoc.T("SetUpscalerXbrzDesc"),
            DreamLoc.T("SetUpscalerScale2xDesc"),
            DreamLoc.T("SetUpscalerMmpxDesc"),
            DreamLoc.T("SetUpscalerLcdDesc"),
            DreamLoc.T("SetUpscalerCrtDesc")
        ], (int)s.UpscaleMode, i =>
        {
            s.UpscaleMode = (StormUpscaleMode)i;
            if (s.UpscaleMode == StormUpscaleMode.None)
            {
                s.ResolutionScale = 1;
            }
            else if (s.ResolutionScale < 2)
            {
                s.ResolutionScale = 2;
            }
        }, reloadAfter: true));
        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecVidColor")));
        p.Children.Add(CreateCombo(DreamLoc.T("SetColorModesLabel"),
        [
            DreamLoc.T("SetColorOff"),
            DreamLoc.T("SetColorCurves"),
            DreamLoc.T("SetColorModBal"),
            DreamLoc.T("SetColorModBoost"),
            DreamLoc.T("SetColorReduce"),
            DreamLoc.T("SetColorLow"),
            DreamLoc.T("SetColorModAcc")
        ], Math.Clamp((int)s.ColorCorrectionMode, 0, 6), i => s.ColorCorrectionMode = (StormColorCorrectionMode)i));

bool isLiteProfile = s.OptimizationProfile == StormOptimizationProfile.Lite;
        if (isLiteProfile)
        {
            s.FrameGeneration = false;
            if (s.VideoFilter == StormVideoFilter.Fsr3)
            {
                s.VideoFilter = StormVideoFilter.Bilinear;
                foreach (var ov in new[] { s.DreamcastOverlayProfile, s.VmuOverlayProfile, s.NaomiOverlayProfile, s.Naomi2OverlayProfile, s.AtomiswaveOverlayProfile, s.HikaruOverlayProfile, s.SystemSpOverlayProfile })
                    ov.LcdFilter = StormVideoFilter.Bilinear;
            }
        }
        string activeShaderPath = GetActiveRetroArchShaderPath(s);
        bool hasCustomShader = !string.IsNullOrWhiteSpace(activeShaderPath);
        bool isFsrFilter = s.VideoFilter is StormVideoFilter.Fsr1 or StormVideoFilter.Fsr3;
        bool canTuneFsr = isFsrFilter && !hasCustomShader;

        p.Children.Add(BuildVideoInterlockBanner(s, isLiteProfile, activeShaderPath, canTuneFsr, out var interlockBannerText));

        string fsr3OptionLabel = isLiteProfile
            ? $"{DreamLoc.T("FilterFsr3")} [{DreamLoc.T("FsrInterlockLockedTag")}]"
            : DreamLoc.T("FilterFsr3");

        p.Children.Add(CreateComboWithDesc(DreamLoc.T("SetVideoFilterLabel"),
        [
            DreamLoc.T("FilterNearest"),
            DreamLoc.T("FilterBilinear"),
            DreamLoc.T("FilterLcdGrid"),
            DreamLoc.T("FilterRgbSubpixel"),
            DreamLoc.T("FilterXbrzLite"),
            DreamLoc.T("FilterCrtScanlines"),
            DreamLoc.T("FilterSharpBilinear"),
            DreamLoc.T("FilterFsr1"),
            fsr3OptionLabel
        ],
        [
            DreamLoc.T("FilterNearestDesc"),
            DreamLoc.T("FilterBilinearDesc"),
            DreamLoc.T("FilterLcdGridDesc"),
            DreamLoc.T("FilterRgbSubpixelDesc"),
            DreamLoc.T("FilterXbrzLiteDesc"),
            DreamLoc.T("FilterCrtScanlinesDesc"),
            DreamLoc.T("FilterSharpBilinearDesc"),
            DreamLoc.T("FilterFsr1Desc"),
            DreamLoc.T("FilterFsr3Desc")
        ],
        (int)s.VideoFilter, i =>
        {
            var filter = (StormVideoFilter)i;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite && filter == StormVideoFilter.Fsr3)
            {
                filter = StormVideoFilter.Bilinear;
                _fsr3BlockedNotice = true;
            }
            else
            {
                _fsr3BlockedNotice = false;
            }
            s.VideoFilter = filter;
            foreach (var ov in new[] { s.DreamcastOverlayProfile, s.VmuOverlayProfile, s.NaomiOverlayProfile, s.Naomi2OverlayProfile, s.AtomiswaveOverlayProfile, s.HikaruOverlayProfile, s.SystemSpOverlayProfile })
                ov.LcdFilter = filter;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        }, reloadAfter: true));

        if (isLiteProfile)
        {
            p.Children.Add(new TextBlock
            {
                Text = _fsr3BlockedNotice ? DreamLoc.T("FsrInterlockFsr3RejectedMsg") : DreamLoc.T("FsrInterlockFsr3LockHint"),
                FontSize = 10.5,
                FontWeight = _fsr3BlockedNotice ? FontWeight.SemiBold : FontWeight.Normal,
                Foreground = GetWarningTextBrush(),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(4, 0, 0, 4)
            });
        }

        var fsrQualityRow = CreateComboWithDesc(DreamLoc.T("FsrQualityLabel"),
        [
            DreamLoc.T("FsrQuality0"),
            DreamLoc.T("FsrQuality1"),
            DreamLoc.T("FsrQuality2"),
            DreamLoc.T("FsrQuality3"),
            DreamLoc.T("FsrQuality4"),
            DreamLoc.T("FsrQuality5")
        ],
        [
            DreamLoc.T("FsrQuality0Desc"),
            DreamLoc.T("FsrQuality1Desc"),
            DreamLoc.T("FsrQuality2Desc"),
            DreamLoc.T("FsrQuality3Desc"),
            DreamLoc.T("FsrQuality4Desc"),
            DreamLoc.T("FsrQuality5Desc")
        ],
        Math.Clamp(s.FsrQualityMode, 0, 5), i =>
        {
            s.FsrQualityMode = i;
            if (canTuneFsr && interlockBannerText != null)
            {
                interlockBannerText.Text = FormatActiveFsrBanner(s);
            }
        });
        fsrQualityRow.IsEnabled = canTuneFsr;
        fsrQualityRow.Opacity = canTuneFsr ? 1.0 : 0.48;
        p.Children.Add(fsrQualityRow);

        var fsrSharpnessRow = CreateSlider(DreamLoc.T("FsrSharpnessLabel"), 0, 100, s.FsrSharpness, "%", v =>
        {
            s.FsrSharpness = Math.Clamp((int)Math.Round(v), 0, 100);
            if (canTuneFsr && interlockBannerText != null)
            {
                interlockBannerText.Text = FormatActiveFsrBanner(s);
            }
        });
        fsrSharpnessRow.IsEnabled = canTuneFsr;
        fsrSharpnessRow.Opacity = canTuneFsr ? 1.0 : 0.48;
        p.Children.Add(fsrSharpnessRow);

        if (!canTuneFsr)
        {
            p.Children.Add(new TextBlock
            {
                Text = hasCustomShader ? DreamLoc.T("FsrInterlockControlsShaderDisabled") : DreamLoc.T("FsrInterlockRequiresFsrHint"),
                FontSize = 10.5,
                Foreground = hasCustomShader ? GetWarningTextBrush() : StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(4, 0, 0, 4)
            });
        }

        var fgCheck = CreateCheck(DreamLoc.T("FrameGenToggle"), !isLiteProfile && s.FrameGeneration, v =>
        {
            if (s.OptimizationProfile == StormOptimizationProfile.Lite)
            {
                s.FrameGeneration = false;
                return;
            }
            s.FrameGeneration = v;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
        });
        fgCheck.IsEnabled = !isLiteProfile;
        fgCheck.Opacity = isLiteProfile ? 0.5 : 1.0;
        p.Children.Add(fgCheck);
        if (isLiteProfile)
        {
            p.Children.Add(new TextBlock
            {
                Text = DreamLoc.T("FsrInterlockFrameGenLockReason"),
                FontSize = 10.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = GetWarningTextBrush(),
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(24, 0, 0, 2)
            });
        }
        p.Children.Add(new TextBlock
        {
            Text = DreamLoc.T("FrameGenNote"),
            FontSize = 10.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(24, 0, 0, 6)
        });
        p.Children.Add(CreateSectionTitle(DreamLoc.T("Depth3dSection")));
        p.Children.Add(CreateComboWithDesc(
            DreamLoc.T("Depth3dModeLabel"),
            [
                DreamLoc.T("Depth3dMode0"),
                DreamLoc.T("Depth3dMode1"),
                DreamLoc.T("Depth3dMode2"),
                DreamLoc.T("Depth3dMode3")
            ],
            [
                DreamLoc.T("Depth3dMode0Desc"),
                DreamLoc.T("Depth3dMode1Desc"),
                DreamLoc.T("Depth3dMode2Desc"),
                DreamLoc.T("Depth3dMode3Desc")
            ],
            Math.Clamp(s.Depth3dMode, 0, 3),
            i =>
            {
                s.Depth3dMode = Math.Clamp(i, 0, 3);
                StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
            },
            reloadAfter: true));

        var depthStrengthValues = new[] { 25, 50, 75, 100 };
        int curDepthStrengthIdx = Array.IndexOf(depthStrengthValues, s.Depth3dStrength);
        if (curDepthStrengthIdx < 0) curDepthStrengthIdx = 1;
        var depthStrengthRow = CreateCombo(
            DreamLoc.T("Depth3dStrengthLabel"),
            ["25%", "50%", "75%", "100%"],
            curDepthStrengthIdx,
            i =>
            {
                s.Depth3dStrength = depthStrengthValues[Math.Clamp(i, 0, 3)];
                StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
            });
        depthStrengthRow.IsEnabled = s.Depth3dMode != 0;
        depthStrengthRow.Opacity = s.Depth3dMode != 0 ? 1.0 : 0.48;
        p.Children.Add(depthStrengthRow);

        p.Children.Add(CreateComboWithDesc(
            DreamLoc.T("SetAspectModeLabel"),
            [DreamLoc.T("SetAspectKeep"), DreamLoc.T("SetAspectInt"), DreamLoc.T("SetAspectStretch")],
            [DreamLoc.T("SetAspectKeepDesc"), DreamLoc.T("SetAspectIntDesc"), DreamLoc.T("SetAspectStretchDesc")],
            (int)s.ScaleMode,
            i =>
            {
                s.ScaleMode = (DreamScaleMode)i;
                StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            }));

        p.Children.Add(CreateCheck(DreamLoc.T("SetBoot3dCheck"), s.Show3DBootSplash, v => s.Show3DBootSplash = v));
        p.Children.Add(CreateCheck(DreamLoc.T("SetShowFpsOverlayChk"), s.ShowFpsOverlay, v =>
        {
            s.ShowFpsOverlay = v;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        // Interactive Shader Gallery + Categories + Search + Before/After Live Skia Preview + Apply/Cancel
        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetVideoFilterLabel")));
        var shaderPanel = new StackPanel { Spacing = 8 };
        var shaderAccent = StormThemeBrushes.AccentPrimaryColor;
        StormVideoFilter stagedFilter = s.VideoFilter;
        string stagedCustomShader = activeShaderPath;
        string activeCategory = "all";
        string shaderQuery = string.Empty;

        var previewControl = new StormShaderPreviewControl
        {
            Height = 165,
            HorizontalAlignment = HorizontalAlignment.Stretch
        };
        var previewOverlayGrid = new Grid { Height = 165, HorizontalAlignment = HorizontalAlignment.Stretch };
        previewOverlayGrid.Children.Add(previewControl);
        static Border BuildPreviewTag(string text, HorizontalAlignment align) => new()
        {
            HorizontalAlignment = align,
            VerticalAlignment = VerticalAlignment.Top,
            Margin = new Thickness(8),
            Padding = new Thickness(7, 3),
            CornerRadius = new CornerRadius(6),
            IsHitTestVisible = false,
            Background = new SolidColorBrush(Color.FromArgb(195, 7, 10, 18)),
            BorderBrush = new SolidColorBrush(Color.FromArgb(90, 255, 255, 255)),
            BorderThickness = new Thickness(1),
            Child = new TextBlock { Text = text, FontSize = 10, FontWeight = FontWeight.Bold, Foreground = Brushes.White }
        };
        previewOverlayGrid.Children.Add(BuildPreviewTag(DreamLoc.T("ShaderPreviewBefore"), HorizontalAlignment.Left));
        previewOverlayGrid.Children.Add(BuildPreviewTag(DreamLoc.T("ShaderPreviewAfter"), HorizontalAlignment.Right));
        var previewBox = new Border
        {
            CornerRadius = new CornerRadius(12),
            ClipToBounds = true,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Background = Brushes.Black,
            Child = previewOverlayGrid
        };

        var activeShaderLabel = new TextBlock { FontSize = 11, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap };
        var applyShaderBtn = new AuroraVolumetricButton { IsHero = true, Height = 32, Padding = new Thickness(14, 0) };
        applyShaderBtn.Content = new TextBlock { Text = DreamLoc.T("ShaderApplyBtn"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        var cancelShaderBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(14, 0) };
        cancelShaderBtn.Content = new TextBlock { Text = DreamLoc.T("ActionCancel"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };

        var catRow = new WrapPanel { Orientation = Orientation.Horizontal };
        var shaderSearchBox = new AuroraSearchBox { PlaceholderText = DreamLoc.T("ShaderSearchHint"), HorizontalAlignment = HorizontalAlignment.Stretch };
        var shaderCardsHost = new StackPanel { Spacing = 4 };
        var shaderScroll = new ScrollViewer { MaxHeight = 160, Content = shaderCardsHost };

        var catalogEntries = new List<(string Id, string Category, string Title, string Desc, StormVideoFilter Filter, string CustomPath)>
        {
            ("nearest", "pixel", DreamLoc.T("FilterNearest"), DreamLoc.T("FilterNearestDesc"), StormVideoFilter.Nearest, string.Empty),
            ("bilinear", "upscale", DreamLoc.T("FilterBilinear"), DreamLoc.T("FilterBilinearDesc"), StormVideoFilter.Bilinear, string.Empty),
            ("lcd_grid", "handheld", DreamLoc.T("FilterLcdGrid"), DreamLoc.T("FilterLcdGridDesc"), StormVideoFilter.LcdGrid, string.Empty),
            ("rgb_subpixel", "handheld", DreamLoc.T("FilterRgbSubpixel"), DreamLoc.T("FilterRgbSubpixelDesc"), StormVideoFilter.RgbSubpixel, string.Empty),
            ("xbrz_lite", "upscale", DreamLoc.T("FilterXbrzLite"), DreamLoc.T("FilterXbrzLiteDesc"), StormVideoFilter.XbrzLite, string.Empty),
            ("crt_scanlines", "crt", DreamLoc.T("FilterCrtScanlines"), DreamLoc.T("FilterCrtScanlinesDesc"), StormVideoFilter.CrtScanlines, string.Empty),
            ("sharp_bilinear", "pixel", DreamLoc.T("FilterSharpBilinear"), DreamLoc.T("FilterSharpBilinearDesc"), StormVideoFilter.SharpBilinear, string.Empty),
            ("fsr1", "upscale", DreamLoc.T("FilterFsr1"), DreamLoc.T("FilterFsr1Desc"), StormVideoFilter.Fsr1, string.Empty),
            ("fsr3", "upscale", DreamLoc.T("FilterFsr3"), DreamLoc.T("FilterFsr3Desc"), StormVideoFilter.Fsr3, string.Empty),
        };
        var redundantBuiltinCustomEffects = new HashSet<string>(StringComparer.OrdinalIgnoreCase)
        {
            "nearest",
            "bilinear",
            "sharp-bilinear",
            "crt-scanlines",
            "lcd_grid_v2",
            "xbrz",
            "fsr1-easu-rcas",
            "fsr3",
        };
        var seenCatalogPaths = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        var seenCatalogEffects = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        foreach (var shPath in RetroArchSkslShaderEngine.DiscoverAllShaders())
        {
            string normPath = RetroArchSkslShaderEngine.NormalizeShaderPath(shPath);
            if (!seenCatalogPaths.Add(normPath)) continue;
            bool isCustomDir = normPath.StartsWith(RetroArchSkslShaderEngine.NormalizeShaderPath(RetroArchSkslShaderEngine.CustomShadersDirectory), StringComparison.OrdinalIgnoreCase);
            string effKey = RetroArchSkslShaderEngine.CanonicalEffectKey(shPath);
            if (!isCustomDir && redundantBuiltinCustomEffects.Contains(effKey) &&
                !string.Equals(normPath, RetroArchSkslShaderEngine.NormalizeShaderPath(stagedCustomShader), StringComparison.OrdinalIgnoreCase))
            {
                continue;
            }
            if (!isCustomDir && !seenCatalogEffects.Add(effKey)) continue;

            catalogEntries.Add((
                "custom:" + normPath,
                "custom",
                Path.GetFileNameWithoutExtension(shPath),
                Path.GetFileName(shPath),
                StormVideoFilter.Nearest,
                shPath));
        }

        void RefreshShaderGalleryUi()
        {
            string modeKey = StormShaderPreviewControl.ResolveModeFromPath(stagedCustomShader, stagedFilter.ToString());
            previewControl.SetPreviewState(modeKey, stagedCustomShader, shaderAccent);
            string normStagedCustom = RetroArchSkslShaderEngine.NormalizeShaderPath(stagedCustomShader);
            string normActivePath = RetroArchSkslShaderEngine.NormalizeShaderPath(activeShaderPath);
            bool hasPending = stagedFilter != s.VideoFilter || !string.Equals(normStagedCustom, normActivePath, StringComparison.OrdinalIgnoreCase);
            applyShaderBtn.IsEnabled = hasPending;
            applyShaderBtn.Opacity = hasPending ? 1.0 : 0.48;
            cancelShaderBtn.IsEnabled = hasPending;
            cancelShaderBtn.Opacity = hasPending ? 1.0 : 0.48;

            string stagedName = !string.IsNullOrWhiteSpace(stagedCustomShader)
                ? Path.GetFileName(stagedCustomShader)
                : (catalogEntries.FirstOrDefault(e => string.IsNullOrEmpty(e.CustomPath) && e.Filter == stagedFilter).Title ?? stagedFilter.ToString());
            activeShaderLabel.Text = $"{DreamLoc.T("SetVideoFilterLabel")} {stagedName}";

            catRow.Children.Clear();
            (string Key, string Label)[] cats =
            [
                ("all", DreamLoc.T("ShaderCatAll")),
                ("handheld", DreamLoc.T("ShaderCatHandheld")),
                ("crt", DreamLoc.T("ShaderCatCrt")),
                ("pixel", DreamLoc.T("ShaderCatPixel")),
                ("upscale", DreamLoc.T("ShaderCatUpscale")),
                ("custom", DreamLoc.T("ShaderCatCustom")),
            ];
            foreach (var (catKey, catLabel) in cats)
            {
                bool sel = string.Equals(activeCategory, catKey, StringComparison.Ordinal);
                var pill = new Border
                {
                    Margin = new Thickness(0, 0, 6, 6),
                    Padding = new Thickness(10, 4),
                    CornerRadius = new CornerRadius(14),
                    Cursor = new Cursor(StandardCursorType.Hand),
                    Background = sel ? new SolidColorBrush(Color.FromArgb(48, shaderAccent.R, shaderAccent.G, shaderAccent.B)) : StormThemeBrushes.RowSurface,
                    BorderBrush = sel ? new SolidColorBrush(shaderAccent) : StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1),
                    Child = new TextBlock { Text = catLabel, FontSize = 11, FontWeight = sel ? FontWeight.Bold : FontWeight.Medium, Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.SecondaryText }
                };
                pill.PointerPressed += (_, _) => { activeCategory = catKey; RefreshShaderGalleryUi(); };
                catRow.Children.Add(pill);
            }

            string? selectedEntryId = !string.IsNullOrWhiteSpace(normStagedCustom)
                ? catalogEntries.FirstOrDefault(e => !string.IsNullOrWhiteSpace(e.CustomPath) &&
                    string.Equals(RetroArchSkslShaderEngine.NormalizeShaderPath(e.CustomPath), normStagedCustom, StringComparison.OrdinalIgnoreCase)).Id
                : catalogEntries.FirstOrDefault(e => string.IsNullOrWhiteSpace(e.CustomPath) && e.Filter == stagedFilter).Id;

            shaderCardsHost.Children.Clear();
            string q = shaderQuery.Trim();
            foreach (var entry in catalogEntries)
            {
                if (activeCategory != "all" && !string.Equals(entry.Category, activeCategory, StringComparison.Ordinal)) continue;
                if (!string.IsNullOrEmpty(q) && !entry.Title.Contains(q, StringComparison.OrdinalIgnoreCase) && !entry.Desc.Contains(q, StringComparison.OrdinalIgnoreCase)) continue;
                bool selected = !string.IsNullOrEmpty(selectedEntryId) && string.Equals(entry.Id, selectedEntryId, StringComparison.Ordinal);
                var card = new Border
                {
                    Padding = new Thickness(10, 6),
                    CornerRadius = new CornerRadius(8),
                    Cursor = new Cursor(StandardCursorType.Hand),
                    Background = selected ? new SolidColorBrush(Color.FromArgb(36, shaderAccent.R, shaderAccent.G, shaderAccent.B)) : StormThemeBrushes.RowSurface,
                    BorderBrush = selected ? new SolidColorBrush(shaderAccent) : StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1),
                    Child = new StackPanel
                    {
                        Spacing = 2,
                        Children =
                        {
                            new TextBlock { Text = entry.Title, FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = selected ? new SolidColorBrush(shaderAccent) : StormThemeBrushes.PrimaryText },
                            new TextBlock { Text = entry.Desc, FontSize = 10.5, Foreground = StormThemeBrushes.SecondaryText, TextTrimming = TextTrimming.CharacterEllipsis }
                        }
                    }
                };
                card.PointerPressed += (_, _) =>
                {
                    stagedCustomShader = entry.CustomPath;
                    stagedFilter = entry.Filter;
                    RefreshShaderGalleryUi();
                };
                shaderCardsHost.Children.Add(card);
            }
        }

        applyShaderBtn.Click += (_, _) =>
        {
            if (!applyShaderBtn.IsEnabled) return;
            var filterToApply = stagedFilter;
            if (s.OptimizationProfile == StormOptimizationProfile.Lite && filterToApply == StormVideoFilter.Fsr3)
            {
                filterToApply = StormVideoFilter.Bilinear;
                _fsr3BlockedNotice = true;
            }
            else
            {
                _fsr3BlockedNotice = false;
            }
            s.VideoFilter = filterToApply;
            foreach (var ov in new[] { s.DreamcastOverlayProfile, s.VmuOverlayProfile, s.NaomiOverlayProfile, s.Naomi2OverlayProfile, s.AtomiswaveOverlayProfile, s.HikaruOverlayProfile, s.SystemSpOverlayProfile })
            {
                ov.LcdFilter = filterToApply;
                ov.RetroArchShaderPath = stagedCustomShader;
            }
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            CommitSave();
            Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
        };
        cancelShaderBtn.Click += (_, _) =>
        {
            if (!cancelShaderBtn.IsEnabled) return;
            stagedFilter = s.VideoFilter;
            stagedCustomShader = activeShaderPath;
            RefreshShaderGalleryUi();
        };
        shaderSearchBox.TextChanged += (_, _) =>
        {
            shaderQuery = shaderSearchBox.Text ?? string.Empty;
            RefreshShaderGalleryUi();
        };

        var applyRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8 };
        applyRow.Children.Add(applyShaderBtn);
        applyRow.Children.Add(cancelShaderBtn);
        shaderPanel.Children.Add(catRow);
        shaderPanel.Children.Add(shaderSearchBox);
        shaderPanel.Children.Add(shaderScroll);
        shaderPanel.Children.Add(previewBox);
        shaderPanel.Children.Add(activeShaderLabel);
        shaderPanel.Children.Add(applyRow);
        RefreshShaderGalleryUi();
        p.Children.Add(shaderPanel);
    }

    private static string GetActiveRetroArchShaderPath(DreamAppSettings s)
    {
        if (StormDreamUiState.Instance.IsEmulationActive)
        {
            return s.GetOverlayProfileForPlatform(StormDreamUiState.Instance.Emulator.ActivePlatform).RetroArchShaderPath ?? string.Empty;
        }
        foreach (var ov in new[] { s.DreamcastOverlayProfile, s.VmuOverlayProfile, s.NaomiOverlayProfile, s.Naomi2OverlayProfile, s.AtomiswaveOverlayProfile, s.HikaruOverlayProfile, s.SystemSpOverlayProfile })
        {
            if (!string.IsNullOrWhiteSpace(ov.RetroArchShaderPath)) return ov.RetroArchShaderPath;
        }
        return string.Empty;
    }

    private static string FormatActiveFsrBanner(DreamAppSettings s)
    {
        string baseText = s.VideoFilter == StormVideoFilter.Fsr3
            ? DreamLoc.T("FsrInterlockActiveFsr3")
            : DreamLoc.T("FsrInterlockActiveFsr1");
        string qualityLabel = DreamLoc.T($"FsrQuality{Math.Clamp(s.FsrQualityMode, 0, 5)}");
        string summary = $"{baseText} | {qualityLabel} | {s.FsrSharpness}%";
        return s.FrameGeneration
            ? $"{summary} + {DreamLoc.T("FsrInterlockFrameGenActive")}"
            : summary;
    }

    private Border BuildVideoInterlockBanner(DreamAppSettings s, bool isLiteProfile, string activeShaderPath, bool canTuneFsr, out TextBlock? bannerText)
    {
        bannerText = null;
        bool hasCustomShader = !string.IsNullOrWhiteSpace(activeShaderPath);
        Color borderColor;
        Color bgColor;
        IBrush textBrush;
        string message;
        string? actionLabel = null;
        Action? actionCallback = null;

        if (isLiteProfile)
        {
            borderColor = Color.Parse("#F59E0B");
            bgColor = Color.FromArgb(42, 245, 158, 11);
            textBrush = GetWarningTextBrush();
            message = DreamLoc.T("FsrInterlockLiteBanner");
            actionLabel = DreamLoc.T("FsrInterlockSwitchBalancedBtn");
            actionCallback = () =>
            {
                s.OptimizationProfile = StormOptimizationProfile.Balanced;
                s.RewindEnabled = true;
                _fsr3BlockedNotice = false;
                StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
                Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
            };
        }
        else if (hasCustomShader)
        {
            borderColor = Color.Parse("#F59E0B");
            bgColor = Color.FromArgb(42, 245, 158, 11);
            textBrush = GetWarningTextBrush();
            message = string.Format(DreamLoc.T("FsrInterlockShaderBanner"), Path.GetFileName(activeShaderPath));
            actionLabel = DreamLoc.T("FsrInterlockResetShaderBtn");
            actionCallback = () =>
            {
                if (StormDreamUiState.Instance.IsEmulationActive)
                {
                    s.GetOverlayProfileForPlatform(StormDreamUiState.Instance.Emulator.ActivePlatform).RetroArchShaderPath = string.Empty;
                }
                else
                {
                    foreach (var ov in new[] { s.DreamcastOverlayProfile, s.VmuOverlayProfile, s.NaomiOverlayProfile, s.Naomi2OverlayProfile, s.AtomiswaveOverlayProfile, s.HikaruOverlayProfile, s.SystemSpOverlayProfile })
                        ov.RetroArchShaderPath = string.Empty;
                }
                StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                CommitSave();
                Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
            };
        }
        else if (canTuneFsr)
        {
            borderColor = Color.Parse("#10B981");
            bgColor = Color.FromArgb(40, 16, 185, 129);
            textBrush = GetSuccessTextBrush();
            message = FormatActiveFsrBanner(s);
        }
        else
        {
            return new Border
            {
                Padding = new Thickness(12, 8),
                Margin = new Thickness(0, 2, 0, 4),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Child = new TextBlock
                {
                    Text = DreamLoc.T("FsrInterlockSelectFsrHint"),
                    FontSize = 11,
                    Foreground = StormThemeBrushes.SecondaryText,
                    TextWrapping = TextWrapping.Wrap
                }
            };
        }

        var rowPanel = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 12 };
        bannerText = new TextBlock
        {
            Text = message,
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = textBrush,
            TextWrapping = TextWrapping.Wrap,
            VerticalAlignment = VerticalAlignment.Center
        };
        rowPanel.Children.Add(bannerText);
        if (!string.IsNullOrEmpty(actionLabel) && actionCallback != null)
        {
            var btn = new AuroraVolumetricButton
            {
                Height = 30,
                Padding = new Thickness(12, 0),
                VerticalAlignment = VerticalAlignment.Center
            };
            btn.Content = new TextBlock
            {
                Text = actionLabel,
                FontSize = 11,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center
            };
            btn.Click += (_, _) => actionCallback();
            rowPanel.Children.Add(btn);
            Grid.SetColumn(btn, 1);
        }

        return new Border
        {
            Padding = new Thickness(12, 8),
            Margin = new Thickness(0, 2, 0, 4),
            CornerRadius = new CornerRadius(10),
            Background = new SolidColorBrush(bgColor),
            BorderBrush = new SolidColorBrush(borderColor),
            BorderThickness = new Thickness(1),
            Child = rowPanel
        };
    }

    private void BuildCoversBadgesTab(StackPanel p)
    {
        var s = StormDreamUiState.Instance.Settings;
        var lib = StormDreamUiState.Instance.Library;
        p.Children.Add(CreateSectionTitle(DreamLoc.T("RomFoldersTitle")));
        p.Children.Add(BuildRomFoldersCard(s));
        p.Children.Add(CreateCheck($"{DreamLoc.T("SgwDirectPlayTitle")} - {DreamLoc.T("SgwDirectPlaySub")}", s.SgwDirectPlayEnabled, v =>
        {
            s.SgwDirectPlayEnabled = v;
            if (v && StormDreamUiState.Instance.CatalogGames.Count == 0)
            {
                _ = StormDreamUiState.Instance.RefreshCatalogAndUpdatesAsync(forceRefresh: false);
            }
            StormDreamUiState.Instance.SetFilter(StormDreamUiState.Instance.ActiveFilter);
        }));
        p.Children.Add(CreateSectionTitle(DreamLoc.T("SecCoversTitle")));
        p.Children.Add(CreateCheck(DreamLoc.T("OptLibretroCovers"), s.ShowLibretroCovers, v =>
        {
            s.ShowLibretroCovers = v;
            s.AutoFetchCovers = v;
            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
            if (v) _ = lib.PreloadAllMissingCoversAsync(s);
        }));
        p.Children.Add(CreateCheck(DreamLoc.T("OptRaCovers"), s.ShowRaCovers, v =>
        {
            s.ShowRaCovers = v;
            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
            if (v) _ = lib.PreloadAllMissingCoversAsync(s);
        }));

        var covActions = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 4) };
        var fetchBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 10, 4) };
        fetchBtn.Content = new TextBlock { Text = DreamLoc.T("BtnFetchCoversNow"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        fetchBtn.Click += (_, _) =>
        {
            if (!s.ShowLibretroCovers && !s.ShowRaCovers)
            {
                s.ShowLibretroCovers = true;
                s.AutoFetchCovers = true;
            }
            lib.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
            CommitSave();
            _ = lib.PreloadAllMissingCoversAsync(s);
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.T("SetDownloadingCovers"));
            LoadTab(_activeTabIndex);
        };
        covActions.Children.Add(fetchBtn);

        var clearBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 0, 4) };
        clearBtn.Content = new TextBlock { Text = DreamLoc.T("BtnClearCoverCache"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        clearBtn.Click += (_, _) =>
        {
            int removed = lib.ClearCoverCache();
            StormDreamUiState.Instance.NotifyStatus(DreamLoc.Format("SetCoverCacheClearedFmt", removed));
            CommitSave();
        };
        covActions.Children.Add(clearBtn);
        p.Children.Add(covActions);

        p.Children.Add(CreateSectionTitle(DreamLoc.T("SecBadgesTitle")));
        p.Children.Add(CreateCheck(DreamLoc.T("OptPlatformBadge"), s.ShowPlatformBadge, v => s.ShowPlatformBadge = v));
        p.Children.Add(CreateCheck(DreamLoc.T("OptRegionBadge"), s.ShowRegionBadge, v => s.ShowRegionBadge = v));
        p.Children.Add(CreateCheck(DreamLoc.T("OptHardwareBadges"), s.ShowHardwareBadges, v => s.ShowHardwareBadges = v));
        p.Children.Add(CreateCheck(DreamLoc.T("OptRaBadge"), s.ShowRaBadge, v => s.ShowRaBadge = v));
    }

    private void BuildMultiplayerTab(StackPanel p)
    {
        var s = StormDreamUiState.Instance.Settings;
        var emu = StormDreamUiState.Instance.Emulator;

        p.Children.Add(CreateSectionTitle(DreamLoc.T("MpSectionTitle")));
        p.Children.Add(new TextBlock { Text = DreamLoc.T("MpUiBannerDesc"), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap });
        p.Children.Add(CreateCombo(DreamLoc.T("SetDreamCable"), ["VGA 480p", "RGB SCART", "Composite"], Math.Clamp((int)s.CableType, 0, 2), i => { s.CableType = (StormDreamCableType)i; emu.ApplySettings(s); }));
        p.Children.Add(CreateCheck(DreamLoc.T("SetDreamVmuPip"), s.ShowVmuPip, v => { s.ShowVmuPip = v; emu.ApplySettings(s); }));

        var btnWrap = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 2) };
        var discBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 8, 6) };
        discBtn.Content = new TextBlock { Text = DreamLoc.T("HudDiscNextBtn"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        discBtn.Click += (_, _) => { emu.SwapNextDisc(0); _mpFeedback = DreamLoc.T("HudDiscNextDone"); LoadTab(_activeTabIndex); };
        btnWrap.Children.Add(discBtn);

        var coinBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0), Margin = new Thickness(0, 0, 0, 6) };
        coinBtn.Content = new TextBlock { Text = DreamLoc.T("HudInsertCoinBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        coinBtn.Click += (_, _) => { emu.InsertCoin(0); _mpFeedback = DreamLoc.T("HudInsertCoinDone"); LoadTab(_activeTabIndex); };
        btnWrap.Children.Add(coinBtn);
        p.Children.Add(btnWrap);

        if (!string.IsNullOrWhiteSpace(_mpFeedback))
        {
            p.Children.Add(new TextBlock { Text = _mpFeedback, FontSize = 11.5, Foreground = StormThemeBrushes.AccentSecondary, TextWrapping = TextWrapping.Wrap });
        }
    }

    private void BuildAudioTab(StackPanel p)
    {
        var s = StormDreamUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(DreamLoc.T("AudSecDsp")));
        p.Children.Add(CreateCombo(DreamLoc.T("AudHpLabel"), [DreamLoc.T("AudHpOff"), DreamLoc.T("AudHpAcc"), DreamLoc.T("AudHpDc")], (int)s.AudioHighpassMode, i => s.AudioHighpassMode = (StormAudioHighpassMode)i));
        p.Children.Add(CreateCombo(DreamLoc.T("AudInterpLabel"), [DreamLoc.T("AudInterpNear"), DreamLoc.T("AudInterpLin"), DreamLoc.T("AudInterpHerm")], (int)s.AudioInterpMode, i => s.AudioInterpMode = (StormAudioInterpMode)i));
        p.Children.Add(CreateCheck(DreamLoc.T("AudDrcLabel"), s.DynamicRateControl, v => s.DynamicRateControl = v));
        p.Children.Add(CreateCheck(DreamLoc.T("AudMuteLabel"), s.AudioMuted, v => s.AudioMuted = v));
        p.Children.Add(CreateCheck(DreamLoc.T("AudMuteFfLabel"), s.MuteAudioOnFastForward, v => s.MuteAudioOnFastForward = v));
        p.Children.Add(CreateSlider(DreamLoc.T("AudMasterVolLabel"), 0.0, 2.0, s.MasterVolume, "x", v => s.MasterVolume = (float)v));

        string[] chLabels = [DreamLoc.T("AudCh1"), DreamLoc.T("AudCh2"), DreamLoc.T("AudCh3"), DreamLoc.T("AudCh4"), DreamLoc.T("AudCh5"), DreamLoc.T("AudCh6")];
        for (int i = 0; i < 6; i++)
        {
            int idx = i;
            p.Children.Add(CreateSlider(chLabels[idx], 0.0, 1.5, s.ChannelVolumes[idx], "x", v => s.ChannelVolumes[idx] = (float)v));
        }

                string panoTitle = DreamLoc.T("AudStereoPanoramaTitle");
        var panoLabel = new TextBlock
        {
            Text = s.AudioStereoPanorama <= 0
                ? $"{panoTitle}: {DreamLoc.T("CommonOffState")}"
                : $"{panoTitle}: {s.AudioStereoPanorama}/12",
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
        };
        var panoSlider = new Slider
        {
            Minimum = 0,
            Maximum = 12,
            TickFrequency = 1,
            IsSnapToTickEnabled = true,
            Value = Math.Clamp(s.AudioStereoPanorama, 0, 12),
        };
        panoSlider.PropertyChanged += (_, ch) =>
        {
            if (ch.Property == RangeBase.ValueProperty)
            {
                int lvl = Math.Clamp((int)Math.Round(panoSlider.Value), 0, 12);
                s.AudioStereoPanorama = lvl;
                panoLabel.Text = lvl <= 0
                    ? $"{panoTitle}: {DreamLoc.T("CommonOffState")}"
                    : $"{panoTitle}: {lvl}/12";
                ScheduleDebouncedSave();
            }
        };
        var panoCard = new Border
        {
            Padding = new Thickness(12, 10),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1),
            Child = new StackPanel { Spacing = 6, Children = { panoLabel, panoSlider } },
        };
        p.Children.Add(panoCard);
        p.Children.Add(CreateCheck(DreamLoc.T("AudUiSoundsLabel"), s.UiTactileAudioEnabled, v =>
        {
            s.UiTactileAudioEnabled = v;
            AuroraTactileFeedbackService.Instance.Enabled = v;
        }));
    }

    private void BuildSkinsSummaryTab(StackPanel p)
    {
        var s = StormDreamUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecSkins")));
        p.Children.Add(CreateCheck(DreamLoc.T("SetSkinEnable3d"), s.ConsoleSkinEnabled, v => { s.ConsoleSkinEnabled = v; if (v) { s.GetOverlayProfileForPlatform(_selectedSkinsTabPlatform).BezelTheme = SystemBezelTheme.None; } StormDreamUiState.Instance.NotifySkinOrOverlayChanged(); }));

        var platOptions = new List<StormDropdownOptionItem>
        {
            new() { Key = StormPlatform.Dreamcast.ToString(), Label = "Sega Dreamcast", IconFile = "ic_plat_dreamcast.png" },
            new() { Key = StormPlatform.Vmu.ToString(), Label = "Sega VMU", IconFile = "ic_plat_vmu.png" },
            new() { Key = StormPlatform.Naomi.ToString(), Label = "Sega Naomi", IconFile = "ic_plat_naomi.png" },
            new() { Key = StormPlatform.Naomi2.ToString(), Label = "Sega Naomi 2", IconFile = "ic_plat_naomi2.png" },
            new() { Key = StormPlatform.Atomiswave.ToString(), Label = "Sammy Atomiswave", IconFile = "ic_plat_atomiswave.png" },
            new() { Key = StormPlatform.Hikaru.ToString(), Label = "Sega Hikaru", IconFile = "ic_plat_hikaru.png" },
            new() { Key = StormPlatform.SystemSp.ToString(), Label = "Sega System SP", IconFile = "ic_plat_system_sp.png" },
        };
        var platRow = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 4) };
        platRow.Children.Add(new TextBlock
        {
            Text = DreamLoc.T("PauseActivePlatFmt").Replace("{0}", string.Empty).Trim(' ', ':') + ":",
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center
        });
        var platDrop = StormPlatformDropdownHelper.CreateIconDropdown(minWidth: 200, maxWidth: 260);
        platDrop.Width = 240;
        platDrop.ItemsSource = platOptions;
        platDrop.SelectedIndex = Math.Max(0, platOptions.FindIndex(o => o.Key == _selectedSkinsTabPlatform.ToString()));
        platDrop.SelectionChanged += (_, _) =>
        {
            if (platDrop.SelectedItem is StormDropdownOptionItem opt &&
                Enum.TryParse<StormPlatform>(opt.Key, out var picked) &&
                picked != _selectedSkinsTabPlatform)
            {
                _selectedSkinsTabPlatform = picked;
                Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
            }
        };
        platRow.Children.Add(platDrop);
        Grid.SetColumn(platDrop, 1);
        p.Children.Add(platRow);

        string[] skinNames;
        int curSkinIdx;
        Action<int> onSkinSelect;
        switch (_selectedSkinsTabPlatform)
        {
            case StormPlatform.Vmu:
                skinNames = Enum.GetNames<VmuConsoleSkin>().Select(n => n == "None" ? DreamLoc.T("SkinNoneLabel") : n).ToArray();
                curSkinIdx = (int)s.VmuConsoleSkin;
                onSkinSelect = i => { s.VmuConsoleSkin = (VmuConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormDreamUiState.Instance.NotifySkinOrOverlayChanged(); };
                break;
            case StormPlatform.Naomi:
                skinNames = Enum.GetNames<NaomiConsoleSkin>().Select(n => n == "None" ? DreamLoc.T("SkinNoneLabel") : n).ToArray();
                curSkinIdx = (int)s.NaomiConsoleSkin;
                onSkinSelect = i => { s.NaomiConsoleSkin = (NaomiConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormDreamUiState.Instance.NotifySkinOrOverlayChanged(); };
                break;
            case StormPlatform.Naomi2:
                skinNames = Enum.GetNames<Naomi2ConsoleSkin>().Select(n => n == "None" ? DreamLoc.T("SkinNoneLabel") : n).ToArray();
                curSkinIdx = (int)s.Naomi2ConsoleSkin;
                onSkinSelect = i => { s.Naomi2ConsoleSkin = (Naomi2ConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormDreamUiState.Instance.NotifySkinOrOverlayChanged(); };
                break;
            case StormPlatform.Atomiswave:
                skinNames = Enum.GetNames<AtomiswaveConsoleSkin>().Select(n => n == "None" ? DreamLoc.T("SkinNoneLabel") : n).ToArray();
                curSkinIdx = (int)s.AtomiswaveConsoleSkin;
                onSkinSelect = i => { s.AtomiswaveConsoleSkin = (AtomiswaveConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormDreamUiState.Instance.NotifySkinOrOverlayChanged(); };
                break;
            case StormPlatform.Hikaru:
                skinNames = Enum.GetNames<HikaruConsoleSkin>().Select(n => n == "None" ? DreamLoc.T("SkinNoneLabel") : n).ToArray();
                curSkinIdx = (int)s.HikaruConsoleSkin;
                onSkinSelect = i => { s.HikaruConsoleSkin = (HikaruConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormDreamUiState.Instance.NotifySkinOrOverlayChanged(); };
                break;
            case StormPlatform.SystemSp:
                skinNames = Enum.GetNames<SystemSpConsoleSkin>().Select(n => n == "None" ? DreamLoc.T("SkinNoneLabel") : n).ToArray();
                curSkinIdx = (int)s.SystemSpConsoleSkin;
                onSkinSelect = i => { s.SystemSpConsoleSkin = (SystemSpConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormDreamUiState.Instance.NotifySkinOrOverlayChanged(); };
                break;
            default:
                skinNames = Enum.GetNames<DreamcastConsoleSkin>().Select(n => n == "None" ? DreamLoc.T("SkinNoneLabel") : n).ToArray();
                curSkinIdx = (int)s.DreamcastConsoleSkin;
                onSkinSelect = i => { s.DreamcastConsoleSkin = (DreamcastConsoleSkin)i; if (i != 0) s.ConsoleSkinEnabled = true; StormDreamUiState.Instance.NotifySkinOrOverlayChanged(); };
                break;
        }
        p.Children.Add(CreateCombo(DreamLoc.T("SetSkinActiveLabel"), skinNames, curSkinIdx, onSkinSelect));
        p.Children.Add(CreateCheck(DreamLoc.T("SetSkinDimLabel"), s.SkinNightDimming, v => { s.SkinNightDimming = v; StormDreamUiState.Instance.NotifySkinOrOverlayChanged(); }));

        p.Children.Add(CreateSectionTitle(DreamLoc.T("BezelSectionTitle")));
        string[] bezelNames =
        [
            DreamLoc.T("BezelStyleNone"),
            DreamLoc.T("BezelStyleHardwareArt"),
            DreamLoc.T("BezelStyleCartridge"),
            DreamLoc.T("BezelStyleSuperBorder"),
            DreamLoc.T("BezelStyleCyberArcade"),
            DreamLoc.T("BezelStyleMuseumDark"),
            DreamLoc.T("BezelStyleRetroMagazine"),
            DreamLoc.T("BezelStyleCustom")
        ];
        var activeProf = s.GetOverlayProfileForPlatform(_selectedSkinsTabPlatform);
        p.Children.Add(CreateCombo(DreamLoc.T("BezelThemeLabel"), bezelNames, (int)activeProf.BezelTheme, i =>
        {
            var theme = (SystemBezelTheme)i;
            if (theme != SystemBezelTheme.None) { s.ConsoleSkinEnabled = false; }
            s.GetOverlayProfileForPlatform(_selectedSkinsTabPlatform).BezelTheme = theme;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        var openStudioBtn = new AuroraVolumetricButton { IsHero = true, Height = 38, Padding = new Thickness(18, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 0) };
        openStudioBtn.Content = new TextBlock { Text = DreamLoc.T("SetOpenStudioBtn"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        openStudioBtn.Click += (_, _) => StormDreamUiState.Instance.SetNavSection(NavSectionKind.SkinsAndOverlays);
        p.Children.Add(openStudioBtn);
    }

    private void BuildInputTab(StackPanel p)
    {
        var s = StormDreamUiState.Instance.Settings;
        float[] rwPresets = [0.5f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f];
        int rwSpeedIdx = 1;
        float bestRwDiff = float.MaxValue;
        for (int i = 0; i < rwPresets.Length; i++)
        {
            float d = Math.Abs(rwPresets[i] - s.RewindSpeed);
            if (d < bestRwDiff) { bestRwDiff = d; rwSpeedIdx = i; }
        }
        p.Children.Add(CreateCombo(DreamLoc.T("SysRewindSpeed"), ["0.5x", "1x", "1.5x", "2x", "3x", "4x"], rwSpeedIdx, idx => s.RewindSpeed = rwPresets[Math.Clamp(idx, 0, rwPresets.Length - 1)]));
        p.Children.Add(CreateSlider(DreamLoc.T("SetFastForwardLabel"), 1, 8, s.FastForwardMultiplier, "x", v => s.FastForwardMultiplier = (float)v));
        p.Children.Add(CreateCombo(DreamLoc.T("SetFfModeLabel"), [DreamLoc.T("FfModeToggle"), DreamLoc.T("FfModeHold")], string.Equals(s.FastForwardMode, "hold", StringComparison.OrdinalIgnoreCase) ? 1 : 0, i => s.FastForwardMode = i == 1 ? "hold" : "toggle"));
        var gp = StormDreamUiState.Instance.Emulator.Gamepad;
        gp.RefreshConnectionStates();

        p.Children.Add(CreateSectionTitle(DreamLoc.T("InputConnectedDevices")));
        var playerCardsGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,*,Auto"), ColumnSpacing = 10, Margin = new Thickness(0, 2, 0, 6) };

        Border BuildPlayerCard(int playerIdx, Color color, string title, bool connected)
        {
            bool selected = _inputTargetPlayer == playerIdx;
            var card = new Border
            {
                Padding = new Thickness(12, 9),
                CornerRadius = new CornerRadius(10),
                Cursor = new Cursor(StandardCursorType.Hand),
                Background = selected
                    ? new SolidColorBrush(Color.FromArgb(48, color.R, color.G, color.B))
                    : StormThemeBrushes.RowSurface,
                BorderBrush = new SolidColorBrush(selected ? color : Color.FromArgb(90, color.R, color.G, color.B)),
                BorderThickness = new Thickness(selected ? 2 : 1)
            };
            var st = new StackPanel { Spacing = 3 };
            st.Children.Add(new TextBlock
            {
                Text = title,
                FontSize = 12.5,
                FontWeight = FontWeight.Bold,
                Foreground = new SolidColorBrush(color)
            });
            st.Children.Add(new TextBlock
            {
                Text = $"XInput {playerIdx + 1}: {(connected ? DreamLoc.T("SetXinputActive") : DreamLoc.T("SetXinputUnavail"))}",
                FontSize = 10.5,
                Foreground = StormThemeBrushes.SecondaryText
            });
            card.Child = st;
            card.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                _inputTargetPlayer = playerIdx;
                _listeningActionKey = null;
                ReloadActiveTabPreservingScroll();
            };
            return card;
        }

        bool p1Conn = s.SwapP1P2Gamepad ? gp.IsPlayer2Connected : gp.IsConnected;
        bool p2Conn = s.SwapP1P2Gamepad ? gp.IsConnected : gp.IsPlayer2Connected;
        var p1Card = BuildPlayerCard(0, Color.Parse("#00E5FF"), DreamLoc.T("InputPlayer1"), p1Conn);
        var p2Card = BuildPlayerCard(1, Color.Parse("#10B981"), DreamLoc.T("InputPlayer2"), p2Conn);
        var swapBtn = new AuroraVolumetricButton { Height = 36, Padding = new Thickness(12, 0), VerticalAlignment = VerticalAlignment.Center };
        swapBtn.Content = new TextBlock
        {
            Text = DreamLoc.T("InputSwapPlayers"),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        swapBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            s.SwapP1P2Gamepad = !s.SwapP1P2Gamepad;
            CommitSave(showBanner: true);
            ReloadActiveTabPreservingScroll();
        };

        playerCardsGrid.Children.Add(p1Card);
        playerCardsGrid.Children.Add(p2Card);
        Grid.SetColumn(p2Card, 1);
        playerCardsGrid.Children.Add(swapBtn);
        Grid.SetColumn(swapBtn, 2);
        p.Children.Add(playerCardsGrid);

        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecKeyboard") + $" ({(_inputTargetPlayer == 1 ? DreamLoc.T("InputPlayer2") : DreamLoc.T("InputPlayer1"))})"));

        var activeMap = _inputTargetPlayer == 1 ? s.KeyBindingsP2 : s.KeyBindings;
        var grid = new UniformGrid { Columns = _isWideInputCols ? 2 : 1 };
        _inputBindingsGrid = grid;
        (string Key, string Label)[] bindings = _inputTargetPlayer == 1
        ? [
            ("Up", DreamLoc.T("KeyUpLabel")),
            ("Down", DreamLoc.T("KeyDownLabel")),
            ("Left", DreamLoc.T("KeyLeftLabel")),
            ("Right", DreamLoc.T("KeyRightLabel")),
            ("A", DreamLoc.T("KeyALabel")),
            ("B", DreamLoc.T("KeyBLabel")),
            ("Start", DreamLoc.T("KeyStartLabel")),
            ("X", "X"),
            ("Y", "Y"),
            ("L", "L"),
            ("R", "R"),
            ("C", "C"),
            ("Z", "Z"),
            ("Coin", DreamLoc.T("HudInsertCoinBtn")),
        ]
        : [
            ("Up", DreamLoc.T("KeyUpLabel")),
            ("Down", DreamLoc.T("KeyDownLabel")),
            ("Left", DreamLoc.T("KeyLeftLabel")),
            ("Right", DreamLoc.T("KeyRightLabel")),
            ("A", DreamLoc.T("KeyALabel")),
            ("B", DreamLoc.T("KeyBLabel")),
            ("Start", DreamLoc.T("KeyStartLabel")),
            ("X", "X"),
            ("Y", "Y"),
            ("TurboA", DreamLoc.T("KeyTurboALabel")),
            ("TurboB", DreamLoc.T("KeyTurboBLabel")),
            ("DiscNext", DreamLoc.T("HudDiscNextBtn")),
            ("L", "L"),
            ("R", "R"),
            ("C", "C"),
            ("Z", "Z"),
            ("Coin", DreamLoc.T("HudInsertCoinBtn")),
            ("Power", DreamLoc.T("KeyPowerLabel")),
            ("OpenMenu", DreamLoc.T("KeyOpenMenu")),
            ("FastForward", DreamLoc.T("KeyFfLabel")),
            ("HoldFastForward", DreamLoc.T("KeyHoldFastForward")),
            ("ToggleTouchControls", DreamLoc.T("KeyToggleTouch")),
            ("LockScreenView", DreamLoc.T("KeyLockScreenView")),
            ("Rewind", DreamLoc.T("KeyRewindLabel")),
            ("QuickSave", DreamLoc.T("MenuQuickSave")),
            ("QuickLoad", DreamLoc.T("MenuQuickLoad"))
        ];

        foreach (var b in bindings)
        {
            string currentKey = activeMap.TryGetValue(b.Key, out string? k) ? k : "-";
            bool listening = _listeningActionKey == b.Key;

            var row = new Border
            {
                Margin = new Thickness(0, 3, 8, 3),
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(10),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = listening ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            rg.Children.Add(new TextBlock
            {
                Text = b.Label,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.BodyText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap,
                Margin = new Thickness(0, 0, 8, 0)
            });

            var keyCap = Create3DPhysicalKeyBadge(listening ? DreamLoc.T("SetPressKeyWait") : currentKey, listening);
            rg.Children.Add(keyCap);
            Grid.SetColumn(keyCap, 1);

            row.Child = rg;
            row.PointerPressed += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                _listeningActionKey = b.Key;
                Focus();
                ReloadActiveTabPreservingScroll();
            };
            grid.Children.Add(row);
        }
        p.Children.Add(grid);

        var resetKeysBtn = new AuroraVolumetricButton { Height = 32, Width = 240, HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 4) };
        resetKeysBtn.Content = new TextBlock { Text = DreamLoc.T("SetResetKeysDefaultBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        resetKeysBtn.Click += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            if (_inputTargetPlayer == 1)
            {
                s.KeyBindingsP2.Clear();
                foreach (var kv in DreamAppSettings.CreateDefaultKeyBindingsP2()) s.KeyBindingsP2[kv.Key] = kv.Value;
            }
            else
            {
                var defaults = new DreamAppSettings().KeyBindings;
                s.KeyBindings.Clear();
                foreach (var kv in defaults) s.KeyBindings[kv.Key] = kv.Value;
            }
            _listeningActionKey = null;
            CommitSave(showBanner: true);
            ReloadActiveTabPreservingScroll();
        };
        p.Children.Add(resetKeysBtn);

        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecXinput")));
        p.Children.Add(new TextBlock
        {
            Text = $"{DreamLoc.T("SetXinputStatusLabel")} {(gp.IsSupported ? $"{DreamLoc.T("SetXinputActive")} ({gp.ConnectedCount}/4)" : DreamLoc.T("SetXinputUnavail"))}",
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        p.Children.Add(CreateCheck(DreamLoc.T("SetXinputXyTurbo"), s.XInputXYAsTurbo, v => { s.XInputXYAsTurbo = v; StormDreamUiState.Instance.Emulator.ApplySettings(s); }));
        p.Children.Add(CreateSlider(DreamLoc.T("InputDeadzone"), 0, 35, s.GamepadDeadzonePercent, "%", v => { s.GamepadDeadzonePercent = Math.Clamp((int)Math.Round(v), 0, 35); StormDreamUiState.Instance.Emulator.ApplySettings(s); }));
        p.Children.Add(CreateSlider(DreamLoc.T("SetTurboRateLabel"), 5, 30, s.TurboRateHz, "Hz", v => { s.TurboRateHz = (int)Math.Round(v); StormDreamUiState.Instance.Emulator.ApplySettings(s); }));

        string[] xiPresetKeys = ["None", "Start+Back", "Back+LeftShoulder", "Back+RightShoulder", "Back+Y", "Back+A", "Back+X", "Back+B", "LeftThumb", "RightThumb", "LeftTrigger+RightTrigger"];
        (string Key, string Label)[] xiHotkeys =
        [
            ("Pause", DreamLoc.T("KeyOpenMenu")),
            ("Rewind", DreamLoc.T("KeyRewindLabel")),
            ("FastForward", DreamLoc.T("KeyFfLabel")),
            ("QuickSave", DreamLoc.T("MenuQuickSave")),
            ("QuickLoad", DreamLoc.T("MenuQuickLoad")),
        ];
        foreach (var hk in xiHotkeys)
        {
            string curHk = s.XInputHotkeyBindings.TryGetValue(hk.Key, out string? v) ? v : "None";
            int hkIdx = Math.Max(0, Array.IndexOf(xiPresetKeys, curHk));
            p.Children.Add(CreateCombo($"{hk.Label} (Gamepad):", xiPresetKeys, hkIdx, i =>
            {
                s.XInputHotkeyBindings[hk.Key] = xiPresetKeys[Math.Clamp(i, 0, xiPresetKeys.Length - 1)];
            }));
        }

        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetRightStickSection")));
        string[] rsActionKeys = ["None", "Rewind", "FastForward", "QuickSave", "QuickLoad", "TurboA", "TurboB", "A", "B", "DiscNext", "Coin"];
        string[] rsActionLabels =
        [
            DreamLoc.T("RsActNone"),
            DreamLoc.T("KeyRewindLabel"),
            DreamLoc.T("KeyFfLabel"),
            DreamLoc.T("MenuQuickSave"),
            DreamLoc.T("MenuQuickLoad"),
            DreamLoc.T("KeyTurboALabel"),
            DreamLoc.T("KeyTurboBLabel"),
            DreamLoc.T("KeyALabel"),
            DreamLoc.T("KeyBLabel"),
            DreamLoc.T("HudDiscNextBtn"),
            DreamLoc.T("HudInsertCoinBtn")
        ];
        p.Children.Add(CreateCombo(DreamLoc.T("SetRsLeft"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickLeftAction)), i => { s.RightStickLeftAction = rsActionKeys[i]; StormDreamUiState.Instance.Emulator.ApplySettings(s); }));
        p.Children.Add(CreateCombo(DreamLoc.T("SetRsRight"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickRightAction)), i => { s.RightStickRightAction = rsActionKeys[i]; StormDreamUiState.Instance.Emulator.ApplySettings(s); }));
        p.Children.Add(CreateCombo(DreamLoc.T("SetRsUp"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickUpAction)), i => { s.RightStickUpAction = rsActionKeys[i]; StormDreamUiState.Instance.Emulator.ApplySettings(s); }));
        p.Children.Add(CreateCombo(DreamLoc.T("SetRsDown"), rsActionLabels, Math.Max(0, Array.IndexOf(rsActionKeys, s.RightStickDownAction)), i => { s.RightStickDownAction = rsActionKeys[i]; StormDreamUiState.Instance.Emulator.ApplySettings(s); }));
    }

    private static Border Create3DPhysicalKeyBadge(string keyName, bool highlighted)
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        bool isDark = StormThemeBrushes.IsDark;

        Color topColor = highlighted
            ? accent
            : (isDark ? Color.Parse("#334155") : Color.Parse("#F8FAFC"));
        Color bottomColor = highlighted
            ? Color.FromArgb(200, accent.R, accent.G, accent.B)
            : (isDark ? Color.Parse("#1E293B") : Color.Parse("#E2E8F0"));
        IBrush borderBrush = highlighted
            ? new SolidColorBrush(Colors.White)
            : (isDark
                ? new SolidColorBrush(Color.FromArgb(140, 255, 255, 255))
                : new SolidColorBrush(Color.Parse("#94A3B8")));
        IBrush textBrush = (highlighted || isDark)
            ? Brushes.White
            : new SolidColorBrush(Color.Parse("#0F172A"));
        Color shadowColor = isDark
            ? Color.FromArgb(120, 0, 0, 0)
            : Color.FromArgb(45, 15, 23, 42);

        return new Border
        {
            MinWidth = 68,
            Height = 28,
            Padding = new Thickness(10, 2),
            CornerRadius = new CornerRadius(7),
            Background = new LinearGradientBrush
            {
                StartPoint = new RelativePoint(0, 0, RelativeUnit.Relative),
                EndPoint = new RelativePoint(0, 1, RelativeUnit.Relative),
                GradientStops =
                {
                    new GradientStop(topColor, 0.0),
                    new GradientStop(bottomColor, 1.0)
                }
            },
            BorderBrush = borderBrush,
            BorderThickness = new Thickness(1, 1, 1, 3),
            BoxShadow = new BoxShadows(new BoxShadow { OffsetX = 0, OffsetY = 2, Blur = 5, Color = shadowColor }),
            Child = new TextBlock
            {
                Text = keyName,
                FontSize = 11,
                FontWeight = FontWeight.Bold,
                FontFamily = new FontFamily("Consolas, Cascadia Mono, monospace"),
                Foreground = textBrush,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            }
        };
    }

    private void OnKeyCaptureKeyDown(object? sender, KeyEventArgs e)
    {
        if (string.IsNullOrWhiteSpace(_listeningActionKey)) return;
        if (e.Key != Key.Escape)
        {
            var map = _inputTargetPlayer == 1
                ? StormDreamUiState.Instance.Settings.KeyBindingsP2
                : StormDreamUiState.Instance.Settings.KeyBindings;
            map[_listeningActionKey] = e.Key.ToString();
            CommitSave();
        }
        _listeningActionKey = null;
        e.Handled = true;
        LoadTab(_activeTabIndex, preserveScroll: true);
    }

    private void BuildRaTab(StackPanel p)
    {
        var s = StormDreamUiState.Instance.Settings;
        var ra = StormDreamUiState.Instance.RetroAchievements;
        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecRaAccount")));

        var statusBanner = new Border
        {
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(10),
            Background = ra.IsLoggedIn
                ? new SolidColorBrush(Color.FromArgb(40, 16, 185, 129))
                : StormThemeBrushes.RowSurface,
            BorderBrush = ra.IsLoggedIn ? new SolidColorBrush(Color.Parse("#10B981")) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var statusCol = new StackPanel { Spacing = 4 };
        var statusTitle = new TextBlock
        {
            Text = ra.IsLoggedIn ? DreamLoc.Format("RaUiConnectedFmt", ra.Username) : DreamLoc.T("SetRaNotLinked"),
            FontSize = 13.5,
            FontWeight = FontWeight.Bold,
            Foreground = ra.IsLoggedIn ? GetSuccessTextBrush() : StormThemeBrushes.PrimaryText,
            TextWrapping = TextWrapping.Wrap
        };
        var statusSub = new TextBlock
        {
            Text = ra.IsLoggedIn
                ? $"Hardcore: {ra.Points} {DreamLoc.T("UnitPts")}  |  Casual: {ra.SoftcorePoints} {DreamLoc.T("UnitPts")}{(ra.Rank > 0 ? $"  |  {DreamLoc.T("SetRaRankWord")} #{ra.Rank}" : "")}"
                : DreamLoc.T("SetRaLoginDesc"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        };
        statusCol.Children.Add(statusTitle);
        statusCol.Children.Add(statusSub);
        statusBanner.Child = statusCol;
        p.Children.Add(statusBanner);

        p.Children.Add(CreateTextRow(DreamLoc.T("SetRaUserLabel"), s.RetroAchievementsUsername, t => s.RetroAchievementsUsername = t));

        var passGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,210"), Margin = new Thickness(0, 4) };
        passGrid.Children.Add(new TextBlock
        {
            Text = DreamLoc.T("SetRaPassLabel"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var passBox = new TextBox { PlaceholderText = DreamLoc.T("SetRaPassHint"), PasswordChar = '*', Height = 32, MinWidth = 0 };
        passGrid.Children.Add(passBox);
        Grid.SetColumn(passBox, 1);
        p.Children.Add(passGrid);

        var statusTxt = new TextBlock { Text = ra.LastStatusMessage, FontSize = 11.5, Foreground = StormThemeBrushes.AccentSecondary, TextWrapping = TextWrapping.Wrap };

        var btnRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10, Margin = new Thickness(0, 4) };

        var loginBtn = new AuroraVolumetricButton { IsHero = true, Height = 34, Padding = new Thickness(16, 0) };
        loginBtn.Content = new TextBlock { Text = DreamLoc.T("SetRaBtnSignIn"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = Brushes.White, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        loginBtn.Click += async (_, _) =>
        {
            statusTxt.Text = DreamLoc.T("SetRaAuthorizing");
            var res = await ra.LoginAsync(s.RetroAchievementsUsername, passBox.Text ?? string.Empty);
            await Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (res.Success)
                {
                    s.RetroAchievementsUsername = ra.Username;
                    s.RetroAchievementsToken = ra.Token;
                    s.RetroAchievementsPoints = ra.Points;
                    s.RetroAchievementsSoftcorePoints = ra.SoftcorePoints;
                    s.RetroAchievementsRank = ra.Rank;
                    StormDreamUiState.Instance.Library.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, s.RetroAchievementsUsername, s.RetroAchievementsToken);
                    CommitSave(true);
                    LoadTab(_activeTabIndex);
                }
                else
                {
                    statusTxt.Text = res.Message;
                }
            });
        };
        btnRow.Children.Add(loginBtn);

        if (ra.IsLoggedIn)
        {
            var logoutBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(14, 0) };
            logoutBtn.Content = new TextBlock { Text = DreamLoc.T("SetRaBtnSignOut"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = GetDangerTextBrush(), HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
            logoutBtn.Click += (_, _) =>
            {
                ra.Logout();
                s.RetroAchievementsUsername = string.Empty;
                s.RetroAchievementsToken = string.Empty;
                s.RetroAchievementsPoints = 0;
                s.RetroAchievementsSoftcorePoints = 0;
                s.RetroAchievementsRank = 0;
                StormDreamUiState.Instance.Library.ConfigureCoverSources(s.ShowLibretroCovers, s.ShowRaCovers, string.Empty, string.Empty);
                CommitSave(true);
                LoadTab(_activeTabIndex);
            };
            btnRow.Children.Add(logoutBtn);
        }

        p.Children.Add(btnRow);

        p.Children.Add(statusTxt);

        var hcCheck = new AuroraNeonCheckBox
        {
            Label = DreamLoc.T("SetRaHardcoreLong"),
            IsChecked = s.RetroAchievementsHardcoreMode,
            Margin = new Thickness(0, 2)
        };
        hcCheck.IsCheckedChanged += (_, v) =>
        {
            if (StormDreamUiState.Instance.IsEmulationActive && v && !StormDreamUiState.Instance.Emulator.IsHardcoreMode)
            {
                _pendingHardcoreConfirm = true;
                LoadTab(_activeTabIndex);
                return;
            }
            _pendingHardcoreConfirm = false;
            StormDreamUiState.Instance.SetHardcoreModeFromUi(v);
            LoadTab(_activeTabIndex);
        };
        p.Children.Add(hcCheck);

        if (_pendingHardcoreConfirm && StormDreamUiState.Instance.IsEmulationActive)
        {
            var confirmCard = new Border
            {
                Padding = new Thickness(12, 9),
                CornerRadius = new CornerRadius(10),
                Background = new SolidColorBrush(Color.FromArgb(45, 245, 158, 11)),
                BorderBrush = new SolidColorBrush(Color.Parse("#F59E0B")),
                BorderThickness = new Thickness(1)
            };
            var cCol = new StackPanel { Spacing = 8 };
            cCol.Children.Add(new TextBlock
            {
                Text = DreamLoc.T("SetRaConfirmTitleMsg"),
                FontSize = 11.5,
                FontWeight = FontWeight.SemiBold,
                Foreground = StormThemeBrushes.PrimaryText,
                TextWrapping = TextWrapping.Wrap
            });
            var cBtns = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8 };
            var okBtn = new AuroraVolumetricButton { IsHero = true, Height = 30, Padding = new Thickness(12, 0) };
            okBtn.Content = new TextBlock { Text = DreamLoc.T("SetBtnConfirmRestart"), FontSize = 11, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
            okBtn.Click += (_, _) =>
            {
                _pendingHardcoreConfirm = false;
                StormDreamUiState.Instance.SetHardcoreModeFromUi(true);
                LoadTab(_activeTabIndex);
            };
            var cancelBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0) };
            cancelBtn.Content = new TextBlock { Text = DreamLoc.T("ActionCancel"), FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
            cancelBtn.Click += (_, _) =>
            {
                _pendingHardcoreConfirm = false;
                LoadTab(_activeTabIndex);
            };
            cBtns.Children.Add(okBtn);
            cBtns.Children.Add(cancelBtn);
            cCol.Children.Add(cBtns);
            confirmCard.Child = cCol;
            p.Children.Add(confirmCard);
        }

        bool isHardcore = s.RetroAchievementsHardcoreMode;
        var rpCheck = CreateCheck(DreamLoc.T("SetRaRichPres"), isHardcore || s.RetroAchievementsRichPresence, v => s.RetroAchievementsRichPresence = v);
        rpCheck.IsEnabled = !isHardcore;
        rpCheck.Opacity = isHardcore ? 0.55 : 1.0;
        p.Children.Add(rpCheck);
        p.Children.Add(CreateCheck(DreamLoc.T("SetRaEnableChk"), s.RetroAchievementsEnabled, v => s.RetroAchievementsEnabled = v));
        p.Children.Add(CreateCheck(DreamLoc.T("SetRaEncoreChk"), s.RetroAchievementsEncoreMode, v => s.RetroAchievementsEncoreMode = v));
        var unoffCheck = CreateCheck(DreamLoc.T("SetRaUnofficialChk"), !isHardcore && s.RetroAchievementsUnofficial, v => s.RetroAchievementsUnofficial = v);
        unoffCheck.IsEnabled = !isHardcore;
        unoffCheck.Opacity = isHardcore ? 0.55 : 1.0;
        p.Children.Add(unoffCheck);
        p.Children.Add(CreateCheck(DreamLoc.T("SetRaNotifPopupsChk"), s.RetroAchievementsNotifications, v => s.RetroAchievementsNotifications = v));
        var lbCheck = CreateCheck(DreamLoc.T("SetRaLbEvalChk"), isHardcore || s.RetroAchievementsLeaderboards, v => s.RetroAchievementsLeaderboards = v);
        lbCheck.IsEnabled = !isHardcore;
        lbCheck.Opacity = isHardcore ? 0.55 : 1.0;
        p.Children.Add(lbCheck);
        p.Children.Add(CreateCheck(DreamLoc.T("SetRaLbPopupsChk"), s.RetroAchievementsShowLeaderboardPopups, v => s.RetroAchievementsShowLeaderboardPopups = v));
        p.Children.Add(CreateCheck(DreamLoc.T("SetRaChallengeIndChk"), s.RetroAchievementsProgressIndicators, v => { s.RetroAchievementsProgressIndicators = v; s.RetroAchievementsChallengeIndicators = v; }));

        var testBtn = new AuroraVolumetricButton { Height = 34, Padding = new Thickness(16, 0), HorizontalAlignment = HorizontalAlignment.Left, Margin = new Thickness(0, 6, 0, 0) };
        testBtn.Content = new TextBlock { Text = DreamLoc.T("RaTestConn"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        testBtn.Click += async (_, _) =>
        {
            statusTxt.Text = DreamLoc.T("RaUiTestingServer");
            var (ok, _, details) = await ra.TestConnectionAsync();
            await Dispatcher.UIThread.InvokeAsync(() => statusTxt.Text = (ok ? "[OK] " : "[FAIL] ") + details);
        };
        p.Children.Add(testBtn);
    }

    private void BuildThemesTab(StackPanel p)
    {
        var s = StormDreamUiState.Instance.Settings;
        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecThemes9")));

        (string Id, string Title, string Sub)[] themes =
        [
            ("MIDNIGHT", "STORM MIDNIGHT", DreamLoc.T("ThemeSubMidnight")),
            ("NIGHT", "STORM NIGHT", DreamLoc.T("ThemeSubNight")),
            ("DARK", "STORM DARK", DreamLoc.T("ThemeSubDark")),
            ("DAY", "STORM DAY", DreamLoc.T("ThemeSubDay")),
            ("FANTASY", "STORM FANTASY", DreamLoc.T("ThemeSubFantasy")),
            ("CYBERPUNK", "STORM CYBERPUNK", DreamLoc.T("ThemeSubCyberpunk")),
            ("WARHAMMER 40K", "STORM WARHAMMER 40K", DreamLoc.T("ThemeSubWh40k")),
            ("ELEMENTAL", "STORM ELEMENTAL", DreamLoc.T("ThemeSubElemental")),
            ("STORM", "STORM AURORA", DreamLoc.T("ThemeSubStorm"))
        ];

        var themesGrid = new UniformGrid { Columns = 3 };
        foreach (var t in themes)
        {
            bool sel = string.Equals(AuroraThemeManager.Instance.CurrentTheme.Id, t.Id, StringComparison.OrdinalIgnoreCase);
            var btn = new Button
            {
                Margin = new Thickness(4),
                Padding = new Thickness(8, 6),
                Background = sel ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = sel ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(8),
                Cursor = new Cursor(StandardCursorType.Hand),
                HorizontalContentAlignment = HorizontalAlignment.Center
            };
            var st = new StackPanel { Spacing = 2, HorizontalAlignment = HorizontalAlignment.Center };
            st.Children.Add(new TextBlock { Text = t.Title, FontSize = 11, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, TextTrimming = TextTrimming.CharacterEllipsis });
            st.Children.Add(new TextBlock { Text = t.Sub, FontSize = 9.5, Foreground = StormThemeBrushes.SecondaryText, HorizontalAlignment = HorizontalAlignment.Center, TextTrimming = TextTrimming.CharacterEllipsis });
            btn.Content = st;
            btn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                s.Theme = t.Id;
                CommitSave();
                AuroraThemeManager.Instance.ApplyTheme(t.Id);
            };
            themesGrid.Children.Add(btn);
        }
        p.Children.Add(themesGrid);

        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecAccents13")));
        var accentsWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        foreach (var kind in Enum.GetValues<AuroraAccentKind>())
        {
            var (swatchColor, _) = AuroraThemeManager.ResolveAccentColors(AuroraThemeManager.Instance.CurrentTheme, kind);
            bool activeAccent = AuroraThemeManager.Instance.CurrentAccentOverride == kind;
            var swatchBtn = new Button
            {
                Margin = new Thickness(0, 0, 6, 6),
                Padding = new Thickness(8, 5),
                CornerRadius = new CornerRadius(8),
                Background = activeAccent ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = activeAccent ? new SolidColorBrush(swatchColor) : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand)
            };
            var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
            row.Children.Add(new Border { Width = 12, Height = 12, CornerRadius = new CornerRadius(6), Background = new SolidColorBrush(swatchColor) });
            row.Children.Add(new TextBlock { Text = kind == AuroraAccentKind.DefaultThemeAccent ? DreamLoc.T("SetAccentByTheme") : kind.ToString(), FontSize = 10.5, Foreground = StormThemeBrushes.PrimaryText });
            swatchBtn.Content = row;
            swatchBtn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                s.AccentName = kind.ToString();
                CommitSave();
                AuroraThemeManager.Instance.ApplyTheme(AuroraThemeManager.Instance.CurrentTheme.Id, kind);
            };
            accentsWrap.Children.Add(swatchBtn);
        }
        p.Children.Add(accentsWrap);

        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecFonts10")));
        var fontsGrid = new UniformGrid { Columns = 2 };
        foreach (var preset in Enum.GetValues<AuroraTypographyPreset>())
        {
            bool activeFont = AuroraThemeManager.Instance.CurrentTypography == preset;
            var fBtn = new Button
            {
                Margin = new Thickness(3),
                Padding = new Thickness(8, 5),
                CornerRadius = new CornerRadius(6),
                Background = activeFont ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = activeFont ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                Cursor = new Cursor(StandardCursorType.Hand),
                HorizontalContentAlignment = HorizontalAlignment.Center,
                Content = new TextBlock { Text = preset.ToString(), FontSize = 11, FontFamily = AuroraThemeManager.ResolveFontFamily(preset), Foreground = StormThemeBrushes.PrimaryText }
            };
            fBtn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                s.TypographyName = preset.ToString();
                CommitSave();
                AuroraThemeManager.Instance.ApplyTheme(AuroraThemeManager.Instance.CurrentTheme.Id, null, preset);
            };
            fontsGrid.Children.Add(fBtn);
        }
        p.Children.Add(fontsGrid);

        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecLangUpdater")));
        var langGrid = new UniformGrid { Columns = 4 };
        foreach (var l in DreamLoc.SupportedLanguages)
        {
            bool activeLang = string.Equals(DreamLoc.CurrentLanguage, l.Code, StringComparison.OrdinalIgnoreCase);
            var lBtn = new Button
            {
                Margin = new Thickness(3),
                Padding = new Thickness(6, 5),
                Background = activeLang ? StormThemeBrushes.HoverSurface : StormThemeBrushes.CardSurface,
                BorderBrush = activeLang ? StormThemeBrushes.Accent : StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                CornerRadius = new CornerRadius(6),
                Cursor = new Cursor(StandardCursorType.Hand),
                HorizontalContentAlignment = HorizontalAlignment.Center
            };
            lBtn.Content = new TextBlock
            {
                Text = l.NativeName,
                FontSize = 11,
                FontWeight = activeLang ? FontWeight.Bold : FontWeight.Medium,
                HorizontalAlignment = HorizontalAlignment.Center,
                Foreground = StormThemeBrushes.PrimaryText
            };
            lBtn.Click += (_, _) =>
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                DreamLoc.CurrentLanguage = l.Code;
                s.Language = l.Code;
                CommitSave();
                LoadTab(_activeTabIndex);
            };
            langGrid.Children.Add(lBtn);
        }
        p.Children.Add(langGrid);
        p.Children.Add(CreateSectionTitle(DreamLoc.T("TvCalSectionTitle")));
        string[] tvCardLabels =
        [
            DreamLoc.T("CommonOffState"),
            DreamLoc.T("TvCalWhiteSnow"),
            "UEIT-0167",
            "TIT-0249",
            "SMPTE",
            "Philips PM5544",
            "EBU",
            "Telefunken FuBK",
            "RCA Indian Head",
        ];
        string[] tvCardIds = ["off", "white_snow", "ueit", "tit_0249", "smpte", "pm5544", "ebu", "fubk", "indian_head"];
        int tvIdx = Math.Max(0, Array.IndexOf(tvCardIds, (s.TvCalibrationMode ?? "off").Trim().ToLowerInvariant()));
        p.Children.Add(CreateCombo(
            DreamLoc.T("TvCalPatternLabel"),
            tvCardLabels,
            tvIdx,
            idx =>
            {
                s.TvCalibrationMode = tvCardIds[Math.Clamp(idx, 0, tvCardIds.Length - 1)];
                if (s.TvCalibrationMode == "off") s.TvCalibrationAsBackground = false;
                StormDreamUiState.Instance.SaveSettings();
                StormDreamUiState.Instance.NotifyTvCalibrationChanged();
            }));
        p.Children.Add(CreateCheck(
            DreamLoc.T("TvCalUseAsBackground"),
            s.TvCalibrationAsBackground,
            v =>
            {
                if (v && string.Equals(s.TvCalibrationMode, "off", StringComparison.OrdinalIgnoreCase))
                {
                    s.TvCalibrationMode = "white_snow";
                }
                s.TvCalibrationAsBackground = v;
                StormDreamUiState.Instance.SaveSettings();
                StormDreamUiState.Instance.NotifyTvCalibrationChanged();
            }));
        var tvPreviewBtn = new AuroraVolumetricButton { Height = 36, Padding = new Thickness(16, 0), HorizontalAlignment = HorizontalAlignment.Left };
        tvPreviewBtn.Content = new TextBlock
        {
            Text = DreamLoc.T("TvCalOpenFullscreen"),
            FontSize = 11.5,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center,
        };
        tvPreviewBtn.Click += (_, _) => StormDreamUiState.Instance.RequestTvCalibrationPreview();
        p.Children.Add(tvPreviewBtn);


        var updateCard = new Border
        {
            Padding = new Thickness(14, 12),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var uStack = new StackPanel { Spacing = 8 };
        uStack.Children.Add(new TextBlock
        {
            Text = DreamLoc.Format("SetUpdateMirrorStatusFmt", DreamLoc.AppVersion),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            TextWrapping = TextWrapping.Wrap
        });
        uStack.Children.Add(CreateCheck(DreamLoc.T("SetAutoCheckUpdatesChk"), s.AutoCheckUpdates, v => s.AutoCheckUpdates = v));
        uStack.Children.Add(CreateCombo(
            DreamLoc.T("DefaultUpdateSourceSetting"),
            [DreamLoc.T("UpdateSourceAsk"), "STORM GAMES WORLD", "GitHub"],
            Math.Clamp(s.DefaultUpdateSourceSetting, 0, 2),
            idx => s.DefaultUpdateSourceSetting = Math.Clamp(idx, 0, 2)));
        uStack.Children.Add(CreateCheck(DreamLoc.T("AutoCheckGameUpdatesSetting"), s.AutoCheckGameUpdates, v =>
        {
            s.AutoCheckGameUpdates = v;
            if (v) _ = StormDreamUiState.Instance.RefreshCatalogAndUpdatesAsync(forceRefresh: false);
        }));
        uStack.Children.Add(CreateCheck(DreamLoc.T("SetCloseToTrayChk"), s.MinimizeToTrayOnClose, v => s.MinimizeToTrayOnClose = v));
        uStack.Children.Add(CreateCheck(DreamLoc.T("SetShowTranslateBtnChk"), s.ShowTranslateButton, v => { s.ShowTranslateButton = v; StormDreamUiState.Instance.NotifySkinOrOverlayChanged(); }));

        var updBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(16, 0), HorizontalAlignment = HorizontalAlignment.Left };
        var updStack = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        updStack.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.UpdateRocket, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        updStack.Children.Add(new TextBlock { Text = DreamLoc.T("SetBtnCheckUpdatesNow"), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center });
        updBtn.Content = updStack;
        updBtn.Click += (_, _) => StormDreamUiState.Instance.RequestUpdateCheck(true);
        uStack.Children.Add(updBtn);
        updateCard.Child = uStack;
        p.Children.Add(updateCard);

        p.Children.Add(CreateSectionTitle(DreamLoc.T("SetSecAboutOpenSource")));
        var aboutCard = new Border
        {
            Padding = new Thickness(14, 10),
            CornerRadius = new CornerRadius(10),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(1)
        };
        var aboutCol = new StackPanel { Spacing = 8 };
        aboutCol.Children.Add(new TextBlock
        {
            Text = DreamLoc.Format("SetAboutMplDescFmt", DreamLoc.AppVersion),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            TextWrapping = TextWrapping.Wrap
        });
        var (aboutVkVer, aboutGlVer) = SkiaLcdViewportControl.ProbeGraphicsApiVersions();
        aboutCol.Children.Add(new TextBlock
        {
            Text = $"{SkiaLcdViewportControl.ActiveRendererInfo} | {string.Format(DreamLoc.T("RendererApiInfoFormat"), aboutVkVer, aboutGlVer)}",
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap
        });
        var copyDiagBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0), HorizontalAlignment = HorizontalAlignment.Left };
        var copyDiagLbl = new TextBlock
        {
            Text = DreamLoc.T("AboutDiagnosticsCopyBtn"),
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center
        };
        copyDiagBtn.Content = copyDiagLbl;
        copyDiagBtn.Click += async (_, _) =>
        {
            string diag = string.Join("\n",
                $"App: STORM DREAM {DreamLoc.AppVersion}",
                $"OS: {Environment.OSVersion}",
                $"CPU Cores: {Environment.ProcessorCount} (64-bit: {Environment.Is64BitOperatingSystem})",
                $"Active Backend: {SkiaLcdViewportControl.ActiveRendererInfo}",
                $"Preferred Renderer: {(s.GraphicsBackend == 1 ? "Vulkan" : "OpenGL")}",
                $"Vulkan: {aboutVkVer} (min 1.1)",
                $"OpenGL: {aboutGlVer} (min 3.0)");
            var clip = TopLevel.GetTopLevel(this)?.Clipboard;
            if (clip != null)
            {
                await clip.SetTextAsync(diag);
                StormDreamUiState.Instance.NotifyStatus(DreamLoc.T("AboutDiagnosticsCopied"));
            }
        };
        aboutCol.Children.Add(copyDiagBtn);
        var linksWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        linksWrap.Children.Add(CreateExternalLinkBtn($"{DreamLoc.T("PrivacyPolicyLink")} (PRIVACY_POLICY.md)", "https://github.com/ReiKatari/STORM_DREAM/blob/main/PRIVACY_POLICY.md"));
        linksWrap.Children.Add(CreateExternalLinkBtn($"{DreamLoc.T("ThirdPartyLicensesLink")} (THIRD_PARTY_LICENSES.md)", "https://github.com/ReiKatari/STORM_DREAM/blob/main/THIRD_PARTY_LICENSES.md"));
        linksWrap.Children.Add(CreateExternalLinkBtn(DreamLoc.T("SetGithubSourceBtn"), "https://github.com/ReiKatari/STORM_DREAM"));
        linksWrap.Children.Add(CreateExternalLinkBtn("STORM GAMES WORLD", "https://stormgamesworld.ru/programs?repo=STORM_DREAM"));
        aboutCol.Children.Add(linksWrap);
        aboutCard.Child = aboutCol;
        p.Children.Add(aboutCard);
    }

    private static AuroraVolumetricButton CreateExternalLinkBtn(string label, string url)
    {
        var btn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0), Margin = new Thickness(0, 0, 8, 6) };
        btn.Content = new TextBlock
        {
            Text = label,
            FontSize = 11,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center
        };
        btn.Click += (_, _) =>
        {
            try
            {
                Process.Start(new ProcessStartInfo(url) { UseShellExecute = true });
            }
            catch { }
        };
        return btn;
    }

    private static TextBlock CreateSectionTitle(string title) => new()
    {
        Text = title.ToUpperInvariant(),
        FontSize = 11,
        FontWeight = FontWeight.Bold,
        Foreground = StormThemeBrushes.Accent,
        Margin = new Thickness(0, 6, 0, 2),
        TextWrapping = TextWrapping.Wrap
    };

    private Control CreateCheck(string label, bool initial, Action<bool> onChange, string? tooltip = null)
    {
        var cb = new AuroraNeonCheckBox { Label = label, IsChecked = initial, Margin = new Thickness(0, 2) };
        cb.IsCheckedChanged += (_, chk) =>
        {
            onChange(chk);
            CommitSave();
        };
        return StormTooltipHelper.Apply(cb, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
    }

    private static string FormatSliderLabel(string label, double value, string unit) =>
        unit == "%" ? $"{label} {value:0.##}%" : (string.IsNullOrEmpty(unit) ? $"{label} {value:0.##}" : $"{label} {value:0.##} {unit}");

    private Grid CreateSlider(string label, double min, double max, double initial, string unit, Action<double> onChange, Func<double, double>? quantize = null, string? tooltip = null)
    {
        double initVal = quantize != null ? quantize(initial) : initial;
        var g = new Grid { Margin = new Thickness(0, 4), RowDefinitions = new RowDefinitions("Auto,Auto") };
        var lbl = new TextBlock { Text = FormatSliderLabel(label, initVal, unit), FontSize = 11, Foreground = StormThemeBrushes.BodyText, TextWrapping = TextWrapping.Wrap };
        g.Children.Add(lbl);
        var slider = new AuroraVolumetricSlider { Minimum = min, Maximum = max, Value = Math.Clamp(initVal, min, max), Height = 24 };
        slider.ValueChanged += (_, val) =>
        {
            double qv = quantize != null ? quantize(val) : val;
            lbl.Text = FormatSliderLabel(label, qv, unit);
            onChange(qv);
            ScheduleDebouncedSave();
        };
        StormTooltipHelper.Apply(slider, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
        g.Children.Add(slider);
        Grid.SetRow(slider, 1);
        return StormTooltipHelper.Apply(g, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip);
    }

    private Grid CreateComboWithDesc(string label, string[] options, string[] descriptions, int selectedIndex, Action<int> onSelect, bool reloadAfter = false)
    {
        int clamped = Math.Clamp(selectedIndex, 0, Math.Max(0, options.Length - 1));
        var g = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,Auto"),
            RowDefinitions = new RowDefinitions("Auto,Auto"),
            Margin = new Thickness(0, 4)
        };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var descText = new TextBlock
        {
            Text = clamped < descriptions.Length ? descriptions[clamped] : string.Empty,
            FontSize = 10.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 2, 12, 2)
        };
        g.Children.Add(descText);
        Grid.SetRow(descText, 1);
        Grid.SetColumnSpan(descText, 2);

        var combo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 200,
            MaxWidth = 260,
            Width = 240,
            ItemsSource = options,
            SelectedIndex = clamped
        };
        string initTip = clamped < descriptions.Length && !string.IsNullOrWhiteSpace(descriptions[clamped]) ? descriptions[clamped] : label;
        StormTooltipHelper.Apply(combo, initTip, revealOnFocus: true);
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0)
            {
                int idx = combo.SelectedIndex;
                string nextDesc = idx < descriptions.Length ? descriptions[idx] : string.Empty;
                descText.Text = nextDesc;
                StormTooltipHelper.Apply(combo, !string.IsNullOrWhiteSpace(nextDesc) ? nextDesc : label);
                onSelect(idx);
                CommitSave();
                if (reloadAfter)
                {
                    Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
                }
            }
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return g;
    }

    private Grid CreateCombo(string label, string[] options, int selectedIndex, Action<int> onSelect, bool reloadAfter = false, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 4) };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var combo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 200,
            MaxWidth = 260,
            Width = 240,
            ItemsSource = options,
            SelectedIndex = Math.Clamp(selectedIndex, 0, Math.Max(0, options.Length - 1))
        };
        StormTooltipHelper.Apply(combo, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0)
            {
                onSelect(combo.SelectedIndex);
                CommitSave();
                if (reloadAfter)
                {
                    Dispatcher.UIThread.Post(ReloadActiveTabPreservingScroll);
                }
            }
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return StormTooltipHelper.Apply(g, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip);
    }

    private Grid CreateTextRow(string label, string initial, Action<string> onChange, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), Margin = new Thickness(0, 4) };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var tb = new TextBox { Text = initial, HorizontalAlignment = HorizontalAlignment.Right, MinWidth = 200, MaxWidth = 260, Width = 240, Height = 30 };
        StormTooltipHelper.Apply(tb, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
        tb.TextChanged += (_, _) =>
        {
            onChange(tb.Text ?? string.Empty);
            ScheduleDebouncedSave();
        };
        g.Children.Add(tb);
        Grid.SetColumn(tb, 1);
        return g;
    }

    private Grid CreatePathRow(string label, string initial, string[] patterns, Action<string> onTextChange, Action<string> onPicked, string? tooltip = null)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,210,Auto"), Margin = new Thickness(0, 4) };
        g.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 11.5,
            Foreground = StormThemeBrushes.BodyText,
            VerticalAlignment = VerticalAlignment.Center,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 12, 0)
        });
        var tb = new TextBox { Text = initial, Height = 30, MinWidth = 0 };
        StormTooltipHelper.Apply(tb, string.IsNullOrWhiteSpace(tooltip) ? label : tooltip, revealOnFocus: true);
        tb.TextChanged += (_, _) => onTextChange(tb.Text ?? string.Empty);
        g.Children.Add(tb);
        Grid.SetColumn(tb, 1);
        var btn = new Button
        {
            Content = "...",
            Foreground = StormThemeBrushes.PrimaryText,
            Width = 34,
            Height = 30,
            Margin = new Thickness(6, 0, 0, 0),
            Cursor = new Cursor(StandardCursorType.Hand),
            HorizontalContentAlignment = HorizontalAlignment.Center,
            VerticalContentAlignment = VerticalAlignment.Center
        };
        StormTooltipHelper.Apply(btn, label, revealOnFocus: true);
        btn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
            {
                Title = label,
                AllowMultiple = false,
                FileTypeFilter = [new FilePickerFileType(label) { Patterns = patterns }, FilePickerFileTypes.All]
            });
            string? path = files.Count > 0 ? files[0].TryGetLocalPath() : null;
            if (!string.IsNullOrWhiteSpace(path))
            {
                tb.Text = path;
                onPicked(path);
            }
        };
        g.Children.Add(btn);
        Grid.SetColumn(btn, 2);
        return g;
    }
}
