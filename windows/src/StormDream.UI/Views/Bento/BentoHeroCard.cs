// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Platform.Storage;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormDream.Core.Configuration;
using StormDream.Core.Library;
using StormDream.Core.Localization;
using StormDream.Core.Native;
using StormDream.UI.Common;

namespace StormDream.UI.Views.Bento;

public class BentoHeroCard : AuroraGlassCard
{
    private readonly Image _coverImage;
    private readonly Border _coverFrame;
    private readonly TextBlock _titleText;
    private readonly TextBlock _metaText;
    private readonly TextBlock _descText;
    private readonly WrapPanel _badgesRow;
    private readonly Border _favButton;
    private readonly AuroraVectorIcon _favIcon;
    private readonly TextBlock _launchBtnText;
    private readonly TextBlock _detailsBtnText;
    private DreamRomRecord? _currentRom;

    public BentoHeroCard()
    {
        Height = 175;
        Margin = new Thickness(0, 0, 8, 8);
        SpotlightEnabled = true;

        var grid = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto") };

        _coverFrame = new Border
        {
            Width = 128,
            Height = 128,
            CornerRadius = new CornerRadius(12),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.StrongBorder,
            BorderThickness = new Thickness(1),
            Margin = new Thickness(12),
            VerticalAlignment = VerticalAlignment.Center,
            HorizontalAlignment = HorizontalAlignment.Center,
            ClipToBounds = true,
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        _coverImage = new Image { Stretch = Stretch.UniformToFill };
        _coverFrame.Child = _coverImage;
        _coverFrame.PointerPressed += (_, _) =>
        {
            if (_currentRom != null)
            {
                AuroraTactileFeedbackService.Instance.PlayClick();
                StormDreamUiState.Instance.RequestCoverViewer(_currentRom);
            }
        };
        ToolTip.SetTip(_coverFrame, DreamLoc.T("HeroViewFullCoverTip"));
        grid.Children.Add(_coverFrame);

        var infoStack = new StackPanel
        {
            VerticalAlignment = VerticalAlignment.Center,
            Margin = new Thickness(8, 0, 16, 0),
            Spacing = 4
        };

        _badgesRow = new WrapPanel { Orientation = Orientation.Horizontal };
        infoStack.Children.Add(_badgesRow);

        _titleText = new TextBlock
        {
            Text = DreamLoc.T("HeroEmptyTitle"),
            FontSize = 16.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextTrimming = TextTrimming.CharacterEllipsis
        };
        infoStack.Children.Add(_titleText);

        _metaText = new TextBlock
        {
            Text = "Dreamcast / VMU / Naomi / Naomi 2 / Atomiswave / Hikaru / System SP | STORM CORE",
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextTrimming = TextTrimming.CharacterEllipsis
        };
        infoStack.Children.Add(_metaText);

        _descText = new TextBlock
        {
            Text = DreamLoc.T("HeroDesc"),
            FontSize = 11.5,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            MaxLines = 2
        };
        infoStack.Children.Add(_descText);

        grid.Children.Add(infoStack);
        Grid.SetColumn(infoStack, 1);

        var actionStack = new StackPanel
        {
            VerticalAlignment = VerticalAlignment.Center,
            Margin = new Thickness(0, 0, 16, 0),
            Spacing = 8
        };

        var launchBtn = new AuroraVolumetricButton
        {
            IsHero = true,
            Width = 180,
            Height = 44,
            Padding = new Thickness(12, 6)
        };
        var btnContent = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        btnContent.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.PlayPrism, Size = 18, VerticalAlignment = VerticalAlignment.Center });
        _launchBtnText = new TextBlock { Text = DreamLoc.T("HeroLaunchGame"), FontSize = 13, FontWeight = FontWeight.Bold, Foreground = Brushes.White, VerticalAlignment = VerticalAlignment.Center };
        btnContent.Children.Add(_launchBtnText);
        launchBtn.Content = btnContent;
        launchBtn.Click += async (_, _) =>
        {
            if (_currentRom != null)
            {
                StormDreamUiState.Instance.StartEmulation(_currentRom);
                return;
            }

            var top = TopLevel.GetTopLevel(this);
            if (top?.StorageProvider != null)
            {
                var files = await top.StorageProvider.OpenFilePickerAsync(new FilePickerOpenOptions
                {
                    Title = DreamLoc.T("MenuOpenRom"),
                    AllowMultiple = false,
                    FileTypeFilter =
                    [
                        new FilePickerFileType(DreamLoc.T("DialogRomFilterName"))
                        {
                            Patterns = ["*.chd", "*.cdi", "*.gdi", "*.cue", "*.m3u", "*.vms", "*.vmu", "*.dci", "*.lst", "*.dat", "*.elf", "*.iso", "*.mds", "*.mdf", "*.cso", "*.ccd", "*.nrg", "*.img", "*.zip", "*.7z"]
                        },
                        FilePickerFileTypes.All
                    ]
                });
                string? localPath = files.Count > 0 ? files[0].TryGetLocalPath() : null;
                if (!string.IsNullOrWhiteSpace(localPath) && File.Exists(localPath))
                {
                    StormDreamUiState.Instance.StartRomFromPath(localPath);
                }
            }
        };
        actionStack.Children.Add(launchBtn);

