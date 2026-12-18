package com.stormdream.emulator.ui

import androidx.compose.ui.geometry.Offset
import com.stormdream.emulator.R
import com.stormdream.emulator.data.RetroArchShaderPreset
import com.stormdream.emulator.data.ShaderRepository
import com.stormdream.emulator.sgw.SgwVersionMatcher
import com.stormdream.emulator.ui.common.BUILTIN_DISPLAY_FILTERS
import com.stormdream.emulator.ui.common.GalleryEntry
import com.stormdream.emulator.ui.common.resolveSelectedGalleryKey
import com.stormdream.emulator.ui.emulator.overlay.SPEED_HOTKEY_DOUBLE_TAP_WINDOW_MS
import com.stormdream.emulator.ui.emulator.overlay.SPEED_HOTKEY_HOLD_THRESHOLD_MS
import com.stormdream.emulator.ui.emulator.overlay.STORM_FF_SPEED_PRESETS
import com.stormdream.emulator.ui.emulator.overlay.STORM_REWIND_SPEED_PRESETS
import com.stormdream.emulator.ui.emulator.overlay.SpeedHotkeyDownOutcome
import com.stormdream.emulator.ui.emulator.overlay.SpeedHotkeyGestureController
import com.stormdream.emulator.ui.emulator.overlay.SpeedHotkeyReleaseOutcome
import com.stormdream.emulator.ui.emulator.overlay.StormFastForwardRadialState
import com.stormdream.emulator.ui.emulator.overlay.StormRewindRadialState
import com.stormdream.emulator.ui.sgw.SgwPlatformIcons
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.dream.NativeCore
import java.io.File

