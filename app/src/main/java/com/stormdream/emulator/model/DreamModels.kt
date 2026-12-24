package com.stormdream.emulator.model

import kotlinx.serialization.Serializable
import ru.stormgames.dream.NativeCore

enum class ConsoleSystem(
    val label: String,
    val fullName: String,
    val linkedGroup: String,
) {
    DREAMCAST("Sega Dreamcast", "Sega Dreamcast", "dreamcast"),
    VMU("Sega VMU", "Sega VMU", "vmu"),
    NAOMI("Sega Naomi", "Sega Naomi", "naomi"),
    NAOMI2("Sega Naomi 2", "Sega Naomi 2", "naomi2"),
    ATOMISWAVE("Sammy Atomiswave", "Sammy Atomiswave", "atomiswave"),
    HIKARU("Sega Hikaru", "Sega Hikaru", "hikaru"),
    SYSTEM_SP("Sega System SP", "Sega System SP", "system_sp");

    fun matchesLinkedGroup(other: ConsoleSystem): Boolean =
        this == other || linkedGroup == other.linkedGroup

    val platformId: Int
        get() = when (this) {
            DREAMCAST -> NativeCore.PLATFORM_DREAMCAST
            VMU -> NativeCore.PLATFORM_VMU
            NAOMI -> NativeCore.PLATFORM_NAOMI
            NAOMI2 -> NativeCore.PLATFORM_NAOMI2
            ATOMISWAVE -> NativeCore.PLATFORM_ATOMISWAVE
            HIKARU -> NativeCore.PLATFORM_HIKARU
            SYSTEM_SP -> NativeCore.PLATFORM_SYSTEM_SP
        }

    val isArcadeSystem: Boolean
        get() = this == NAOMI || this == NAOMI2 || this == ATOMISWAVE || this == HIKARU || this == SYSTEM_SP

    val bezelPlatformKey: String
        get() = when (this) {
            DREAMCAST -> "dreamcast"
            VMU -> "vmu"
            NAOMI -> "naomi"
            NAOMI2 -> "naomi2"
            ATOMISWAVE -> "atomiswave"
            HIKARU -> "hikaru"
            SYSTEM_SP -> "system_sp"
        }

    companion object {
        fun fromPlatform(platform: Int): ConsoleSystem = when (platform) {
            NativeCore.PLATFORM_VMU -> VMU
            NativeCore.PLATFORM_NAOMI -> NAOMI
            NativeCore.PLATFORM_NAOMI2 -> NAOMI2
            NativeCore.PLATFORM_ATOMISWAVE -> ATOMISWAVE
            NativeCore.PLATFORM_HIKARU -> HIKARU
            NativeCore.PLATFORM_SYSTEM_SP -> SYSTEM_SP
            else -> DREAMCAST
        }
    }
}

enum class RomFilter {
    ALL,
    FAVORITES,
    RECENTLY_PLAYED,
    UNPLAYED,
    HAS_SAVES,
    DREAMCAST,
    VMU,
    NAOMI,
    NAOMI2,
    ATOMISWAVE,
    HIKARU,
    SYSTEM_SP,
    RUS_TRANSLATIONS,
    RETRO_ACHIEVEMENTS;

    val targetSystem: ConsoleSystem?
        get() = when (this) {
            DREAMCAST -> ConsoleSystem.DREAMCAST
            VMU -> ConsoleSystem.VMU
            NAOMI -> ConsoleSystem.NAOMI
            NAOMI2 -> ConsoleSystem.NAOMI2
            ATOMISWAVE -> ConsoleSystem.ATOMISWAVE
            HIKARU -> ConsoleSystem.HIKARU
            SYSTEM_SP -> ConsoleSystem.SYSTEM_SP
            else -> null
        }

    val linkedGroup: String?
        get() = targetSystem?.linkedGroup

    fun matchesPlatform(platform: Int): Boolean {
        val group = linkedGroup ?: return true
        return ConsoleSystem.fromPlatform(platform).linkedGroup == group
    }
}

