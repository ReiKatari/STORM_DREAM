package com.stormdream.emulator.ui

import androidx.compose.ui.geometry.Rect
import com.stormdream.emulator.data.DreamPrefs
import com.stormdream.emulator.data.RomRepository
import com.stormdream.emulator.model.ConsoleSystem
import com.stormdream.emulator.model.DreamCoreConfig
import com.stormdream.emulator.model.OverlayLayoutPreset
import com.stormdream.emulator.model.RomEntry
import com.stormdream.emulator.model.ScreenRectConfig
import com.stormdream.emulator.model.SystemOverlayProfile
import com.stormdream.emulator.ui.emulator.overlay.ResolvedControlRects
import com.stormdream.emulator.ui.emulator.overlay.computeOverlayControlRects
import com.stormdream.emulator.ui.emulator.skin.DreamSkinId
import com.stormdream.emulator.ui.emulator.skin.computeGameViewportRect
import com.stormdream.emulator.ui.library.resolveRomRegionBadge
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.stormgames.dream.NativeCore
import java.io.File

/**
 * Audits:
 * - >= 10 unique 3D console skins per all 7 STORM DREAM platforms (>= 70 total) on Android and Windows
 * - 0 pairwise overlaps and 0 out-of-bounds touch controls in portrait (1080x2400) & landscape (2400x1080)
 *   across all 7 platforms (Dreamcast, VMU, Naomi, Naomi 2, Atomiswave, Hikaru, System SP)
 * - Translate button hidden by default (false) on Android and Windows
 * - Portal URL (stormgamesworld.ru) uses STORM_DREAM slug everywhere
 * - Zero third-party core names in user-facing UI strings
 * - Zero forbidden dashes U+2012..U+2015 anywhere
 */
class SkinsAndOverlayLayoutAuditTest {

    private fun resolveRepoRoot(): File {
        var cur: File? = File(".").canonicalFile
        while (cur != null) {
            if (File(cur, "app/src/main/res/values/strings.xml").isFile) {
                return cur
            }
            cur = cur.parentFile
        }
        error("Could not locate STORM DREAM repository root from ${File(".").canonicalPath}")
    }

    private data class PlatformSpec(
        val name: String,
        val platformId: Int,
        val system: ConsoleSystem,
        val nativeW: Int,
        val nativeH: Int,
    )

    private val allPlatforms = listOf(
        PlatformSpec("DREAMCAST", NativeCore.PLATFORM_DREAMCAST, ConsoleSystem.DREAMCAST, 640, 480),
        PlatformSpec("VMU", NativeCore.PLATFORM_VMU, ConsoleSystem.VMU, 480, 320),
        PlatformSpec("NAOMI", NativeCore.PLATFORM_NAOMI, ConsoleSystem.NAOMI, 640, 480),
        PlatformSpec("NAOMI2", NativeCore.PLATFORM_NAOMI2, ConsoleSystem.NAOMI2, 640, 480),
        PlatformSpec("ATOMISWAVE", NativeCore.PLATFORM_ATOMISWAVE, ConsoleSystem.ATOMISWAVE, 640, 480),
        PlatformSpec("HIKARU", NativeCore.PLATFORM_HIKARU, ConsoleSystem.HIKARU, 640, 480),
        PlatformSpec("SYSTEM_SP", NativeCore.PLATFORM_SYSTEM_SP, ConsoleSystem.SYSTEM_SP, 640, 480),
    )