class Rules25To27Test {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) return cur
            cur = cur.parentFile
        }
        error("Could not locate STORM DREAM repository root")
    }

    @Test
    fun rule25_all11DropdownIconsDeployedAndMappedForAndroidAndWindows() {
        val root = resolveRepoRoot()
        val expectedIcons = listOf(
            "ic_reg_all.png",
            "ic_reg_usa.png",
            "ic_reg_eur.png",
            "ic_reg_jpn.png",
            "ic_reg_ww.png",
            "ic_reg_bra.png",
            "ic_reg_kor.png",
            "ic_src_all.png",
            "ic_src_storm_team.png",
            "ic_src_installed.png",
            "ic_src_other_team.png",
            "ic_cat_translations.png",
        )
        val androidDir = File(root, "app/src/main/res/drawable-nodpi")
        val windowsDir = File(root, "windows/src/StormDream.UI/Assets/Icons/Dropdowns")
        for (icon in expectedIcons) {
            assertTrue("Missing Android icon $icon", File(androidDir, icon).isFile)
            assertTrue("Missing Windows icon $icon", File(windowsDir, icon).isFile)
        }

        assertEquals(R.drawable.ic_reg_all, SgwPlatformIcons.iconResForRegion("ALL"))
        assertEquals(R.drawable.ic_reg_all, SgwPlatformIcons.iconResForRegion(null))
        assertEquals(R.drawable.ic_reg_usa, SgwPlatformIcons.iconResForRegion("USA"))
        assertEquals(R.drawable.ic_reg_eur, SgwPlatformIcons.iconResForRegion("EUR"))
        assertEquals(R.drawable.ic_reg_jpn, SgwPlatformIcons.iconResForRegion("JPN"))
        assertEquals(R.drawable.ic_reg_ww, SgwPlatformIcons.iconResForRegion("WW"))
        assertEquals(R.drawable.ic_reg_bra, SgwPlatformIcons.iconResForRegion("BRA"))
        assertEquals(R.drawable.ic_reg_kor, SgwPlatformIcons.iconResForRegion("KOR"))
        assertEquals(R.drawable.ic_reg_ww, SgwPlatformIcons.iconResForRegion("UNKNOWN_REGION"))

        assertEquals(R.drawable.ic_src_all, SgwPlatformIcons.iconResForSourceFilter("ALL"))
        assertEquals(R.drawable.ic_src_storm_team, SgwPlatformIcons.iconResForSourceFilter("STORM TEAM"))
        assertEquals(R.drawable.ic_src_storm_team, SgwPlatformIcons.iconResForSourceFilter("STORM_TEAM"))
        assertEquals(R.drawable.ic_cat_translations, SgwPlatformIcons.iconResForSourceFilter("TRANSLATIONS"))
        assertEquals(R.drawable.ic_src_installed, SgwPlatformIcons.iconResForSourceFilter("INSTALLED"))
        assertEquals(R.drawable.ic_src_other_team, SgwPlatformIcons.iconResForSourceFilter("Shedevr"))
        assertEquals(R.drawable.ic_src_other_team, SgwPlatformIcons.iconResForSourceFilter("Chief-NET"))

        assertEquals(listOf("BR", "KR"), SgwVersionMatcher.normalizeRegions(listOf("BRA", "KOR")))
    }

    @Test
    fun rule26_shaderCatalogHasZeroDuplicatesAndStrictSingleRowSelection() {
        val root = resolveRepoRoot()
        val catalogFile = File(root, "app/src/main/assets/shaders/shaders_catalog.json")
        val arr = Json.parseToJsonElement(catalogFile.readText(Charsets.UTF_8)).jsonArray
        val ids = HashSet<String>()
        val paths = HashSet<String>()
        val forbiddenAliases = setOf(
            "dot_glsl",
            "ds_builtin_lcd",
            "storm_lcd3x_sharp",
            "ds_builtin_scanlines",
            "ds_builtin_hq4x",
            "ds_builtin_ai_upscale",
        )
        for (el in arr) {
            val obj = el.jsonObject
            val id = obj["id"]?.jsonPrimitive?.content ?: ""
            val fallback = obj["slangpFallback"]?.jsonPrimitive?.content ?: ""
            val presetPath = obj["presetPath"]?.jsonPrimitive?.content ?: ""
            val effPath = fallback.ifBlank { presetPath }.lowercase()
            assertFalse("Forbidden duplicate alias $id in shaders_catalog.json", id in forbiddenAliases)
            assertTrue("Duplicate shader id $id", ids.add(id.lowercase()))
            assertTrue("Duplicate shader path $effPath", paths.add(effPath))
        }

        val dupList = listOf(
            RetroArchShaderPreset("dot_glsl", "Dot Matrix (dot.glsl)", "", "/shaders/handheld/dot.slangp"),
            RetroArchShaderPreset("dot_matrix_slang", "Dot Matrix", "", "/shaders/handheld/dot.slangp"),
            RetroArchShaderPreset("dot_root", "Dot Root", "", "/shaders/dot.slangp"),
            RetroArchShaderPreset("ra_lcd3x", "LCD3x", "", "/shaders/handheld/lcd3x.slangp"),
            RetroArchShaderPreset("storm_lcd3x_sharp", "LCD3x Sharp", "", "/shaders/lcd3x-sharp.slangp"),
            RetroArchShaderPreset("ra_hq2x", "hq2x", "", "/shaders/edge-smoothing/hqx/hq2x.slangp"),
            RetroArchShaderPreset("ds_builtin_hq4x", "hq4x", "", "/shaders/edge-smoothing/hqx/hq2x.slangp"),
            RetroArchShaderPreset("custom/a", "My Custom A", "", "/custom/a.slangp", isBuiltIn = false),
            RetroArchShaderPreset("custom/b", "My Custom B", "", "/custom/b.slangp", isBuiltIn = false),
        )
        val deduped = ShaderRepository.deduplicateShaderPresets(dupList)
        assertEquals(5, deduped.size)
        assertEquals(listOf("dot_glsl", "ra_lcd3x", "ra_hq2x", "custom/a", "custom/b"), deduped.map { it.id })

        val galleryEntries = BUILTIN_DISPLAY_FILTERS.map { GalleryEntry.BuiltinFilter(it) } +
            deduped.map { GalleryEntry.SlangpPreset(it) }

        val builtinSel = resolveSelectedGalleryKey(galleryEntries, NativeCore.FILTER_LCD_GRID, "")
        assertEquals("builtin_${NativeCore.FILTER_LCD_GRID}", builtinSel)
        assertEquals(1, galleryEntries.count { it.stableKey == builtinSel })

        val slangpSel = resolveSelectedGalleryKey(galleryEntries, NativeCore.FILTER_NEAREST, "/shaders/handheld/lcd3x.slangp")
        assertEquals("slangp_ra_lcd3x", slangpSel)
        assertEquals(1, galleryEntries.count { it.stableKey == slangpSel })
    }

    @Test
    fun rule27_unifiedSpeedHotkeyGesturesTapHoldAndDoubleTap() {
        assertEquals(260L, SPEED_HOTKEY_HOLD_THRESHOLD_MS)
        assertEquals(450L, SPEED_HOTKEY_DOUBLE_TAP_WINDOW_MS)
        assertEquals(listOf(1.5f, 2.0f, 3.0f, 4.0f, 6.0f, 8.0f), STORM_FF_SPEED_PRESETS)
        assertEquals(listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f), STORM_REWIND_SPEED_PRESETS)

        val ctrl = SpeedHotkeyGestureController()
        var active = false
        var radialOpenedCount = 0

        // 1) Single short tap (< 260ms) -> Toggle ON, then another tap after > 280ms -> Toggle OFF
        assertEquals(
            SpeedHotkeyDownOutcome.STARTED,
            ctrl.onPressDown(1000L, active, { active = it }, { radialOpenedCount++ }),
        )
        assertEquals(
            SpeedHotkeyReleaseOutcome.TAPPED_ON,
            ctrl.onRelease(1090L, active) { active = it },
        )
        assertTrue(active)
        assertEquals(0, radialOpenedCount)

        assertEquals(
            SpeedHotkeyDownOutcome.STARTED,
            ctrl.onPressDown(1650L, active, { active = it }, { radialOpenedCount++ }),
        )
        assertEquals(
            SpeedHotkeyReleaseOutcome.TAPPED_OFF,
            ctrl.onRelease(1740L, active) { active = it },
        )
        assertFalse(active)
        assertEquals(0, radialOpenedCount)

        // 2) Hold (>= 260ms) -> Momentary active while held, turns OFF on release, NO radial wheel
        assertEquals(
            SpeedHotkeyDownOutcome.STARTED,
            ctrl.onPressDown(2300L, active, { active = it }, { radialOpenedCount++ }),
        )
        assertFalse(ctrl.onHoldThresholdReached(2559L) { active = it })
        assertTrue(ctrl.onHoldThresholdReached(2560L) { active = it })
        assertTrue(active)
        assertEquals(0, radialOpenedCount)
        assertEquals(
            SpeedHotkeyReleaseOutcome.HOLD_ENDED,
            ctrl.onRelease(2600L, active) { active = it },
        )
        assertFalse(active)
        assertEquals(0, radialOpenedCount)

        // 3) Fast double-tap (<= 280ms) when pre-tap was OFF -> restores OFF and opens radial wheel
        assertEquals(
            SpeedHotkeyDownOutcome.STARTED,
            ctrl.onPressDown(3000L, active, { active = it }, { radialOpenedCount++ }),
        )
        assertEquals(
            SpeedHotkeyReleaseOutcome.TAPPED_ON,
            ctrl.onRelease(3070L, active) { active = it },
        )
        assertTrue(active)
        assertEquals(
            SpeedHotkeyDownOutcome.DOUBLE_TAP_RADIAL_OPENED,
            ctrl.onPressDown(3210L, active, { active = it }, { radialOpenedCount++ }),
        )
        assertFalse("Pre-tap OFF state must be restored cleanly", active)
        assertEquals(1, radialOpenedCount)
        assertEquals(
            SpeedHotkeyReleaseOutcome.RADIAL_RELEASED,
            ctrl.onRelease(3280L, active) { active = it },
        )
        assertFalse(active)

        // 4) Fast double-tap when pre-tap was ON -> restores ON and opens radial wheel
        active = true
        assertEquals(
            SpeedHotkeyDownOutcome.STARTED,
            ctrl.onPressDown(4000L, active, { active = it }, { radialOpenedCount++ }),
        )
        assertEquals(
            SpeedHotkeyReleaseOutcome.TAPPED_OFF,
            ctrl.onRelease(4060L, active) { active = it },
        )
        assertFalse(active)
        assertEquals(
            SpeedHotkeyDownOutcome.DOUBLE_TAP_RADIAL_OPENED,
            ctrl.onPressDown(4200L, active, { active = it }, { radialOpenedCount++ }),
        )
        assertTrue("Pre-tap ON state must be restored cleanly", active)
        assertEquals(2, radialOpenedCount)

        // Radial states support openFromDoubleTap
        val ffState = StormFastForwardRadialState()
        ffState.openFromDoubleTap(Offset(300f, 300f))
        assertTrue(ffState.visible)
        val rwState = StormRewindRadialState()
        rwState.openFromDoubleTap(Offset(300f, 300f))
        assertTrue(rwState.visible)
    }

    @Test
    fun rules25To27_crossPlatformWiringAndZeroForbiddenDashes() {
        val root = resolveRepoRoot()
        val files = listOf(
            "app/src/main/java/com/stormdream/emulator/ui/sgw/SgwPlatformIcons.kt",
            "app/src/main/java/com/stormdream/emulator/ui/sgw/StormGamesWorldScreen.kt",
            "app/src/main/java/com/stormdream/emulator/data/ShaderRepository.kt",
            "app/src/main/java/com/stormdream/emulator/ui/common/StormShaderGalleryDialog.kt",
            "app/src/main/java/com/stormdream/emulator/ui/emulator/overlay/SpeedHotkeyGestureController.kt",
            "app/src/main/java/com/stormdream/emulator/ui/emulator/overlay/VirtualGamepadOverlay.kt",
            "app/src/main/java/com/stormdream/emulator/ui/emulator/EmulatorActivity.kt",
            "windows/src/StormDream.UI/Common/StormPlatformDropdownHelper.cs",
            "windows/src/StormDream.UI/Common/SpeedHotkeyGestureHandler.cs",
            "windows/src/StormDream.UI/Views/Sections/CatalogView.cs",
            "windows/src/StormDream.UI/Views/Emulation/RetroArchSkslShaderEngine.cs",
            "windows/src/StormDream.UI/Views/Settings/SettingsView.cs",
            "windows/src/StormDream.UI/Views/Emulation/SingleScreenSessionView.cs",
            "windows/src/StormDream.Core/Engine/DreamEmulatorSession.cs",
            "windows/src/StormDream.Core/Localization/DreamLoc.cs",
        )
        val forbidden = listOf('\u2012', '\u2013', '\u2014', '\u2015')
        for (rel in files) {
            val f = File(root, rel)
            assertTrue("Missing file $rel", f.isFile)
            val txt = f.readText(Charsets.UTF_8)
            for (ch in forbidden) {
                assertFalse("Forbidden dash U+${ch.code.toString(16)} in $rel", txt.contains(ch))
            }
        }

        val catalogCs = File(root, "windows/src/StormDream.UI/Views/Sections/CatalogView.cs").readText(Charsets.UTF_8)
        assertTrue(catalogCs.contains("_sourceDropdown"))
        assertTrue(catalogCs.contains("_regionDropdown"))
        assertTrue(catalogCs.contains("GetRegionIconFile"))
        assertTrue(catalogCs.contains("GetSourceTeamIconFile"))

        val sessionCs = File(root, "windows/src/StormDream.UI/Views/Emulation/SingleScreenSessionView.cs").readText(Charsets.UTF_8)
        assertTrue(sessionCs.contains("SpeedHotkeyGestureHandler"))
        assertTrue(sessionCs.contains("OpenSpeedRadialWheel"))

        val emuKt = File(root, "app/src/main/java/com/stormdream/emulator/ui/emulator/EmulatorActivity.kt").readText(Charsets.UTF_8)
        assertNotNull(emuKt)
        assertTrue(emuKt.contains("onSetFastForwardActive"))
        assertTrue(emuKt.contains("onSetRewindActive"))
        assertTrue(emuKt.contains("applyRewindState"))
    }
}