enum class RomSortMode {
    TITLE,
    RECENT,
    PLATFORM,
    PLAY_TIME,
}

enum class RomViewMode {
    GRID,
    LIST,
}

enum class OverlayLayoutPreset(val key: String) {
    CLASSIC_HANDHELD("classic_handheld"),
    WIDE_GRIP("wide_grip"),
    COMPACT_MINIMAL("compact_minimal"),
    FLOATING_GLASS("floating_glass"),
    CUSTOM("custom");

    companion object {
        fun fromKey(key: String?): OverlayLayoutPreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CLASSIC_HANDHELD
    }
}

enum class RightStickMapping(val key: String) {
    DPAD("dpad"),
    AB_LR("ab_lr"),
    TURBO_AB("turbo_ab"),
    HOTKEYS("hotkeys");

    companion object {
        fun fromKey(key: String?): RightStickMapping =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: AB_LR
    }
}

enum class LeftControlMode(val key: String) {
    DPAD("dpad"),
    STICK("stick"),
    FLOATING_STICK("floating_stick");

    companion object {
        fun fromKey(key: String?, fallbackStick: Boolean): LeftControlMode =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
                ?: if (fallbackStick) STICK else DPAD
    }
}

@Serializable
data class CustomControlPos(
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1.0f,
)

@Serializable
data class OrientationControlsLayout(
    val dpadPos: CustomControlPos,
    val abPos: CustomControlPos,
    val btnAPos: CustomControlPos,
    val btnBPos: CustomControlPos,
    val selectPos: CustomControlPos,
    val startPos: CustomControlPos,
    val lPos: CustomControlPos,
    val rPos: CustomControlPos,
    val menuBtnPos: CustomControlPos,
    val rewindBtnPos: CustomControlPos,
    val fastForwardBtnPos: CustomControlPos,
    val quickSaveBtnPos: CustomControlPos,
    val quickLoadBtnPos: CustomControlPos,
    val screenshotBtnPos: CustomControlPos = CustomControlPos(0.91f, 0.048f, 1.0f),
    val turboAPos: CustomControlPos = CustomControlPos(0.900f, 0.635f, 1.0f),
    val turboBPos: CustomControlPos = CustomControlPos(0.730f, 0.690f, 1.0f),
    val rightStickPos: CustomControlPos = CustomControlPos(0.640f, 0.840f, 1.0f),
) {
    companion object {
        fun defaultPortrait(system: ConsoleSystem = ConsoleSystem.DREAMCAST): OrientationControlsLayout {
            val qy = 0.048f
            return OrientationControlsLayout(
                dpadPos = CustomControlPos(0.195f, 0.765f, 1.0f),
                abPos = CustomControlPos(0.815f, 0.775f, 1.0f),
                btnAPos = CustomControlPos(0.900f, 0.755f, 1.0f),
                btnBPos = CustomControlPos(0.730f, 0.815f, 1.0f),
                selectPos = CustomControlPos(0.340f, 0.925f, 1.0f),
                startPos = CustomControlPos(0.660f, 0.925f, 1.0f),
                lPos = CustomControlPos(0.170f, 0.565f, 1.0f),
                rPos = CustomControlPos(0.830f, 0.565f, 1.0f),
                rewindBtnPos = CustomControlPos(0.090f, qy, 1.0f),
                fastForwardBtnPos = CustomControlPos(0.254f, qy, 1.0f),
                menuBtnPos = CustomControlPos(0.418f, qy, 1.0f),
                quickSaveBtnPos = CustomControlPos(0.582f, qy, 1.0f),
                quickLoadBtnPos = CustomControlPos(0.746f, qy, 1.0f),
                screenshotBtnPos = CustomControlPos(0.910f, qy, 1.0f),
                turboAPos = CustomControlPos(0.900f, 0.635f, 1.0f),
                turboBPos = CustomControlPos(0.730f, 0.690f, 1.0f),
                rightStickPos = CustomControlPos(0.500f, 0.785f, 0.82f),
            )
        }

        fun defaultLandscape(system: ConsoleSystem = ConsoleSystem.DREAMCAST): OrientationControlsLayout {
            return OrientationControlsLayout(
                dpadPos = CustomControlPos(0.062f, 0.665f, 0.88f),
                abPos = CustomControlPos(0.935f, 0.725f, 0.94f),
                btnAPos = CustomControlPos(0.958f, 0.692f, 0.94f),
                btnBPos = CustomControlPos(0.892f, 0.778f, 0.94f),
                selectPos = CustomControlPos(0.062f, 0.915f, 1.0f),
                startPos = CustomControlPos(0.935f, 0.915f, 1.0f),
                lPos = CustomControlPos(0.062f, 0.275f, 1.0f),
                rPos = CustomControlPos(0.935f, 0.275f, 1.0f),
                menuBtnPos = CustomControlPos(0.028f, 0.105f, 1.0f),
                rewindBtnPos = CustomControlPos(0.080f, 0.105f, 1.0f),
                fastForwardBtnPos = CustomControlPos(0.132f, 0.105f, 1.0f),
                quickSaveBtnPos = CustomControlPos(0.868f, 0.105f, 1.0f),
                quickLoadBtnPos = CustomControlPos(0.920f, 0.105f, 1.0f),
                screenshotBtnPos = CustomControlPos(0.972f, 0.105f, 1.0f),
                turboAPos = CustomControlPos(0.958f, 0.525f, 0.94f),
                turboBPos = CustomControlPos(0.892f, 0.605f, 0.94f),
                rightStickPos = CustomControlPos(0.062f, 0.420f, 0.76f),
            )
        }
    }
}

