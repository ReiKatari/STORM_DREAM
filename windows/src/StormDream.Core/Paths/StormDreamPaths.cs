// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

namespace StormDream.Core.Paths;

/// <summary>
/// Resolves user data directories for STORM DREAM (%APPDATA%\STORM_DREAM or portable mode).
/// </summary>
public static class StormDreamPaths
{
    private const string AppFolderName = "STORM_DREAM";
    private const string PortableMarkerFileName = "portable.txt";

    private static readonly Lazy<string> s_rootDirectory = new(ResolveRootDirectory);

    public static string RootDirectory => s_rootDirectory.Value;
    public static string SettingsFilePath => Path.Combine(RootDirectory, "settings.json");

    public static string RomsDirectory => Path.Combine(RootDirectory, "roms");
    public static string SavesDirectory => Path.Combine(RootDirectory, "saves");
    public static string StatesDirectory => Path.Combine(RootDirectory, "states");
    public static string BiosDirectory => Path.Combine(RootDirectory, "bios");
    public static string PatchesDirectory => Path.Combine(RootDirectory, "patches");
    public static string CheatsDirectory => Path.Combine(RootDirectory, "cheats");
    public static string ConfigDirectory => Path.Combine(RootDirectory, "config");
    public static string CacheDirectory => Path.Combine(RootDirectory, "cache");
    public static string CoversDirectory => Path.Combine(CacheDirectory, "covers");
    public static string SgwStreamCacheDirectory => Path.Combine(CacheDirectory, "sgw_stream_cache");
    public static string ScreenshotsDirectory => Path.Combine(RootDirectory, "screenshots");
    public static string LogsDirectory => Path.Combine(RootDirectory, "logs");

    public static string RetroAchievementsQueuePath => Path.Combine(ConfigDirectory, "ra_offline_queue.json");
    public static string LibraryCachePath => Path.Combine(CacheDirectory, "rom_library.json");

    public static void EnsureDirectories()
    {
        try
        {
            Directory.CreateDirectory(RootDirectory);
            Directory.CreateDirectory(RomsDirectory);
            Directory.CreateDirectory(SavesDirectory);
            Directory.CreateDirectory(StatesDirectory);
            Directory.CreateDirectory(BiosDirectory);
            Directory.CreateDirectory(PatchesDirectory);
            Directory.CreateDirectory(CheatsDirectory);
            Directory.CreateDirectory(ConfigDirectory);
            Directory.CreateDirectory(CacheDirectory);
            Directory.CreateDirectory(CoversDirectory);
            Directory.CreateDirectory(SgwStreamCacheDirectory);
            Directory.CreateDirectory(ScreenshotsDirectory);
            Directory.CreateDirectory(LogsDirectory);
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[StormDreamPaths] Warning: Failed to create directories: {ex.Message}");
        }
    }

    public static string GetSaveFilePath(string romPathOrKey)
    {
        string safe = SanitizeFileKey(Path.GetFileNameWithoutExtension(romPathOrKey));
        return Path.Combine(SavesDirectory, $"{safe}.sav");
    }

    public static string GetSaveStateFilePath(string romPathOrKey, int slotIndex)
    {
        string safe = SanitizeFileKey(Path.GetFileNameWithoutExtension(romPathOrKey));
        return Path.Combine(StatesDirectory, $"{safe}.st{slotIndex}");
    }

    public static string GetSaveStateThumbnailPath(string romPathOrKey, int slotIndex)
    {
        string safe = SanitizeFileKey(Path.GetFileNameWithoutExtension(romPathOrKey));
        return Path.Combine(StatesDirectory, $"{safe}.st{slotIndex}.png");
    }

    public static string GetCheatsFilePath(string romKey)
    {
        string safe = SanitizeFileKey(romKey);
        return Path.Combine(CheatsDirectory, $"{safe}.json");
    }

    public static string SanitizeFileKey(string raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return "STORM_ROM";
        char[] invalid = Path.GetInvalidFileNameChars();
        var chars = raw.Trim().ToCharArray();
        for (int i = 0; i < chars.Length; i++)
        {
            if (Array.IndexOf(invalid, chars[i]) >= 0) chars[i] = '_';
        }
        return new string(chars);
    }