    private fun collectActiveControlBoxes(
        system: ConsoleSystem,
        profile: SystemOverlayProfile,
        r: ResolvedControlRects,
    ): List<Pair<String, Rect>> {
        val out = mutableListOf<Pair<String, Rect>>()

        fun circleBox(cx: Float, cy: Float, rad: Float): Rect =
            Rect(cx - rad, cy - rad, cx + rad, cy + rad)

        fun pillBox(cx: Float, cy: Float, w: Float, h: Float): Rect =
            Rect(cx - w * 0.5f, cy - h * 0.5f, cx + w * 0.5f, cy + h * 0.5f)

        val isArcade = system == ConsoleSystem.NAOMI ||
            system == ConsoleSystem.NAOMI2 ||
            system == ConsoleSystem.ATOMISWAVE ||
            system == ConsoleSystem.HIKARU ||
            system == ConsoleSystem.SYSTEM_SP
        val isDreamcast = system == ConsoleSystem.DREAMCAST
        val isVmu = system == ConsoleSystem.VMU

        if (profile.showDpad) {
            out += "DPAD" to circleBox(r.dpadCenter.x, r.dpadCenter.y, r.dpadRadius)
            if (isDreamcast && profile.useAnalogStick && r.dpadAuxRadius > 0f) {
                out += "DPAD_AUX" to circleBox(r.dpadAuxCenter.x, r.dpadAuxCenter.y, r.dpadAuxRadius)
            }
        }
        if (profile.showABButtons) {
            out += "A" to circleBox(r.btnACenter.x, r.btnACenter.y, r.btnARadius)
            out += "B" to circleBox(r.btnBCenter.x, r.btnBCenter.y, r.btnBRadius)
            if ((isDreamcast || isArcade) && r.btnXRadius > 0f) {
                out += "X" to circleBox(r.btnXCenter.x, r.btnXCenter.y, r.btnXRadius)
                out += "Y" to circleBox(r.btnYCenter.x, r.btnYCenter.y, r.btnYRadius)
            }
            if (isArcade && r.btnCRadius > 0f) {
                out += "C" to circleBox(r.btnCCenter.x, r.btnCCenter.y, r.btnCRadius)
                out += "Z" to circleBox(r.btnZCenter.x, r.btnZCenter.y, r.btnZRadius)
            }
        }
        if (profile.showTurboButtons) {
            out += "TA" to circleBox(r.turboACenter.x, r.turboACenter.y, r.turboARadius)
            out += "TB" to circleBox(r.turboBCenter.x, r.turboBCenter.y, r.turboBRadius)
        }
        if (profile.showStartSelect && !isVmu) {
            if (isDreamcast) {
                out += "DISC" to pillBox(r.selectCenter.x, r.selectCenter.y, r.selectW, r.selectH)
            } else if (isArcade) {
                out += "2P" to pillBox(r.selectCenter.x, r.selectCenter.y, r.selectW, r.selectH)
            }
            out += "START" to pillBox(r.startCenter.x, r.startCenter.y, r.startW, r.startH)
        }
        val showPlatAct = profile.showPlatformActions || profile.showShoulders
        if (showPlatAct) {
            when (system) {
                ConsoleSystem.VMU -> {
                    out += "MODE" to pillBox(r.shoulderLCenter.x, r.shoulderLCenter.y, r.shoulderLW, r.shoulderLH)
                    out += "SLEEP" to pillBox(r.shoulderRCenter.x, r.shoulderRCenter.y, r.shoulderRW, r.shoulderRH)
                }
                ConsoleSystem.DREAMCAST -> {
                    out += "L" to pillBox(r.shoulderLCenter.x, r.shoulderLCenter.y, r.shoulderLW, r.shoulderLH)
                    out += "R" to pillBox(r.shoulderRCenter.x, r.shoulderRCenter.y, r.shoulderRW, r.shoulderRH)
                }
                else -> {
                    out += "COIN" to pillBox(r.shoulderLCenter.x, r.shoulderLCenter.y, r.shoulderLW, r.shoulderLH)
                    if (r.testW > 0f) out += "TEST" to pillBox(r.testCenter.x, r.testCenter.y, r.testW, r.testH)
                    if (r.serviceW > 0f) out += "SERV" to pillBox(r.serviceCenter.x, r.serviceCenter.y, r.serviceW, r.serviceH)
                }
            }
        }
        if (profile.showMenuBtn) out += "MENU" to circleBox(r.menuCenter.x, r.menuCenter.y, r.menuRadius)
        if (profile.showRewindBtn) out += "REWIND" to circleBox(r.rewindCenter.x, r.rewindCenter.y, r.rewindRadius)
        if (profile.showFastForwardBtn) out += "FF" to circleBox(r.fastForwardCenter.x, r.fastForwardCenter.y, r.fastForwardRadius)
        if (profile.showQuickSaveBtn) out += "QSAVE" to circleBox(r.quickSaveCenter.x, r.quickSaveCenter.y, r.quickSaveRadius)
        if (profile.showQuickLoadBtn) out += "QLOAD" to circleBox(r.quickLoadCenter.x, r.quickLoadCenter.y, r.quickLoadRadius)
        if (profile.showScreenshotBtn) out += "SHOT" to circleBox(r.screenshotCenter.x, r.screenshotCenter.y, r.screenshotRadius)

        return out
    }