@Serializable
data class ScreenRectConfig(
    val useCustom: Boolean = false,
    val screenPreset: Int = 0,
    val hideSkinInFullscreen: Boolean = true,
    val centerX: Float = 0.50f,
    val centerY: Float = 0.30f,
    val widthFraction: Float = 0.92f,
    val heightFraction: Float = 0.46f,
    val aspectMode: Int = 0,
    val rotationDeg: Int = 0,
)

@Serializable
data class SystemOverlayProfile(
    val layoutVersion: Int = 13,
    val layoutPreset: String = OverlayLayoutPreset.CLASSIC_HANDHELD.key,
    val buttonStyle: String = "storm_neon",
    val customAccentColorHex: String = "",
    val stickStyle: String = "classic",
    val hotkeyStyle: String = "circle",
    val buttonIconOverrides: Map<String, String> = emptyMap(),
    val uiThemeKey: String = "",
    val shaderOverlay: Int = NativeCore.FILTER_NEAREST,
    val retroArchShaderPath: String = "",
    val bezelStyle: String = "none",
    val customBezelPath: String = "",
    val bezelDimmingPercent: Int = 100,
    val opacityPercent: Int = 78,
    val scalePercent: Int = 100,
    val hapticsEnabled: Boolean = true,
    val showDpad: Boolean = true,
    val showABButtons: Boolean = true,
    val showStartSelect: Boolean = true,
    val showPlatformActions: Boolean = true,
    val showShoulders: Boolean = true,
    val showQuickStrip: Boolean = true,
    val showMenuBtn: Boolean = true,
    val showRewindBtn: Boolean = true,
    val showFastForwardBtn: Boolean = true,
    val showQuickSaveBtn: Boolean = true,
    val showQuickLoadBtn: Boolean = true,
    val showScreenshotBtn: Boolean = true,
    val separateABButtons: Boolean = false,
    val abSpacingPercent: Int = 132,
    val useAnalogStick: Boolean = true,
    val leftControlMode: String = "",
    val leftHandedMirror: Boolean = false,
    val showHotkeyDrawerByDefault: Boolean = false,
    val swapDpadAndStick: Boolean = false,
    val showRightStick: Boolean = false,
    val rightStickMapping: String = RightStickMapping.AB_LR.key,
    val showTurboButtons: Boolean = false,
    val portraitScreen: ScreenRectConfig = ScreenRectConfig(
        useCustom = false, screenPreset = 0, hideSkinInFullscreen = true, centerX = 0.50f, centerY = 0.30f, widthFraction = 0.94f, heightFraction = 0.43f, aspectMode = 0, rotationDeg = 0,
    ),
    val landscapeScreen: ScreenRectConfig = ScreenRectConfig(
        useCustom = false, screenPreset = 0, hideSkinInFullscreen = true, centerX = 0.50f, centerY = 0.50f, widthFraction = 1.0f, heightFraction = 1.0f, aspectMode = 0, rotationDeg = 0,
    ),
    val portraitControls: OrientationControlsLayout = OrientationControlsLayout.defaultPortrait(),
    val landscapeControls: OrientationControlsLayout = OrientationControlsLayout.defaultLandscape(),
    val dpadPos: CustomControlPos = CustomControlPos(0.102f, 0.665f, 1.0f),
    val abPos: CustomControlPos = CustomControlPos(0.895f, 0.725f, 1.0f),
    val btnAPos: CustomControlPos = CustomControlPos(0.938f, 0.682f, 1.0f),
    val btnBPos: CustomControlPos = CustomControlPos(0.852f, 0.768f, 1.0f),
    val startSelectPos: CustomControlPos = CustomControlPos(0.500f, 0.922f, 1.0f),
    val lPos: CustomControlPos = CustomControlPos(0.095f, 0.275f, 1.0f),
    val rPos: CustomControlPos = CustomControlPos(0.905f, 0.275f, 1.0f),
    val quickStripPos: CustomControlPos = CustomControlPos(0.500f, 0.068f, 1.0f),
) {
    val effectiveLeftControlMode: LeftControlMode
        get() = LeftControlMode.fromKey(leftControlMode, fallbackStick = useAnalogStick)

    fun effectiveLeftControlModeFor(system: ConsoleSystem): LeftControlMode {
        val raw = effectiveLeftControlMode
        return if (system.isArcadeSystem && raw == LeftControlMode.DPAD) LeftControlMode.STICK else raw
    }
}

