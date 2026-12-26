package com.stormdream.emulator.data

import android.app.ActivityManager
import android.content.Context
import java.io.File
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.documentfile.provider.DocumentFile
import android.provider.DocumentsContract
import android.net.Uri
import android.content.SharedPreferences
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.os.LocaleListCompat
import androidx.preference.PreferenceManager
import com.stormdream.emulator.model.AppOrientation
import com.stormdream.emulator.model.CheatItem
import com.stormdream.emulator.model.ConsoleSystem
import com.stormdream.emulator.model.CustomControlPos
import com.stormdream.emulator.model.DreamCoreConfig
import com.stormdream.emulator.model.LeftControlMode
import com.stormdream.emulator.model.OrientationControlsLayout
import com.stormdream.emulator.model.OverlayLayoutPreset
import com.stormdream.emulator.model.PhysicalAction
import com.stormdream.emulator.model.RightStickMapping
import com.stormdream.emulator.model.RomEntry
import com.stormdream.emulator.model.RomFilter
import com.stormdream.emulator.model.RomSortMode
import com.stormdream.emulator.model.RomViewMode
import com.stormdream.emulator.model.SystemOverlayProfile
import com.stormdream.emulator.sgw.SgwInstalledMeta
import com.stormdream.emulator.vulkandriver.InstalledVulkanDriver
import kotlinx.serialization.json.Json
import ru.stormgames.dream.NativeCore

object DreamPrefs {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private lateinit var prefs: SharedPreferences
    private val romCacheLock = Any()
    private val _cachedRomsFlow = MutableStateFlow<List<RomEntry>>(emptyList())
    val cachedRomsFlow: StateFlow<List<RomEntry>> = _cachedRomsFlow.asStateFlow()
    private val _sgwInstalledMetaFlow = MutableStateFlow<Map<String, SgwInstalledMeta>>(emptyMap())
    val sgwInstalledMetaFlow: StateFlow<Map<String, SgwInstalledMeta>> = _sgwInstalledMetaFlow.asStateFlow()

    val autoSkinBezelOrientationState = mutableStateOf(false)
    val coreConfigState = mutableStateOf(DreamCoreConfig())

    private val skinStates = ConsoleSystem.entries.associateWith {
        mutableStateOf(defaultSkinFor(it))
    }
    private val skinDimmingStates = ConsoleSystem.entries.associateWith {
        mutableIntStateOf(100)
    }
    private val overlayStates = ConsoleSystem.entries.associateWith {
        mutableStateOf(defaultOverlayFor(it))
    }

    val romFoldersState = mutableStateOf<List<String>>(emptyList())
    val raHardcoreState = mutableStateOf(false)
    val installedVulkanDriversState = mutableStateOf<List<InstalledVulkanDriver>>(emptyList())
    val coverCacheGenState = mutableStateOf(0)
    val hiddenPauseTilesState = mutableStateOf<Set<String>>(emptySet())
    val pauseTileOrderState = mutableStateOf<List<String>>(emptyList())
    val prefsRevisionState = mutableIntStateOf(0)
    val activeVirtualPortState = mutableIntStateOf(0)
    val gamepadAssignmentsState = mutableStateOf<Map<String, Int>>(emptyMap())
    val inputBindingsRevisionState = mutableIntStateOf(0)
    private var romFoldersDirty: Boolean = false

    fun isInitialized(): Boolean = ::prefs.isInitialized

    fun consumeRomFoldersDirty(): Boolean {
        val d = romFoldersDirty
        romFoldersDirty = false
        return d
    }

    var detectedTotalRamMb: Long = 4096L
        private set
    var detectedPrimaryAbi: String = "arm64-v8a"
        private set
    var isLowEndDevice: Boolean = false
        private set

    fun defaultSkinFor(system: ConsoleSystem): String = when (system) {
        ConsoleSystem.DREAMCAST -> "dc_pearl_white"
        ConsoleSystem.VMU -> "vmu_classic_white"
        ConsoleSystem.NAOMI -> "naomi_universal_white"
        ConsoleSystem.NAOMI2 -> "naomi2_dual_indigo"
        ConsoleSystem.ATOMISWAVE -> "aw_sammy_orange"
        ConsoleSystem.HIKARU -> "hikaru_star_silver"
        ConsoleSystem.SYSTEM_SP -> "sp_aurora_chassis"
    }