        var subRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, HorizontalAlignment = HorizontalAlignment.Center };
        var detailsBtn = new AuroraVolumetricButton { Height = 32, Width = 136, Padding = new Thickness(6, 2) };
        _detailsBtnText = new TextBlock { Text = DreamLoc.T("HeroGameDetails"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        detailsBtn.Content = _detailsBtnText;
        detailsBtn.Click += (_, _) =>
        {
            if (_currentRom != null) StormDreamUiState.Instance.RequestRomModal(_currentRom, 0);
        };
        subRow.Children.Add(detailsBtn);

        _favIcon = new AuroraVectorIcon
        {
            Kind = AuroraIconKind.StarFavorite,
            Size = 15,
            CustomColorOverride = StormThemeBrushes.PrimaryText,
            HorizontalAlignment = HorizontalAlignment.Center,
            VerticalAlignment = VerticalAlignment.Center
        };
        _favButton = new Border
        {
            Width = 36,
            Height = 32,
            CornerRadius = new CornerRadius(8),
            Background = StormThemeBrushes.RowSurface,
            BorderBrush = StormThemeBrushes.StrongBorder,
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand),
            Child = _favIcon
        };
        _favButton.PointerPressed += (_, _) =>
        {
            if (_currentRom != null)
            {
                StormDreamUiState.Instance.ToggleFavorite(_currentRom);
                UpdateFavoriteVisual();
            }
        };
        subRow.Children.Add(_favButton);
        actionStack.Children.Add(subRow);

        grid.Children.Add(actionStack);
        Grid.SetColumn(actionStack, 2);

        Content = grid;

        void OnLanguageChanged(string _) => ApplyLocalization();
        AttachedToVisualTree += (_, _) =>
        {
            DreamLoc.LanguageChanged -= OnLanguageChanged;
            DreamLoc.LanguageChanged += OnLanguageChanged;
            ApplyLocalization();
        };
        DetachedFromVisualTree += (_, _) => DreamLoc.LanguageChanged -= OnLanguageChanged;

        StormDreamUiState.Instance.RomSelected += UpdateWithRom;
        StormDreamUiState.Instance.SettingsSaved += () => Avalonia.Threading.Dispatcher.UIThread.Post(() => UpdateWithRom(_currentRom));
        StormDreamUiState.Instance.StateChanged += () => Avalonia.Threading.Dispatcher.UIThread.Post(UpdateFavoriteVisual);
        StormDreamUiState.Instance.Library.CoverArtUpdated += updated =>
        {
            if (_currentRom != null && string.Equals(updated.FilePath, _currentRom.FilePath, StringComparison.OrdinalIgnoreCase))
            {
                Avalonia.Threading.Dispatcher.UIThread.Post(() => UpdateWithRom(_currentRom));
            }
        };
        StormThemeBrushes.BindTheme(this, () =>
        {
            _coverFrame.Background = StormThemeBrushes.RowSurface;
            _coverFrame.BorderBrush = StormThemeBrushes.StrongBorder;
            _titleText.Foreground = StormThemeBrushes.PrimaryText;
            _metaText.Foreground = StormThemeBrushes.SecondaryText;
            _descText.Foreground = StormThemeBrushes.SecondaryText;
            _detailsBtnText.Foreground = StormThemeBrushes.PrimaryText;
            UpdateWithRom(_currentRom);
        });

        UpdateWithRom(StormDreamUiState.Instance.SelectedRom);
    }

    public void ApplyLocalization()
    {
        if (!Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(ApplyLocalization);
            return;
        }
        ToolTip.SetTip(_coverFrame, DreamLoc.T("HeroViewFullCoverTip"));
        _launchBtnText.Text = DreamLoc.T("HeroLaunchGame");
        _detailsBtnText.Text = DreamLoc.T("HeroGameDetails");
        UpdateWithRom(_currentRom);
    }

    private void UpdateWithRom(DreamRomRecord? rom)
    {
        if (!Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => UpdateWithRom(rom));
            return;
        }
        _currentRom = rom;
        _badgesRow.Children.Clear();

        var s = StormDreamUiState.Instance.Settings;
        bool showCover = s.ShowLibretroCovers || s.ShowRaCovers;

        if (rom == null)
        {
            if (s.ShowPlatformBadge)
            {
                _badgesRow.Children.Add(BentoRomCard.CreateTagBadge("DC", BentoRomCard.GetPlatformBadgeColor(StormPlatform.Dreamcast), true));
                _badgesRow.Children.Add(BentoRomCard.CreateTagBadge("VMU", BentoRomCard.GetPlatformBadgeColor(StormPlatform.Vmu), true));
                _badgesRow.Children.Add(BentoRomCard.CreateTagBadge("NAOMI", BentoRomCard.GetPlatformBadgeColor(StormPlatform.Naomi), true));
                _badgesRow.Children.Add(BentoRomCard.CreateTagBadge("NAOMI 2", BentoRomCard.GetPlatformBadgeColor(StormPlatform.Naomi2), true));
                _badgesRow.Children.Add(BentoRomCard.CreateTagBadge("AW", BentoRomCard.GetPlatformBadgeColor(StormPlatform.Atomiswave), true));
                _badgesRow.Children.Add(BentoRomCard.CreateTagBadge("Hikaru", BentoRomCard.GetPlatformBadgeColor(StormPlatform.Hikaru), true));
                _badgesRow.Children.Add(BentoRomCard.CreateTagBadge("Sys SP", BentoRomCard.GetPlatformBadgeColor(StormPlatform.SystemSp), true));
            }
            _badgesRow.IsVisible = _badgesRow.Children.Count > 0;
            _titleText.Text = DreamLoc.Format("HeroReadyBannerFmt", DreamLoc.AppVersion);
            _metaText.Text = DreamLoc.T("HeroSpecLine");
            _descText.Text = DreamLoc.T("HeroDropTip");
            _coverImage.Source = null;
            _coverFrame.IsVisible = false;
            UpdateFavoriteVisual();
            return;
        }

        if (s.ShowPlatformBadge)
        {
            _badgesRow.Children.Add(BentoRomCard.CreateTagBadge(rom.PlatformShortName, BentoRomCard.GetPlatformBadgeColor(rom.Platform), true));
        }
        if (s.ShowRegionBadge)
        {
            _badgesRow.Children.Add(BentoRomCard.CreateTagBadge(rom.RegionBadgeCode, Color.Parse("#38BDF8"), false));
        }
        if (s.ShowHardwareBadges)
        {
            BentoRomCard.AddHardwareBadges(_badgesRow, rom.HardwareFlags);
        }
        if (s.ShowRaBadge)
        {
            _badgesRow.Children.Add(BentoRomCard.CreateTagBadge("RA", Color.Parse("#F59E0B"), true));
        }
        _badgesRow.IsVisible = _badgesRow.Children.Count > 0;

        _titleText.Text = rom.GetDisplayTitle();
        string codePart = string.IsNullOrWhiteSpace(rom.GameCode) ? "-" : rom.GameCode;
        _metaText.Text = DreamLoc.Format("HeroMetaFmt", codePart, BentoRomCard.FormatRomSize(rom.RomSize), rom.Crc32Hex);
        _descText.Text = showCover
            ? DreamLoc.Format("HeroPlaysWithCoverFmt", rom.PlayCount)
            : DreamLoc.Format("HeroPlaysNoCoverFmt", rom.PlayCount);

        var coverBmp = showCover ? BitmapHelper.LoadBitmapCached(rom.CoverLocalPath) : null;
        _coverImage.Source = coverBmp;
        _coverFrame.IsVisible = showCover;
        UpdateFavoriteVisual();
    }

    private void UpdateFavoriteVisual()
    {
        bool fav = _currentRom?.IsFavorite == true;
        _favButton.Background = fav
            ? new SolidColorBrush(Color.Parse("#F59E0B"))
            : StormThemeBrushes.RowSurface;
        _favButton.BorderBrush = fav
            ? new SolidColorBrush(Color.Parse("#F59E0B"))
            : StormThemeBrushes.StrongBorder;
        _favIcon.CustomColorOverride = fav ? Brushes.White : StormThemeBrushes.PrimaryText;
    }
}
