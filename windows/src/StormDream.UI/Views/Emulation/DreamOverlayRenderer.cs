// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using SkiaSharp;
using StormDream.Core.Configuration;
using StormDream.Core.Native;

namespace StormDream.UI.Views.Emulation;

public sealed record ButtonStylePalette(
    string DisplayName,
    SKColor DeckFill,
    SKColor DpadColor,
    SKColor ButtonAFill,
    SKColor ButtonBFill,
    SKColor TriggerFill,
    SKColor StartSelectFill,
    SKColor GlyphColor,
    SKColor GlowColor
);

public readonly record struct OverlayHitbox(StormKeyMask Key, Rect Bounds, bool IsTurbo = false, int TargetPlayer = 0);

/// <summary>
/// Per-System Overlay & Interactive Button Deck renderer using SkiaSharp.
/// Renders selectable bezel/deck styles and authentic Dreamcast / 6-button Arcade / VMU action controls.
/// </summary>
public static class DreamOverlayRenderer
{
    public static ButtonStylePalette GetButtonPalette(OverlayButtonStyle style) => style switch
    {
        OverlayButtonStyle.DreamcastSwirl => new("Dreamcast Swirl", new SKColor(28, 24, 24, 155), SKColor.Parse("#1F232B"), SKColor.Parse("#DC2626"), SKColor.Parse("#2563EB"), SKColor.Parse("#EA580C"), SKColor.Parse("#4B5563"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#EA580C")),
        OverlayButtonStyle.SportsBlack => new("Sega Sports Black", new SKColor(15, 23, 42, 165), SKColor.Parse("#1E293B"), SKColor.Parse("#EF4444"), SKColor.Parse("#3B82F6"), SKColor.Parse("#EA580C"), SKColor.Parse("#334155"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#F97316")),
        OverlayButtonStyle.VmuEmerald => new("VMU Emerald", new SKColor(6, 78, 59, 155), SKColor.Parse("#064E3B"), SKColor.Parse("#10B981"), SKColor.Parse("#34D399"), SKColor.Parse("#059669"), SKColor.Parse("#047857"), SKColor.Parse("#ECFDF5"), SKColor.Parse("#34D399")),
        OverlayButtonStyle.NaomiArcade => new("NAOMI Arcade", new SKColor(23, 37, 84, 155), SKColor.Parse("#0F172A"), SKColor.Parse("#2563EB"), SKColor.Parse("#3B82F6"), SKColor.Parse("#F59E0B"), SKColor.Parse("#1E40AF"), SKColor.Parse("#EFF6FF"), SKColor.Parse("#60A5FA")),
        OverlayButtonStyle.AtomiswaveBlue => new("Atomiswave Blue", new SKColor(12, 42, 74, 155), SKColor.Parse("#0F172A"), SKColor.Parse("#0284C7"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#F59E0B"), SKColor.Parse("#1E293B"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#38BDF8")),
        OverlayButtonStyle.HikaruGold => new("Hikaru Gold", new SKColor(69, 26, 3, 155), SKColor.Parse("#1C1917"), SKColor.Parse("#D97706"), SKColor.Parse("#F59E0B"), SKColor.Parse("#EF4444"), SKColor.Parse("#78350F"), SKColor.Parse("#FFFBEB"), SKColor.Parse("#FACC15")),
        OverlayButtonStyle.StormNeon => new("STORM NEON", new SKColor(14, 16, 32, 150), SKColor.Parse("#1E293B"), SKColor.Parse("#6366F1"), SKColor.Parse("#8B5CF6"), SKColor.Parse("#06B6D4"), SKColor.Parse("#334155"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#22D3EE")),
        OverlayButtonStyle.MatteDark => new("Matte Dark", new SKColor(18, 20, 26, 165), SKColor.Parse("#272A35"), SKColor.Parse("#323644"), SKColor.Parse("#323644"), SKColor.Parse("#272A35"), SKColor.Parse("#1F222D"), SKColor.Parse("#E2E8F0"), SKColor.Parse("#94A3B8")),
        OverlayButtonStyle.CrystalGlass => new("Crystal Glass", new SKColor(255, 255, 255, 90), new SKColor(226, 232, 240, 135), new SKColor(56, 189, 248, 150), new SKColor(168, 85, 247, 150), new SKColor(203, 213, 225, 135), new SKColor(148, 163, 184, 135), SKColor.Parse("#FFFFFF"), SKColor.Parse("#38BDF8")),
        OverlayButtonStyle.Cyberpunk => new("Cyberpunk", new SKColor(16, 12, 28, 160), SKColor.Parse("#1F1A38"), SKColor.Parse("#FCEE09"), SKColor.Parse("#FF007F"), SKColor.Parse("#00F0FF"), SKColor.Parse("#312E81"), SKColor.Parse("#0B0A10"), SKColor.Parse("#FF007F")),
        OverlayButtonStyle.Sakura => new("Sakura", new SKColor(80, 28, 52, 145), SKColor.Parse("#FBCFE8"), SKColor.Parse("#F472B6"), SKColor.Parse("#EC4899"), SKColor.Parse("#F9A8D4"), SKColor.Parse("#9D174D"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#F472B6")),
        OverlayButtonStyle.CrimsonGold => new("Crimson Gold", new SKColor(85, 16, 16, 160), SKColor.Parse("#27272A"), SKColor.Parse("#D4AF37"), SKColor.Parse("#D4AF37"), SKColor.Parse("#B45309"), SKColor.Parse("#52525B"), SKColor.Parse("#18181B"), SKColor.Parse("#FACC15")),
        OverlayButtonStyle.EmeraldMint => new("Emerald Mint", new SKColor(20, 83, 45, 150), SKColor.Parse("#15803D"), SKColor.Parse("#BEF264"), SKColor.Parse("#4ADE80"), SKColor.Parse("#22C55E"), SKColor.Parse("#166534"), SKColor.Parse("#052E16"), SKColor.Parse("#84CC16")),
        OverlayButtonStyle.MinimalBlack => new("Minimal Black", new SKColor(12, 13, 18, 170), SKColor.Parse("#1F222A"), SKColor.Parse("#2D323E"), SKColor.Parse("#2D323E"), SKColor.Parse("#374151"), SKColor.Parse("#181A20"), SKColor.Parse("#F8FAFC"), SKColor.Parse("#E2E8F0")),
        OverlayButtonStyle.SmokedGlass => new("Smoked Glass", new SKColor(31, 41, 55, 125), new SKColor(75, 85, 99, 165), new SKColor(107, 114, 128, 175), new SKColor(107, 114, 128, 175), new SKColor(55, 65, 81, 165), new SKColor(31, 41, 55, 170), SKColor.Parse("#F3F4F6"), SKColor.Parse("#9CA3AF")),
        OverlayButtonStyle.StudioCyan => new("Studio Cyan", new SKColor(15, 23, 42, 155), SKColor.Parse("#1E293B"), SKColor.Parse("#06B6D4"), SKColor.Parse("#38BDF8"), SKColor.Parse("#0EA5E9"), SKColor.Parse("#334155"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#22D3EE")),
        _ => new("STORM NEON", new SKColor(14, 16, 32, 150), SKColor.Parse("#1E293B"), SKColor.Parse("#6366F1"), SKColor.Parse("#8B5CF6"), SKColor.Parse("#06B6D4"), SKColor.Parse("#334155"), SKColor.Parse("#FFFFFF"), SKColor.Parse("#22D3EE")),
    };

    public static List<OverlayHitbox> ComputeHitboxes(int width, int height, SystemOverlayProfile profile, StormPlatform platform = StormPlatform.None)
    {
        var boxes = new List<OverlayHitbox>();
        if (!profile.ShowControlsDeck || width < 120 || height < 120) return boxes;

        double s = Math.Clamp(profile.Scale, 0.5, 2.0);
        double deckH = Math.Clamp(height * 0.22 * s, 82, 175);
        double cy = height - deckH * 0.52;

        // D-Pad on left
        double dpadR = Math.Clamp(deckH * 0.32, 24, 48);
        double dpadCx = Math.Clamp(width * 0.085, dpadR + 14, 128);
        double arm = dpadR * 0.72;
        boxes.Add(new(StormKeyMask.Up, new Rect(dpadCx - arm * 0.5, cy - dpadR, arm, arm)));
        boxes.Add(new(StormKeyMask.Down, new Rect(dpadCx - arm * 0.5, cy + dpadR - arm, arm, arm)));
        boxes.Add(new(StormKeyMask.Left, new Rect(dpadCx - dpadR, cy - arm * 0.5, arm, arm)));
        boxes.Add(new(StormKeyMask.Right, new Rect(dpadCx + dpadR - arm, cy - arm * 0.5, arm, arm)));

        bool isArcade = platform is StormPlatform.Naomi or StormPlatform.Naomi2
            or StormPlatform.Atomiswave or StormPlatform.Hikaru or StormPlatform.SystemSp;
        bool isVmu = platform == StormPlatform.Vmu;

        double abBaseX = width - Math.Clamp(width * 0.125, 118, 195);
        double topRowY = cy - dpadR;

        if (isVmu)
        {
            double btnR = Math.Clamp(deckH * 0.19, 15, 28);
            double spacingFactor = Math.Clamp(profile.AbSpacingPercent, 95, 200) / 100.0;
            double distX = btnR * (profile.SeparateABButtons ? 2.55 : 2.30) * spacingFactor;
            double bCx = abBaseX - distX * 0.55;
            double aCx = abBaseX + distX * 0.45;
            double bCy = cy + btnR * 0.34;
            double aCy = cy - btnR * 0.34;
            boxes.Add(new(StormKeyMask.B, new Rect(bCx - btnR, bCy - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.A, new Rect(aCx - btnR, aCy - btnR, btnR * 2, btnR * 2)));
            topRowY = Math.Min(bCy, aCy) - btnR;

            double auxW = Math.Clamp(64 * s, 48, 88);
            double auxH = Math.Clamp(22 * s, 18, 28);
            double auxY = Math.Max(8, Math.Min(topRowY - auxH - 8, cy - dpadR - auxH - 8));
            boxes.Add(new(StormKeyMask.VmuMode, new Rect(18, auxY, auxW, auxH)));
            boxes.Add(new(StormKeyMask.VmuSleep, new Rect(width - auxW - 18, auxY, auxW, auxH)));
        }
        else if (isArcade)
        {
            double btnR = Math.Clamp(deckH * 0.145, 13, 23);
            double colStep = btnR * 2.30;
            double rowStep = btnR * 2.25;
            double topY = cy - rowStep * 0.5;
            double botY = cy + rowStep * 0.5;
            double c0 = abBaseX - colStep;
            double c1 = abBaseX;
            double c2 = abBaseX + colStep;
            boxes.Add(new(StormKeyMask.X, new Rect(c0 - btnR, topY - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.Y, new Rect(c1 - btnR, topY - btnR, btnR * 2, btnR * 2)));
            if (platform != StormPlatform.Atomiswave)
            {
                boxes.Add(new(StormKeyMask.Z, new Rect(c2 - btnR, topY - btnR, btnR * 2, btnR * 2)));
            }
            boxes.Add(new(StormKeyMask.A, new Rect(c0 - btnR, botY - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.B, new Rect(c1 - btnR, botY - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.C, new Rect(c2 - btnR, botY - btnR, btnR * 2, btnR * 2)));
            topRowY = topY - btnR;

            if (profile.ShowTurboButtons)
            {
                double tR = Math.Clamp(btnR * 0.72, 10, 17);
                double ty = Math.Max(8 + tR, topRowY - tR - 6);
                boxes.Add(new(StormKeyMask.A, new Rect(c0 - tR, ty - tR, tR * 2, tR * 2), IsTurbo: true));
                boxes.Add(new(StormKeyMask.B, new Rect(c1 - tR, ty - tR, tR * 2, tR * 2), IsTurbo: true));
                topRowY = ty - tR;
            }

            double pillW = Math.Clamp(44 * s, 36, 62);
            double pillH = Math.Clamp(18 * s, 15, 24);
            double auxY = Math.Max(8, Math.Min(topRowY - pillH - 8, cy - dpadR - pillH - 8));
            boxes.Add(new(StormKeyMask.Coin, new Rect(16, auxY, pillW, pillH)));
            boxes.Add(new(StormKeyMask.Start, new Rect(16 + pillW + 6, auxY, pillW, pillH), TargetPlayer: 0));
            boxes.Add(new(StormKeyMask.Start, new Rect(16 + (pillW + 6) * 2, auxY, pillW, pillH), TargetPlayer: 1));
            boxes.Add(new(StormKeyMask.Test, new Rect(width - pillW * 2 - 22, auxY, pillW, pillH)));
            boxes.Add(new(StormKeyMask.Service, new Rect(width - pillW - 16, auxY, pillW, pillH)));
        }
        else
        {
            // Dreamcast 4-button diamond (Y top, X left, B right, A bottom) + L, R, START, DISC
            double btnR = Math.Clamp(deckH * 0.155, 13, 24);
            double dx = btnR * 2.15;
            double dy = btnR * 1.95;
            boxes.Add(new(StormKeyMask.Y, new Rect(abBaseX - btnR, cy - dy - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.X, new Rect(abBaseX - dx - btnR, cy - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.B, new Rect(abBaseX + dx - btnR, cy - btnR, btnR * 2, btnR * 2)));
            boxes.Add(new(StormKeyMask.A, new Rect(abBaseX - btnR, cy + dy - btnR, btnR * 2, btnR * 2)));
            topRowY = cy - dy - btnR;

            if (profile.ShowTurboButtons)
            {
                double tR = Math.Clamp(btnR * 0.72, 10, 17);
                double ty = Math.Max(8 + tR, topRowY - tR - 6);
                boxes.Add(new(StormKeyMask.B, new Rect(abBaseX - tR - tR * 1.4, ty - tR, tR * 2, tR * 2), IsTurbo: true));
                boxes.Add(new(StormKeyMask.A, new Rect(abBaseX + tR * 0.4, ty - tR, tR * 2, tR * 2), IsTurbo: true));
                topRowY = ty - tR;
            }

            double pillW = Math.Clamp(54 * s, 42, 76);
            double pillH = Math.Clamp(19 * s, 15, 25);
            double auxY = Math.Max(8, Math.Min(topRowY - pillH - 8, cy - dpadR - pillH - 8));
            boxes.Add(new(StormKeyMask.L, new Rect(18, auxY, pillW, pillH)));
            boxes.Add(new(StormKeyMask.DiscNext, new Rect(18 + pillW + 8, auxY, pillW, pillH)));
            boxes.Add(new(StormKeyMask.R, new Rect(width - pillW - 18, auxY, pillW, pillH)));
            boxes.Add(new(StormKeyMask.Start, new Rect(Math.Min(width - pillW - 14, abBaseX - pillW * 0.5), height - pillH - 8, pillW, pillH)));
        }

        return boxes;
    }

    public static WriteableBitmap RenderOverlayBitmap(
        int width,
        int height,
        Rect screenRect,
        StormPlatform platform,
        SystemOverlayProfile profile,
        uint pressedMask,
        uint pressedTurboMask = 0,
        bool hideControlsDeck = false)
    {
        int w = Math.Max(64, width);
        int h = Math.Max(64, height);
        var wb = new WriteableBitmap(new PixelSize(w, h), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);

        using var locked = wb.Lock();
        var info = new SKImageInfo(w, h, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColors.Transparent);

        byte alpha = (byte)Math.Clamp((int)(profile.Opacity * 255f), 25, 255);
        var pal = GetButtonPalette(profile.ButtonStyle);

        // 1. Optional LCD Bezel Frame Overlay around screenRect
        DrawBezelOverlay(canvas, screenRect, profile.OverlayLayout, pal, alpha);

        // 2. Interactive / Live Status Button Deck
        if (!hideControlsDeck && profile.ShowControlsDeck)
        {
            var hitboxes = ComputeHitboxes(w, h, profile, platform);
            DrawButtonDeck(canvas, w, h, profile, pal, hitboxes, pressedMask, alpha, platform, pressedTurboMask);
        }

        canvas.Flush();
        return wb;
    }

    public static WriteableBitmap RenderPreviewBitmap(int width, int height, StormPlatform platform, SystemOverlayProfile profile)
    {
        var wb = new WriteableBitmap(new PixelSize(width, height), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);
        using var locked = wb.Lock();
        var info = new SKImageInfo(width, height, SKColorType.Bgra8888, SKAlphaType.Premul);
        using var surface = SKSurface.Create(info, locked.Address, locked.RowBytes);
        var canvas = surface.Canvas;
        canvas.Clear(SKColor.Parse("#0B0D16"));

        var pal = GetButtonPalette(profile.ButtonStyle);
        var screenRect = new Rect(18, 10, width - 36, height * 0.50);
        DrawBezelOverlay(canvas, screenRect, profile.OverlayLayout, pal, 240);

        if (profile.ShowControlsDeck)
        {
            var miniProfile = new SystemOverlayProfile
            {
                OverlayLayout = profile.OverlayLayout,
                ButtonStyle = profile.ButtonStyle,
                Opacity = profile.Opacity,
                Scale = 0.72f,
                ShowControlsDeck = true,
                ShowPlatformActions = profile.ShowPlatformActions,
                SeparateABButtons = profile.SeparateABButtons,
                AbSpacingPercent = profile.AbSpacingPercent
            };
            var hitboxes = ComputeHitboxes(width, height, miniProfile, platform);
            DrawButtonDeck(canvas, width, height, miniProfile, pal, hitboxes, (uint)(StormKeyMask.A | StormKeyMask.Right), 240, platform);
        }

        canvas.Flush();
        return wb;
    }

    private static void DrawBezelOverlay(SKCanvas canvas, Rect screenRect, OverlayBezelStyle style, ButtonStylePalette pal, byte alpha)
    {
        if (style == OverlayBezelStyle.None) return;

        var r = new SKRect((float)screenRect.X - 4, (float)screenRect.Y - 4, (float)screenRect.Right + 4, (float)screenRect.Bottom + 4);
        var rr = new SKRoundRect(r, 8f, 8f);

        using var stroke = new SKPaint
        {
            Style = SKPaintStyle.Stroke,
            StrokeWidth = style is OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.CyberGrid ? 2.4f : 1.5f,
            Color = (style is OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.CyberGrid ? pal.GlowColor : SKColor.Parse("#94A3B8")).WithAlpha(alpha),
            IsAntialias = true
        };
        canvas.DrawRoundRect(rr, stroke);

        if (style == OverlayBezelStyle.StormNeonDeck)
        {
            using var glow = new SKPaint
            {
                Style = SKPaintStyle.Stroke,
                StrokeWidth = 4f,
                Color = pal.GlowColor.WithAlpha((byte)(alpha / 3)),
                MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 5f),
                IsAntialias = true
            };
            canvas.DrawRoundRect(rr, glow);
        }
        else if (style == OverlayBezelStyle.CyberGrid)
        {
            using var cornerPaint = new SKPaint { Color = pal.GlowColor.WithAlpha(alpha), StrokeWidth = 3f, IsAntialias = true };
            float cl = 14f;
            canvas.DrawLine(r.Left, r.Top, r.Left + cl, r.Top, cornerPaint);
            canvas.DrawLine(r.Left, r.Top, r.Left, r.Top + cl, cornerPaint);
            canvas.DrawLine(r.Right - cl, r.Top, r.Right, r.Top, cornerPaint);
            canvas.DrawLine(r.Right, r.Top, r.Right, r.Top + cl, cornerPaint);
            canvas.DrawLine(r.Left, r.Bottom, r.Left + cl, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Left, r.Bottom - cl, r.Left, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Right - cl, r.Bottom, r.Right, r.Bottom, cornerPaint);
            canvas.DrawLine(r.Right, r.Bottom - cl, r.Right, r.Bottom, cornerPaint);
        }
    }

    private static void DrawButtonDeck(
        SKCanvas canvas,
        int w,
        int h,
        SystemOverlayProfile profile,
        ButtonStylePalette pal,
        List<OverlayHitbox> hitboxes,
        uint pressedMask,
        byte alpha,
        StormPlatform platform,
        uint pressedTurboMask = 0)
    {
        if (profile.OverlayLayout is OverlayBezelStyle.GlassDeck or OverlayBezelStyle.StormNeonDeck or OverlayBezelStyle.RetroPlastic)
        {
            float deckH = (float)Math.Clamp(h * 0.19 * profile.Scale, 60, 150);
            var deckRect = new SKRect(10, h - deckH - 4, w - 10, h - 4);
            var deckColor = pal.DeckFill.WithAlpha((byte)Math.Clamp((int)(pal.DeckFill.Alpha * (alpha / 255f)), 25, 210));
            using var deckPaint = new SKPaint { Color = deckColor, IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(deckRect, 14f), deckPaint);

            using var rim = new SKPaint
            {
                Style = SKPaintStyle.Stroke,
                StrokeWidth = 1.2f,
                Color = pal.GlowColor.WithAlpha((byte)(alpha * 0.45)),
                IsAntialias = true
            };
            canvas.DrawRoundRect(new SKRoundRect(deckRect, 14f), rim);
        }

        foreach (var box in hitboxes)
        {
            var r = new SKRect((float)box.Bounds.X, (float)box.Bounds.Y, (float)box.Bounds.Right, (float)box.Bounds.Bottom);
            if (box.IsTurbo)
            {
                bool tPressed = (pressedTurboMask & (uint)box.Key) != 0;
                SKColor tFill = tPressed ? pal.GlowColor : SKColor.Parse("#D97706");
                string tLabel = box.Key == StormKeyMask.A ? "TA" : "TB";
                DrawRoundButton(canvas, r.MidX, r.MidY, r.Width * 0.46f, tFill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), tLabel, tPressed, pal.GlowColor);
                continue;
            }

            bool pressed = (pressedMask & (uint)box.Key) != 0;

            if (box.Key is StormKeyMask.A or StormKeyMask.B or StormKeyMask.X or StormKeyMask.Y or StormKeyMask.C or StormKeyMask.Z)
            {
                SKColor fill = box.Key switch
                {
                    StormKeyMask.A => pal.ButtonAFill,
                    StormKeyMask.B => pal.ButtonBFill,
                    StormKeyMask.X or StormKeyMask.Z => pal.TriggerFill,
                    _ => pal.StartSelectFill,
                };
                if (pressed) fill = pal.GlowColor;
                string label = box.Key switch
                {
                    StormKeyMask.A => "A",
                    StormKeyMask.B => "B",
                    StormKeyMask.X => "X",
                    StormKeyMask.Y => "Y",
                    StormKeyMask.C => "C",
                    _ => "Z",
                };
                DrawRoundButton(canvas, r.MidX, r.MidY, r.Width * 0.46f, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
            }
            else if (box.Key is StormKeyMask.Start or StormKeyMask.Power)
            {
                SKColor fill = pressed ? pal.GlowColor : pal.StartSelectFill;
                bool isArc = platform is StormPlatform.Naomi or StormPlatform.Naomi2 or StormPlatform.Atomiswave or StormPlatform.Hikaru or StormPlatform.SystemSp;
                string label = box.Key == StormKeyMask.Power ? "PWR" : (box.TargetPlayer == 1 ? "2P" : (isArc ? "1P" : "START"));
                DrawPillButton(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
            }
            else if (box.Key is StormKeyMask.L or StormKeyMask.R or StormKeyMask.Coin or StormKeyMask.Test or StormKeyMask.Service or StormKeyMask.DiscNext or StormKeyMask.VmuMode or StormKeyMask.VmuSleep)
            {
                SKColor fill = pressed ? pal.GlowColor : pal.TriggerFill;
                string label = box.Key switch
                {
                    StormKeyMask.L => "L",
                    StormKeyMask.R => "R",
                    StormKeyMask.Test => "TEST",
                    StormKeyMask.Service => "SVC",
                    StormKeyMask.DiscNext => "DISC",
                    StormKeyMask.VmuMode => "MODE",
                    StormKeyMask.VmuSleep => "SLEEP",
                    _ => "COIN",
                };
                DrawPillButton(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), label, pressed, pal.GlowColor);
            }
            else
            {
                SKColor fill = pressed ? pal.GlowColor : pal.DpadColor;
                string arrow = box.Key switch
                {
                    StormKeyMask.Up => "^",
                    StormKeyMask.Down => "v",
                    StormKeyMask.Left => "<",
                    _ => ">",
                };
                DrawDpadSegment(canvas, r, fill.WithAlpha(alpha), pal.GlyphColor.WithAlpha(alpha), arrow, pressed);
            }
        }
    }

    private static void DrawRoundButton(SKCanvas canvas, float cx, float cy, float radius, SKColor fill, SKColor glyphCol, string text, bool pressed, SKColor glow)
    {
        if (pressed)
        {
            using var gp = new SKPaint { Color = glow.WithAlpha(160), MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 6f), IsAntialias = true };
            canvas.DrawCircle(cx, cy, radius + 3f, gp);
        }
        using (var p = new SKPaint
        {
            Shader = SKShader.CreateRadialGradient(new SKPoint(cx - radius * 0.25f, cy - radius * 0.25f), radius * 1.3f, [fill, new SKColor((byte)(fill.Red * 0.65), (byte)(fill.Green * 0.65), (byte)(fill.Blue * 0.65), fill.Alpha)], SKShaderTileMode.Clamp),
            IsAntialias = true
        })
        {
            canvas.DrawCircle(cx, cy, radius, p);
        }
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = 1.4f, Color = new SKColor((byte)(255), (byte)(255), (byte)(255), (byte)(140)), IsAntialias = true };
        canvas.DrawCircle(cx, cy, radius, border);

        using var tf = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Max(10f, radius * 0.92f));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        float textY = cy - (fm.Ascent + fm.Descent) * 0.5f;
        canvas.DrawText(text, cx, textY, SKTextAlign.Center, font, tp);
    }

    private static void DrawPillButton(SKCanvas canvas, SKRect rect, SKColor fill, SKColor glyphCol, string text, bool pressed, SKColor glow)
    {
        if (pressed)
        {
            using var gp = new SKPaint { Color = glow.WithAlpha(150), MaskFilter = SKMaskFilter.CreateBlur(SKBlurStyle.Normal, 5f), IsAntialias = true };
            canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), gp);
        }
        using var p = new SKPaint { Color = fill, IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), p);
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = 1.1f, Color = new SKColor((byte)(255), (byte)(255), (byte)(255), (byte)(130)), IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, rect.Height * 0.5f), border);

        using var tf = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Clamp(rect.Height * 0.56f, 8.5f, 12f));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        float textY = rect.MidY - (fm.Ascent + fm.Descent) * 0.5f;
        canvas.DrawText(text, rect.MidX, textY, SKTextAlign.Center, font, tp);
    }

    private static void DrawDpadSegment(SKCanvas canvas, SKRect rect, SKColor fill, SKColor glyphCol, string arrow, bool pressed)
    {
        using var p = new SKPaint { Color = fill, IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, 5f), p);
        using var border = new SKPaint { Style = SKPaintStyle.Stroke, StrokeWidth = pressed ? 1.6f : 1.0f, Color = new SKColor((byte)(255), (byte)(255), (byte)(255), (byte)(110)), IsAntialias = true };
        canvas.DrawRoundRect(new SKRoundRect(rect, 5f), border);

        using var tf = SKTypeface.FromFamilyName("Segoe UI", SKFontStyleWeight.Bold, SKFontStyleWidth.Normal, SKFontStyleSlant.Upright);
        using var font = new SKFont(tf, Math.Clamp(rect.Height * 0.56f, 9f, 13f));
        using var tp = new SKPaint { Color = glyphCol, IsAntialias = true };
        var fm = font.Metrics;
        float textY = rect.MidY - (fm.Ascent + fm.Descent) * 0.5f;
        canvas.DrawText(arrow, rect.MidX, textY, SKTextAlign.Center, font, tp);
    }
}
