package com.stormdream.emulator.ui

import android.view.InputDevice
import androidx.compose.ui.geometry.Offset
import com.stormdream.emulator.data.DreamPrefs
import com.stormdream.emulator.model.ConsoleSystem
import com.stormdream.emulator.model.DreamCoreConfig
import com.stormdream.emulator.model.LeftControlMode
import com.stormdream.emulator.model.RomEntry
import com.stormdream.emulator.model.SystemOverlayProfile
import com.stormdream.emulator.sgw.SgwDirectPlayManager
import com.stormdream.emulator.sgw.SgwGameEntry
import com.stormdream.emulator.sgw.SgwPlatform
import com.stormdream.emulator.sgw.SgwSourceKind
import com.stormdream.emulator.ui.emulator.GamepadHotkeyHelper
import com.stormdream.emulator.ui.emulator.overlay.STORM_REWIND_SPEED_PRESETS
import com.stormdream.emulator.ui.emulator.overlay.StormRewindRadialState
import com.stormdream.emulator.ui.emulator.overlay.findClosestRewindPresetIndex
import com.stormdream.emulator.ui.emulator.overlay.formatRewindSpeedLabel
import com.stormdream.emulator.ui.emulator.overlay.resolveRewindRadialSectorIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.dream.NativeCore
import java.io.File

