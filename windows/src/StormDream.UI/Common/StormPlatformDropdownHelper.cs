// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Collections.Concurrent;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Templates;
using Avalonia.Input;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using StormDream.Core.Native;

namespace StormDream.UI.Common;

public sealed class StormDropdownOptionItem
{
    public string Key { get; init; } = string.Empty;
    public string Label { get; init; } = string.Empty;
    public string IconFile { get; init; } = "ic_plat_all.png";
    public Bitmap? IconBitmap => StormPlatformDropdownHelper.LoadIconBitmap(IconFile);
}

public static class StormPlatformDropdownHelper
{
    private static readonly ConcurrentDictionary<string, Bitmap?> s_iconCache = new(StringComparer.OrdinalIgnoreCase);

    public static string GetPlatformIconFile(StormPlatform platform) => platform switch
    {
        StormPlatform.Dreamcast => "ic_plat_dreamcast.png",
        StormPlatform.Vmu => "ic_plat_vmu.png",
        StormPlatform.Naomi => "ic_plat_naomi.png",
        StormPlatform.Naomi2 => "ic_plat_naomi2.png",
        StormPlatform.Atomiswave => "ic_plat_atomiswave.png",
        StormPlatform.Hikaru => "ic_plat_hikaru.png",
        StormPlatform.SystemSp => "ic_plat_system_sp.png",
        _ => "ic_plat_all.png",
    };

    public static string GetRegionIconFile(string? regionCode) => (regionCode ?? string.Empty).Trim().ToUpperInvariant() switch
    {
        "" or "ALL" => "ic_reg_all.png",
        "US" or "USA" => "ic_reg_usa.png",
        "EU" or "EUR" or "EUROPE" => "ic_reg_eur.png",
        "JP" or "JPN" or "JAPAN" => "ic_reg_jpn.png",
        "WW" or "WORLD" or "WLD" => "ic_reg_ww.png",
        "BR" or "BRA" or "BRAZIL" => "ic_reg_bra.png",
        "KR" or "KOR" or "KOREA" => "ic_reg_kor.png",
        _ => "ic_reg_ww.png",
    };

    public static string GetSourceTeamIconFile(string? sourceKeyOrTeam)
    {
        string norm = (sourceKeyOrTeam ?? string.Empty).Trim().ToUpperInvariant();
        return norm switch
        {
            "" or "ALL" => "ic_src_all.png",
            "STORM_TEAM" or "STORM TEAM" => "ic_src_storm_team.png",
            "TRANSLATIONS" => "ic_cat_translations.png",
            "INSTALLED" => "ic_src_installed.png",
            _ => "ic_src_other_team.png",
        };
    }

    public static Bitmap? LoadIconBitmap(string? iconFile)
    {
        if (string.IsNullOrWhiteSpace(iconFile)) return null;
        return s_iconCache.GetOrAdd(iconFile, static name =>
        {
            try
            {
                var uri = new Uri($"avares://StormDream.UI/Assets/Icons/Dropdowns/{name}");
                using var stream = AssetLoader.Open(uri);
                return new Bitmap(stream);
            }
            catch
            {
                return null;
            }
        });
    }

    public static ComboBox CreateIconDropdown(double minWidth = 220, double maxWidth = 340)
    {
        return new ComboBox
        {
            MinWidth = minWidth,
            MaxWidth = maxWidth,
            Height = 36,
            VerticalAlignment = VerticalAlignment.Center,
            HorizontalAlignment = HorizontalAlignment.Left,
            Cursor = new Cursor(StandardCursorType.Hand),
            ItemTemplate = new FuncDataTemplate<StormDropdownOptionItem>((item, _) => BuildRow(item), supportsRecycling: true)
        };
    }

    private static Control BuildRow(StormDropdownOptionItem? item)
    {
        var row = new StackPanel
        {
            Orientation = Orientation.Horizontal,
            Spacing = 8,
            VerticalAlignment = VerticalAlignment.Center
        };
        if (item?.IconBitmap is { } bmp)
        {
            row.Children.Add(new Image
            {
                Source = bmp,
                Width = 18,
                Height = 18,
                Stretch = Stretch.Uniform,
                VerticalAlignment = VerticalAlignment.Center
            });
        }
        row.Children.Add(new TextBlock
        {
            Text = item?.Label ?? string.Empty,
            FontSize = 12,
            FontWeight = FontWeight.SemiBold,
            Foreground = StormThemeBrushes.PrimaryText,
            VerticalAlignment = VerticalAlignment.Center,
            TextTrimming = TextTrimming.CharacterEllipsis
        });
        return row;
    }
}