    public static IReadOnlyList<string> DiscoverRomDirectories()
    {
        var discovered = new List<string> { RomsDirectory };

        if (OperatingSystem.IsWindows())
        {
            string userProfile = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
            string documents = Environment.GetFolderPath(Environment.SpecialFolder.MyDocuments);
            string downloads = Path.Combine(userProfile, "Downloads");

            string[] candidates =
            [
                Path.Combine(downloads, "Dreamcast"),
                Path.Combine(downloads, "Sega Dreamcast"),
                Path.Combine(downloads, "VMU"),
                Path.Combine(downloads, "Sega VMU"),
                Path.Combine(downloads, "Naomi"),
                Path.Combine(downloads, "Sega Naomi"),
                Path.Combine(downloads, "Naomi 2"),
                Path.Combine(downloads, "Sega Naomi 2"),
                Path.Combine(downloads, "Atomiswave"),
                Path.Combine(downloads, "Sammy Atomiswave"),
                Path.Combine(downloads, "Hikaru"),
                Path.Combine(downloads, "Sega Hikaru"),
                Path.Combine(downloads, "System SP"),
                Path.Combine(downloads, "Sega System SP"),
                Path.Combine(documents, "ROMs", "Dreamcast"),
                Path.Combine(documents, "ROMs", "Sega Dreamcast"),
                Path.Combine(documents, "ROMs", "VMU"),
                Path.Combine(documents, "ROMs", "Naomi"),
                Path.Combine(documents, "ROMs", "Naomi 2"),
                Path.Combine(documents, "ROMs", "Atomiswave"),
                Path.Combine(documents, "ROMs", "Hikaru"),
                Path.Combine(documents, "ROMs", "System SP"),
                Path.Combine(userProfile, "GAMES", "CONSOLES", "Sega Dreamcast"),
                Path.Combine(userProfile, "GAMES", "HANDHELDS", "Sega VMU"),
                Path.Combine(userProfile, "GAMES", "ARCADES", "Sega Naomi"),
                Path.Combine(userProfile, "GAMES", "ARCADES", "Sega Naomi 2"),
                Path.Combine(userProfile, "GAMES", "ARCADES", "Sammy Atomiswave"),
                Path.Combine(userProfile, "GAMES", "ARCADES", "Sega Hikaru"),
                Path.Combine(userProfile, "GAMES", "ARCADES", "Sega System SP"),
                Path.Combine(userProfile, "Emulation", "roms", "dreamcast"),
                Path.Combine(userProfile, "Emulation", "roms", "naomi"),
                Path.Combine(userProfile, "Emulation", "roms", "atomiswave"),
                @"D:\GAMES\CONSOLES\Sega Dreamcast",
                @"D:\GAMES\HANDHELDS\Sega VMU",
                @"D:\GAMES\ARCADES\Sega Naomi",
                @"D:\GAMES\ARCADES\Sega Naomi 2",
                @"D:\GAMES\ARCADES\Sammy Atomiswave",
                @"D:\GAMES\ARCADES\Sega Hikaru",
                @"D:\GAMES\ARCADES\Sega System SP",
                @"D:\ROMs\Dreamcast",
                @"D:\ROMs\Naomi",
                @"D:\ROMs\Atomiswave",
                @"E:\ROMs\Dreamcast",
                @"F:\ROMs\Dreamcast",
            ];

            foreach (string candidate in candidates)
            {
                if (Directory.Exists(candidate) && !discovered.Contains(candidate, StringComparer.OrdinalIgnoreCase))
                {
                    discovered.Add(candidate);
                }
            }

            try
            {
                string[] driveSubfolders =
                [
                    Path.Combine("ROMs", "Dreamcast"),
                    Path.Combine("ROMs", "Sega Dreamcast"),
                    Path.Combine("ROMs", "VMU"),
                    Path.Combine("ROMs", "Naomi"),
                    Path.Combine("ROMs", "Naomi 2"),
                    Path.Combine("ROMs", "Atomiswave"),
                    Path.Combine("ROMs", "Hikaru"),
                    Path.Combine("ROMs", "System SP"),
                    "Dreamcast",
                    "Sega Dreamcast",
                    Path.Combine("GAMES", "CONSOLES", "Sega Dreamcast"),
                    Path.Combine("GAMES", "HANDHELDS", "Sega VMU"),
                    Path.Combine("GAMES", "ARCADES", "Sega Naomi"),
                    Path.Combine("GAMES", "ARCADES", "Sega Naomi 2"),
                    Path.Combine("GAMES", "ARCADES", "Sammy Atomiswave"),
                    Path.Combine("GAMES", "ARCADES", "Sega Hikaru"),
                    Path.Combine("GAMES", "ARCADES", "Sega System SP"),
                ];
                foreach (var drv in DriveInfo.GetDrives())
                {
                    if ((drv.DriveType is DriveType.Removable or DriveType.Fixed) && drv.IsReady)
                    {
                        string root = drv.RootDirectory.FullName;
                        foreach (string sub in driveSubfolders)
                        {
                            string probe = Path.Combine(root, sub);
                            if (Directory.Exists(probe) && !discovered.Contains(probe, StringComparer.OrdinalIgnoreCase))
                            {
                                discovered.Add(probe);
                            }
                        }
                    }
                }
            }
            catch
            {
            }
        }

        return discovered;
    }

    private static string ResolveRootDirectory()
    {
        string baseDirectory = AppContext.BaseDirectory;
        string dotPortableMarker = Path.Combine(baseDirectory, ".portable");
        if (File.Exists(dotPortableMarker))
        {
            return Path.Combine(baseDirectory, "data");
        }

        string portableMarker = Path.Combine(baseDirectory, PortableMarkerFileName);
        if (File.Exists(portableMarker))
        {
            return baseDirectory;
        }

        if (OperatingSystem.IsWindows())
        {
            string appData = Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData);
            return Path.Combine(appData, AppFolderName);
        }

        string home = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
        return Path.Combine(home, ".config", AppFolderName);
    }
}