class EcosystemV130FeaturesTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) return cur
            cur = cur.parentFile
        }
        error("Could not locate STORM DREAM repository root")
    }

    @Test
    fun rewindRadialPresetsFormattingAndSectorResolutionWork() {
        assertEquals(listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f), STORM_REWIND_SPEED_PRESETS)
        assertEquals("0.5x", formatRewindSpeedLabel(0.5f))
        assertEquals("1x", formatRewindSpeedLabel(1.0f))
        assertEquals("2x", formatRewindSpeedLabel(2.0f))
        assertEquals("4x", formatRewindSpeedLabel(4.0f))
        assertEquals(0, findClosestRewindPresetIndex(0.5f))
        assertEquals(2, findClosestRewindPresetIndex(1.9f))
        assertEquals(4, findClosestRewindPresetIndex(4.0f))

        val center = Offset(500f, 500f)
        assertNull(resolveRewindRadialSectorIndex(center, center, 180f))
        assertNull(resolveRewindRadialSectorIndex(Offset(500f, 100f), center, 180f))
        // Top sector (270 deg) -> index 0
        assertEquals(0, resolveRewindRadialSectorIndex(Offset(500f, 380f), center, 180f))

        val st = StormRewindRadialState()
        st.openFromLongPress(center)
        assertTrue(st.visible)
        assertTrue(st.dragModeActive)
        st.updateDragPointer(Offset(500f, 380f), 180f) {}
        assertEquals(0, st.hoveredSector)
        var picked = -1f
        st.finishDragRelease { picked = it }
        assertEquals(0.5f, picked, 0.001f)
        assertFalse(st.visible)
    }

    @Test
    fun coreConfigDefaultsMatchV130EcosystemInvariants() {
        val cfg = DreamCoreConfig()
        assertEquals(NativeCore.CABLE_COMPOSITE, cfg.cableType)
        assertEquals(1.0f, cfg.rewindSpeed, 0.001f)
        assertFalse(cfg.sgwDirectPlayEnabled)
        assertFalse(cfg.showPlatformBadge)
        assertFalse(cfg.showFpsCounter)
        assertFalse(cfg.showTranslateButton)
        assertEquals("stable", cfg.updateChannel)
    }

    @Test
    fun sgwDirectPlayMergesCloudAndRespectsDeduplicationAndCacheTrim() {
        val local = listOf(
            RomEntry(
                uriString = "file:///roms/CoasterWorks.chd",
                fileName = "Coaster Works (USA).chd",
                internalTitle = "Coaster Works",
                platform = NativeCore.PLATFORM_DREAMCAST,
                gameCode = "MK-51089",
                region = "USA",
                crc32 = 0x12345678L,
                md5 = "abc",
                romSize = 1024L,
                hwFlags = 0,
            ),
        )
        val catalog = listOf(
            SgwGameEntry(
                id = 10,
                title = "Coaster Works",
                normalizedTitle = "coaster works",
                platform = SgwPlatform.DREAMCAST,
                version = "1.0",
                releaseYear = 2000,
                fileSizeBytes = 1024L,
                coverUrl = null,
                downloadUrl = "https://stormgamesworld.ru/dl/10",
                fallbackDownloadUrl = null,
                sourceKind = SgwSourceKind.MAIN_CATALOG,
            ),
            SgwGameEntry(
                id = 20,
                title = "Power Stone",
                normalizedTitle = "power stone",
                platform = SgwPlatform.DREAMCAST,
                version = "1.0",
                releaseYear = 1999,
                fileSizeBytes = 2048L,
                coverUrl = null,
                downloadUrl = "https://stormgamesworld.ru/dl/20",
                fallbackDownloadUrl = null,
                sourceKind = SgwSourceKind.MAIN_CATALOG,
            ),
        )

        val offMerged = SgwDirectPlayManager.mergeCatalogWithLocalRoms(local, catalog, emptyMap(), directPlayEnabled = false)
        assertEquals(1, offMerged.size)

        val cloudFav = setOf("sgw://game/dreamcast/20/0")
        val onMerged = SgwDirectPlayManager.mergeCatalogWithLocalRoms(local, catalog, emptyMap(), directPlayEnabled = true, cloudFavoriteUris = cloudFav)
        assertEquals(2, onMerged.size)
        val powerStone = onMerged.firstOrNull { it.sgwGameId == 20 }
        assertNotNull(powerStone)
        assertTrue(powerStone!!.isCloudSgw)
        assertTrue(powerStone.isFavorite)
    }

    @Test
    fun gamepadHotkeyTriggerNormalizationAndHysteresisAreStable() {
        assertEquals(0f, GamepadHotkeyHelper.normalizeTriggerValue(-1.0f, -1.0f), 0.01f)
        assertEquals(0.5f, GamepadHotkeyHelper.normalizeTriggerValue(0.0f, -1.0f), 0.01f)
        assertEquals(1.0f, GamepadHotkeyHelper.normalizeTriggerValue(1.0f, -1.0f), 0.01f)
        assertEquals(0f, GamepadHotkeyHelper.normalizeTriggerValue(0.05f, 0.05f), 0.01f)
        assertEquals(0.75f, GamepadHotkeyHelper.normalizeTriggerValue(0.8f, 0.05f), 0.01f)

        assertFalse(GamepadHotkeyHelper.evaluateHysteresis(0.40f, positive = true, wasActive = false))
        assertTrue(GamepadHotkeyHelper.evaluateHysteresis(0.45f, positive = true, wasActive = false))
        assertTrue(GamepadHotkeyHelper.evaluateHysteresis(0.30f, positive = true, wasActive = true))
        assertFalse(GamepadHotkeyHelper.evaluateHysteresis(0.20f, positive = true, wasActive = true))
    }

    @Test
    fun cPlusPlusCoreShadersAndLocalizationInvariantsHold() {
        val root = resolveRepoRoot()

        val coreCpp = File(root, "core/src/storm_dream_core.cpp").readText(Charsets.UTF_8)
        assertTrue(coreCpp.contains("soulsurf"))
        assertTrue(coreCpp.contains("reicast_force_wince"))
        assertTrue(coreCpp.contains("reicast_force_freeplay"))

        val naomiRoms = File(root, "core/third_party/flycast/core/hw/naomi/naomi_roms.cpp").readText(Charsets.UTF_8)
        assertTrue("System SP aminosan entry missing", naomiRoms.contains("\"aminosan\""))

        val libraCpp = File(root, "core/jni/storm_librashader.cpp").readText(Charsets.UTF_8)
        assertTrue(libraCpp.contains("GL_TEXTURE_MAX_LEVEL"))
        assertTrue(libraCpp.contains("force_no_mipmaps"))
        assertTrue(libraCpp.contains("LIBRA_PRESET_CTX_RUNTIME_NONE"))

        val lcdSlang = File(root, "app/src/main/assets/shaders/lcd-grid-v2.slang").readText(Charsets.UTF_8)
        assertFalse("Broken yellow RGB ratios in lcd-grid-v2.slang", lcdSlang.contains("1.0, 1.0, 0.0"))

        val idXml = File(root, "app/src/main/res/values-b+id/strings.xml").readText(Charsets.UTF_8)
        assertFalse("Indonesian strings.xml must not keep raw English Rewind", idXml.contains(">Rewind<"))
        assertTrue(idXml.contains("Putar Balik"))

        val winLoc = File(root, "windows/src/StormDream.Core/Localization/DreamLoc.cs").readText(Charsets.UTF_8)
        assertFalse("Windows GbcaLoc must update GBA scale labels to 640x480", winLoc.contains("240x160"))
        assertTrue("Windows DreamLoc must contain Dreamcast 640x480 scale label", winLoc.contains("640x480"))

        val resDir = File(root, "app/src/main/res")
        resDir.listFiles { f -> f.isDirectory && f.name.startsWith("values") }?.forEach { dir ->
            val xml = File(dir, "strings.xml").readText(Charsets.UTF_8)
            val bezelLines = xml.lines().filter { it.contains("name=\"bezel_") }
            bezelLines.forEach { line ->
                assertFalse("Bezel string in ${dir.name} must not mention RetroArch: $line", line.contains("RetroArch", ignoreCase = true))
                assertFalse("Bezel string in ${dir.name} must not mention Bezel Project: $line", line.contains("Bezel Project", ignoreCase = true))
            }
        }
    }

    @Test
    fun rules21To24InvariantsHoldAcrossAndroidWindowsAndCore() {
        val root = resolveRepoRoot()

        // Rule 22: All 5 arcade systems never resolve to DPAD; Dreamcast & VMU keep all 3 modes
        val arcadeSystems = listOf(
            ConsoleSystem.NAOMI,
            ConsoleSystem.NAOMI2,
            ConsoleSystem.ATOMISWAVE,
            ConsoleSystem.HIKARU,
            ConsoleSystem.SYSTEM_SP,
        )
        val forcedDpad = SystemOverlayProfile(leftControlMode = LeftControlMode.DPAD.key, useAnalogStick = false)
        val forcedFloating = SystemOverlayProfile(leftControlMode = LeftControlMode.FLOATING_STICK.key, useAnalogStick = true)
        arcadeSystems.forEach { sys ->
            assertTrue("$sys must be arcade", sys.isArcadeSystem)
            assertEquals(LeftControlMode.STICK, forcedDpad.effectiveLeftControlModeFor(sys))
            assertEquals(LeftControlMode.FLOATING_STICK, forcedFloating.effectiveLeftControlModeFor(sys))
            assertEquals(LeftControlMode.STICK, DreamPrefs.defaultOverlayFor(sys).effectiveLeftControlModeFor(sys))
        }
        assertEquals(LeftControlMode.DPAD, forcedDpad.effectiveLeftControlModeFor(ConsoleSystem.DREAMCAST))
        assertEquals(LeftControlMode.DPAD, forcedDpad.effectiveLeftControlModeFor(ConsoleSystem.VMU))
        assertEquals(LeftControlMode.FLOATING_STICK, forcedFloating.effectiveLeftControlModeFor(ConsoleSystem.DREAMCAST))

        // Rule 23: Touch overlay is strictly single-player (no 1P/2P virtual port pill in Pause Menu), and core syncs netplay
        val androidPause = File(root, "app/src/main/java/com/stormdream/emulator/ui/emulator/PauseMenuOverlay.kt").readText(Charsets.UTF_8)
        assertFalse("Android PauseMenuOverlay must not contain activeVirtualPortState 1P/2P toggle", androidPause.contains("activeVirtualPortState"))
        val winPause = File(root, "windows/src/StormDream.UI/Views/Emulation/EmulationPauseOverlay.cs").readText(Charsets.UTF_8)
        assertFalse("Windows EmulationPauseOverlay must not contain ActiveVirtualPort 1P/2P toggle", winPause.contains("ActiveVirtualPort"))

        val coreCpp = File(root, "core/src/storm_dream_core.cpp").readText(Charsets.UTF_8)
        assertTrue("Native core must sync netplay inputs in run_frame", coreCpp.contains("netplay_begin_frame_sync"))
        assertTrue("Native core must restore netplay inputs after run_frame", coreCpp.contains("netplay_end_frame_sync"))

        // Rule 24: Auto-hide touch overlay defaults to ON (true) on Android & Windows, and filters real physical gamepads
        assertTrue("Android hideTouchOnGamepad must default to true", DreamCoreConfig().hideTouchOnGamepad)
        val winStore = File(root, "windows/src/StormDream.Core/Configuration/DreamSettingsStore.cs").readText(Charsets.UTF_8)
        assertTrue("Windows HideTouchOnGamepad must default to true", winStore.contains("HideTouchOnGamepad { get; set; } = true;"))
        val winSessionView = File(root, "windows/src/StormDream.UI/Views/Emulation/SingleScreenSessionView.cs").readText(Charsets.UTF_8)
        assertTrue("Windows SingleScreenSessionView must enforce HideTouchOnGamepad", winSessionView.contains("settings.HideTouchOnGamepad"))

        assertTrue(
            GamepadHotkeyHelper.isPhysicalGamepadProperties(
                isVirtual = false,
                sources = InputDevice.SOURCE_GAMEPAD,
                deviceName = "Xbox Wireless Controller",
                hasGamepadKeys = true,
            ),
        )
        assertFalse(
            GamepadHotkeyHelper.isPhysicalGamepadProperties(
                isVirtual = true,
                sources = InputDevice.SOURCE_GAMEPAD,
                deviceName = "Virtual Pad",
                hasGamepadKeys = true,
            ),
        )
        assertFalse(
            GamepadHotkeyHelper.isPhysicalGamepadProperties(
                isVirtual = false,
                sources = InputDevice.SOURCE_JOYSTICK,
                deviceName = "uinput-fpc fingerprint",
                hasGamepadKeys = false,
            ),
        )
        assertFalse(
            GamepadHotkeyHelper.isPhysicalGamepadProperties(
                isVirtual = false,
                sources = InputDevice.SOURCE_KEYBOARD,
                deviceName = "USB Keyboard",
                hasGamepadKeys = false,
            ),
        )
    }
}
