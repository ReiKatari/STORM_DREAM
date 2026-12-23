// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Services;
using StormDream.Core.Configuration;
using StormDream.Core.Library;
using StormDream.Core.Localization;
using StormDream.Core.Native;
using StormDream.Core.Paths;
using StormDream.Core.Subsystems;
using StormDream.UI.Common;
using StormDream.UI.Views.Bento;

namespace StormDream.UI.Views.Modals;

public class RomDetailsModal : AuroraGlassCard
{
    private readonly DreamRomRecord _rom;
    private readonly WrapPanel _tabBar;
    private readonly ContentControl _tabContent;
    private readonly TextBlock _headerTitle;
    private readonly List<TextBlock> _tabLabels = [];
    private RaGameSessionInfo? _raModalSession;
    private int _selectedTab;

    public event Action? CloseRequested;

    public RomDetailsModal(DreamRomRecord rom, int initialTab = 0)
    {
        _rom = rom;
        _selectedTab = initialTab;
        MaxWidth = 660;
        MaxHeight = 560;
        Margin = new Thickness(24, 18);
        HorizontalAlignment = HorizontalAlignment.Stretch;
        VerticalAlignment = VerticalAlignment.Center;
        Padding = new Thickness(20);
        SpotlightEnabled = true;

        var mainGrid = new Grid { RowDefinitions = new RowDefinitions("Auto,Auto,*") };

        var header = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,*,Auto"), ColumnSpacing = 8, Margin = new Thickness(0, 0, 0, 10) };
        header.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.RomCartridge, Size = 20, VerticalAlignment = VerticalAlignment.Center });
        _headerTitle = new TextBlock
        {
            Text = $"{_rom.GetCleanTitleBeforeYear()} ({_rom.PlatformShortName})",
            FontSize = 14,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            VerticalAlignment = VerticalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        };
        header.Children.Add(_headerTitle);
        Grid.SetColumn(_headerTitle, 1);

        var closeBtn = new Button
        {
            Width = 30,
            Height = 30,
            Background = Brushes.Transparent,
            BorderThickness = new Thickness(0),
            Cursor = new Cursor(StandardCursorType.Hand),
            Content = new AuroraVectorIcon { Kind = AuroraIconKind.WindowClose, Size = 13 }
        };
        closeBtn.Click += (_, _) => CloseRequested?.Invoke();
        header.Children.Add(closeBtn);
        Grid.SetColumn(closeBtn, 2);
        mainGrid.Children.Add(header);

        _tabBar = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 0, 0, 12) };
        AddTabHeader(0, AuroraIconKind.InfoCrystal, DreamLoc.T("RomDetailsTabInfo"));
        AddTabHeader(1, AuroraIconKind.CheatMatrix, DreamLoc.T("InspectorBtnCheats"));
        AddTabHeader(2, AuroraIconKind.TrophyCrown, DreamLoc.T("RomDetailsTabAchievements"));
        AddTabHeader(3, AuroraIconKind.SaveSlotRibbon, DreamLoc.T("RomDetailsTabSaves"));
        AddTabHeader(4, AuroraIconKind.SettingsCore, DreamLoc.T("NavSettings"));
        mainGrid.Children.Add(_tabBar);
        Grid.SetRow(_tabBar, 1);

        _tabContent = new ContentControl();
        mainGrid.Children.Add(_tabContent);
        Grid.SetRow(_tabContent, 2);

        Content = mainGrid;

        DreamLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(() =>
        {
            if (_tabLabels.Count >= 5)
            {
                _tabLabels[0].Text = DreamLoc.T("RomDetailsTabInfo");
                _tabLabels[1].Text = DreamLoc.T("InspectorBtnCheats");
                _tabLabels[2].Text = DreamLoc.T("RomDetailsTabAchievements");
                _tabLabels[3].Text = DreamLoc.T("RomDetailsTabSaves");
                _tabLabels[4].Text = DreamLoc.T("NavSettings");
            }
            LoadTab(_selectedTab);
        });

        StormThemeBrushes.BindTheme(this, () =>
        {
            _headerTitle.Foreground = StormThemeBrushes.Accent;
            LoadTab(_selectedTab);
        });
        LoadTab(_selectedTab);
    }

    private void AddTabHeader(int idx, AuroraIconKind icon, string title)
    {
        var btn = new Border
        {
            Height = 32,
            Margin = new Thickness(0, 0, 6, 4),
            Padding = new Thickness(10, 4),
            CornerRadius = new CornerRadius(8),
            BorderThickness = new Thickness(1),
            Cursor = new Cursor(StandardCursorType.Hand)
        };
        var s = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        s.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        var lbl = new TextBlock { Text = title, FontSize = 11.5, FontWeight = FontWeight.Medium, VerticalAlignment = VerticalAlignment.Center };
        _tabLabels.Add(lbl);
        s.Children.Add(lbl);
        btn.Child = s;
        btn.PointerPressed += (_, _) =>
        {
            AuroraTactileFeedbackService.Instance.PlayClick();
            LoadTab(idx);
        };
        StormTooltipHelper.Apply(btn, title);
        _tabBar.Children.Add(btn);
    }

    private void LoadTab(int index)
    {
        _selectedTab = index;
        var accent = StormThemeBrushes.AccentPrimaryColor;

        for (int i = 0; i < _tabBar.Children.Count; i++)
        {
            if (_tabBar.Children[i] is Border b)
            {
                bool sel = i == index;
                b.Background = sel ? StormThemeBrushes.HoverSurface : Brushes.Transparent;
                b.BorderBrush = sel ? new SolidColorBrush(accent) : StormThemeBrushes.SubtleBorder;
                if (b.Child is StackPanel sp && sp.Children.Count > 1 && sp.Children[1] is TextBlock tb)
                {
                    tb.Foreground = sel ? StormThemeBrushes.PrimaryText : StormThemeBrushes.BodyText;
                }
            }
        }

        var scroll = new ScrollViewer { Padding = new Thickness(0, 0, 8, 0) };
        var stack = new StackPanel { Spacing = 8 };
        switch (index)
        {
            case 0: BuildInfoTab(stack); break;
            case 1: BuildCheatsTab(stack); break;
            case 2: BuildAchievementsTab(stack); break;
            case 3: BuildSavesTab(stack); break;
            case 4: BuildConfigTab(stack); break;
        }
        scroll.Content = stack;
        _tabContent.Content = scroll;
    }

    private void BuildInfoTab(StackPanel stack)
    {
        string sourceName = !string.IsNullOrWhiteSpace(_rom.FileName) ? _rom.FileName : _rom.FilePath;
        string ext = Path.GetExtension(sourceName).ToUpperInvariant();
        if (string.IsNullOrWhiteSpace(ext)) ext = "-";

        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomFieldTitle"), _rom.GetCleanTitleBeforeYear()));
        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomFieldFile"), _rom.FilePath));
        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomFieldExtension"), ext));
        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomFieldPlatform"), _rom.PlatformShortName));
        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomFieldHeader"), string.IsNullOrWhiteSpace(_rom.Title) ? "-" : _rom.Title));
        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomFieldCode"), string.IsNullOrWhiteSpace(_rom.GameCode) ? "-" : _rom.GameCode));
        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomFieldRegion"), DreamLoc.LocalizeRegion(_rom.Region)));
        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomFieldSize"), $"{BentoRomCard.FormatRomSize(_rom.RomSize)} ({_rom.RomSize} {DreamLoc.T("UnitBytes")})"));
        stack.Children.Add(CreateMetaRow("CRC32:", _rom.Crc32Hex));
        stack.Children.Add(CreateMetaRow("MD5:", _rom.Md5));

        string raHash = !string.IsNullOrWhiteSpace(_rom.RaHash)
            ? _rom.RaHash
            : StormDreamUiState.Instance.RetroAchievements.ComputeRomHash(_rom.FilePath, _rom.Platform);
        _rom.RaHash = raHash;
        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomFieldRaHash"), string.IsNullOrWhiteSpace(raHash) ? "-" : raHash));

        var badges = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 0) };
        badges.Children.Add(BentoRomCard.CreateTagBadge(_rom.PlatformShortName, BentoRomCard.GetPlatformBadgeColor(_rom.Platform), true));
        BentoRomCard.AddHardwareBadges(badges, _rom.HardwareFlags);
        if (badges.Children.Count > 0) stack.Children.Add(badges);

        var sgwUpdate = StormDreamUiState.Instance.GetUpdateForRom(_rom);
        if (sgwUpdate != null)
        {
            var updCard = new Border
            {
                Margin = new Thickness(0, 8, 0, 0),
                Padding = new Thickness(12, 10),
                CornerRadius = new CornerRadius(10),
                Background = new SolidColorBrush(Color.FromArgb(30, 16, 185, 129)),
                BorderBrush = new SolidColorBrush(Color.Parse("#10B981")),
                BorderThickness = new Thickness(1)
            };
            var updStack = new StackPanel { Spacing = 6 };
            updStack.Children.Add(new TextBlock
            {
                Text = $"{sgwUpdate.RemoteGame.Title} ({sgwUpdate.LocalVersion} -> {sgwUpdate.RemoteVersion})",
                FontSize = 12,
                FontWeight = FontWeight.Bold,
                Foreground = StormThemeBrushes.PrimaryText,
                TextWrapping = TextWrapping.Wrap
            });
            updStack.Children.Add(new TextBlock
            {
                Text = DreamLoc.T("SgwSaveMigrationNote"),
                FontSize = 11,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            });
            var updBtnLabel = new TextBlock
            {
                Text = DreamLoc.T("BtnUpdateFromSgw"),
                FontSize = 12,
                FontWeight = FontWeight.Bold,
                Foreground = Brushes.White,
                HorizontalAlignment = HorizontalAlignment.Center,
                VerticalAlignment = VerticalAlignment.Center
            };
            var updBtn = new AuroraVolumetricButton
            {
                IsHero = true,
                Height = 36,
                HorizontalAlignment = HorizontalAlignment.Stretch,
                Content = updBtnLabel
            };
            updBtn.Click += async (_, _) =>
            {
                updBtn.IsEnabled = false;
                var progress = new Progress<SgwDownloadProgress>(p =>
                {
                    Avalonia.Threading.Dispatcher.UIThread.Post(() =>
                    {
                        if (p.TotalBytes > 1)
                        {
                            int pct = (int)Math.Clamp((double)p.DownloadedBytes * 100.0 / p.TotalBytes, 0.0, 100.0);
                            updBtnLabel.Text = $"{pct}%";
                        }
                        else if (!string.IsNullOrWhiteSpace(p.StatusText))
                        {
                            updBtnLabel.Text = p.StatusText;
                        }
                    });
                });
                var res = await StormDreamUiState.Instance.DownloadCatalogGameAsync(sgwUpdate.RemoteGame, _rom, progress);
                Avalonia.Threading.Dispatcher.UIThread.Post(() =>
                {
                    if (res.Success)
                    {
                        CloseRequested?.Invoke();
                    }
                    else
                    {
                        updBtn.IsEnabled = true;
                        updBtnLabel.Text = DreamLoc.T("BtnUpdateFromSgw");
                        if (!string.IsNullOrWhiteSpace(res.ErrorMessage))
                        {
                            StormDreamUiState.Instance.NotifyStatus(res.ErrorMessage);
                        }
                    }
                });
            };
            updStack.Children.Add(updBtn);
            updCard.Child = updStack;
            stack.Children.Add(updCard);
        }

        if (!_rom.IsCloudSgw)
        {
            var delBtn = new AuroraVolumetricButton
            {
                Height = 34,
                Margin = new Thickness(0, 8, 0, 0),
                HorizontalAlignment = HorizontalAlignment.Left,
                Padding = new Thickness(14, 0)
            };
            var delRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
            delRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.TrashClean, Size = 14, CustomColorOverride = new SolidColorBrush(Color.Parse("#EF4444")) });
            delRow.Children.Add(new TextBlock
            {
                Text = DreamLoc.T("RomActionDeleteGame"),
                FontSize = 11.5,
                FontWeight = FontWeight.Bold,
                Foreground = new SolidColorBrush(Color.Parse("#EF4444")),
                VerticalAlignment = VerticalAlignment.Center
            });
            delBtn.Content = delRow;
            delBtn.Click += (_, _) =>
            {
                CloseRequested?.Invoke();
                StormDreamUiState.Instance.RequestDeleteRom(_rom);
            };
            stack.Children.Add(delBtn);
        }
    }

    private void BuildCheatsTab(StackPanel stack)
    {
        bool cheatsBlocked = StormDreamUiState.Instance.IsEmulationActive && StormDreamUiState.Instance.Emulator.IsHardcoreMode;
        if (cheatsBlocked)
        {
            stack.Children.Add(new Border
            {
                Padding = new Thickness(10, 7),
                CornerRadius = new CornerRadius(8),
                Background = new SolidColorBrush(Color.FromArgb(40, 250, 204, 21)),
                BorderBrush = new SolidColorBrush(Color.Parse("#FACC15")),
                BorderThickness = new Thickness(1),
                Child = new TextBlock
                {
                    Text = DreamLoc.T("CheatsHardcoreLocked"),
                    FontSize = 11.5,
                    FontWeight = FontWeight.SemiBold,
                    Foreground = StormThemeBrushes.PrimaryText,
                    TextWrapping = TextWrapping.Wrap
                }
            });
        }

        string romKey = !string.IsNullOrWhiteSpace(_rom.FileName) ? _rom.FileName : _rom.GameCode;
        var cheats = StormDreamUiState.Instance.Cheats;
        cheats.LoadCheatsForRom(romKey);

        var listPanel = new StackPanel { Spacing = 6, IsEnabled = !cheatsBlocked };
        void RebuildList()
        {
            listPanel.Children.Clear();
            var list = cheats.Cheats;
            if (list.Count == 0)
            {
                listPanel.Children.Add(new TextBlock { Text = DreamLoc.T("CheatsNoneAdded"), FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText });
                return;
            }

            for (int i = 0; i < list.Count; i++)
            {
                int idx = i;
                var item = list[idx];
                var row = new Border
                {
                    Padding = new Thickness(10, 6),
                    CornerRadius = new CornerRadius(8),
                    Background = StormThemeBrushes.RowSurface,
                    BorderBrush = StormThemeBrushes.SubtleBorder,
                    BorderThickness = new Thickness(1)
                };
                var rg = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
                var cb = new AuroraNeonCheckBox { Label = $"{item.Name} ({item.Code})", IsChecked = item.Enabled };
                cb.IsCheckedChanged += (_, _) =>
                {
                    cheats.ToggleCheat(idx, romKey);
                    StormDreamUiState.Instance.ApplyLiveCheats();
                };
                rg.Children.Add(cb);

                var del = new Button { Width = 28, Height = 28, Background = Brushes.Transparent, BorderThickness = new Thickness(0), Cursor = new Cursor(StandardCursorType.Hand), Content = new AuroraVectorIcon { Kind = AuroraIconKind.TrashClean, Size = 13 } };
                del.Click += (_, _) =>
                {
                    cheats.RemoveCheat(idx, romKey);
                    StormDreamUiState.Instance.ApplyLiveCheats();
                    RebuildList();
                };
                rg.Children.Add(del);
                Grid.SetColumn(del, 1);

                row.Child = rg;
                listPanel.Children.Add(row);
            }
        }
        RebuildList();
        stack.Children.Add(listPanel);

        var nameBox = new TextBox { PlaceholderText = DreamLoc.T("CheatNamePlaceholder"), Height = 32, IsEnabled = !cheatsBlocked };
        var codeBox = new TextBox { PlaceholderText = DreamLoc.T("CheatCodePlaceholder"), Height = 68, AcceptsReturn = true, TextWrapping = TextWrapping.Wrap, FontFamily = new Avalonia.Media.FontFamily("Consolas, monospace"), IsEnabled = !cheatsBlocked };
        var statusMsg = new TextBlock { FontSize = 11, Foreground = StormThemeBrushes.AccentSecondary, TextWrapping = TextWrapping.Wrap };
        var addBtn = new AuroraVolumetricButton { Height = 32, Width = 180, HorizontalAlignment = HorizontalAlignment.Left, IsEnabled = !cheatsBlocked };
        addBtn.Content = new TextBlock { Text = DreamLoc.T("BtnAddCheatCode"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        addBtn.Click += (_, _) =>
        {
            string n = (nameBox.Text ?? string.Empty).Trim();
            string c = (codeBox.Text ?? string.Empty).Trim();
            if (string.IsNullOrWhiteSpace(n) || string.IsNullOrWhiteSpace(c))
            {
                statusMsg.Text = DreamLoc.T("CheatValidationEmpty");
                return;
            }
            cheats.AddCheat(new DreamCheatEntry { Name = n, Code = c, Enabled = true }, romKey);
            StormDreamUiState.Instance.ApplyLiveCheats();
            nameBox.Text = string.Empty;
            codeBox.Text = string.Empty;
            statusMsg.Text = string.Empty;
            RebuildList();
        };
        var addToCodeBtn = new AuroraVolumetricButton { Height = 32, MinWidth = 150, Padding = new Thickness(12, 0), Margin = new Thickness(0, 0, 8, 0), HorizontalAlignment = HorizontalAlignment.Left, IsEnabled = !cheatsBlocked };
        addToCodeBtn.Content = new TextBlock { Text = DreamLoc.T("BtnAddToCheatCode"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center };
        addToCodeBtn.Click += (_, _) =>
        {
            string cur = codeBox.Text ?? string.Empty;
            string next = (cur.Length == 0 || cur.EndsWith("\n")) ? cur : cur + Environment.NewLine;
            codeBox.Text = next;
            codeBox.CaretIndex = next.Length;
            codeBox.Focus();
        };
        var btnRowCheats = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 0 };
        btnRowCheats.Children.Add(addToCodeBtn);
        btnRowCheats.Children.Add(addBtn);
        stack.Children.Add(nameBox);
        stack.Children.Add(codeBox);
        stack.Children.Add(btnRowCheats);
        stack.Children.Add(statusMsg);
    }

    private void BuildAchievementsTab(StackPanel stack)
    {
        var ra = StormDreamUiState.Instance.RetroAchievements;
        string raHash = !string.IsNullOrWhiteSpace(_rom.RaHash)
            ? _rom.RaHash
            : ra.ComputeRomHash(_rom.FilePath, _rom.Platform);
        _rom.RaHash = raHash;

        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomDetailsRaAccountRow"), ra.IsLoggedIn ? ra.Username : DreamLoc.T("RaUiNotConnected")));
        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomFieldRaHash"), string.IsNullOrWhiteSpace(raHash) ? "-" : raHash));
        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomDetailsRaModeRow"), ra.IsHardcoreMode ? DreamLoc.T("RaBadgeHardcore") : DreamLoc.T("RaBadgeCasual")));
        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomDetailsRaRichPresenceRow"), ra.IsRichPresenceEnabled ? DreamLoc.T("CommonEnabled") : DreamLoc.T("CommonDisabled")));

        var statusLabel = new TextBlock { FontSize = 11.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap };
        var btnRow = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 4, 0, 2) };

        var loadBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(12, 0), Margin = new Thickness(0, 0, 8, 4) };
        loadBtn.Content = new TextBlock { Text = DreamLoc.T("RomDetailsRaLoadBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
        loadBtn.Click += async (_, _) =>
        {
            if (!ra.IsLoggedIn)
            {
                statusLabel.Text = DreamLoc.T("RaUiSignInFirst");
                return;
            }
            if (string.IsNullOrWhiteSpace(raHash))
            {
                statusLabel.Text = DreamLoc.Format("RaUiNoSetHashFmt", _rom.GetCleanTitleBeforeYear(), "-");
                return;
            }
            loadBtn.IsEnabled = false;
            var fetched = await ra.FetchGameSessionAsync(raHash);
            Dispatcher.UIThread.Post(() =>
            {
                loadBtn.IsEnabled = true;
                if (fetched != null)
                {
                    _raModalSession = fetched;
                    LoadTab(2);
                }
                else
                {
                    statusLabel.Text = DreamLoc.Format("RaUiNoSetHashFmt", _rom.GetCleanTitleBeforeYear(), raHash);
                }
            });
        };
        btnRow.Children.Add(loadBtn);

        var openHubBtn = new AuroraVolumetricButton { Height = 32, Padding = new Thickness(12, 0), Margin = new Thickness(0, 0, 0, 4) };
        openHubBtn.Content = new TextBlock { Text = DreamLoc.T("RomDetailsRaOpenHubBtn"), FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.Accent, VerticalAlignment = VerticalAlignment.Center };
        openHubBtn.Click += (_, _) =>
        {
            CloseRequested?.Invoke();
            StormDreamUiState.Instance.SetNavSection(NavSectionKind.Achievements);
        };
        btnRow.Children.Add(openHubBtn);
        stack.Children.Add(btnRow);
        stack.Children.Add(statusLabel);

        var session = (_raModalSession != null && string.Equals(_raModalSession.GameHash, raHash, StringComparison.OrdinalIgnoreCase))
            ? _raModalSession
            : (ra.ActiveSession != null && (string.Equals(ra.ActiveSession.GameHash, raHash, StringComparison.OrdinalIgnoreCase) || (_rom.RaGameId > 0 && ra.ActiveSession.GameId == _rom.RaGameId))
                ? ra.ActiveSession
                : null);

        if (session == null)
        {
            stack.Children.Add(new TextBlock
            {
                Text = DreamLoc.T("RomDetailsRaNoSessionHint"),
                FontSize = 11.5,
                Foreground = StormThemeBrushes.SecondaryText,
                TextWrapping = TextWrapping.Wrap
            });
            return;
        }

        stack.Children.Add(new TextBlock
        {
            Text = $"{session.GameTitle}  |  {DreamLoc.Format("RomDetailsRaSummaryFmt", session.UnlockedCount, session.TotalCount, session.EarnedPoints, session.TotalPoints)}",
            FontSize = 12,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.Accent,
            TextWrapping = TextWrapping.Wrap
        });

        int softUnlocked = session.Achievements.Count(a => a.Unlocked || a.UnlockedHardcore);
        int softPoints = session.Achievements.Where(a => a.Unlocked || a.UnlockedHardcore).Sum(a => a.Points);
        int hardUnlocked = session.Achievements.Count(a => a.UnlockedHardcore);
        int hardPoints2x = session.Achievements.Where(a => a.UnlockedHardcore).Sum(a => a.Points) * 2;
        int totalPoints2x = session.TotalPoints * 2;

        var metricsGrid = new Grid
        {
            ColumnDefinitions = new ColumnDefinitions("*,*"),
            ColumnSpacing = 10,
            Margin = new Thickness(0, 2, 0, 2)
        };
        metricsGrid.Children.Add(CreateDualMetricCard(
            DreamLoc.T("RaMetricSoftcore"),
            $"{softUnlocked}/{session.TotalCount} | {softPoints}/{session.TotalPoints} {DreamLoc.T("UnitPts")}",
            Color.Parse("#38BDF8")));
        var hardCard = CreateDualMetricCard(
            DreamLoc.T("RaMetricHardcore2x"),
            $"{hardUnlocked}/{session.TotalCount} | {hardPoints2x}/{totalPoints2x} {DreamLoc.T("UnitPts")}",
            Color.Parse("#FBBF24"));
        Grid.SetColumn(hardCard, 1);
        metricsGrid.Children.Add(hardCard);
        stack.Children.Add(metricsGrid);

        stack.Children.Add(new ProgressBar
        {
            Minimum = 0,
            Maximum = Math.Max(1, session.TotalCount),
            Value = session.UnlockedCount,
            Height = 7,
            CornerRadius = new CornerRadius(4)
        });

        Color amber = StormThemeBrushes.IsDark ? Color.Parse("#FACC15") : Color.Parse("#B45309");
        foreach (var ach in session.Achievements)
        {
            bool earned = ach.Unlocked || ach.UnlockedHardcore;
            Color badgeColor = ach.UnlockedHardcore ? amber : (ach.Unlocked ? Color.Parse("#10B981") : Color.Parse("#38BDF8"));
            var row = new Border
            {
                Padding = new Thickness(10, 7),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = new SolidColorBrush(Color.FromArgb(earned ? (byte)190 : (byte)70, badgeColor.R, badgeColor.G, badgeColor.B)),
                BorderThickness = new Thickness(1)
            };
            var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 10 };
            var col = new StackPanel { Spacing = 2 };
            col.Children.Add(new TextBlock { Text = ach.Title, FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, TextWrapping = TextWrapping.Wrap });
            col.Children.Add(new TextBlock { Text = ach.Description, FontSize = 10.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap });
            g.Children.Add(col);

            var right = new StackPanel { Spacing = 2, HorizontalAlignment = HorizontalAlignment.Right, VerticalAlignment = VerticalAlignment.Center };
            right.Children.Add(new TextBlock { Text = $"{ach.Points} {DreamLoc.T("UnitPts")}", FontSize = 11, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(amber), HorizontalAlignment = HorizontalAlignment.Right });
            right.Children.Add(new TextBlock { Text = ach.UnlockedHardcore ? DreamLoc.T("RaBadgeHardcore") : (ach.Unlocked ? DreamLoc.T("RaBadgeCasual") : DreamLoc.T("RaBadgeLocked")), FontSize = 9, FontWeight = FontWeight.Bold, Foreground = new SolidColorBrush(badgeColor), HorizontalAlignment = HorizontalAlignment.Right });
            g.Children.Add(right);
            Grid.SetColumn(right, 1);

            row.Child = g;
            stack.Children.Add(row);
        }
    }

    private void BuildSavesTab(StackPanel stack)
    {
        string key = !string.IsNullOrWhiteSpace(_rom.FileName) ? _rom.FileName : _rom.GameCode;
        string savPath = StormDreamPaths.GetSaveFilePath(key);
        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomFieldSavSave"), savPath));
        stack.Children.Add(CreateMetaRow(DreamLoc.T("RomFieldSavSize"), File.Exists(savPath) ? $"{new FileInfo(savPath).Length / 1024.0:0.1} {DreamLoc.T("UnitKb")}" : DreamLoc.T("RomSavNotCreated")));

        for (int i = 0; i < 10; i++)
        {
            int slot = i;
            string slotPath = StormDreamPaths.GetSaveStateFilePath(key, slot);
            string thumbPath = StormDreamPaths.GetSaveStateThumbnailPath(key, slot);
            bool exists = File.Exists(slotPath);
            var row = new Border
            {
                Padding = new Thickness(10, 6),
                CornerRadius = new CornerRadius(8),
                Background = StormThemeBrushes.RowSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1)
            };
            var g = new Grid { ColumnDefinitions = new ColumnDefinitions("Auto,78,*,Auto"), ColumnSpacing = 10 };

            var thumbBox = new Border
            {
                Width = 64,
                Height = 42,
                CornerRadius = new CornerRadius(6),
                Background = StormThemeBrushes.CardSurface,
                BorderBrush = StormThemeBrushes.SubtleBorder,
                BorderThickness = new Thickness(1),
                ClipToBounds = true,
                Child = new Image
                {
                    Stretch = Stretch.Uniform,
                    Source = File.Exists(thumbPath) ? BitmapHelper.LoadBitmapCached(thumbPath) : null
                }
            };
            g.Children.Add(thumbBox);

            var slotLbl = new TextBlock { Text = DreamLoc.Format("SlotNumberFmt", slot + 1), FontSize = 11.5, FontWeight = FontWeight.Bold, Foreground = StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center };
            g.Children.Add(slotLbl);
            Grid.SetColumn(slotLbl, 1);

            var dt = new TextBlock
            {
                Text = exists ? $"{new FileInfo(slotPath).Length / 1024.0:0.1} {DreamLoc.T("UnitKb")} | {File.GetLastWriteTime(slotPath):dd.MM.yyyy HH:mm}" : DreamLoc.T("SlotEmptyLabel"),
                FontSize = 11,
                Foreground = StormThemeBrushes.SecondaryText,
                VerticalAlignment = VerticalAlignment.Center,
                TextTrimming = TextTrimming.CharacterEllipsis
            };
            g.Children.Add(dt);
            Grid.SetColumn(dt, 2);

            if (exists)
            {
                var delBtn = new Button { Width = 28, Height = 28, Background = Brushes.Transparent, BorderThickness = new Thickness(0), Cursor = new Cursor(StandardCursorType.Hand), Content = new AuroraVectorIcon { Kind = AuroraIconKind.TrashClean, Size = 13 } };
                delBtn.Click += (_, _) =>
                {
                    try { File.Delete(slotPath); } catch { }
                    try { if (File.Exists(thumbPath)) File.Delete(thumbPath); } catch { }
                    LoadTab(3);
                };
                g.Children.Add(delBtn);
                Grid.SetColumn(delBtn, 3);
            }
            row.Child = g;
            stack.Children.Add(row);
        }
    }

    private static Border CreateDualMetricCard(string label, string value, Color accent)
    {
        var sp = new StackPanel { Spacing = 2 };
        sp.Children.Add(new TextBlock
        {
            Text = label,
            FontSize = 10,
            FontWeight = FontWeight.Bold,
            Foreground = new SolidColorBrush(accent)
        });
        sp.Children.Add(new TextBlock
        {
            Text = value,
            FontSize = 11.5,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText,
            TextTrimming = TextTrimming.CharacterEllipsis
        });
        return new Border
        {
            Padding = new Thickness(10, 7),
            CornerRadius = new CornerRadius(8),
            Background = StormThemeBrushes.BadgeFill(accent),
            BorderBrush = StormThemeBrushes.BadgeBorder(accent),
            BorderThickness = new Thickness(1),
            Child = sp
        };
    }

    private static Grid CreateMetaRow(string label, string val)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("190,*"), Margin = new Thickness(0, 2) };
        g.Children.Add(new TextBlock { Text = label, FontSize = 11, Foreground = StormThemeBrushes.SecondaryText });
        var vt = new TextBlock { Text = val, FontSize = 11, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText, TextTrimming = TextTrimming.CharacterEllipsis };
        g.Children.Add(vt);
        Grid.SetColumn(vt, 1);
        StormTooltipHelper.Apply(g, $"{label} {val}");
        return g;
    }

    private void BuildConfigTab(StackPanel stack)
    {
        var ui = StormDreamUiState.Instance;
        StormVideoFilter? pendingFilter = _rom.OverrideVideoFilter;
        DreamScaleMode? pendingScale = _rom.OverrideScaleMode;
        float? pendingFf = _rom.OverrideFastForwardMultiplier;
        bool? pendingRewind = _rom.OverrideRewindEnabled;

        stack.Children.Add(new TextBlock
        {
            Text = DreamLoc.T("NavSettings"),
            FontSize = 13,
            FontWeight = FontWeight.Bold,
            Foreground = StormThemeBrushes.PrimaryText
        });
        stack.Children.Add(new TextBlock
        {
            Text = _rom.GetCleanTitleBeforeYear(),
            FontSize = 11,
            Foreground = StormThemeBrushes.SecondaryText,
            TextWrapping = TextWrapping.Wrap,
            Margin = new Thickness(0, 0, 0, 6)
        });

        string globalLbl = $"{DreamLoc.T("NavSettings")} - {DreamLoc.T("SetHwAuto")}";

        ComboBox AddComboRow(string label, string[] items, int selectedIdx, Action<int> onPick, TextBlock? liveDesc = null, string? tip = null)
        {
            var rowStack = new StackPanel { Spacing = 3, Margin = new Thickness(0, 2) };
            var g = new Grid { ColumnDefinitions = new ColumnDefinitions("200,*"), ColumnSpacing = 8 };
            g.Children.Add(new TextBlock
            {
                Text = label,
                FontSize = 11.5,
                Foreground = StormThemeBrushes.SecondaryText,
                VerticalAlignment = VerticalAlignment.Center,
                TextWrapping = TextWrapping.Wrap
            });
            var cb = new ComboBox
            {
                ItemsSource = items,
                SelectedIndex = Math.Clamp(selectedIdx, 0, Math.Max(0, items.Length - 1)),
                HorizontalAlignment = HorizontalAlignment.Stretch,
                FontSize = 11.5
            };
            cb.SelectionChanged += (_, _) =>
            {
                if (cb.SelectedIndex >= 0) onPick(cb.SelectedIndex);
            };
            StormTooltipHelper.Apply(cb, tip ?? label, revealOnFocus: true);
            g.Children.Add(cb);
            Grid.SetColumn(cb, 1);
            rowStack.Children.Add(g);
            if (liveDesc != null)
            {
                liveDesc.Margin = new Thickness(208, 0, 0, 2);
                rowStack.Children.Add(liveDesc);
            }
            stack.Children.Add(rowStack);
            return cb;
        }

        string[] filterNames =
        [
            globalLbl,
            DreamLoc.T("FilterNearest"),
            DreamLoc.T("FilterBilinear"),
            DreamLoc.T("FilterLcdGrid"),
            DreamLoc.T("FilterRgbSubpixel"),
            DreamLoc.T("FilterXbrzLite"),
            DreamLoc.T("FilterCrtScanlines"),
            DreamLoc.T("FilterSharpBilinear"),
            DreamLoc.T("FilterFsr1"),
            DreamLoc.T("FilterFsr3")
        ];
        string[] filterDescs =
        [
            string.Empty,
            DreamLoc.T("FilterNearestDesc"),
            DreamLoc.T("FilterBilinearDesc"),
            DreamLoc.T("FilterLcdGridDesc"),
            DreamLoc.T("FilterRgbSubpixelDesc"),
            DreamLoc.T("FilterXbrzLiteDesc"),
            DreamLoc.T("FilterCrtScanlinesDesc"),
            DreamLoc.T("FilterSharpBilinearDesc"),
            DreamLoc.T("FilterFsr1Desc"),
            DreamLoc.T("FilterFsr3Desc")
        ];
        var filterDescLbl = new TextBlock { FontSize = 10.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap };
        int filterIdx = pendingFilter.HasValue ? (int)pendingFilter.Value + 1 : 0;
        filterDescLbl.Text = filterDescs[Math.Clamp(filterIdx, 0, filterDescs.Length - 1)];
        filterDescLbl.IsVisible = !string.IsNullOrEmpty(filterDescLbl.Text);
        ComboBox? filterCb = null;
        filterCb = AddComboRow(DreamLoc.T("SetVideoFilterLabel"), filterNames, filterIdx, idx =>
        {
            pendingFilter = idx == 0 ? null : (StormVideoFilter)(idx - 1);
            string desc = filterDescs[Math.Clamp(idx, 0, filterDescs.Length - 1)];
            filterDescLbl.Text = desc;
            filterDescLbl.IsVisible = !string.IsNullOrEmpty(desc);
            if (filterCb != null) StormTooltipHelper.Apply(filterCb, string.IsNullOrEmpty(desc) ? DreamLoc.T("SetVideoFilterLabel") : desc);
        }, filterDescLbl, string.IsNullOrEmpty(filterDescLbl.Text) ? DreamLoc.T("SetVideoFilterLabel") : filterDescLbl.Text);

        string[] aspectNames =
        [
            globalLbl,
            DreamLoc.T("SetAspectKeep"),
            DreamLoc.T("SetAspectInt"),
            DreamLoc.T("SetAspectStretch")
        ];
        string[] aspectDescs =
        [
            string.Empty,
            DreamLoc.T("SetAspectKeepDesc"),
            DreamLoc.T("SetAspectIntDesc"),
            DreamLoc.T("SetAspectStretchDesc")
        ];
        var aspectDescLbl = new TextBlock { FontSize = 10.5, Foreground = StormThemeBrushes.SecondaryText, TextWrapping = TextWrapping.Wrap };
        int aspectIdx = pendingScale.HasValue ? (int)pendingScale.Value + 1 : 0;
        aspectDescLbl.Text = aspectDescs[Math.Clamp(aspectIdx, 0, aspectDescs.Length - 1)];
        aspectDescLbl.IsVisible = !string.IsNullOrEmpty(aspectDescLbl.Text);
        ComboBox? aspectCb = null;
        aspectCb = AddComboRow(DreamLoc.T("SetAspectModeLabel"), aspectNames, aspectIdx, idx =>
        {
            pendingScale = idx == 0 ? null : (DreamScaleMode)(idx - 1);
            string desc = aspectDescs[Math.Clamp(idx, 0, aspectDescs.Length - 1)];
            aspectDescLbl.Text = desc;
            aspectDescLbl.IsVisible = !string.IsNullOrEmpty(desc);
            if (aspectCb != null) StormTooltipHelper.Apply(aspectCb, string.IsNullOrEmpty(desc) ? DreamLoc.T("SetAspectModeLabel") : desc);
        }, aspectDescLbl, string.IsNullOrEmpty(aspectDescLbl.Text) ? DreamLoc.T("SetAspectModeLabel") : aspectDescLbl.Text);

        float[] ffVals = [1.5f, 2.0f, 3.0f, 4.0f, 6.0f, 8.0f];
        string[] ffNames = [globalLbl, "1.5x", "2.0x", "3.0x", "4.0x", "6.0x", "8.0x"];
        int ffIdx = 0;
        if (pendingFf.HasValue)
        {
            int best = 0;
            float bestDiff = float.MaxValue;
            for (int i = 0; i < ffVals.Length; i++)
            {
                float d = Math.Abs(ffVals[i] - pendingFf.Value);
                if (d < bestDiff) { bestDiff = d; best = i; }
            }
            ffIdx = best + 1;
        }
        AddComboRow(DreamLoc.T("SetFastForwardLabel"), ffNames, ffIdx, idx =>
        {
            pendingFf = idx == 0 ? null : ffVals[Math.Clamp(idx - 1, 0, ffVals.Length - 1)];
        }, tip: DreamLoc.T("SetFastForwardLabel"));

        string[] rwNames = [globalLbl, DreamLoc.T("CommonEnabled"), DreamLoc.T("CommonDisabled")];
        int rwIdx = pendingRewind.HasValue ? (pendingRewind.Value ? 1 : 2) : 0;
        AddComboRow(DreamLoc.T("SetRewindEnable"), rwNames, rwIdx, idx =>
        {
            pendingRewind = idx == 0 ? null : (idx == 1);
        }, tip: DreamLoc.T("SetRewindEnable"));

        var btnRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10, Margin = new Thickness(0, 12, 0, 4) };
        var saveBtn = new AuroraVolumetricButton
        {
            IsHero = true,
            Height = 34,
            Padding = new Thickness(16, 4),
            Content = new TextBlock { Text = DreamLoc.T("SaveSettingsBtn"), FontSize = 12, FontWeight = FontWeight.Bold, Foreground = Brushes.White }
        };
        StormTooltipHelper.Apply(saveBtn, DreamLoc.T("SaveSettingsBtn"), revealOnFocus: true);
        saveBtn.Click += (_, _) =>
        {
            _rom.OverrideVideoFilter = pendingFilter;
            _rom.OverrideScaleMode = pendingScale;
            _rom.OverrideFastForwardMultiplier = pendingFf;
            _rom.OverrideRewindEnabled = pendingRewind;
            ui.Library.PersistCache();
            if (ui.IsEmulationActive && ui.Emulator.ActiveRom == _rom)
            {
                ui.Emulator.ApplySettings(ui.Settings, ui.Emulator.IsHardcoreMode);
            }
            ui.NotifyStatus(DreamLoc.T("SettingsSavedMsg"));
        };
        var resetBtn = new AuroraVolumetricButton
        {
            Height = 34,
            Padding = new Thickness(14, 4),
            Content = new TextBlock { Text = DreamLoc.T("SetResetKeysDefaultBtn"), FontSize = 12, FontWeight = FontWeight.SemiBold, Foreground = StormThemeBrushes.PrimaryText }
        };
        StormTooltipHelper.Apply(resetBtn, DreamLoc.T("SetResetKeysDefaultBtn"), revealOnFocus: true);
        resetBtn.Click += (_, _) =>
        {
            _rom.OverrideVideoFilter = null;
            _rom.OverrideScaleMode = null;
            _rom.OverrideFastForwardMultiplier = null;
            _rom.OverrideRewindEnabled = null;
            ui.Library.PersistCache();
            if (ui.IsEmulationActive && ui.Emulator.ActiveRom == _rom)
            {
                ui.Emulator.ApplySettings(ui.Settings, ui.Emulator.IsHardcoreMode);
            }
            ui.NotifyStatus(DreamLoc.T("SettingsSavedMsg"));
            LoadTab(4);
        };
        btnRow.Children.Add(saveBtn);
        btnRow.Children.Add(resetBtn);
        stack.Children.Add(btnRow);
    }
}