@Serializable
data class CheatItem(
    val id: String,
    val name: String,
    val code: String,
    val enabled: Boolean = true,
)

private val YEAR_TAG_REGEX = Regex("""\s*[\(\[]\s*(?:19|20)\d{2}\b.*""")
private val BRACKET_TAG_REGEX = Regex("""\s*[\(\[].*""")

@Serializable
data class RomEntry(
    val uriString: String,
    val fileName: String,
    val internalTitle: String,
    val platform: Int,
    val gameCode: String,
    val region: String,
    val crc32: Long,
    val md5: String,
    val romSize: Long,
    val hwFlags: Int,
    val discIndex: Int = 1,
    val discCount: Int = 1,
    val vmuAttached: Boolean = true,
    val isFavorite: Boolean = false,
    val coreOverride: Int = -1,
    val softPatchUri: String = "",
    val customName: String = "",
    val lastPlayedEpochMs: Long = 0L,
    val totalPlaySeconds: Long = 0L,
    val isCloudSgw: Boolean = false,
    val sgwGameId: Int = 0,
    val sgwReleaseId: Int = 0,
    val sgwDownloadUrl: String = "",
    val sgwFallbackUrls: List<String> = emptyList(),
    val sgwCoverUrl: String? = null,
    val sgwIsStormTeam: Boolean = false,
    val sgwTranslator: String = "",
    val sgwVersion: String = "",
) {
    val consoleSystem: ConsoleSystem get() = ConsoleSystem.fromPlatform(platform)
    val platformLabel: String get() = ConsoleSystem.fromPlatform(platform).fullName

    val fileExtension: String get() {
        val ext = fileName.substringAfterLast('.', "").trim()
        return if (ext.isNotBlank() && ext.length <= 8) ".${ext.uppercase()}" else "-"
    }

    val displayTitle: String get() {
        ArcadeTitleResolver.resolveOrNull(fileName)?.let { return it }
        val base = fileName.substringBeforeLast('.').replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        if (base.isNotBlank() && !com.stormdream.emulator.data.RomRepository.isGenericRomTitle(base)) return base
        val cleanInternal = internalTitle.trim()
        if (cleanInternal.isNotBlank() && !com.stormdream.emulator.data.RomRepository.isGenericRomTitle(cleanInternal)) {
            return ArcadeTitleResolver.resolveOrNull(cleanInternal) ?: cleanInternal
        }
        return base.ifBlank { cleanInternal.ifBlank { fileName.replace('_', ' ') } }
    }

    val cleanTitleBeforeYear: String get() {
        val raw = displayTitle
        val yearMatch = YEAR_TAG_REGEX.find(raw)
        val cut = if (yearMatch != null) {
            raw.substring(0, yearMatch.range.first)
        } else {
            raw.replace(BRACKET_TAG_REGEX, "")
        }
        val trimmed = cut.trim().trimEnd('-', '_').trim()
        return trimmed.ifBlank { raw }
    }

    fun formattedTitle(useInternalTitle: Boolean): String =
        customName.trim().ifBlank {
            if (useInternalTitle && internalTitle.isNotBlank()) {
                ArcadeTitleResolver.resolveOrNull(internalTitle) ?: internalTitle
            } else {
                displayTitle
            }
        }

    val hasBattery: Boolean get() = (hwFlags and NativeCore.HW_BATTERY) != 0
    val hasVmu: Boolean get() = (hwFlags and NativeCore.HW_VMU) != 0
    val hasArcadeJvs: Boolean get() = (hwFlags and NativeCore.HW_ARCADE_JVS) != 0
    val hasHikaru: Boolean get() = (hwFlags and NativeCore.HW_HIKARU) != 0
    val hasMultiDisc: Boolean get() = (hwFlags and NativeCore.HW_MULTI_DISC) != 0
    val hasVgaBox: Boolean get() = (hwFlags and NativeCore.HW_VGA_BOX) != 0
    val hasRumblePack: Boolean get() = (hwFlags and NativeCore.HW_RUMBLE_PACK) != 0
    val hasPalTiming: Boolean get() = (hwFlags and NativeCore.HW_PAL_TIMING) != 0
}

