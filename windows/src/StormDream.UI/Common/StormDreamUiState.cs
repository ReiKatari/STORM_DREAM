// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using Avalonia.Media;
using StormDream.Core.Configuration;
using StormDream.Core.Engine;
using StormDream.Core.Library;
using StormDream.Core.Localization;
using StormDream.Core.Native;
using StormDream.Core.Netplay;
using StormDream.Core.Subsystems;

namespace StormDream.UI.Common;

public enum NavSectionKind
{
    Library = 0,
    Favorites = 1,
    Recent = 2,
    SkinsAndOverlays = 3,
    Achievements = 4,
    Settings = 5,
    Catalog = 6,
    Netplay = 7,
    Stats = 8,
}

public enum DreamViewMode
{
    BentoCards = 0,
    CollectorTable = 1,
}

public sealed class StormDreamUiState
{
    private static readonly Lazy<StormDreamUiState> s_instance = new(() => new StormDreamUiState());
    public static StormDreamUiState Instance => s_instance.Value;

    public DreamAppSettings Settings { get; }
    public DreamRomLibrary Library { get; }
    public DreamEmulatorSession Emulator { get; }
    public DreamCheatService Cheats { get; }
    public RetroAchievementsService RetroAchievements { get; }
    public SgwCatalogService CatalogService { get; }
    public StormInternetRelayClient NetplayRelay { get; } = new("DREAM");