    fun defaultOverlayFor(system: ConsoleSystem): SystemOverlayProfile = when (system) {
        ConsoleSystem.DREAMCAST -> SystemOverlayProfile(
            layoutVersion = 13,
            buttonStyle = "dc_swirl",
            shaderOverlay = NativeCore.FILTER_NEAREST,
            useAnalogStick = true,
            leftControlMode = LeftControlMode.STICK.key,
            showRightStick = false,
            showPlatformActions = true,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
        ConsoleSystem.VMU -> SystemOverlayProfile(
            layoutVersion = 13,
            buttonStyle = "vmu_emerald",
            shaderOverlay = NativeCore.FILTER_LCD_GRID,
            useAnalogStick = false,
            leftControlMode = LeftControlMode.DPAD.key,
            showRightStick = false,
            showPlatformActions = true,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
        ConsoleSystem.NAOMI, ConsoleSystem.NAOMI2 -> SystemOverlayProfile(
            layoutVersion = 13,
            buttonStyle = "naomi_arcade",
            shaderOverlay = NativeCore.FILTER_NEAREST,
            useAnalogStick = true,
            leftControlMode = LeftControlMode.STICK.key,
            showRightStick = false,
            showPlatformActions = true,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
        ConsoleSystem.ATOMISWAVE -> SystemOverlayProfile(
            layoutVersion = 13,
            buttonStyle = "aw_blue",
            shaderOverlay = NativeCore.FILTER_NEAREST,
            useAnalogStick = true,
            leftControlMode = LeftControlMode.STICK.key,
            showRightStick = false,
            showPlatformActions = true,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
        ConsoleSystem.HIKARU, ConsoleSystem.SYSTEM_SP -> SystemOverlayProfile(
            layoutVersion = 13,
            buttonStyle = "hikaru_gold",
            shaderOverlay = NativeCore.FILTER_NEAREST,
            useAnalogStick = true,
            leftControlMode = LeftControlMode.STICK.key,
            showRightStick = false,
            showPlatformActions = true,
            portraitControls = OrientationControlsLayout.defaultPortrait(system),
            landscapeControls = OrientationControlsLayout.defaultLandscape(system),
        )
    }

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        val appCtx = context.applicationContext
        prefs = PreferenceManager.getDefaultSharedPreferences(appCtx)

        detectDeviceCapabilities(appCtx)
        ensureBundledBiosExtracted(appCtx)

        autoSkinBezelOrientationState.value = prefs.getBoolean("auto_skin_bezel_orientation", false)
        var loaded = loadCoreConfig()
        if (loaded.optimizationProfile < 0) {
            val autoProfile = if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED
            loaded = if (autoProfile == NativeCore.OPT_LITE) {
                loaded.copy(
                    optimizationProfile = NativeCore.OPT_LITE,
                    rewindBufferMb = 4,
                    rewindInterval = 2,
                    audioInterpMode = NativeCore.INTERP_NEAREST,
                    runAheadFrames = 0,
                    resolutionScale = 1,
                )
            } else {
                loaded.copy(optimizationProfile = NativeCore.OPT_BALANCED)
            }
            prefs.edit().putString("core_config_json", json.encodeToString(loaded)).apply()
        }
        val shouldReseedBios = !prefs.getBoolean("bios_dream_seeded_v2", false)
        if (shouldReseedBios) {
            val biosDir = bundledBiosDir(appCtx)
            val vmuBin = java.io.File(biosDir, "vmu_bios.bin")
            val oldDcSubdir = java.io.File(biosDir, "dc").absolutePath
            val currentDcDir = loaded.biosDcDir.trimEnd('/', '\\')
            val nextDcDir = if (currentDcDir.isNotBlank() &&
                currentDcDir != oldDcSubdir &&
                !currentDcDir.endsWith("/dc", ignoreCase = true) &&
                !currentDcDir.endsWith("\\dc", ignoreCase = true) &&
                java.io.File(currentDcDir).isDirectory
            ) {
                currentDcDir
            } else {
                biosDir.absolutePath
            }
            val nextVmuPath = if (loaded.vmuBiosPath.isNotBlank() && java.io.File(loaded.vmuBiosPath).isFile) {
                loaded.vmuBiosPath
            } else if (vmuBin.isFile) {
                vmuBin.absolutePath
            } else loaded.vmuBiosPath
            loaded = loaded.copy(biosDcDir = nextDcDir, vmuBiosPath = nextVmuPath)
            prefs.edit()
                .putString("core_config_json", json.encodeToString(loaded))
                .putBoolean("bios_dream_seeded_v1", true)
                .putBoolean("bios_dream_seeded_v2", true)
                .apply()
        }
        if (prefs.getInt("ui_badge_defaults_version", 0) < 2) {
            loaded = loaded.copy(
                showPlatformBadge = false,
                showRegionBadge = true,
                showHardwareBadges = true,
                showRaBadge = true,
            )
            prefs.edit()
                .putString("core_config_json", json.encodeToString(loaded))
                .putInt("ui_badge_defaults_version", 2)
                .apply()
        }
        if (loaded.updateChannel != "stable") {
            loaded = loaded.copy(updateChannel = "stable")
            prefs.edit().putString("core_config_json", json.encodeToString(loaded)).apply()
        }
        val prefDirectPlay = prefs.getBoolean("sgw_direct_play_enabled", loaded.sgwDirectPlayEnabled)
        if (prefDirectPlay != loaded.sgwDirectPlayEnabled) {
            loaded = loaded.copy(sgwDirectPlayEnabled = prefDirectPlay)
        }
        if (prefs.getInt("ui_cover_defaults_version", 0) < 1) {
            loaded = loaded.copy(showLibretroCovers = true)
            prefs.edit()
                .putString("core_config_json", json.encodeToString(loaded))
                .putInt("ui_cover_defaults_version", 1)
                .apply()
        }
        coreConfigState.value = loaded
        applyAppLanguage(loaded.appLanguage)

        ConsoleSystem.entries.forEach { sys ->
            skinStates.getValue(sys).value =
                prefs.getString("skin_${sys.name.lowercase()}", defaultSkinFor(sys)) ?: defaultSkinFor(sys)
            skinDimmingStates.getValue(sys).intValue =
                prefs.getInt("skin_dimming_${sys.name.lowercase()}", 100).coerceIn(30, 100)
            overlayStates.getValue(sys).value = loadOverlayProfile(sys)
        }

        romFoldersState.value = loadRomFolders()
        raHardcoreState.value = prefs.getBoolean("ra_hardcore", false)
        hiddenPauseTilesState.value = (prefs.getStringSet("pause_menu_hidden_tiles", emptySet()) ?: emptySet()).toSet()
        pauseTileOrderState.value = (prefs.getString("pause_tile_order", "") ?: "")
            .split(',').map { it.trim() }.filter { it.isNotEmpty() }
        installedVulkanDriversState.value = loadInstalledVulkanDrivers()
        activeVirtualPortState.intValue = prefs.getInt("active_virtual_port", 0).coerceIn(0, 1)
        gamepadAssignmentsState.value = prefs.getString("gamepad_port_map_json", null)?.let { raw ->
            runCatching { json.decodeFromString<Map<String, Int>>(raw) }.getOrNull()
        }.orEmpty()
        _cachedRomsFlow.value = getCachedRoms()
        _sgwInstalledMetaFlow.value = getSgwInstalledMeta()
    }

    private fun bundledBiosDir(context: Context): java.io.File =
        java.io.File(context.filesDir, "bios").apply { mkdirs() }

    fun ensureBundledBiosExtracted(context: Context) {
        val dir = bundledBiosDir(context)
        val targetBundleVer = 101
        val currentBundleVer = if (::prefs.isInitialized) prefs.getInt("bios_bundle_version", 0) else 0
        val forceOverwrite = currentBundleVer < targetBundleVer
        fun walk(assetRel: String) {
            val children = runCatching { context.assets.list(assetRel) }.getOrNull() ?: return
            if (children.isEmpty()) {
                val rel = assetRel.removePrefix("bios/").trimStart('/')
                if (rel.isEmpty()) return
                val dst = java.io.File(dir, rel)
                if (!forceOverwrite && dst.isFile && dst.length() > 0L) return
                dst.parentFile?.mkdirs()
                runCatching {
                    context.assets.open(assetRel).use { input ->
                        dst.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                return
            }
            for (child in children) {
                walk("$assetRel/$child")
            }
        }
        walk("bios")
        if (forceOverwrite && ::prefs.isInitialized) {
            prefs.edit().putInt("bios_bundle_version", targetBundleVer).apply()
        }
    }

    private fun detectDeviceCapabilities(context: Context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        if (am != null) {
            am.getMemoryInfo(mi)
            detectedTotalRamMb = (mi.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        }
        detectedPrimaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val profile = runCatching {
            com.stormdream.emulator.impl.DevicePerformanceProfiler.inspectDevice(context)
        }.getOrNull()
        val is32BitOnly = Build.SUPPORTED_64_BIT_ABIS.isEmpty()
        isLowEndDevice = profile?.recommendsLiteMode ?: (is32BitOnly || detectedTotalRamMb < 3200L || (am?.isLowRamDevice == true))
    }

    fun applyAppLanguage(tag: String) {
        val locales = if (tag.isBlank() || tag == "system") {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        if (AppCompatDelegate.getApplicationLocales() != locales) {
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    fun getAppOrientation(): AppOrientation {
        if (!::prefs.isInitialized) return AppOrientation.AUTO
        return AppOrientation.fromPrefValue(coreConfigState.value.appOrientation)
    }

    fun setAppOrientation(orientation: AppOrientation) {
        if (!::prefs.isInitialized) return
        updateCoreConfig { it.copy(appOrientation = orientation.prefValue) }
    }

    fun getEffectiveOptimizationProfile(): Int {
        val p = coreConfigState.value.optimizationProfile
        return if (p in 0..3) p else if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED
    }

    private fun sanitizeCoreConfig(cfg: DreamCoreConfig): DreamCoreConfig {
        val allowedStrength = when {
            cfg.depth3dStrength <= 37 -> 25
            cfg.depth3dStrength <= 62 -> 50
            cfg.depth3dStrength <= 87 -> 75
            else -> 100
        }
        return cfg.copy(
            resolutionScale = cfg.resolutionScale.coerceIn(1, 4),
            cableType = cfg.cableType.coerceIn(0, 2),
            vmuPalette = cfg.vmuPalette.coerceIn(0, 2),
            fsrQualityMode = cfg.fsrQualityMode.coerceIn(0, 5),
            rewindSpeed = cfg.rewindSpeed.coerceIn(0.5f, 4.0f),
            audioLatencyMs = cfg.audioLatencyMs.coerceIn(6, 96),
            audioStereoPanorama = cfg.audioStereoPanorama.coerceIn(0, 12),
            gamepadDeadzonePercent = cfg.gamepadDeadzonePercent.coerceIn(0, 35),
            stormCompilerMode = if (cfg.enableStormCompiler) {
                cfg.stormCompilerMode.coerceIn(NativeCore.COMPILER_LOW_LATENCY, NativeCore.COMPILER_AUTO)
            } else {
                NativeCore.COMPILER_LOW_LATENCY
            },
        )
    }

    fun setAutoSkinBezelOrientation(enabled: Boolean) {
        autoSkinBezelOrientationState.value = enabled
        if (::prefs.isInitialized) {
            prefs.edit().putBoolean("auto_skin_bezel_orientation", enabled).apply()
        }
        if (enabled) {
            ConsoleSystem.entries.forEach { sys ->
                val cur = getOverlayProfile(sys)
                if (cur.bezelStyle.isBlank() || cur.bezelStyle.equals("none", ignoreCase = true)) {
                    saveOverlayProfile(sys, cur.copy(bezelStyle = "hardware_art"))
                }
            }
            updateCoreConfig {
                it.copy(
                    consoleSkinEnabled = true,
                    aspectMode = if (it.aspectMode == 2) 0 else it.aspectMode,
                    depth3dMode = 0,
                )
            }
        } else {
            val skinEnabled = false
            val bezelEnabled = false
            if (!bezelEnabled) {
                ConsoleSystem.entries.forEach { sys ->
                    val cur = getOverlayProfile(sys)
                    if (!cur.bezelStyle.equals("none", ignoreCase = true)) {
                        saveOverlayProfile(sys, cur.copy(bezelStyle = "none"))
                    }
                }
            }
            updateCoreConfig { it.copy(consoleSkinEnabled = skinEnabled) }
        }
    }

    fun setConsoleSkinEnabled(enabled: Boolean) {
        if (enabled) {
            if (!autoSkinBezelOrientationState.value) {
                ConsoleSystem.entries.forEach { sys ->
                    val cur = getOverlayProfile(sys)
                    if (!cur.bezelStyle.equals("none", ignoreCase = true)) {
                        saveOverlayProfile(sys, cur.copy(bezelStyle = "none"))
                    }
                }
            }
            updateCoreConfig {
                it.copy(
                    consoleSkinEnabled = true,
                    aspectMode = if (it.aspectMode == 2) 0 else it.aspectMode,
                    depth3dMode = 0,
                )
            }
        } else {
            updateCoreConfig { it.copy(consoleSkinEnabled = false) }
        }
    }

    private fun loadCoreConfig(): DreamCoreConfig {
        val raw = prefs.getString("core_config_json", null)
        if (!raw.isNullOrBlank()) {
            runCatching { return sanitizeCoreConfig(json.decodeFromString<DreamCoreConfig>(raw)) }
        }
        return DreamCoreConfig()
    }

    fun updateCoreConfig(transform: (DreamCoreConfig) -> DreamCoreConfig) {
        val next = sanitizeCoreConfig(transform(coreConfigState.value)).copy(updateChannel = "stable")
        coreConfigState.value = next
        if (::prefs.isInitialized) {
            prefs.edit()
                .putString("core_config_json", json.encodeToString(next))
                .putBoolean("sgw_direct_play_enabled", next.sgwDirectPlayEnabled)
                .commit()
        }
        prefsRevisionState.intValue++
    }

    fun isSgwDirectPlayEnabled(): Boolean = coreConfigState.value.sgwDirectPlayEnabled

    fun setSgwDirectPlayEnabled(enabled: Boolean) {
        updateCoreConfig { it.copy(sgwDirectPlayEnabled = enabled) }
    }

    fun toggleCloudFavorite(uriString: String) {
        updateCoreConfig { cfg ->
            val next = if (uriString in cfg.cloudFavoriteUris) {
                cfg.cloudFavoriteUris.filterNot { it == uriString }
            } else {
                cfg.cloudFavoriteUris + uriString
            }
            cfg.copy(cloudFavoriteUris = next)
        }
    }

    fun skinStateFor(system: ConsoleSystem) = skinStates.getValue(system)
    fun skinDimmingStateFor(system: ConsoleSystem) = skinDimmingStates.getValue(system)
    fun overlayStateFor(system: ConsoleSystem) = overlayStates.getValue(system)

    fun getSkinKey(system: ConsoleSystem): String = skinStates.getValue(system).value

    fun setSkinKey(system: ConsoleSystem, key: String) {
        skinStates.getValue(system).value = key
        prefs.edit().putString("skin_${system.name.lowercase()}", key).apply()
    }

    fun getSkinDimming(system: ConsoleSystem): Int = skinDimmingStates.getValue(system).intValue

    fun setSkinDimming(system: ConsoleSystem, percent: Int) {
        val clamped = percent.coerceIn(30, 100)
        skinDimmingStates.getValue(system).intValue = clamped
        prefs.edit().putInt("skin_dimming_${system.name.lowercase()}", clamped).apply()
    }

    private fun overlayPrefKey(system: ConsoleSystem): String =
        "dream_overlay_profile_v1_${system.name.lowercase()}"

    private fun sanitizeOverlayForSystem(system: ConsoleSystem, profile: SystemOverlayProfile): SystemOverlayProfile {
        if (!system.isArcadeSystem) return profile
        val eff = profile.effectiveLeftControlModeFor(system)
        return if (profile.effectiveLeftControlMode == LeftControlMode.DPAD || !profile.useAnalogStick) {
            profile.copy(leftControlMode = eff.key, useAnalogStick = true)
        } else {
            profile
        }
    }

    fun loadOverlayProfile(system: ConsoleSystem): SystemOverlayProfile {
        val raw = prefs.getString(overlayPrefKey(system), null)
        if (!raw.isNullOrBlank()) {
            val decoded = runCatching { json.decodeFromString<SystemOverlayProfile>(raw) }.getOrNull()
            if (decoded != null) {
                if (decoded.layoutVersion < 13) {
                    val isPre10 = decoded.layoutVersion < 10
                    val migrated = sanitizeOverlayForSystem(
                        system,
                        decoded.copy(
                            layoutVersion = 13,
                            showTurboButtons = false,
                            portraitControls = if (isPre10) OrientationControlsLayout.defaultPortrait(system) else decoded.portraitControls,
                            landscapeControls = if (isPre10) OrientationControlsLayout.defaultLandscape(system) else decoded.landscapeControls,
                        ),
                    )
                    prefs.edit().putString(overlayPrefKey(system), json.encodeToString(migrated)).apply()
                    return migrated
                }
                return sanitizeOverlayForSystem(system, decoded)
            }
        }
        return defaultOverlayFor(system)
    }

    fun getOverlayProfile(system: ConsoleSystem): SystemOverlayProfile = overlayStates.getValue(system).value

    fun saveOverlayProfile(system: ConsoleSystem, profile: SystemOverlayProfile) {
        val sanitized = sanitizeOverlayForSystem(system, profile)
        overlayStates.getValue(system).value = sanitized
        prefs.edit().putString(overlayPrefKey(system), json.encodeToString(sanitized)).apply()
    }

    fun updateOverlayProfile(system: ConsoleSystem, transform: (SystemOverlayProfile) -> SystemOverlayProfile) {
        val next = transform(getOverlayProfile(system))
        if (!autoSkinBezelOrientationState.value && !next.bezelStyle.equals("none", ignoreCase = true) && coreConfigState.value.consoleSkinEnabled) {
            updateCoreConfig { it.copy(consoleSkinEnabled = false) }
        }
        saveOverlayProfile(system, next)
    }

    fun resetAllSettings() {
        val defaultCfg = sanitizeCoreConfig(
            DreamCoreConfig(
                optimizationProfile = if (isLowEndDevice) NativeCore.OPT_LITE else NativeCore.OPT_BALANCED,
            ),
        )
        coreConfigState.value = defaultCfg
        prefs.edit().putString("core_config_json", json.encodeToString(defaultCfg)).apply()

        ConsoleSystem.entries.forEach { sys ->
            setSkinKey(sys, defaultSkinFor(sys))
            setSkinDimming(sys, 100)
            saveOverlayProfile(sys, defaultOverlayFor(sys))
        }
        resetKeyMappings()
        setHiddenPauseTiles(emptySet())
        setActiveQuickSlot(1)
        setAutoSkinBezelOrientation(false)
        applyAppLanguage(defaultCfg.appLanguage)
    }

    private fun loadRomFolders(): List<String> {
        val raw = prefs.getString("rom_folder_uris_json", null)
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull()
            if (parsed != null) {
                return parsed.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            }
        }
        val legacy = prefs.getStringSet("rom_folder_uris", null)
        if (!legacy.isNullOrEmpty()) {
            val migrated = legacy.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            saveRomFolders(migrated)
            return migrated
        }
        return emptyList()
    }

    private fun saveRomFolders(list: List<String>) {
        val clean = list.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        prefs.edit()
            .putString("rom_folder_uris_json", json.encodeToString(clean))
            .putStringSet("rom_folder_uris", HashSet(clean))
            .apply()
    }

    fun getRomFolders(): Set<String> = romFoldersState.value.toSet()
    fun getRomFoldersList(): List<String> = romFoldersState.value

    fun addRomFolder(uriString: String) {
        val trimmed = uriString.trim()
        if (trimmed.isBlank()) return
        val current = romFoldersState.value
        if (trimmed in current) return
        val next = current + trimmed
        saveRomFolders(next)
        romFoldersState.value = next
        romFoldersDirty = true
    }

    fun removeRomFolder(uriString: String) {
        val current = romFoldersState.value
        if (uriString !in current) return
        val next = current.filterNot { it == uriString }
        saveRomFolders(next)
        romFoldersState.value = next
        romFoldersDirty = true
    }

    fun getCachedRoms(): List<RomEntry> {
        if (!::prefs.isInitialized) return emptyList()
        synchronized(romCacheLock) {
            val raw = prefs.getString("cached_roms_json", null) ?: return emptyList()
            return runCatching { json.decodeFromString<List<RomEntry>>(raw) }.getOrDefault(emptyList())
        }
    }

    fun saveCachedRoms(roms: List<RomEntry>) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            prefs.edit().putString("cached_roms_json", json.encodeToString(roms)).apply()
            _cachedRomsFlow.value = roms
        }
    }

    fun pruneMissingCachedRoms(context: Context): List<RomEntry> {
        if (!::prefs.isInitialized) return emptyList()
        val cached = getCachedRoms()
        val meta = getSgwInstalledMeta()
        val unreachableFolders = getRomFoldersList().filter { folderStr ->
            val treeUri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: return@filter false
            if (treeUri.scheme == "file") {
                val dir = treeUri.path?.let(::File)
                dir == null || !dir.isDirectory || !dir.canRead()
            } else {
                val doc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
                doc == null || !doc.exists() || !doc.isDirectory
            }
        }
        val existingRoms = cached.filter { rom ->
            if (rom.isCloudSgw || rom.uriString.startsWith("sgw://")) return@filter false
            if (RomDeletionHelper.belongsToUnreachableFolder(rom.uriString, unreachableFolders)) return@filter true
            doesRomExistOnDisk(context, rom.uriString)
        }
        if (existingRoms.size != cached.size) {
            saveCachedRoms(existingRoms)
        }
        val existingUris = existingRoms.mapTo(HashSet(existingRoms.size)) { it.uriString }
        val staleMetaKeys = meta.keys.filter { key ->
            key !in existingUris && !doesRomExistOnDisk(context, key)
        }
        if (staleMetaKeys.isNotEmpty()) {
            val cleaned = meta.toMutableMap()
            staleMetaKeys.forEach { cleaned.remove(it) }
            saveSgwInstalledMetaMap(cleaned)
        }
        return existingRoms
    }

    private fun doesRomExistOnDisk(context: Context, uriStr: String): Boolean {
        if (uriStr.isBlank()) return false
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return false
        val scheme = uri.scheme
        if (scheme == null || scheme == "file") {
            val path = uri.path ?: uriStr
            val f = File(path)
            return f.exists() && f.isFile && f.length() > 0L
        }
        val docExists = runCatching {
            DocumentFile.fromSingleUri(context, uri)?.let { it.exists() && it.isFile }
        }.getOrNull()
        if (docExists == true) return true
        val fdExists = runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize > 0L } ?: false
        }.getOrDefault(false)
        if (fdExists) return true
        if (scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
            if (docId != null && docId.startsWith("primary:")) {
                val rel = docId.removePrefix("primary:").trimStart('/')
                val f = File("/storage/emulated/0", rel)
                return f.exists() && f.isFile && f.length() > 0L
            }
        }
        return false
    }

    fun getCachedRaGameIds(): MutableMap<String, Int> {
        val raw = prefs.getString("ra_hash_gameid_cache_v1", null) ?: return mutableMapOf()
        return runCatching { json.decodeFromString<Map<String, Int>>(raw).toMutableMap() }.getOrDefault(mutableMapOf())
    }

    fun saveCachedRaGameIds(map: Map<String, Int>) {
        prefs.edit().putString("ra_hash_gameid_cache_v1", json.encodeToString(map)).apply()
    }

    fun getCheatsForRom(romKey: String): List<CheatItem> {
        val raw = prefs.getString("cheats_$romKey", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<CheatItem>>(raw) }.getOrDefault(emptyList())
    }

    fun saveCheatsForRom(romKey: String, cheats: List<CheatItem>) {
        prefs.edit().putString("cheats_$romKey", json.encodeToString(cheats)).apply()
    }

    fun getRomFilter(): RomFilter {
        val name = prefs.getString("rom_filter", RomFilter.ALL.name) ?: RomFilter.ALL.name
        return runCatching { RomFilter.valueOf(name) }.getOrDefault(RomFilter.ALL)
    }

    fun setRomFilter(filter: RomFilter) {
        prefs.edit().putString("rom_filter", filter.name).apply()
    }

    fun getRomSortMode(): RomSortMode {
        val name = prefs.getString("rom_sort_mode", RomSortMode.TITLE.name) ?: RomSortMode.TITLE.name
        return runCatching { RomSortMode.valueOf(name) }.getOrDefault(RomSortMode.TITLE)
    }

    fun setRomSortMode(mode: RomSortMode) {
        prefs.edit().putString("rom_sort_mode", mode.name).apply()
    }

    fun getRomViewMode(): RomViewMode {
        val name = prefs.getString("rom_view_mode", RomViewMode.LIST.name) ?: RomViewMode.LIST.name
        return runCatching { RomViewMode.valueOf(name) }.getOrDefault(RomViewMode.LIST)
    }

    fun setRomViewMode(mode: RomViewMode) {
        prefs.edit().putString("rom_view_mode", mode.name).apply()
    }

    private fun keyMapPrefName(action: PhysicalAction, player: Int): String =
        if (player == 1) "key_map_p2_${action.name}" else "key_map_${action.name}"

    fun getKeyCodeForAction(action: PhysicalAction, player: Int = 0): Int {
        val defCode = if (player == 1) 0 else action.defaultKeyCode
        return if (::prefs.isInitialized) prefs.getInt(keyMapPrefName(action, player), defCode) else defCode
    }

    fun setKeyCodeForAction(action: PhysicalAction, keyCode: Int, player: Int = 0) {
        if (::prefs.isInitialized) {
            prefs.edit().putInt(keyMapPrefName(action, player), keyCode).apply()
            inputBindingsRevisionState.intValue++
        }
    }

    fun clearKeyCodeForAction(action: PhysicalAction, player: Int = 0) {
        if (::prefs.isInitialized) {
            prefs.edit().putInt(keyMapPrefName(action, player), 0).apply()
            inputBindingsRevisionState.intValue++
        }
    }

    fun clearAllKeyMappings(player: Int = 0) {
        if (!::prefs.isInitialized) return
        val edit = prefs.edit()
        PhysicalAction.entries.forEach { edit.putInt(keyMapPrefName(it, player), 0) }
        edit.apply()
        inputBindingsRevisionState.intValue++
    }

    fun resetKeyMappings(player: Int = 0) {
        if (!::prefs.isInitialized) return
        val edit = prefs.edit()
        PhysicalAction.entries.forEach { edit.remove(keyMapPrefName(it, player)) }
        edit.apply()
        inputBindingsRevisionState.intValue++
    }

    fun setActiveVirtualPort(port: Int) {
        val clamped = port.coerceIn(0, 1)
        activeVirtualPortState.intValue = clamped
        if (::prefs.isInitialized) {
            prefs.edit().putInt("active_virtual_port", clamped).apply()
        }
    }

    private fun saveGamepadAssignments(map: Map<String, Int>) {
        gamepadAssignmentsState.value = map
        if (::prefs.isInitialized) {
            prefs.edit().putString("gamepad_port_map_json", json.encodeToString(map)).apply()
        }
    }

    fun setGamepadPortAssignment(descriptor: String, port: Int) {
        if (descriptor.isBlank()) return
        val next = gamepadAssignmentsState.value.toMutableMap()
        next[descriptor] = port.coerceIn(0, 1)
        saveGamepadAssignments(next)
    }

    fun resolveGamepadPort(device: android.view.InputDevice?, connectedDescriptors: List<String> = emptyList()): Int {
        if (device == null) return 0
        val desc = device.descriptor?.takeIf { it.isNotBlank() } ?: device.name.orEmpty()
        gamepadAssignmentsState.value[desc]?.let { return it.coerceIn(0, 1) }
        val idx = connectedDescriptors.indexOf(desc)
        if (idx >= 0) return if (idx % 2 == 1) 1 else 0
        val ctrlNum = runCatching { device.controllerNumber }.getOrDefault(1)
        return if (connectedDescriptors.size > 1 && ctrlNum >= 2) 1 else 0
    }

    fun swapPlayerGamepadAssignments(connectedDescriptors: List<String> = emptyList()) {
        val cur = gamepadAssignmentsState.value.toMutableMap()
        val keys = (cur.keys + connectedDescriptors.filter { it.isNotBlank() }).distinct()
        if (keys.isEmpty()) return
        keys.forEachIndexed { idx, desc ->
            val prevPort = cur[desc] ?: if (idx % 2 == 1) 1 else 0
            cur[desc] = if (prevPort == 0) 1 else 0
        }
        saveGamepadAssignments(cur)
    }

    fun getHiddenPauseTiles(): Set<String> =
        if (::prefs.isInitialized) hiddenPauseTilesState.value else emptySet()

    fun setHiddenPauseTiles(keys: Set<String>) {
        val snapshot = keys.toSet()
        hiddenPauseTilesState.value = snapshot
        if (::prefs.isInitialized) {
            prefs.edit().putStringSet("pause_menu_hidden_tiles", HashSet(snapshot)).apply()
        }
        prefsRevisionState.intValue++
    }

    fun getPauseTileOrder(): List<String> = pauseTileOrderState.value

    fun setPauseTileOrder(order: List<String>) {
        val clean = order.map { it.trim() }.filter { it.isNotEmpty() }
        pauseTileOrderState.value = clean
        if (::prefs.isInitialized) {
            if (clean.isEmpty()) {
                prefs.edit().remove("pause_tile_order").apply()
            } else {
                prefs.edit().putString("pause_tile_order", clean.joinToString(",")).apply()
            }
        }
        prefsRevisionState.intValue++
    }
    fun getActiveQuickSlot(): Int = prefs.getInt("active_quick_slot", 1).coerceIn(1, 10)
    fun setActiveQuickSlot(slot: Int) {
        prefs.edit().putInt("active_quick_slot", slot.coerceIn(1, 10)).apply()
    }

    fun getRaUsername(): String = prefs.getString("ra_username", "") ?: ""
    fun getRaToken(): String = prefs.getString("ra_token", "") ?: ""
    fun isRaEnabled(): Boolean = prefs.getBoolean("ra_enabled", true)
    fun isRaHardcore(): Boolean = prefs.getBoolean("ra_hardcore", false)
    fun isRaRichPresence(): Boolean = prefs.getBoolean("ra_rich_presence", true)
    fun isRaEncore(): Boolean = prefs.getBoolean("ra_encore", false)
    fun isRaUnofficial(): Boolean = prefs.getBoolean("ra_unofficial", false)
    fun isRaNotifications(): Boolean = prefs.getBoolean("ra_notifications", true)
    fun isRaOfflineSoftcore(): Boolean = prefs.getBoolean("ra_offline_softcore", true)
    fun isRaChallengeIndicators(): Boolean = prefs.getBoolean("ra_challenge_indicators", true)
    fun isRaProgressIndicators(): Boolean = prefs.getBoolean("ra_progress_indicators", true)
    fun isRaLeaderboardIndicators(): Boolean = prefs.getBoolean("ra_leaderboard_indicators", true)
    fun isLeaderboardPopupsEnabled(): Boolean = isRaLeaderboardIndicators()
    fun getRaNotifPosition(): String = prefs.getString("ra_notif_position", "top") ?: "top"
    fun getRaNotifStyle(): String = prefs.getString("ra_notif_style", "detailed") ?: "detailed"
    fun getRaNotifSound(): String = prefs.getString("ra_notif_sound", "chime") ?: "chime"
    fun getRaPendingQueueCount(): Int {
        val raw = getRaPendingQueueJson()
        return runCatching { org.json.JSONArray(raw).length() }.getOrDefault(0)
    }
    fun getRaPoints(): Int = prefs.getInt("ra_points", 0)
    fun getRaSoftcorePoints(): Int = prefs.getInt("ra_softcore_points", 0)
    fun getRaRank(): Int = prefs.getInt("ra_rank", 0)
    fun getRaMotto(): String = prefs.getString("ra_motto", "") ?: ""

    fun setRaCredentials(username: String, token: String) {
        prefs.edit().putString("ra_username", username).putString("ra_token", token).apply()
    }
    fun setRaProfileStats(points: Int, softcorePoints: Int, rank: Int, motto: String) {
        prefs.edit()
            .putInt("ra_points", points)
            .putInt("ra_softcore_points", softcorePoints)
            .putInt("ra_rank", rank)
            .putString("ra_motto", motto)
            .apply()
    }
    fun setRaEnabled(v: Boolean) { prefs.edit().putBoolean("ra_enabled", v).apply() }
    fun setRaHardcore(v: Boolean) {
        raHardcoreState.value = v
        prefs.edit().putBoolean("ra_hardcore", v).apply()
    }
    fun setRaRichPresence(v: Boolean) { prefs.edit().putBoolean("ra_rich_presence", v).apply() }
    fun setRaEncore(v: Boolean) { prefs.edit().putBoolean("ra_encore", v).apply() }
    fun setRaUnofficial(v: Boolean) { prefs.edit().putBoolean("ra_unofficial", v).apply() }
    fun setRaNotifications(v: Boolean) { prefs.edit().putBoolean("ra_notifications", v).apply() }
    fun setRaOfflineSoftcore(v: Boolean) { prefs.edit().putBoolean("ra_offline_softcore", v).apply() }
    fun setRaChallengeIndicators(v: Boolean) { prefs.edit().putBoolean("ra_challenge_indicators", v).apply() }
    fun setRaProgressIndicators(v: Boolean) { prefs.edit().putBoolean("ra_progress_indicators", v).apply() }
    fun setRaLeaderboardIndicators(v: Boolean) { prefs.edit().putBoolean("ra_leaderboard_indicators", v).apply() }
    fun setLeaderboardPopupsEnabled(v: Boolean) { setRaLeaderboardIndicators(v) }
    fun setRaNotifPosition(v: String) { prefs.edit().putString("ra_notif_position", v).apply() }
    fun setRaNotifStyle(v: String) { prefs.edit().putString("ra_notif_style", v).apply() }
    fun setRaNotifSound(v: String) { prefs.edit().putString("ra_notif_sound", v).apply() }

    fun getRaPendingQueueJson(): String {
        return try {
            prefs.getString("ra_pending_queue", "[]")?.takeIf { it.isNotBlank() } ?: "[]"
        } catch (_: ClassCastException) {
            val legacy = runCatching { prefs.getStringSet("ra_pending_queue", emptySet()) }.getOrNull().orEmpty()
            val arr = org.json.JSONArray()
            for (item in legacy) {
                val id = item.toIntOrNull() ?: continue
                arr.put(org.json.JSONObject().apply {
                    put("kind", "achievement")
                    put("id", id)
                    put("hardcore", false)
                    put("score", 0)
                    put("hash", "")
                    put("timestamp", System.currentTimeMillis())
                })
            }
            val migrated = arr.toString()
            prefs.edit().remove("ra_pending_queue").putString("ra_pending_queue", migrated).apply()
            migrated
        }
    }

    fun saveRaPendingQueueJson(jsonArrayStr: String) {
        prefs.edit().putString("ra_pending_queue", jsonArrayStr).apply()
    }

    fun clearRaPendingQueue() { prefs.edit().remove("ra_pending_queue").apply() }

    fun clearRaAccount() {
        prefs.edit()
            .remove("ra_username")
            .remove("ra_token")
            .remove("ra_points")
            .remove("ra_softcore_points")
            .remove("ra_rank")
            .remove("ra_motto")
            .apply()
    }

    fun getSkippedUpdateVersion(): String = prefs.getString("skipped_update_version", "") ?: ""
    fun setSkippedUpdateVersion(ver: String) {
        prefs.edit().putString("skipped_update_version", ver).apply()
    }

    fun getSgwInstalledMeta(): Map<String, SgwInstalledMeta> {
        if (!::prefs.isInitialized) return emptyMap()
        synchronized(romCacheLock) {
            val raw = prefs.getString("sgw_installed_meta_v1", null) ?: return emptyMap()
            return runCatching { json.decodeFromString<Map<String, SgwInstalledMeta>>(raw) }.getOrDefault(emptyMap())
        }
    }

    fun putSgwInstalledMeta(meta: SgwInstalledMeta) {
        saveSgwInstalledMeta(meta)
    }

    fun saveSgwInstalledMeta(meta: SgwInstalledMeta) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            val map = getSgwInstalledMeta().toMutableMap()
            map[meta.uriString] = meta
            prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(map)).apply()
            _sgwInstalledMetaFlow.value = map.toMap()
        }
    }

    fun saveSgwInstalledMetaMap(map: Map<String, SgwInstalledMeta>) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            val copy = map.toMap()
            prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(copy)).apply()
            _sgwInstalledMetaFlow.value = copy
        }
    }

    fun removeSgwInstalledMeta(uriString: String) {
        if (!::prefs.isInitialized) return
        synchronized(romCacheLock) {
            val map = getSgwInstalledMeta().toMutableMap()
            if (map.remove(uriString) != null) {
                prefs.edit().putString("sgw_installed_meta_v1", json.encodeToString(map)).apply()
                _sgwInstalledMetaFlow.value = map.toMap()
            }
        }
    }

    private fun loadInstalledVulkanDrivers(): List<InstalledVulkanDriver> {
        val raw = prefs.getString("installed_vulkan_drivers", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<InstalledVulkanDriver>>(raw) }
            .getOrDefault(emptyList())
            .filter { java.io.File(it.soPath).isFile }
    }

    fun getInstalledVulkanDrivers(): List<InstalledVulkanDriver> {
        if (!::prefs.isInitialized) return emptyList()
        return installedVulkanDriversState.value
    }

    fun saveInstalledVulkanDrivers(drivers: List<InstalledVulkanDriver>) {
        installedVulkanDriversState.value = drivers
        prefs.edit().putString("installed_vulkan_drivers", json.encodeToString(drivers)).commit()
    }

    fun getFsrSharpness(): Int = coreConfigState.value.fsrSharpness.coerceIn(0, 100)
    fun getFsrQualityMode(): Int = coreConfigState.value.fsrQualityMode.coerceIn(0, 5)
    fun isFrameGenerationEnabled(): Boolean = coreConfigState.value.frameGenerationEnabled

    fun exportAllPrefsJson(): String = buildString {
        appendLine("{")
        ConsoleSystem.entries.forEach { sys ->
            appendLine("  \"skin_${sys.name.lowercase()}\": \"${getSkinKey(sys)}\",")
        }
        appendLine("  \"coreConfig\": ${json.encodeToString(coreConfigState.value)}")
        append("}")
    }
}