@Serializable
data class DreamCoreConfig(
    val stormCompilerMode: Int = NativeCore.COMPILER_AUTO,
    val enableStormCompiler: Boolean = true,
    val regionMode: Int = NativeCore.REGION_AUTO,
    val widescreenHack: Boolean = false,
    val perPixelAlpha: Boolean = false,
    val cableType: Int = NativeCore.CABLE_COMPOSITE,
    val vmuPalette: Int = NativeCore.VMU_PALETTE_CLASSIC_GREEN,
    val enableVmuAudio: Boolean = true,
    val showVmuPip: Boolean = true,
    val vmuPipXPortrait: Float = -1f,
    val vmuPipYPortrait: Float = -1f,
    val vmuPipXLandscape: Float = -1f,
    val vmuPipYLandscape: Float = -1f,
    val biosDcDir: String = "",
    val vmuBiosPath: String = "",
    val colorCorrectionMode: Int = NativeCore.CC_DISABLED,
    val videoFilter: Int = NativeCore.FILTER_CRT_SCANLINES,
    val aspectMode: Int = 0,
    val audioHighpassMode: Int = NativeCore.HIGHPASS_ACCURATE,
    val audioInterpMode: Int = NativeCore.INTERP_HERMITE,
    val channelVolumes: List<Float> = listOf(1f, 1f),
    val masterVolume: Float = 1.0f,
    val audioMuted: Boolean = false,
    val runAheadFrames: Int = 0,
    val rewindEnabled: Boolean = true,
    val rewindBufferMb: Int = 32,
    val rewindInterval: Int = 2,
    val rewindSpeed: Float = 1.0f,
    val dynamicRateControl: Boolean = true,
    val drcMaxSkew: Float = 0.005f,
    val fastForwardMultiplier: Float = 3.0f,
    val showBootSplash: Boolean = false,
    val showTranslateButton: Boolean = false,
    val showLibretroCovers: Boolean = true,
    val showRaCovers: Boolean = false,
    val showPlatformBadge: Boolean = false,
    val showRegionBadge: Boolean = true,
    val showHardwareBadges: Boolean = true,
    val showRaBadge: Boolean = true,
    val sgwDirectPlayEnabled: Boolean = false,
    val cloudFavoriteUris: List<String> = emptyList(),
    val romDisplayNameMode: Int = 0,
    val graphicsBackend: Int = 1,
    val customVulkanDriverPath: String = "",
    val resolutionScale: Int = 1,
    val upscaleMode: Int = NativeCore.UPSCALE_NONE,
    val fsrSharpness: Int = 65,
    val fsrQualityMode: Int = 1,
    val frameGenerationEnabled: Boolean = false,
    val depth3dMode: Int = 0,
    val depth3dStrength: Int = 50,
    val cpuOverclockPct: Int = 100,
    val frameSkip: Int = 0,
    val optimizationProfile: Int = -1,
    val appLanguage: String = "system",
    val appOrientation: String = "auto",
    val extendedPauseMenu: Boolean = false,
    val autoCheckUpdates: Boolean = true,
    val updateChannel: String = "stable",
    val updateSourcePref: String = "auto",
    val autoCheckGameUpdates: Boolean = true,
    val showFpsCounter: Boolean = false,
    val fpsCounterPosition: Int = 0,
    val muteAudioOnFastForward: Boolean = false,
    val audioLatencyMs: Int = 48,
    val autoSaveOnExit: Boolean = true,
    val autoLoadOnStart: Boolean = false,
    val periodicAutoSaveMin: Int = 0,
    val consoleSkinEnabled: Boolean = false,
    val turboRateHz: Int = 15,
    val gamepadDeadzonePercent: Int = 15,
    val showTouchControls: Boolean = true,
    val hideTouchOnGamepad: Boolean = true,
    val keepHotkeysOnGamepad: Boolean = false,
    val fastForwardMode: String = FastForwardMode.TOGGLE.prefValue,
    val screenViewLocked: Boolean = false,
    val audioStereoPanorama: Int = 0,
    val tvCalibrationMode: String = "off",
    val tvCalibrationAsBackground: Boolean = false,
)

