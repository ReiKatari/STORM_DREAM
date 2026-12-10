// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormDream.Core.Configuration;
using StormDream.Core.Localization;
using StormDream.Core.Native;
using StormDream.UI.Common;
using StormDream.UI.Views.Emulation;

namespace StormDream.UI.Views.Skins;

/// <summary>
/// Dedicated per-system [GB] / [GBC] / [GBA] 3D Skin and Overlay customization studio
/// with live SkiaSharp mini-renders for every chassis skin and button/bezel overlay profile.
/// </summary>
public class GbcaSkinAndOverlayViews : Grid
{
    private readonly WrapPanel _tabsRow;
    private readonly StackPanel _bodyStack;
    private readonly TextBlock _titleText;
    private readonly TextBlock _subtitleText;
    private Image? _overlayLivePreview;
    private Grid? _ovGrid;
    private Border? _previewFrame;
    private int _selectedSystemTab; // 0 = NES, 1 = Famicom, 2 = FDS, 3 = Dendy, 4 = Vs. System, 5 = PlayChoice-10, 6 = NESmaker

    public GbcaSkinAndOverlayViews()
    {
        Margin = new Thickness(16, 8, 16, 12);
        RowDefinitions = new RowDefinitions("Auto,*");

        var headerCard = new AuroraGlassCard { Padding = new Thickness(16, 12), Margin = new Thickness(0, 0, 0, 10), SpotlightEnabled = true };
        var hGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 12, RowSpacing = 8 };
        var titleCol = new StackPanel { Spacing = 3 };
        _titleText = new TextBlock { Text = GbcaLoc.T("StudioTitle"), FontSize = 14.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.Accent, TextWrapping = TextWrapping.Wrap };
        _subtitleText = new TextBlock { Text = GbcaLoc.T("StudioSubtitle"), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap };
        titleCol.Children.Add(_titleText);
        titleCol.Children.Add(_subtitleText);
        hGrid.Children.Add(titleCol);

        _tabsRow = new WrapPanel { Orientation = Orientation.Horizontal, VerticalAlignment = VerticalAlignment.Center };
        AddSystemTab(0, "Sega Dreamcast", Color.Parse("#EA580C"));
        AddSystemTab(1, "Sega VMU", Color.Parse("#10B981"));
        AddSystemTab(2, "Sega Naomi", Color.Parse("#2563EB"));
        AddSystemTab(3, "Sega Naomi 2", Color.Parse("#7C3AED"));
        AddSystemTab(4, "Sammy Atomiswave", Color.Parse("#0284C7"));
        AddSystemTab(5, "Sega Hikaru", Color.Parse("#D97706"));
        AddSystemTab(6, "Sega System SP", Color.Parse("#059669"));
        hGrid.Children.Add(_tabsRow);
        Grid.SetColumn(_tabsRow, 1);

        headerCard.Content = hGrid;
        Children.Add(headerCard);

        var scroll = new ScrollViewer
        {
            Padding = new Thickness(0, 0, 14, 0),
            HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled
        };
        _bodyStack = new StackPanel { Spacing = 14 };
        scroll.Content = _bodyStack;
        Children.Add(scroll);
        Grid.SetRow(scroll, 1);

        PropertyChanged += (_, ch) =>
        {
            if (ch.Property == BoundsProperty && Bounds.Width > 0)
            {
                bool narrowHeader = Bounds.Width < 700;
                if (narrowHeader)
                {
                    hGrid.ColumnDefinitions = new ColumnDefinitions("*");
                    hGrid.RowDefinitions = new RowDefinitions("Auto,Auto");
                    Grid.SetColumn(_tabsRow, 0);
                    Grid.SetRow(_tabsRow, 1);
                }
                else
                {
                    hGrid.ColumnDefinitions = new ColumnDefinitions("*,Auto");
                    hGrid.RowDefinitions = new RowDefinitions("Auto");
                    Grid.SetColumn(_tabsRow, 1);
                    Grid.SetRow(_tabsRow, 0);
                }
                ApplyOvGridLayout();
            }
        };

        GbcaLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(() =>
        {
            _titleText.Text = GbcaLoc.T("StudioTitle");
            _subtitleText.Text = GbcaLoc.T("StudioSubtitle");
            RefreshBody();
        });
        StormThemeBrushes.BindTheme(this, RefreshBody);
        RefreshBody();
    }

    private void ApplyOvGridLayout()
    {
        if (_ovGrid == null || _previewFrame == null) return;
        bool stackVert = Bounds.Width > 0 && Bounds.Width < 860;
        if (stackVert)
        {
            _ovGrid.ColumnDefinitions = new ColumnDefinitions("*");
            _ovGrid.RowDefinitions = new RowDefinitions("Auto,Auto");
            Grid.SetColumn(_previewFrame, 0);
            Grid.SetRow(_previewFrame, 1);
        }
        else
        {
            _ovGrid.ColumnDefinitions = new ColumnDefinitions("*,300");
            _ovGrid.RowDefinitions = new RowDefinitions("Auto");
            Grid.SetColumn(_previewFrame, 1);
            Grid.SetRow(_previewFrame, 0);
        }
    }

    private void AddSystemTab(int idx, string code, Color color)
    {
        var b = new Border
        {
            Height = 36,
            Margin = new Thickness(0, 0, 6, 6),
            Padding = new Thickness(14, 4),
            CornerRadius = new CornerRadius(10),
            BorderThickness = new Thickness(1.5),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = new TextBlock { Text = code, FontSize = 12, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center, HorizontalAlignment = HorizontalAlignment.Center }
        };
        b.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            _selectedSystemTab = idx;
            RefreshBody();
        };
        _tabsRow.Children.Add(b);
    }

    public void RefreshBody()
    {
        _titleText.Foreground = StormThemeBrushes.Accent;
        _subtitleText.Foreground = StormThemeBrushes.SecondaryText;
        Color[] tabColors =
        [
            Color.Parse("#EA580C"),
            Color.Parse("#10B981"),
            Color.Parse("#2563EB"),
            Color.Parse("#7C3AED"),
            Color.Parse("#0284C7"),
            Color.Parse("#D97706"),
            Color.Parse("#059669"),
        ];
        for (int i = 0; i < _tabsRow.Children.Count; i++)
        {
            if (_tabsRow.Children[i] is Border b)
            {
                bool sel = i == _selectedSystemTab;
                Color c = tabColors[i];
                b.Background = sel ? new SolidColorBrush(Color.FromArgb(200, c.R, c.G, c.B)) : StormThemeBrushes.RowSurface;
                b.BorderBrush = new SolidColorBrush(sel ? c : Color.FromArgb(80, c.R, c.G, c.B));
                if (b.Child is TextBlock tb) tb.Foreground = sel ? Brushes.White : StormThemeBrushes.BodyText;
            }
        }

        _bodyStack.Children.Clear();
        var s = StormDreamUiState.Instance.Settings;
        StormPlatform plat = _selectedSystemTab switch
        {
            0 => StormPlatform.Dreamcast,
            1 => StormPlatform.Vmu,
            2 => StormPlatform.Naomi,
            3 => StormPlatform.Naomi2,
            4 => StormPlatform.Atomiswave,
            5 => StormPlatform.Hikaru,
            _ => StormPlatform.SystemSp,
        };

        // 1. 3D Console Skins Catalog with Live SkiaSharp Mini-Renders
        var skinCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        var skinStack = new StackPanel { Spacing = 10 };
        skinStack.Children.Add(new TextBlock
        {
            Text = GbcaLoc.Format("StudioPickSkinFmt", plat),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        var enable3dCheck = new AuroraNeonCheckBox { Label = GbcaLoc.T("SetSkinEnable3d"), IsChecked = s.ConsoleSkinEnabled };
        enable3dCheck.IsCheckedChanged += (_, v) =>
        {
            s.ConsoleSkinEnabled = v;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            RefreshBody();
        };
        skinStack.Children.Add(enable3dCheck);

        var skinsWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        if (_selectedSystemTab == 0)
        {
            foreach (var skin in Enum.GetValues<DreamcastConsoleSkin>())
            {
                var pal = GbcaConsoleSkinRenderer.GetDreamcastPalette(skin);
                bool active = skin == DreamcastConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.DreamcastConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.DreamcastConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != DreamcastConsoleSkin.None;
                    StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        else if (_selectedSystemTab == 1)
        {
            foreach (var skin in Enum.GetValues<VmuConsoleSkin>())
            {
                var pal = GbcaConsoleSkinRenderer.GetVmuPalette(skin);
                bool active = skin == VmuConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.VmuConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.VmuConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != VmuConsoleSkin.None;
                    StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        else if (_selectedSystemTab == 2)
        {
            foreach (var skin in Enum.GetValues<NaomiConsoleSkin>())
            {
                var pal = GbcaConsoleSkinRenderer.GetNaomiPalette(skin);
                bool active = skin == NaomiConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.NaomiConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.NaomiConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != NaomiConsoleSkin.None;
                    StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        else if (_selectedSystemTab == 3)
        {
            foreach (var skin in Enum.GetValues<Naomi2ConsoleSkin>())
            {
                var pal = GbcaConsoleSkinRenderer.GetNaomi2Palette(skin);
                bool active = skin == Naomi2ConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.Naomi2ConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.Naomi2ConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != Naomi2ConsoleSkin.None;
                    StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        else if (_selectedSystemTab == 4)
        {
            foreach (var skin in Enum.GetValues<AtomiswaveConsoleSkin>())
            {
                var pal = GbcaConsoleSkinRenderer.GetAtomiswavePalette(skin);
                bool active = skin == AtomiswaveConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.AtomiswaveConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.AtomiswaveConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != AtomiswaveConsoleSkin.None;
                    StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        else if (_selectedSystemTab == 5)
        {
            foreach (var skin in Enum.GetValues<HikaruConsoleSkin>())
            {
                var pal = GbcaConsoleSkinRenderer.GetHikaruPalette(skin);
                bool active = skin == HikaruConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.HikaruConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.HikaruConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != HikaruConsoleSkin.None;
                    StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        else
        {
            foreach (var skin in Enum.GetValues<SystemSpConsoleSkin>())
            {
                var pal = GbcaConsoleSkinRenderer.GetSystemSpPalette(skin);
                bool active = skin == SystemSpConsoleSkin.None ? !s.ConsoleSkinEnabled : (s.ConsoleSkinEnabled && s.SystemSpConsoleSkin == skin);
                skinsWrap.Children.Add(CreateSkinTile(plat, pal, active, () =>
                {
                    s.SystemSpConsoleSkin = skin;
                    s.ConsoleSkinEnabled = skin != SystemSpConsoleSkin.None;
                    StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }));
            }
        }
        skinStack.Children.Add(skinsWrap);

        var nightCheck = new AuroraNeonCheckBox { Label = GbcaLoc.T("StudioSkinDimmingLong"), IsChecked = s.SkinNightDimming };
        nightCheck.IsCheckedChanged += (_, v) =>
        {
            s.SkinNightDimming = v;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        };
        skinStack.Children.Add(nightCheck);
        skinCard.Content = skinStack;
        _bodyStack.Children.Add(skinCard);

        // 1b. Per-System Auto-Adapting Bezels & Custom PNG Import
        var prof = s.GetOverlayProfileForPlatform(plat);
        var bezelCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        var bezelStack = new StackPanel { Spacing = 10 };
        var bezelHeader = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
        bezelHeader.Children.Add(new TextBlock
        {
            Text = GbcaLoc.Format("StudioPickBezelFmt", plat),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center
        });
        var importBezelBtn = new AuroraVolumetricButton { Height = 30, Padding = new Thickness(12, 0) };
        importBezelBtn.Content = new TextBlock { Text = GbcaLoc.T("BezelImportPngBtn"), FontSize = 11, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText };
        importBezelBtn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var picked = await top.StorageProvider.OpenFilePickerAsync(new Avalonia.Platform.Storage.FilePickerOpenOptions
            {
                AllowMultiple = false,
                Title = GbcaLoc.T("BezelImportPngBtn"),
                FileTypeFilter = [new Avalonia.Platform.Storage.FilePickerFileType("PNG / Image") { Patterns = ["*.png", "*.jpg", "*.jpeg", "*.webp"] }]
            });
            if (picked.Count > 0)
            {
                string? localPath = picked[0].TryGetLocalPath();
                string? imported = localPath != null ? GbcaBezelRenderer.ImportCustomBezelPng(localPath, plat) : null;
                if (imported != null)
                {
                    prof.CustomBezelPath = imported;
                    prof.BezelTheme = SystemBezelTheme.CustomPng;
                    StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }
            }
        };
        bezelHeader.Children.Add(importBezelBtn);
        Grid.SetColumn(importBezelBtn, 1);
        bezelStack.Children.Add(bezelHeader);

        var bezelWrap = new WrapPanel { Orientation = Orientation.Horizontal };
        foreach (var bTheme in Enum.GetValues<SystemBezelTheme>())
        {
            if (bTheme == SystemBezelTheme.CustomPng && string.IsNullOrWhiteSpace(prof.CustomBezelPath)) continue;
            bool bActive = prof.BezelTheme == bTheme;
            bezelWrap.Children.Add(CreateBezelTile(plat, bTheme, prof.CustomBezelPath, bActive, () =>
            {
                prof.BezelTheme = bTheme;
                StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                RefreshBody();
            }));
        }
        bezelStack.Children.Add(bezelWrap);
        bezelStack.Children.Add(CreateSlider(GbcaLoc.T("BezelDimmingSlider"), 30, 100, prof.BezelDimmingPercent, "%", v =>
        {
            prof.BezelDimmingPercent = (int)Math.Round(v);
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        bezelCard.Content = bezelStack;
        _bodyStack.Children.Add(bezelCard);

        // 2. Per-System Overlay Profile & Live SkiaSharp Preview
        var overlayCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        _ovGrid = new Grid { ColumnDefinitions = new ColumnDefinitions("*,300"), ColumnSpacing = 16, RowSpacing = 12 };

        var controlsCol = new StackPanel { Spacing = 8 };
        controlsCol.Children.Add(new TextBlock
        {
            Text = GbcaLoc.Format("StudioOverlayProfileFmt", plat),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        controlsCol.Children.Add(CreateCombo(GbcaLoc.T("StudioOverlayLayoutLabel"), Enum.GetNames<OverlayBezelStyle>(), (int)prof.OverlayLayout, idx =>
        {
            prof.OverlayLayout = (OverlayBezelStyle)idx;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        controlsCol.Children.Add(CreateCombo(GbcaLoc.T("StudioBtnStyleLabel"), Enum.GetNames<OverlayButtonStyle>(), (int)prof.ButtonStyle, idx =>
        {
            prof.ButtonStyle = (OverlayButtonStyle)idx;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        controlsCol.Children.Add(CreateCombo(GbcaLoc.T("SystemLcdFilterLabel"),
        [
            GbcaLoc.T("FilterNearest"),
            GbcaLoc.T("FilterBilinear"),
            GbcaLoc.T("FilterLcdGrid"),
            GbcaLoc.T("FilterRgbSubpixel"),
            GbcaLoc.T("FilterXbrzLite"),
            GbcaLoc.T("FilterCrtScanlines"),
            GbcaLoc.T("FilterSharpBilinear"),
            GbcaLoc.T("FilterFsr1"),
            GbcaLoc.T("FilterFsr3")
        ], (int)prof.LcdFilter, idx =>
        {
            prof.LcdFilter = (StormVideoFilter)idx;
            s.VideoFilter = prof.LcdFilter;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        controlsCol.Children.Add(CreateSlider(GbcaLoc.T("StudioOverlayOpacityLabel"), 0.15, 1.0, prof.Opacity, "", v =>
        {
            prof.Opacity = (float)v;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        controlsCol.Children.Add(CreateSlider(GbcaLoc.T("StudioOverlayScaleLabel"), 0.6, 1.6, prof.Scale, "x", v =>
        {
            prof.Scale = (float)v;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        var deckCheck = new AuroraNeonCheckBox { Label = GbcaLoc.T("StudioShowButtonsChk"), IsChecked = prof.ShowControlsDeck };
        deckCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowControlsDeck = v;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(deckCheck);

        var lrCheck = new AuroraNeonCheckBox { Label = GbcaLoc.T("StudioShowShouldersChk"), IsChecked = prof.ShowPlatformActions };
        lrCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowPlatformActions = v;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(lrCheck);

        var turboCheck = new AuroraNeonCheckBox { Label = GbcaLoc.T("StudioShowTurboChk"), IsChecked = prof.ShowTurboButtons };
        turboCheck.IsCheckedChanged += (_, v) =>
        {
            prof.ShowTurboButtons = v;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(turboCheck);

        var sepAbCheck = new AuroraNeonCheckBox { Label = GbcaLoc.T("StudioSeparateABChk"), IsChecked = prof.SeparateABButtons };
        sepAbCheck.IsCheckedChanged += (_, v) =>
        {
            prof.SeparateABButtons = v;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        };
        controlsCol.Children.Add(sepAbCheck);

        controlsCol.Children.Add(CreateSlider(GbcaLoc.T("StudioAbSpacingLabel"), 95, 200, prof.AbSpacingPercent, "%", v =>
        {
            prof.AbSpacingPercent = (int)Math.Round(v);
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            UpdateOverlayPreview(plat, prof);
        }));

        _ovGrid.Children.Add(controlsCol);

        _overlayLivePreview = new Image { Width = 280, Height = 165, Stretch = Stretch.Uniform };
        _previewFrame = new Border
        {
            CornerRadius = new CornerRadius(12),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.StrongBorder,
            BorderThickness = new Thickness(1),
            Padding = new Thickness(10),
            VerticalAlignment = VerticalAlignment.Center,
            Child = new StackPanel
            {
                Spacing = 8,
                HorizontalAlignment = HorizontalAlignment.Center,
                Children =
                {
                    new TextBlock { Text = GbcaLoc.T("StudioOverlayPreviewHdr"), FontSize = 10, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.SecondaryText, HorizontalAlignment = HorizontalAlignment.Center },
                    _overlayLivePreview
                }
            }
        };
        _ovGrid.Children.Add(_previewFrame);
        Grid.SetColumn(_previewFrame, 1);
        ApplyOvGridLayout();

        overlayCard.Content = _ovGrid;
        _bodyStack.Children.Add(overlayCard);
        UpdateOverlayPreview(plat, prof);

        // 3. Per-System Screen Size, Position, Rotation & RetroArch Shader Preset
        var scr = prof.ScreenRect ?? new ScreenRectSettings();
        prof.ScreenRect = scr;

        var screenCard = new AuroraGlassCard { Padding = new Thickness(16), SpotlightEnabled = true };
        var screenStack = new StackPanel { Spacing = 8 };
        screenStack.Children.Add(new TextBlock
        {
            Text = GbcaLoc.Format("StudioScreenShaderHdrFmt", plat),
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent
        });

        var presetRow = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 2, 0, 4) };
        (int Id, string Label)[] screenPresets =
        [
            (0, GbcaLoc.T("StudioPresetInsideSkin")),
            (1, GbcaLoc.T("StudioPresetMaxAspect")),
            (2, GbcaLoc.T("StudioPresetFullscreen")),
            (3, GbcaLoc.T("StudioPresetPixelPerfect"))
        ];
        foreach (var pr in screenPresets)
        {
            bool activePreset = !scr.UseCustom && scr.ScreenPreset == pr.Id;
            var pBtn = new AuroraVolumetricButton { IsHero = activePreset, Height = 30, Margin = new Thickness(0, 0, 8, 6), Padding = new Thickness(12, 0) };
            pBtn.Content = new TextBlock
            {
                Text = pr.Label,
                FontSize = 11,
                FontWeight = activePreset ? FontWeight.Bold : FontWeight.SemiBold,
                Foreground = activePreset ? Brushes.White : StormThemeBrushes.PrimaryText,
                VerticalAlignment = VerticalAlignment.Center
            };
            pBtn.Click += (_, _) =>
            {
                scr.UseCustom = false;
                scr.ScreenPreset = pr.Id;
                StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                RefreshBody();
            };
            presetRow.Children.Add(pBtn);
        }
        screenStack.Children.Add(presetRow);

        var hideSkinFs = new AuroraNeonCheckBox { Label = GbcaLoc.T("StudioAutoHideSkinFs"), IsChecked = scr.HideSkinInFullscreen };
        hideSkinFs.IsCheckedChanged += (_, v) =>
        {
            scr.HideSkinInFullscreen = v;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        };
        screenStack.Children.Add(hideSkinFs);

        var customCheck = new AuroraNeonCheckBox { Label = GbcaLoc.T("StudioCustomRectChk"), IsChecked = scr.UseCustom };
        customCheck.IsCheckedChanged += (_, v) =>
        {
            scr.UseCustom = v;
            if (v) scr.ScreenPreset = 4;
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        };
        screenStack.Children.Add(customCheck);

        screenStack.Children.Add(CreateSlider(GbcaLoc.T("StudioScreenW"), 25, 100, Math.Round(scr.WidthFraction * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.WidthFraction = (float)(v / 100.0);
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        screenStack.Children.Add(CreateSlider(GbcaLoc.T("StudioScreenH"), 20, 100, Math.Round(scr.HeightFraction * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.HeightFraction = (float)(v / 100.0);
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        screenStack.Children.Add(CreateSlider(GbcaLoc.T("StudioScreenPosX"), 10, 90, Math.Round(scr.CenterX * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.CenterX = (float)(v / 100.0);
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        }));
        screenStack.Children.Add(CreateSlider(GbcaLoc.T("StudioScreenPosY"), 10, 90, Math.Round(scr.CenterY * 100), "%", v =>
        {
            scr.UseCustom = true;
            scr.CenterY = (float)(v / 100.0);
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        int[] rotAngles = [0, 90, 180, 270];
        int rotIdx = Math.Max(0, Array.IndexOf(rotAngles, scr.RotationDeg));
        screenStack.Children.Add(CreateCombo(GbcaLoc.T("StudioScreenRotLabel"), [GbcaLoc.T("StudioDeg0"), GbcaLoc.T("StudioDeg90"), GbcaLoc.T("StudioDeg180"), GbcaLoc.T("StudioDeg270")], rotIdx, idx =>
        {
            scr.RotationDeg = rotAngles[Math.Clamp(idx, 0, rotAngles.Length - 1)];
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        // RetroArch shaders (.slangp / .glslp / .slang / .glsl + dot.glsl + custom packs)
        var shaderFiles = DiscoverRetroArchShaders();
        var shaderLabels = new List<string> { GbcaLoc.T("StudioShaderOffBuiltin") };
        shaderLabels.AddRange(shaderFiles.Select(f =>
        {
            string fn = Path.GetFileName(f);
            return fn.Equals("dot.slangp", StringComparison.OrdinalIgnoreCase)
                ? "dot.glsl (Dot Matrix LCD)"
                : Path.GetFileNameWithoutExtension(f);
        }));
        int shaderIdx = 0;
        if (!string.IsNullOrWhiteSpace(prof.RetroArchShaderPath))
        {
            int found = shaderFiles.FindIndex(f => string.Equals(f, prof.RetroArchShaderPath, StringComparison.OrdinalIgnoreCase)
                || string.Equals(Path.GetFileName(f), Path.GetFileName(prof.RetroArchShaderPath), StringComparison.OrdinalIgnoreCase));
            if (found >= 0) shaderIdx = found + 1;
        }
        screenStack.Children.Add(CreateCombo(GbcaLoc.T("StudioShaderLabel"), shaderLabels.ToArray(), shaderIdx, idx =>
        {
            prof.RetroArchShaderPath = idx == 0 ? string.Empty : shaderFiles[idx - 1];
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
        }));

        var importShaderBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(14, 0), HorizontalAlignment = HorizontalAlignment.Left };
        importShaderBtn.Content = new TextBlock { Text = GbcaLoc.T("StudioImportShaderBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        importShaderBtn.Click += async (_, _) =>
        {
            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider == null) return;
            var picked = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
            {
                AllowMultiple = false,
                Title = GbcaLoc.T("StudioImportShaderBtn"),
                FileTypeFilter = [new FilePickerFileType("RetroArch Shader") { Patterns = ["*.glsl", "*.glslp", "*.slang", "*.slangp", "*.zip"] }]
            });
            if (picked.Count > 0)
            {
                string? localPath = picked[0].TryGetLocalPath();
                string? imported = localPath != null ? RetroArchSkslShaderEngine.ImportCustomShader(localPath) : null;
                if (imported != null)
                {
                    prof.RetroArchShaderPath = imported;
                    StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
                    RefreshBody();
                }
            }
        };
        screenStack.Children.Add(importShaderBtn);

        var resetBtn = new AuroraVolumetricButton { Height = 32, Width = 240, HorizontalAlignment = HorizontalAlignment.Left };
        resetBtn.Content = new TextBlock { Text = GbcaLoc.T("StudioResetGeoBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        resetBtn.Click += (_, _) =>
        {
            prof.ScreenRect = new ScreenRectSettings();
            StormDreamUiState.Instance.NotifySkinOrOverlayChanged();
            RefreshBody();
        };
        screenStack.Children.Add(resetBtn);

        screenCard.Content = screenStack;
        _bodyStack.Children.Add(screenCard);
    }

    private static List<string> DiscoverRetroArchShaders() => RetroArchSkslShaderEngine.DiscoverAllShaders();

    private void UpdateOverlayPreview(StormPlatform plat, SystemOverlayProfile prof)
    {
        if (_overlayLivePreview != null)
        {
            _overlayLivePreview.Source = GbcaOverlayRenderer.RenderPreviewBitmap(280, 165, plat, prof);
        }
    }

    private static Border CreateSkinTile(StormPlatform plat, ConsoleSkinPalette pal, bool isSelected, Action onSelect)
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        var tile = new Border
        {
            Width = 176,
            Margin = new Thickness(0, 0, 10, 10),
            Padding = new Thickness(8),
            CornerRadius = new CornerRadius(12),
            Background = isSelected ? StormThemeBrushes.HoverSurface : StormThemeBrushes.RowSurface,
            BorderBrush = isSelected ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(isSelected ? 2 : 1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };

        var stack = new StackPanel { Spacing = 6 };
        var imgBorder = new Border
        {
            Width = 158,
            Height = 108,
            CornerRadius = new CornerRadius(8),
            ClipToBounds = true,
            Child = new Image
            {
                Width = 158,
                Height = 108,
                Stretch = Stretch.UniformToFill,
                Source = GbcaConsoleSkinRenderer.RenderPreviewBitmap(158, 108, plat, pal)
            }
        };
        stack.Children.Add(imgBorder);
        stack.Children.Add(new TextBlock
        {
            Text = pal.DisplayName == "None" ? GbcaLoc.T("SkinNoneLabel") : pal.DisplayName,
            FontSize = 11.5,
            FontWeight = isSelected ? FontWeight.Bold : FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            HorizontalAlignment = HorizontalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        });

        tile.Child = stack;
        tile.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onSelect();
        };
        return tile;
    }

    private static Border CreateBezelTile(StormPlatform plat, SystemBezelTheme bTheme, string customPath, bool isSelected, Action onSelect)
    {
        var accent = StormThemeBrushes.AccentPrimaryColor;
        var tile = new Border
        {
            Width = 176,
            Margin = new Thickness(0, 0, 10, 10),
            Padding = new Thickness(8),
            CornerRadius = new CornerRadius(12),
            Background = isSelected ? StormThemeBrushes.HoverSurface : StormThemeBrushes.RowSurface,
            BorderBrush = isSelected ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder,
            BorderThickness = new Thickness(isSelected ? 2 : 1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var stack = new StackPanel { Spacing = 6 };
        stack.Children.Add(new Border
        {
            Width = 158,
            Height = 96,
            CornerRadius = new CornerRadius(8),
            ClipToBounds = true,
            Child = new Image
            {
                Width = 158,
                Height = 96,
                Stretch = Stretch.UniformToFill,
                Source = GbcaBezelRenderer.RenderPreviewBitmap(158, 96, plat, bTheme, customPath)
            }
        });
        string bLabel = bTheme switch
        {
            SystemBezelTheme.None => GbcaLoc.T("BezelStyleNone"),
            SystemBezelTheme.HardwareArt => GbcaLoc.T("BezelStyleHardwareArt"),
            SystemBezelTheme.ClassicCartridge => GbcaLoc.T("BezelStyleCartridge"),
            SystemBezelTheme.SuperBorder => GbcaLoc.T("BezelStyleSuperBorder"),
            SystemBezelTheme.CyberArcade => GbcaLoc.T("BezelStyleCyberArcade"),
            SystemBezelTheme.MuseumDark => GbcaLoc.T("BezelStyleMuseumDark"),
            SystemBezelTheme.RetroMagazine => GbcaLoc.T("BezelStyleRetroMagazine"),
            _ => GbcaLoc.T("BezelStyleCustom"),
        };
        stack.Children.Add(new TextBlock
        {
            Text = bLabel,
            FontSize = 11.5,
            FontWeight = isSelected ? FontWeight.Bold : FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            HorizontalAlignment = HorizontalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        });
        tile.Child = stack;
        tile.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            onSelect();
        };
        return tile;
    }

    private static Grid CreateCombo(string label, string[] options, int selectedIdx, Action<int> onChanged)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,220"), Margin = new Thickness(0, 2) };
        g.Children.Add(new TextBlock { Text = label, FontSize = 11.5, Foreground = StormThemeBrushes.BodyText, VerticalAlignment = VerticalAlignment.Center });
        var combo = new ComboBox { ItemsSource = options, SelectedIndex = Math.Clamp(selectedIdx, 0, Math.Max(0, options.Length - 1)), HorizontalAlignment = HorizontalAlignment.Stretch };
        combo.SelectionChanged += (_, _) =>
        {
            if (combo.SelectedIndex >= 0) onChanged(combo.SelectedIndex);
        };
        g.Children.Add(combo);
        Grid.SetColumn(combo, 1);
        return g;
    }

    private static Grid CreateSlider(string label, double min, double max, double val, string unit, Action<double> onChanged)
    {
        var g = new Grid { RowDefinitions = new RowDefinitions("Auto,Auto"), Margin = new Thickness(0, 2) };
        var lbl = new TextBlock { Text = $"{label} {val:0.00} {unit}".Trim(), FontSize = 11, Foreground = StormThemeBrushes.BodyText };
        g.Children.Add(lbl);
        var sld = new AuroraVolumetricSlider { Minimum = min, Maximum = max, Value = Math.Clamp(val, min, max), Height = 22 };
        sld.ValueChanged += (_, v) =>
        {
            lbl.Text = $"{label} {v:0.00} {unit}".Trim();
            onChanged(v);
        };
        g.Children.Add(sld);
        Grid.SetRow(sld, 1);
        return g;
    }
}
