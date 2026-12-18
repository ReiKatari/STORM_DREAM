// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Text.Json;
using StormDream.Core.Configuration;
using StormDream.Core.Localization;
using StormDream.Core.Native;
using StormDream.Core.Paths;

namespace StormDream.Core.Subsystems;

/// <summary>
/// Manages per-ROM Game Genie, Pro Action Rocky, and raw cheats and pushes them into storm_dream_core.dll.
/// </summary>
public sealed class DreamCheatService
{
    private readonly List<DreamCheatEntry> _cheats = [];
    private readonly object _lock = new();

    public IReadOnlyList<DreamCheatEntry> Cheats
    {
        get
        {
            lock (_lock) return _cheats.ToList();
        }
    }

    public void LoadCheatsForRom(string romKey)
    {
        if (string.IsNullOrWhiteSpace(romKey)) return;
        string path = StormDreamPaths.GetCheatsFilePath(romKey);
        lock (_lock)
        {
            _cheats.Clear();
            if (File.Exists(path))
            {
                try
                {
                    string json = File.ReadAllText(path);
                    var items = JsonSerializer.Deserialize(json, DreamJsonContext.Default.ListDreamCheatEntry);
                    if (items != null) _cheats.AddRange(items);
                }
                catch
                {
                }
            }
        }
    }

    public void SaveCheatsForRom(string romKey)
    {
        if (string.IsNullOrWhiteSpace(romKey)) return;
        try
        {
            Directory.CreateDirectory(StormDreamPaths.CheatsDirectory);
            string path = StormDreamPaths.GetCheatsFilePath(romKey);
            lock (_lock)
            {
                string json = JsonSerializer.Serialize(_cheats, DreamJsonContext.Default.ListDreamCheatEntry);
                File.WriteAllText(path, json);
            }
        }
        catch
        {
        }
    }

    public void AddCheat(DreamCheatEntry entry, string romKey)
    {
        lock (_lock) _cheats.Add(entry);
        SaveCheatsForRom(romKey);
    }

    public void ToggleCheat(int index, string romKey)
    {
        lock (_lock)
        {
            if (index >= 0 && index < _cheats.Count)
            {
                _cheats[index].Enabled = !_cheats[index].Enabled;
            }
        }
        SaveCheatsForRom(romKey);
    }

    public void RemoveCheat(int index, string romKey)
    {
        lock (_lock)
        {
            if (index >= 0 && index < _cheats.Count)
            {
                _cheats.RemoveAt(index);
            }
        }
        SaveCheatsForRom(romKey);
    }

    public void ApplyToNative(nint nativeCtx, bool cheatsAllowed = true)
    {
        if (nativeCtx == nint.Zero || !NativeCoreBindings.IsAvailable) return;

        NativeCoreBindings.storm_dream_cheats_clear(nativeCtx);
        if (!cheatsAllowed) return;

        List<DreamCheatEntry> snapshot;
        lock (_lock) snapshot = _cheats.Where(c => c.Enabled).ToList();

        foreach (var cheat in snapshot)
        {
            if (!string.IsNullOrWhiteSpace(cheat.Code))
            {
                NativeCoreBindings.storm_dream_cheat_add(
                    nativeCtx,
                    string.IsNullOrWhiteSpace(cheat.Name) ? DreamLoc.T("CheatDefaultName") : cheat.Name,
                    cheat.Code,
                    1);
            }
        }
    }
}