enum class FastForwardMode(val prefValue: String) {
    TOGGLE("toggle"),
    HOLD("hold");

    companion object {
        fun fromPrefValue(value: String?): FastForwardMode =
            entries.firstOrNull { it.prefValue.equals(value?.trim(), ignoreCase = true) } ?: TOGGLE
    }
}

object GamepadAxisBinding {
    const val AXIS_FLAG: Int = 0x40000000
    const val NEGATIVE_FLAG: Int = 0x20000000
    private const val AXIS_MASK: Int = 0x0000FFFF

    fun encode(axis: Int, positive: Boolean): Int {
        val sign = if (positive) 0 else NEGATIVE_FLAG
        return AXIS_FLAG or sign or (axis and AXIS_MASK)
    }

    fun isAxis(code: Int): Boolean = code != 0 && (code and AXIS_FLAG) != 0
    fun axisCode(code: Int): Int = code and AXIS_MASK
    fun isPositive(code: Int): Boolean = (code and NEGATIVE_FLAG) == 0

    fun formatAxisChip(code: Int): String {
        if (!isAxis(code)) return ""
        val axis = axisCode(code)
        val pos = isPositive(code)
        return when (axis) {
            android.view.MotionEvent.AXIS_Z -> if (pos) "RS ->" else "RS <-"
            android.view.MotionEvent.AXIS_RZ -> if (pos) "RS down" else "RS up"
            android.view.MotionEvent.AXIS_RX -> if (pos) "RX ->" else "RX <-"
            android.view.MotionEvent.AXIS_RY -> if (pos) "RY down" else "RY up"
            android.view.MotionEvent.AXIS_X -> if (pos) "LS ->" else "LS <-"
            android.view.MotionEvent.AXIS_Y -> if (pos) "LS down" else "LS up"
            android.view.MotionEvent.AXIS_HAT_X -> if (pos) "HAT ->" else "HAT <-"
            android.view.MotionEvent.AXIS_HAT_Y -> if (pos) "HAT down" else "HAT up"
            android.view.MotionEvent.AXIS_LTRIGGER,
            android.view.MotionEvent.AXIS_BRAKE -> "LT"
            android.view.MotionEvent.AXIS_RTRIGGER,
            android.view.MotionEvent.AXIS_GAS -> "RT"
            else -> {
                val name = android.view.MotionEvent.axisToString(axis).removePrefix("AXIS_")
                if (pos) "$name +" else "$name -"
            }
        }
    }
}