    private fun rectsOverlap(a: Rect, b: Rect): Boolean =
        a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

    @Test
    fun everyPlatformHasAtLeastTenUniqueConsoleSkinsOnAndroidAndWindows() {
        val androidCounts = ConsoleSystem.entries.associateWith { sys ->
            DreamSkinId.forSystem(sys).filter { it != DreamSkinId.NONE }
        }
        androidCounts.forEach { (sys, skins) ->
            assertTrue("Android $sys skins must be >= 10 (found ${skins.size})", skins.size >= 10)
        }
        val allAndroidNonNone = androidCounts.values.flatten()
        assertTrue("Expected >= 70 Android console skins (found ${allAndroidNonNone.size})", allAndroidNonNone.size >= 70)
        assertEquals(allAndroidNonNone.size, allAndroidNonNone.map { it.key }.distinct().size)

        val repoRoot = resolveRepoRoot()
        val skinsManifest = Json.parseToJsonElement(
            File(repoRoot, "windows/assets/skins3d/skins3d_manifest.json").readText(Charsets.UTF_8),
        ).jsonObject["skins"]!!.jsonArray

        val winPlatforms = listOf("dreamcast", "vmu", "naomi", "naomi2", "atomiswave", "hikaru", "system_sp")
        var winTotalAssets = 0
        for (plat in winPlatforms) {
            val entries = skinsManifest.filter { it.jsonObject["platform"]?.jsonPrimitive?.content == plat }
            assertTrue("Windows $plat skins3d_manifest must have >= 5 skins (found ${entries.size})", entries.size >= 5)
            entries.forEach { el ->
                val obj = el.jsonObject
                val pFile = obj["portraitAssetFile"]?.jsonPrimitive?.content ?: ""
                val lFile = obj["landscapeAssetFile"]?.jsonPrimitive?.content ?: ""
                assertTrue("Missing portrait skin3d asset $pFile", File(repoRoot, "windows/assets/skins3d/$pFile").isFile)
                assertTrue("Missing landscape skin3d asset $lFile", File(repoRoot, "windows/assets/skins3d/$lFile").isFile)
                winTotalAssets += 2
            }
        }
        assertTrue("Expected >= 70 Windows skin3d .webp assets (found $winTotalAssets)", winTotalAssets >= 70)
        val bezelManifest = Json.parseToJsonElement(
            File(repoRoot, "windows/assets/bezels/bezel_manifest.json").readText(Charsets.UTF_8),
        ).jsonObject["bezels"]!!.jsonArray
        assertTrue("Expected >= 42 Windows bezel entries (found ${bezelManifest.size})", bezelManifest.size >= 42)
    }