    public IReadOnlyList<SgwCatalogGame> CatalogGames { get; private set; } = [];
    public IReadOnlyDictionary<string, SgwGameUpdateInfo> AvailableRomUpdates { get; private set; } =
        new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);

    public NavSectionKind ActiveNavSection { get; private set; } = NavSectionKind.Library;
    public DreamPlatformFilter ActiveFilter { get; private set; } = DreamPlatformFilter.All;
    public string? ActiveModFilter { get; private set; }
    public DreamSortMode ActiveSort { get; private set; } = DreamSortMode.Title;
    public DreamViewMode ActiveViewMode { get; private set; } = DreamViewMode.BentoCards;
    public string SearchQuery { get; private set; } = string.Empty;

    private readonly object _metricsLock = new();
    private DreamFrameMetrics _lastMetrics;

    public DreamRomRecord? SelectedRom { get; private set; }
    public bool IsEmulationActive { get; private set; }
    public bool IsPaused { get; private set; }
    public bool IsHiddenToTray { get; private set; }
    public bool IsFullscreen { get; private set; }
    public DreamFrameMetrics LastMetrics
    {
        get { lock (_metricsLock) return _lastMetrics; }
        set { lock (_metricsLock) _lastMetrics = value; }
    }

    public event Action? StateChanged;
    public event Action<DreamRomRecord?>? RomSelected;
    public event Action<DreamRomRecord>? EmulationStarted;
    public event Action? EmulationStopped;
    public event Action<NavSectionKind>? NavSectionChanged;
    public event Action? FilterChanged;
    public event Action? SkinOrOverlayChanged;
    public event Action? TvCalibrationChanged;
    public event Action? TvCalibrationPreviewRequested;
    public void NotifyTvCalibrationChanged() => TvCalibrationChanged?.Invoke();
    public void RequestTvCalibrationPreview() => TvCalibrationPreviewRequested?.Invoke();
    public event Action? UiScaleChanged;
    public event Action? FullscreenToggled;
    public event Action<bool>? FullscreenChanged;
    public event Action<bool>? UpdateCheckRequested;
    public event Action<DreamRomRecord, int>? RomModalRequested;
    public event Action<DreamRomRecord>? CoverViewerRequested;
    public event Action<bool>? HiddenToTrayChanged;
    public event Action? SettingsSaved;
    public event Action<string>? StatusNotification;
    public event Action? RomUpdatesChanged;
    public event Action<int>? SettingsTabRequested;
    public event Action? CatalogUpdatesRequested;
    public event Action<DreamRomRecord>? DeleteRomRequested;
    public event Action<string, double, bool>? DirectPlayProgressChanged;

    private StormDreamUiState()
    {
        Settings = DreamSettingsStore.Load();
        Library = new DreamRomLibrary();
        Emulator = new DreamEmulatorSession();
        Cheats = new DreamCheatService();
        RetroAchievements = new RetroAchievementsService();
        CatalogService = new SgwCatalogService();

        Library.SyncFavoritesAndRecents(Settings);
        SyncServicesFromSettings();

        Library.LibraryChanged += () =>
        {
            Library.SyncFavoritesAndRecents(Settings);
            if (Settings.ShowLibretroCovers)
            {
                _ = Library.PreloadAllMissingCoversAsync();
            }
            void NotifyOnUi()
            {
                if (SelectedRom == null && Library.AllRoms.Count > 0)
                {
                    SelectRom(Library.AllRoms[0]);
                }
                RecomputeLibraryUpdates();
                StateChanged?.Invoke();
            }
            if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
            {
                NotifyOnUi();
            }
            else
            {
                Avalonia.Threading.Dispatcher.UIThread.Post(NotifyOnUi);
            }
        };

        Emulator.FrameCompleted += metrics => LastMetrics = metrics;
        Emulator.StatusMessage += msg => NotifyStatus(msg);
    }

    public void SyncServicesFromSettings()
    {
        RetroAchievements.Username = Settings.RetroAchievementsUsername;
        RetroAchievements.Token = Settings.RetroAchievementsToken;
        RetroAchievements.IsHardcoreMode = Settings.RetroAchievementsHardcoreMode;
        RetroAchievements.IsRichPresenceEnabled = Settings.RetroAchievementsRichPresence;
        RetroAchievements.Points = Settings.RetroAchievementsPoints;
        RetroAchievements.SoftcorePoints = Settings.RetroAchievementsSoftcorePoints;
        RetroAchievements.Rank = Settings.RetroAchievementsRank;
        RetroAchievements.IsEnabled = Settings.RetroAchievementsEnabled;
        RetroAchievements.IsEncoreMode = Settings.RetroAchievementsEncoreMode;
        RetroAchievements.IsUnofficialEnabled = Settings.RetroAchievementsUnofficial;
        RetroAchievements.NotificationsEnabled = Settings.RetroAchievementsNotifications;
        RetroAchievements.LeaderboardsEnabled = Settings.RetroAchievementsLeaderboards;
        RetroAchievements.ShowLeaderboardPopups = Settings.RetroAchievementsShowLeaderboardPopups;
    }

    public void SetHardcoreModeFromUi(bool enabled)
    {
        Settings.RetroAchievementsHardcoreMode = enabled;
        if (enabled)
        {
            Settings.RetroAchievementsRichPresence = true;
            Settings.RetroAchievementsLeaderboards = true;
            Settings.RetroAchievementsUnofficial = false;
        }
        SyncServicesFromSettings();
        DreamSettingsStore.Save(Settings);
        if (IsEmulationActive)
        {
            Emulator.SetHardcoreMode(enabled, Settings, Cheats, RetroAchievements);
        }
        SettingsSaved?.Invoke();
        StateChanged?.Invoke();
    }

    public void SaveSettings(bool notify = false)
    {
        DreamSettingsStore.Save(Settings);
        SyncServicesFromSettings();
        if (IsEmulationActive)
        {
            Emulator.ApplySettings(Settings, RetroAchievements.IsHardcoreMode);
        }
        SettingsSaved?.Invoke();
        SkinOrOverlayChanged?.Invoke();
        if (notify) NotifyStatus(DreamLoc.T("UiConfigSaved"));
    }

    public void NotifyStatus(string message) => StatusNotification?.Invoke(message ?? string.Empty);

    public void SelectRom(DreamRomRecord? rom)
    {
        SelectedRom = rom;
        if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            RomSelected?.Invoke(rom);
        }
        else
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => RomSelected?.Invoke(rom));
        }
        if (rom != null && Settings.ShowLibretroCovers && string.IsNullOrWhiteSpace(rom.CoverLocalPath))
        {
            _ = Library.EnsureCoverArtAsync(rom);
        }
    }

    public void RequestSettingsTab(int tabIndex)
    {
        if (Avalonia.Threading.Dispatcher.UIThread.CheckAccess())
        {
            SettingsTabRequested?.Invoke(tabIndex);
        }
        else
        {
            Avalonia.Threading.Dispatcher.UIThread.Post(() => SettingsTabRequested?.Invoke(tabIndex));
        }
    }

    public void SetNavSection(NavSectionKind section)
    {
        ActiveNavSection = section;
        if (section == NavSectionKind.Favorites)
        {
            ActiveFilter = DreamPlatformFilter.Favorites;
            FilterChanged?.Invoke();
        }
        else if (section is NavSectionKind.Library or NavSectionKind.Recent && ActiveFilter == DreamPlatformFilter.Favorites)
        {
            ActiveFilter = DreamPlatformFilter.All;
            FilterChanged?.Invoke();
        }
        NavSectionChanged?.Invoke(section);
        StateChanged?.Invoke();
    }

    public void SetFilter(DreamPlatformFilter filter)
    {
        ActiveFilter = filter;
        if (filter == DreamPlatformFilter.All)
        {
            ActiveModFilter = null;
        }
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetModFilter(string? modFilter)
    {
        ActiveModFilter = string.Equals(ActiveModFilter, modFilter, StringComparison.OrdinalIgnoreCase)
            ? null
            : (string.IsNullOrWhiteSpace(modFilter) ? null : modFilter);
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetSort(DreamSortMode sort)
    {
        ActiveSort = sort;
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void SetViewMode(DreamViewMode mode)
    {
        ActiveViewMode = mode;
        StateChanged?.Invoke();
    }

    public void SetSearchQuery(string query)
    {
        SearchQuery = query ?? string.Empty;
        FilterChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void ToggleFavorite(DreamRomRecord rom)
    {
        if (rom.IsCloudSgw)
        {
            rom.IsFavorite = !rom.IsFavorite;
            if (rom.IsFavorite)
            {
                if (!Settings.CloudFavoriteUris.Contains(rom.FilePath, StringComparer.OrdinalIgnoreCase))
                {
                    Settings.CloudFavoriteUris.Add(rom.FilePath);
                }
            }
            else
            {
                Settings.CloudFavoriteUris.RemoveAll(u => string.Equals(u, rom.FilePath, StringComparison.OrdinalIgnoreCase));
            }
            DreamSettingsStore.Save(Settings);
            StateChanged?.Invoke();
            return;
        }
        Library.ToggleFavorite(rom, Settings);
        DreamSettingsStore.Save(Settings);
        StateChanged?.Invoke();
    }

    public void RequestDeleteRom(DreamRomRecord rom)
    {
        if (rom.IsCloudSgw)
        {
            NotifyStatus(DreamLoc.T("RomDeleteCloudBlocked"));
            return;
        }
        DeleteRomRequested?.Invoke(rom);
    }

    public bool DeleteLocalRomConfirmed(DreamRomRecord rom)
    {
        if (rom.IsCloudSgw)
        {
            NotifyStatus(DreamLoc.T("RomDeleteCloudBlocked"));
            return false;
        }
        if (IsEmulationActive && SelectedRom != null &&
            string.Equals(SelectedRom.FilePath, rom.FilePath, StringComparison.OrdinalIgnoreCase))
        {
            StopEmulation();
        }
        var (ok, err) = Library.DeleteLocalRom(rom, Settings);
        if (ok)
        {
            DreamSettingsStore.Save(Settings);
            if (SelectedRom != null && string.Equals(SelectedRom.FilePath, rom.FilePath, StringComparison.OrdinalIgnoreCase))
            {
                SelectRom(Library.AllRoms.FirstOrDefault());
            }
            NotifyStatus(DreamLoc.T("RomDeleteSuccess"));
            StateChanged?.Invoke();
        }
        else if (!string.IsNullOrWhiteSpace(err))
        {
            NotifyStatus(err);
        }
        return ok;
    }

    public bool StartEmulation(DreamRomRecord? rom = null)
    {
        var target = rom ?? SelectedRom;
        if (target == null)
        {
            NotifyStatus(DreamLoc.T("UiSelectOrDropRom"));
            return false;
        }

        if (target.IsCloudSgw)
        {
            _ = StartCloudSgwDirectPlayAsync(target);
            return true;
        }

        SelectRom(target);
        bool ok = Emulator.LoadAndStartRom(target, Settings, Cheats, RetroAchievements);
        if (!ok)
        {
            NotifyStatus(DreamLoc.Format("UiLaunchFailedFmt", target.FileName));
            return false;
        }

        Library.RecordPlay(target, Settings);
        string raHash = !string.IsNullOrWhiteSpace(Emulator.LoadedRaHash)
            ? Emulator.LoadedRaHash
            : target.RaHash;
        if (string.IsNullOrWhiteSpace(raHash))
        {
            raHash = RetroAchievements.ComputeRomHash(target.FilePath, target.Platform);
        }
        if (!string.IsNullOrWhiteSpace(raHash))
        {
            target.RaHash = raHash;
        }
        if (RetroAchievements.IsEnabled && RetroAchievements.IsLoggedIn && !string.IsNullOrWhiteSpace(raHash))
        {
            _ = Task.Run(async () =>
            {
                var session = await RetroAchievements.FetchGameSessionAsync(raHash).ConfigureAwait(false);
                if (session != null && IsEmulationActive)
                {
                    await Emulator.ActivateRaSessionAsync(session, raHash).ConfigureAwait(false);
                    NotifyStatus(DreamLoc.Format("UiRaSummaryFmt", session.GameTitle, session.UnlockedCount, session.TotalCount, session.EarnedPoints));
                }
            });
        }

        DreamSettingsStore.Save(Settings);
        IsEmulationActive = true;
        IsPaused = false;
        EmulationStarted?.Invoke(target);
        StateChanged?.Invoke();
        return true;
    }

    private async Task StartCloudSgwDirectPlayAsync(DreamRomRecord cloudRom)
    {
        var game = new SgwCatalogGame
        {
            GameId = cloudRom.SgwGameId,
            TranslationReleaseId = cloudRom.SgwReleaseId,
            Platform = cloudRom.Platform,
            Title = cloudRom.Title,
            Version = cloudRom.SgwVersion,
            DownloadUrl = cloudRom.SgwDownloadUrl,
            FallbackDownloadUrls = cloudRom.SgwFallbackUrls,
            CoverUrl = cloudRom.SgwCoverUrl,
            IsStormTeam = cloudRom.SgwIsStormTeam,
            TranslatorTeam = cloudRom.SgwTranslator,
            FileSizeBytes = cloudRom.RomSize,
        };
        DirectPlayProgressChanged?.Invoke(DreamLoc.Format("SgwDirectPlayStreamingFmt", cloudRom.GetDisplayTitle()), 0.0, true);
        var progress = new Progress<SgwDownloadProgress>(p =>
        {
            double pct = p.TotalBytes > 1 ? Math.Clamp((double)p.DownloadedBytes / p.TotalBytes, 0.0, 1.0) : 0.0;
            DirectPlayProgressChanged?.Invoke(DreamLoc.Format("SgwDirectPlayStreamingFmt", cloudRom.GetDisplayTitle()), pct, true);
        });
        var res = await CatalogService.StreamToCacheForDirectPlayAsync(game, Library, progress).ConfigureAwait(false);
        await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(() =>
        {
            DirectPlayProgressChanged?.Invoke(string.Empty, 1.0, false);
            if (res.Success && res.NewRecord != null)
            {
                var launchRec = res.NewRecord;
                launchRec.IsFavorite = cloudRom.IsFavorite;
                launchRec.CoverLocalPath = !string.IsNullOrWhiteSpace(cloudRom.CoverLocalPath) ? cloudRom.CoverLocalPath : launchRec.CoverLocalPath;
                StartEmulation(launchRec);
            }
            else
            {
                NotifyStatus(res.ErrorMessage ?? DreamLoc.Format("UiLaunchFailedFmt", cloudRom.GetDisplayTitle()));
            }
        });
    }

    public void StartRomFromPath(string romPath)
    {
        var rec = Library.ImportSingleFile(romPath);
        if (rec != null)
        {
            StartEmulation(rec);
        }
        else
        {
            NotifyStatus(DreamLoc.Format("UiUnsupportedFileFmt", Path.GetFileName(romPath)));
        }
    }

    public void StopEmulation()
    {
        NetplayRelay.StopRelayLoop();
        Emulator.Stop();
        IsEmulationActive = false;
        IsPaused = false;
        EmulationStopped?.Invoke();
        StateChanged?.Invoke();
    }

    public void TogglePause()
    {
        if (!IsEmulationActive) return;
        IsPaused = !IsPaused;
        Emulator.SetPaused(IsPaused);
        StateChanged?.Invoke();
    }

    public void SetPaused(bool paused)
    {
        if (!IsEmulationActive) return;
        IsPaused = paused;
        Emulator.SetPaused(paused);
        StateChanged?.Invoke();
    }

    public void SetHiddenToTray(bool hidden)
    {
        if (IsHiddenToTray == hidden) return;
        IsHiddenToTray = hidden;
        if (IsEmulationActive)
        {
            Emulator.SetPaused(hidden || IsPaused);
        }
        HiddenToTrayChanged?.Invoke(hidden);
        StateChanged?.Invoke();
    }

    public void ApplyLiveCheats()
    {
        if (!IsEmulationActive || Emulator.NativeContext == nint.Zero) return;
        bool allowed = !Emulator.IsHardcoreMode && RetroAchievements.IsFeatureAllowedInCurrentMode("cheats");
        Cheats.ApplyToNative(Emulator.NativeContext, allowed);
    }

    public void NotifySkinOrOverlayChanged()
    {
        DreamSettingsStore.Save(Settings);
        if (IsEmulationActive)
        {
            Emulator.ApplySettings(Settings, RetroAchievements.IsHardcoreMode);
        }
        SkinOrOverlayChanged?.Invoke();
        StateChanged?.Invoke();
    }

    public void NotifyUiScaleChanged() => UiScaleChanged?.Invoke();
    public void RequestToggleFullscreen() => FullscreenToggled?.Invoke();

    public void SetFullscreen(bool active)
    {
        IsFullscreen = active;
        FullscreenChanged?.Invoke(active);
    }

    public void RequestUpdateCheck(bool manual = true) => UpdateCheckRequested?.Invoke(manual);
    public void RequestCatalogUpdates()
    {
        SetNavSection(NavSectionKind.Catalog);
        CatalogUpdatesRequested?.Invoke();
    }
    public void RequestRomModal(DreamRomRecord rom, int tabIndex = 0) => RomModalRequested?.Invoke(rom, tabIndex);
    public void RequestCoverViewer(DreamRomRecord rom) => CoverViewerRequested?.Invoke(rom);

    public SgwGameUpdateInfo? GetUpdateForRom(DreamRomRecord? rom)
    {
        if (rom == null || string.IsNullOrWhiteSpace(rom.FilePath)) return null;
        return AvailableRomUpdates.TryGetValue(rom.FilePath, out var info) ? info : null;
    }

    public void RecomputeLibraryUpdates()
    {
        if (CatalogGames.Count == 0)
        {
            AvailableRomUpdates = new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);
            RomUpdatesChanged?.Invoke();
            return;
        }
        AvailableRomUpdates = CatalogService.FindUpdatesForLibrary(Library.AllRoms, CatalogGames);
        RomUpdatesChanged?.Invoke();
    }

    public async Task RefreshCatalogAndUpdatesAsync(bool forceRefresh = false, CancellationToken ct = default)
    {
        var games = await CatalogService.GetCatalogAsync(forceRefresh, ct).ConfigureAwait(false);
        CatalogGames = games;
        var updates = CatalogService.FindUpdatesForLibrary(Library.AllRoms, games);
        AvailableRomUpdates = updates;
        await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(() =>
        {
            RomUpdatesChanged?.Invoke();
            StateChanged?.Invoke();
        });
    }

    public async Task<SgwDownloadResult> DownloadCatalogGameAsync(
        SgwCatalogGame game,
        DreamRomRecord? replacingRom = null,
        IProgress<SgwDownloadProgress>? progress = null,
        CancellationToken ct = default)
    {
        if (replacingRom != null && IsEmulationActive &&
            string.Equals(Emulator.ActiveRomKey, replacingRom.FileName, StringComparison.OrdinalIgnoreCase))
        {
            await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(StopEmulation);
        }

        bool wasSelected = replacingRom != null && SelectedRom != null &&
                           string.Equals(SelectedRom.FilePath, replacingRom.FilePath, StringComparison.OrdinalIgnoreCase);

        var res = await CatalogService.DownloadOrUpdateRomAsync(game, Settings, Library, replacingRom, progress, ct).ConfigureAwait(false);
        if (res.Success)
        {
            var refreshedUpdates = CatalogGames.Count > 0
                ? CatalogService.FindUpdatesForLibrary(Library.AllRoms, CatalogGames)
                : new Dictionary<string, SgwGameUpdateInfo>(StringComparer.OrdinalIgnoreCase);
            AvailableRomUpdates = refreshedUpdates;

            await Avalonia.Threading.Dispatcher.UIThread.InvokeAsync(() =>
            {
                if (wasSelected && res.NewRecord != null)
                {
                    SelectRom(res.NewRecord);
                }
                RomUpdatesChanged?.Invoke();
                StateChanged?.Invoke();
                NotifyStatus(string.Format(System.Globalization.CultureInfo.InvariantCulture,
                    StormDream.Core.Localization.DreamLoc.T("CatalogDoneMsgFmt"),
                    res.NewRecord?.GetDisplayTitle() ?? game.Title));
            });
        }
        return res;
    }

    public (int TotalModCount, List<(string Tag, int Count)> Options) GetAvailableModOptions()
        => RomModTagExtractor.CollectAvailableModOptions(Library.AllRoms);

    public IReadOnlyList<DreamRomRecord> GetMergedRoms()
    {
        var local = Library.AllRoms;
        if (!Settings.SgwDirectPlayEnabled || CatalogGames.Count == 0)
        {
            return local;
        }

        var merged = new List<DreamRomRecord>(local.Count + CatalogGames.Count);
        merged.AddRange(local);
        var localKeys = local.Select(r => $"{(int)r.Platform}|{r.GetCleanTitleBeforeYear().ToLowerInvariant()}")
            .ToHashSet(StringComparer.Ordinal);

        foreach (var g in CatalogGames)
        {
            if (string.IsNullOrWhiteSpace(g.DownloadUrl) && g.GameId <= 0) continue;
            string cleanKey = $"{(int)g.Platform}|{g.Title.Trim().ToLowerInvariant()}";
            if (localKeys.Contains(cleanKey)) continue;
            localKeys.Add(cleanKey);

            string cloudUri = $"sgw://{(int)g.Platform}/{g.GameId}/{g.TranslationReleaseId}";
            merged.Add(new DreamRomRecord
            {
                FilePath = cloudUri,
                FileName = Path.GetFileName(string.IsNullOrWhiteSpace(g.TranslationFileName) ? $"{g.Title}.bin" : g.TranslationFileName),
                Platform = g.Platform,
                Title = g.Title,
                GameCode = !string.IsNullOrWhiteSpace(g.CodeName) ? g.CodeName : g.SerialId,
                Region = g.Regions.FirstOrDefault() ?? "WW",
                RomSize = (uint)Math.Clamp(g.FileSizeBytes, 0L, uint.MaxValue),
                IsFavorite = Settings.CloudFavoriteUris.Contains(cloudUri, StringComparer.OrdinalIgnoreCase),
                IsCloudSgw = true,
                SgwGameId = g.GameId,
                SgwReleaseId = g.TranslationReleaseId,
                SgwDownloadUrl = g.DownloadUrl,
                SgwFallbackUrls = g.FallbackDownloadUrls,
                SgwCoverUrl = g.CoverUrl,
                SgwIsStormTeam = g.IsStormTeam,
                SgwTranslator = g.EffectiveTranslator,
                SgwVersion = g.CleanVersion,
            });
        }
        return merged;
    }

    public IReadOnlyList<DreamRomRecord> GetFilteredRoms()
    {
        IEnumerable<DreamRomRecord> list;
        if (!Settings.SgwDirectPlayEnabled || CatalogGames.Count == 0)
        {
            list = Library.Query(SearchQuery, ActiveFilter, ActiveSort);
        }
        else
        {
            list = GetMergedRoms();
            list = ActiveFilter switch
            {
                DreamPlatformFilter.Dreamcast => list.Where(r => r.Platform == StormPlatform.Dreamcast),
                DreamPlatformFilter.Vmu => list.Where(r => r.Platform == StormPlatform.Vmu),
                DreamPlatformFilter.Naomi => list.Where(r => r.Platform == StormPlatform.Naomi),
                DreamPlatformFilter.Naomi2 => list.Where(r => r.Platform == StormPlatform.Naomi2),
                DreamPlatformFilter.Atomiswave => list.Where(r => r.Platform == StormPlatform.Atomiswave),
                DreamPlatformFilter.Hikaru => list.Where(r => r.Platform == StormPlatform.Hikaru),
                DreamPlatformFilter.SystemSp => list.Where(r => r.Platform == StormPlatform.SystemSp),
                DreamPlatformFilter.Favorites => list.Where(r => r.IsFavorite),
                _ => list,
            };
            if (!string.IsNullOrWhiteSpace(SearchQuery))
            {
                string q = SearchQuery.Trim();
                list = list.Where(r =>
                    r.GetDisplayTitle().Contains(q, StringComparison.OrdinalIgnoreCase) ||
                    r.Title.Contains(q, StringComparison.OrdinalIgnoreCase) ||
                    r.GameCode.Contains(q, StringComparison.OrdinalIgnoreCase));
            }
            list = ActiveSort switch
            {
                DreamSortMode.RecentlyPlayed => list.OrderByDescending(r => r.LastPlayedUtc ?? DateTime.MinValue),
                DreamSortMode.MostPlayed => list.OrderByDescending(r => r.PlayCount),
                DreamSortMode.FileSize => list.OrderByDescending(r => r.RomSize),
                DreamSortMode.Platform => list.OrderBy(r => r.Platform).ThenBy(r => r.GetDisplayTitle(), StringComparer.OrdinalIgnoreCase),
                _ => list.OrderBy(r => r.GetDisplayTitle(), StringComparer.OrdinalIgnoreCase),
            };
            list = list.ToList();
        }
        if (!string.IsNullOrWhiteSpace(ActiveModFilter))
        {
            list = list.Where(r => RomModTagExtractor.MatchesFilter(r.FileName, r.Title, ActiveModFilter)).ToList();
        }
        if (ActiveNavSection == NavSectionKind.Favorites)
        {
            return list.Where(r => r.IsFavorite).ToList();
        }
        if (ActiveNavSection == NavSectionKind.Recent)
        {
            return list.Where(r => r.PlayCount > 0).OrderByDescending(r => r.LastPlayedUtc).ToList();
        }
        return list as IReadOnlyList<DreamRomRecord> ?? list.ToList();
    }

    public static Color GetPlatformBadgeColor(StormPlatform platform) => platform switch
    {
        StormPlatform.Dreamcast => Color.Parse("#EA580C"),
        StormPlatform.Vmu => Color.Parse("#10B981"),
        StormPlatform.Naomi => Color.Parse("#2563EB"),
        StormPlatform.Naomi2 => Color.Parse("#7C3AED"),
        StormPlatform.Atomiswave => Color.Parse("#0284C7"),
        StormPlatform.Hikaru => Color.Parse("#D97706"),
        StormPlatform.SystemSp => Color.Parse("#059669"),
        _ => Color.Parse("#64748B"),
    };
}