enum class PhysicalAction(val defaultKeyCode: Int, val coreKeyMask: Int = 0, val isTurbo: Boolean = false) {
    UP(android.view.KeyEvent.KEYCODE_DPAD_UP, NativeCore.KEY_UP),
    DOWN(android.view.KeyEvent.KEYCODE_DPAD_DOWN, NativeCore.KEY_DOWN),
    LEFT(android.view.KeyEvent.KEYCODE_DPAD_LEFT, NativeCore.KEY_LEFT),
    RIGHT(android.view.KeyEvent.KEYCODE_DPAD_RIGHT, NativeCore.KEY_RIGHT),
    A(android.view.KeyEvent.KEYCODE_BUTTON_A, NativeCore.KEY_A),
    B(android.view.KeyEvent.KEYCODE_BUTTON_B, NativeCore.KEY_B),
    X(android.view.KeyEvent.KEYCODE_BUTTON_X, NativeCore.KEY_X),
    Y(android.view.KeyEvent.KEYCODE_BUTTON_Y, NativeCore.KEY_Y),
    L(android.view.KeyEvent.KEYCODE_BUTTON_L1, NativeCore.KEY_L),
    R(android.view.KeyEvent.KEYCODE_BUTTON_R1, NativeCore.KEY_R),
    C(0, NativeCore.KEY_C),
    Z(0, NativeCore.KEY_Z),
    TURBO_A(0, NativeCore.KEY_A, isTurbo = true),
    TURBO_B(0, NativeCore.KEY_B, isTurbo = true),
    START(android.view.KeyEvent.KEYCODE_BUTTON_START, NativeCore.KEY_START),
    COIN(android.view.KeyEvent.KEYCODE_BUTTON_SELECT, NativeCore.KEY_COIN),
    JVS_TEST(0, NativeCore.KEY_TEST),
    JVS_SERVICE(0, NativeCore.KEY_SERVICE),
    VMU_MODE(0, NativeCore.KEY_VMU_MODE),
    VMU_SLEEP(0, NativeCore.KEY_VMU_SLEEP),
    DISC_NEXT(0, NativeCore.KEY_DISC_NEXT),
    POWER(0, NativeCore.KEY_POWER),
    FAST_FORWARD(android.view.KeyEvent.KEYCODE_BUTTON_R2),
    HOLD_FAST_FORWARD(0),
    REWIND(android.view.KeyEvent.KEYCODE_BUTTON_L2),
    SLOW_MOTION(0),
    FRAME_ADVANCE(0),
    QUICK_SAVE(0),
    QUICK_LOAD(0),
    SAVE_SLOT_PREV(0),
    SAVE_SLOT_NEXT(0),
    TAKE_SCREENSHOT(0),
    OPEN_MENU(0),
    PAUSE_TOGGLE(0),
    TOGGLE_SOFT_INPUT(0),
    SCREEN_VIEW_LOCK(0),
    LOCK_ROTATION(0),
    CYCLE_LAYOUT(0),
    RESET_ROM(0),
}