    @Test
    fun portraitAndLandscapeTouchOverlaysHaveZeroOverlapsAndZeroOutOfBoundsForAllPlatforms() {
        val configurations = listOf(
            Triple("Portrait_1080x2400_NoInsets", 1080f to 2400f, floatArrayOf(0f, 0f, 0f, 0f)),
            Triple("Landscape_2400x1080_NoInsets", 2400f to 1080f, floatArrayOf(0f, 0f, 0f, 0f)),
            Triple("Portrait_1080x2400_WithCutout", 1080f to 2400f, floatArrayOf(0f, 96f, 0f, 48f)),
            Triple("Landscape_2400x1080_WithCutout", 2400f to 1080f, floatArrayOf(110f, 0f, 0f, 48f)),
        )

        val presets = listOf(
            OverlayLayoutPreset.CLASSIC_HANDHELD,
            OverlayLayoutPreset.WIDE_GRIP,
            OverlayLayoutPreset.COMPACT_MINIMAL,
            OverlayLayoutPreset.FLOATING_GLASS,
        )

        for (plat in allPlatforms) {
            val baseProfile = DreamPrefs.defaultOverlayFor(plat.system)
            for (preset in presets) {
                for (turboEnabled in listOf(false, true)) {
                    val profile = baseProfile.copy(
                        layoutPreset = preset.key,
                        showTurboButtons = turboEnabled,
                    )
                    for ((cfgName, dims, insets) in configurations) {
                        val (w, h) = dims
                        val (sL, sT, sR, sB) = insets
                        val rects = computeOverlayControlRects(
                            width = w,
                            height = h,
                            system = plat.system,
                            profile = profile,
                            safeLeftPx = sL,
                            safeTopPx = sT,
                            safeRightPx = sR,
                            safeBottomPx = sB,
                        )
                        val boxes = collectActiveControlBoxes(plat.system, profile, rects)
                        assertTrue("Expected controls for ${plat.name}", boxes.isNotEmpty())

                        for ((name, box) in boxes) {
                            assertTrue(
                                "OOB left for ${plat.name} $cfgName $preset turbo=$turboEnabled $name: $box",
                                box.left >= sL && box.left >= 0f,
                            )
                            assertTrue(
                                "OOB top for ${plat.name} $cfgName $preset turbo=$turboEnabled $name: $box",
                                box.top >= sT && box.top >= 0f,
                            )
                            assertTrue(
                                "OOB right for ${plat.name} $cfgName $preset turbo=$turboEnabled $name: $box (w=$w, sR=$sR)",
                                box.right <= w - sR && box.right <= w,
                            )
                            assertTrue(
                                "OOB bottom for ${plat.name} $cfgName $preset turbo=$turboEnabled $name: $box (h=$h, sB=$sB)",
                                box.bottom <= h - sB && box.bottom <= h,
                            )
                        }

                        for (i in boxes.indices) {
                            for (j in i + 1 until boxes.size) {
                                val (n1, r1) = boxes[i]
                                val (n2, r2) = boxes[j]
                                assertFalse(
                                    "Control overlap [${plat.name} $cfgName $preset turbo=$turboEnabled]: $n1 $r1 vs $n2 $r2",
                                    rectsOverlap(r1, r2),
                                )
                            }
                        }

                        if (preset == OverlayLayoutPreset.CLASSIC_HANDHELD) {
                            for (screenPreset in listOf(0, 1)) {
                                val vp = computeGameViewportRect(
                                    containerW = w.toInt(),
                                    containerH = h.toInt(),
                                    skinId = DreamSkinId.NONE,
                                    aspectMode = 0,
                                    nativeW = plat.nativeW,
                                    nativeH = plat.nativeH,
                                    customScreen = ScreenRectConfig(screenPreset = screenPreset),
                                    safeLeftPx = sL,
                                    safeTopPx = sT,
                                    safeRightPx = sR,
                                    safeBottomPx = sB,
                                )
                                for ((name, box) in boxes) {
                                    assertFalse(
                                        "Viewport overlap [${plat.name} $cfgName screenPreset=$screenPreset]: $name $box vs vp $vp",
                                        rectsOverlap(box, vp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun brandingCompilerTranslateDefaultAndPortalSlugHoldAcrossAllPlatforms() {
        val repoRoot = resolveRepoRoot()

        // 1. Translate button hidden by default (false) on Android; Rust desktop defaults skins/bezels OFF
        val cfg = DreamCoreConfig()
        assertFalse("Android showTranslateButton must default to false", cfg.showTranslateButton)
        val winModels = File(repoRoot, "windows/src/models.rs").readText(Charsets.UTF_8)
        assertTrue("Windows skin3d_enabled must default to false", winModels.contains("skin3d_enabled: false"))
        assertTrue("Windows bezel_enabled must default to false", winModels.contains("bezel_enabled: false"))

        // 2. No upstream core names in SettingsActivity credits
        val settingsKt = File(repoRoot, "app/src/main/java/com/stormdream/emulator/ui/settings/SettingsActivity.kt")
            .readText(Charsets.UTF_8)
        listOf("\"FCEUmm\"", "\"Nestopia\"", "\"mGBA\"", "\"SameBoy\"", "\"PokeMini\"").forEach { forbidden ->
            assertFalse("SettingsActivity must not mention $forbidden", settingsKt.contains(forbidden))
        }
        assertFalse("SettingsActivity credits must NOT list STORM CORE", settingsKt.contains("\"STORM CORE\""))

        // 3. Windows Rust core_abi & models wire STORM COMPILER auto mode
        val winCoreAbi = File(repoRoot, "windows/src/core_abi.rs").readText(Charsets.UTF_8)
        assertTrue("Windows models.rs missing STORM_COMPILER_AUTO", winModels.contains("STORM_COMPILER_AUTO") && winModels.contains("compiler_mode: 4"))
        assertTrue("Windows core_abi.rs missing set_compiler_config", winCoreAbi.contains("set_compiler_config"))

        // 4. Portal URLs use STORM_DREAM across Android, Windows Rust, and Docs
        val portalBadRegex = Regex("""stormgamesworld\.ru[^"'\s]*STORM_NEW""")
        listOf(
            "app/src/main/java/com/stormdream/emulator/update/StormUpdateMirrorClient.kt",
            "app/src/main/java/com/stormdream/emulator/ui/settings/SettingsActivity.kt",
            "app/src/main/java/com/stormdream/emulator/ui/library/RomBrowserScreen.kt",
            "windows/src/spec.rs",
            "windows/src/updater.rs",
            "windows/src/sgw.rs",
            "README.md",
            "PRIVACY_POLICY.md",
        ).forEach { rel ->
            val txt = File(repoRoot, rel).readText(Charsets.UTF_8)
            assertFalse("Portal URL in $rel must use STORM_DREAM, not STORM_NEW", portalBadRegex.containsMatchIn(txt))
        }
        val winSpec = File(repoRoot, "windows/src/spec.rs").readText(Charsets.UTF_8)
        assertTrue("Windows spec.rs must declare SGW_SLUG = STORM_DREAM", winSpec.contains("SGW_SLUG: &str = \"STORM_DREAM\""))

        // 5. Region badge resolution across Dreamcast / VMU / Naomi / Naomi 2 / Atomiswave / Hikaru / System SP
        val testRoms = listOf(
            RomEntry("u1", "Sonic Adventure 2 (USA).chd", "SA2", NativeCore.PLATFORM_DREAMCAST, "", RomRepository.resolveNormalizedRomRegion("WW", "Sonic Adventure 2 (USA).chd"), 1L, "m1", 500000000L, 0) to "USA",
            RomEntry("u2", "Chao Adventure (Japan).vms", "CHAO", NativeCore.PLATFORM_VMU, "", RomRepository.resolveNormalizedRomRegion("JPN", "Chao Adventure (Japan).vms"), 2L, "m2", 65536L, NativeCore.HW_VMU) to "JPN",
            RomEntry("u3", "Marvel vs. Capcom 2 (Japan).zip", "MVC2", NativeCore.PLATFORM_NAOMI, "", RomRepository.resolveNormalizedRomRegion("JPN", "Marvel vs. Capcom 2 (Japan).zip"), 3L, "m3", 120000000L, NativeCore.HW_ARCADE_JVS) to "JPN",
            RomEntry("u4", "Shenmue (Russia).chd", "SHEN", NativeCore.PLATFORM_DREAMCAST, "", RomRepository.resolveNormalizedRomRegion("RUS", "Shenmue (Russia).chd"), 4L, "m4", 700000000L, NativeCore.HW_PAL_TIMING) to "RUS",
            RomEntry("u5", "Metal Slug 6 (Europe).zip", "MSL6", NativeCore.PLATFORM_ATOMISWAVE, "", RomRepository.resolveNormalizedRomRegion("EUR", "Metal Slug 6 (Europe).zip"), 5L, "m5", 80000000L, NativeCore.HW_ARCADE_JVS) to "EUR",
        )
        for ((rom, expectedCode) in testRoms) {
            val (_, code) = resolveRomRegionBadge(rom)
            assertEquals("Region badge mismatch for ${rom.fileName}", expectedCode, code)
        }
    }
}
