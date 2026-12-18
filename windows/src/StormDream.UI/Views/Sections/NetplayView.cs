// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Controls;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Controls;
using Storm.AuroraFluid.Kit.Icons;
using StormDream.Core.Configuration;
using StormDream.Core.Native;
using StormDream.Core.Localization;
using StormDream.UI.Common;

namespace StormDream.UI.Views.Sections;

public class NetplayView : ScrollViewer
{
    private readonly TextBlock _titleBlock;
    private readonly TextBlock _linkStatusText;
    private readonly TextBlock _modeSummaryText;
    private readonly TextBlock _actionNoteText;
    private readonly ComboBox _cableCombo;
    private readonly AuroraNeonCheckBox _vmuPipCheck;

    public NetplayView()
    {
        Margin = new Thickness(16, 8, 16, 8);
        Padding = new Thickness(0, 0, 14, 0);

        var rootStack = new StackPanel { Spacing = 14 };
        rootStack.Children.Add(new UnifiedNetplay4ModeCard());

        var card = new AuroraGlassCard { Padding = new Thickness(18), SpotlightEnabled = true };
        var stack = new StackPanel { Spacing = 10 };

        var titleRow = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, VerticalAlignment = VerticalAlignment.Center };
        titleRow.Children.Add(new AuroraVectorIcon { Kind = AuroraIconKind.GamepadController, Size = 22, VerticalAlignment = VerticalAlignment.Center });
        _titleBlock = new TextBlock { Text = DreamLoc.T("MpSectionTitle"), FontSize = 15, FontWeight = FontWeight.Bold, TextWrapping = TextWrapping.Wrap };
        titleRow.Children.Add(_titleBlock);
        stack.Children.Add(titleRow);

        _linkStatusText = new TextBlock { FontSize = 12.5, FontWeight = FontWeight.SemiBold, TextWrapping = TextWrapping.Wrap };
        _modeSummaryText = new TextBlock { Text = DreamLoc.T("MpUiBannerDesc"), FontSize = 11.5, TextWrapping = TextWrapping.Wrap };
        _actionNoteText = new TextBlock { FontSize = 11.5, TextWrapping = TextWrapping.Wrap };
        stack.Children.Add(_linkStatusText);
        stack.Children.Add(_modeSummaryText);

        var s = StormDreamUiState.Instance.Settings;
        _cableCombo = new ComboBox
        {
            HorizontalAlignment = HorizontalAlignment.Right,
            MinWidth = 220,
            MaxWidth = 340,
            Width = 300,
            ItemsSource = new[] { "VGA 480p", "RGB SCART", "Composite" },
            SelectedIndex = Math.Clamp((int)s.CableType, 0, 2)
        };
        _cableCombo.SelectionChanged += (_, _) =>
        {
            if (_cableCombo.SelectedIndex < 0) return;
            StormDreamUiState.Instance.Settings.CableType = (StormDreamCableType)Math.Clamp(_cableCombo.SelectedIndex, 0, 2);
            StormDreamUiState.Instance.Emulator.ApplySettings(StormDreamUiState.Instance.Settings);
            StormDreamUiState.Instance.SaveSettings();
            RefreshData();
        };
        stack.Children.Add(CreateInputRow(DreamLoc.T("SetDreamCable"), _cableCombo));

        _vmuPipCheck = new AuroraNeonCheckBox { Label = DreamLoc.T("SetDreamVmuPip"), IsChecked = s.ShowVmuPip };
        _vmuPipCheck.IsCheckedChanged += (_, v) =>
        {
            StormDreamUiState.Instance.Settings.ShowVmuPip = v;
            StormDreamUiState.Instance.Emulator.ApplySettings(StormDreamUiState.Instance.Settings);
            StormDreamUiState.Instance.SaveSettings();
        };
        stack.Children.Add(_vmuPipCheck);

        var btnRow = new WrapPanel { Orientation = Orientation.Horizontal, Margin = new Thickness(0, 6, 0, 0) };
        btnRow.Children.Add(CreateBtn(AuroraIconKind.SaveSlotRibbon, DreamLoc.T("HudDiscNextBtn"), () =>
        {
            StormDreamUiState.Instance.Emulator.SwapNextDisc(0);
            _actionNoteText.Text = DreamLoc.T("HudDiscNextDone");
        }, isHero: true));
        btnRow.Children.Add(CreateBtn(AuroraIconKind.SpeedGauge, DreamLoc.T("HudInsertCoinBtn"), () =>
        {
            StormDreamUiState.Instance.Emulator.InsertCoin(0);
            _actionNoteText.Text = DreamLoc.T("HudInsertCoinDone");
        }));
        btnRow.Children.Add(CreateBtn(AuroraIconKind.SettingsCore, DreamLoc.T("NavSettings"), () =>
            StormDreamUiState.Instance.SetNavSection(NavSectionKind.Settings)));
        stack.Children.Add(btnRow);
        stack.Children.Add(_actionNoteText);

        card.Content = stack;
        rootStack.Children.Add(card);
        Content = rootStack;

        StormThemeBrushes.BindTheme(this, RefreshData);
        DreamLoc.LanguageChanged += _ => Dispatcher.UIThread.Post(RefreshData);
        RefreshData();
    }

    public void RefreshData()
    {
        if (!Dispatcher.UIThread.CheckAccess()) { Dispatcher.UIThread.Post(RefreshData); return; }
        var s = StormDreamUiState.Instance.Settings;
        _titleBlock.Text = DreamLoc.T("MpSectionTitle");
        _modeSummaryText.Text = DreamLoc.T("MpUiBannerDesc");
        _linkStatusText.Text = $"{s.CableType} | VMU Live LCD: {(s.ShowVmuPip ? "ON" : "OFF")}";
        _linkStatusText.Foreground = StormThemeBrushes.Accent;
    }

    private static Grid CreateInputRow(string labelText, Control inputCtrl)
    {
        var g = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto"), ColumnSpacing = 12 };
        g.Children.Add(new TextBlock { Text = labelText, FontSize = 11.5, Foreground = StormThemeBrushes.BodyText, VerticalAlignment = VerticalAlignment.Center, TextWrapping = TextWrapping.Wrap });
        g.Children.Add(inputCtrl);
        Grid.SetColumn(inputCtrl, 1);
        return g;
    }

    private AuroraVolumetricButton CreateBtn(AuroraIconKind icon, string text, Action onClick, bool isHero = false)
    {
        var btn = new AuroraVolumetricButton { IsHero = isHero, Height = 32, Padding = new Thickness(12, 2), Margin = new Thickness(0, 0, 8, 6) };
        var sp = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        sp.Children.Add(new AuroraVectorIcon { Kind = icon, Size = 14, VerticalAlignment = VerticalAlignment.Center });
        sp.Children.Add(new TextBlock { Text = text, FontSize = 11.5, FontWeight = FontWeight.SemiBold, Foreground = isHero ? Brushes.White : StormThemeBrushes.PrimaryText, VerticalAlignment = VerticalAlignment.Center });
        btn.Content = sp;
        btn.Click += (_, _) => onClick();
        return btn;
    }
}
