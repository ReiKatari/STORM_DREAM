package com.stormdream.emulator.ui.emulator.skin

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import com.stormdream.emulator.R
import com.stormdream.emulator.StormDreamApplication
import com.stormdream.emulator.model.ConsoleSystem
import com.stormdream.emulator.model.ScreenRectConfig
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

enum class DreamSkinId(
    val key: String,
    val system: ConsoleSystem?,
    @StringRes val labelRes: Int,
) {
    NONE("none", null, R.string.skin_none),

    // ==================== DREAMCAST (10 models) ====================
    DC_PEARL_WHITE("dc_pearl_white", ConsoleSystem.DREAMCAST, R.string.skin_dc_pearl_white),
    DC_SPORTS_BLACK("dc_sports_black", ConsoleSystem.DREAMCAST, R.string.skin_dc_sports_black),
    DC_AQUA_BLUE("dc_aqua_blue", ConsoleSystem.DREAMCAST, R.string.skin_dc_aqua_blue),
    DC_CRIMSON_RED("dc_crimson_red", ConsoleSystem.DREAMCAST, R.string.skin_dc_crimson_red),
    DC_SEAMAN_CLEAR("dc_seaman_clear", ConsoleSystem.DREAMCAST, R.string.skin_dc_seaman_clear),
    DC_RX78_EDITION("dc_rx78_edition", ConsoleSystem.DREAMCAST, R.string.skin_dc_rx78_edition),
    DC_SONIC_COBALT("dc_sonic_cobalt", ConsoleSystem.DREAMCAST, R.string.skin_dc_sonic_cobalt),
    DC_GOLD_EDITION("dc_gold_edition", ConsoleSystem.DREAMCAST, R.string.skin_dc_gold_edition),
    DC_STORM_AURORA("dc_storm_aurora", ConsoleSystem.DREAMCAST, R.string.skin_dc_storm_aurora),
    DC_STORM_STYLE("dc_storm_style", ConsoleSystem.DREAMCAST, R.string.skin_dc_storm_style),

    // ==================== VMU (10 models) ====================
    VMU_CLASSIC_WHITE("vmu_classic_white", ConsoleSystem.VMU, R.string.skin_vmu_classic_white),
    VMU_EMERALD_CLEAR("vmu_emerald_clear", ConsoleSystem.VMU, R.string.skin_vmu_emerald_clear),
    VMU_SONIC_BLUE("vmu_sonic_blue", ConsoleSystem.VMU, R.string.skin_vmu_sonic_blue),
    VMU_SAKURA_PINK("vmu_sakura_pink", ConsoleSystem.VMU, R.string.skin_vmu_sakura_pink),
    VMU_SMOKE_BLACK("vmu_smoke_black", ConsoleSystem.VMU, R.string.skin_vmu_smoke_black),
    VMU_CANARY_YELLOW("vmu_canary_yellow", ConsoleSystem.VMU, R.string.skin_vmu_canary_yellow),
    VMU_GOLD_EDITION("vmu_gold_edition", ConsoleSystem.VMU, R.string.skin_vmu_gold_edition),
    VMU_CYBER_CYAN("vmu_cyber_cyan", ConsoleSystem.VMU, R.string.skin_vmu_cyber_cyan),
    VMU_STORM_AURORA("vmu_storm_aurora", ConsoleSystem.VMU, R.string.skin_vmu_storm_aurora),
    VMU_STORM_STYLE("vmu_storm_style", ConsoleSystem.VMU, R.string.skin_vmu_storm_style),

    // ==================== NAOMI (10 models) ====================
    NAOMI_UNIVERSAL_WHITE("naomi_universal_white", ConsoleSystem.NAOMI, R.string.skin_naomi_universal_white),
    NAOMI_CYBER_BLUE("naomi_cyber_blue", ConsoleSystem.NAOMI, R.string.skin_naomi_cyber_blue),
    NAOMI_CRIMSON_BLAST("naomi_crimson_blast", ConsoleSystem.NAOMI, R.string.skin_naomi_crimson_blast),
    NAOMI_CARBON_NET("naomi_carbon_net", ConsoleSystem.NAOMI, R.string.skin_naomi_carbon_net),
    NAOMI_GDROM_SILVER("naomi_gdrom_silver", ConsoleSystem.NAOMI, R.string.skin_naomi_gdrom_silver),
    NAOMI_AMBER_CRT("naomi_amber_crt", ConsoleSystem.NAOMI, R.string.skin_naomi_amber_crt),
    NAOMI_GOLD_EDITION("naomi_gold_edition", ConsoleSystem.NAOMI, R.string.skin_naomi_gold_edition),
    NAOMI_CRYSTAL_SHELL("naomi_crystal_shell", ConsoleSystem.NAOMI, R.string.skin_naomi_crystal_shell),
    NAOMI_STORM_AURORA("naomi_storm_aurora", ConsoleSystem.NAOMI, R.string.skin_naomi_storm_aurora),
    NAOMI_STORM_STYLE("naomi_storm_style", ConsoleSystem.NAOMI, R.string.skin_naomi_storm_style),

    // ==================== NAOMI2 (10 models) ====================
    NAOMI2_DUAL_INDIGO("naomi2_dual_indigo", ConsoleSystem.NAOMI2, R.string.skin_naomi2_dual_indigo),
    NAOMI2_TITANIUM_GRAY("naomi2_titanium_gray", ConsoleSystem.NAOMI2, R.string.skin_naomi2_titanium_gray),
    NAOMI2_NEON_LIME("naomi2_neon_lime", ConsoleSystem.NAOMI2, R.string.skin_naomi2_neon_lime),
    NAOMI2_OBSIDIAN("naomi2_obsidian", ConsoleSystem.NAOMI2, R.string.skin_naomi2_obsidian),
    NAOMI2_CRIMSON_V4("naomi2_crimson_v4", ConsoleSystem.NAOMI2, R.string.skin_naomi2_crimson_v4),
    NAOMI2_ICE_SILVER("naomi2_ice_silver", ConsoleSystem.NAOMI2, R.string.skin_naomi2_ice_silver),
    NAOMI2_GOLD_EDITION("naomi2_gold_edition", ConsoleSystem.NAOMI2, R.string.skin_naomi2_gold_edition),
    NAOMI2_CRYSTAL_PCB("naomi2_crystal_pcb", ConsoleSystem.NAOMI2, R.string.skin_naomi2_crystal_pcb),
    NAOMI2_STORM_AURORA("naomi2_storm_aurora", ConsoleSystem.NAOMI2, R.string.skin_naomi2_storm_aurora),
    NAOMI2_STORM_STYLE("naomi2_storm_style", ConsoleSystem.NAOMI2, R.string.skin_naomi2_storm_style),

    // ==================== ATOMISWAVE (10 models) ====================
    AW_SAMMY_ORANGE("aw_sammy_orange", ConsoleSystem.ATOMISWAVE, R.string.skin_aw_sammy_orange),
    AW_COBALT_CAB("aw_cobalt_cab", ConsoleSystem.ATOMISWAVE, R.string.skin_aw_cobalt_cab),
    AW_SNK_CRIMSON("aw_snk_crimson", ConsoleSystem.ATOMISWAVE, R.string.skin_aw_snk_crimson),
    AW_GRAPHITE_PRO("aw_graphite_pro", ConsoleSystem.ATOMISWAVE, R.string.skin_aw_graphite_pro),
    AW_MINT_JADE("aw_mint_jade", ConsoleSystem.ATOMISWAVE, R.string.skin_aw_mint_jade),
    AW_CHROME_STEEL("aw_chrome_steel", ConsoleSystem.ATOMISWAVE, R.string.skin_aw_chrome_steel),
    AW_GOLD_EDITION("aw_gold_edition", ConsoleSystem.ATOMISWAVE, R.string.skin_aw_gold_edition),
    AW_CRYSTAL_CART("aw_crystal_cart", ConsoleSystem.ATOMISWAVE, R.string.skin_aw_crystal_cart),
    AW_STORM_AURORA("aw_storm_aurora", ConsoleSystem.ATOMISWAVE, R.string.skin_aw_storm_aurora),
    AW_STORM_STYLE("aw_storm_style", ConsoleSystem.ATOMISWAVE, R.string.skin_aw_storm_style),

    // ==================== HIKARU (10 models) ====================
    HIKARU_STAR_SILVER("hikaru_star_silver", ConsoleSystem.HIKARU, R.string.skin_hikaru_star_silver),
    HIKARU_NAVY_DELUXE("hikaru_navy_deluxe", ConsoleSystem.HIKARU, R.string.skin_hikaru_navy_deluxe),
    HIKARU_FLAME_RED("hikaru_flame_red", ConsoleSystem.HIKARU, R.string.skin_hikaru_flame_red),
    HIKARU_EMERALD_MESH("hikaru_emerald_mesh", ConsoleSystem.HIKARU, R.string.skin_hikaru_emerald_mesh),
    HIKARU_MIDNIGHT_RACK("hikaru_midnight_rack", ConsoleSystem.HIKARU, R.string.skin_hikaru_midnight_rack),
    HIKARU_ARCTIC_WHITE("hikaru_arctic_white", ConsoleSystem.HIKARU, R.string.skin_hikaru_arctic_white),
    HIKARU_GOLD_EDITION("hikaru_gold_edition", ConsoleSystem.HIKARU, R.string.skin_hikaru_gold_edition),
    HIKARU_CRYSTAL_PCB("hikaru_crystal_pcb", ConsoleSystem.HIKARU, R.string.skin_hikaru_crystal_pcb),
    HIKARU_STORM_AURORA("hikaru_storm_aurora", ConsoleSystem.HIKARU, R.string.skin_hikaru_storm_aurora),
    HIKARU_STORM_STYLE("hikaru_storm_style", ConsoleSystem.HIKARU, R.string.skin_hikaru_storm_style),

    // ==================== SYSTEM_SP (10 models) ====================
    SP_AURORA_CHASSIS("sp_aurora_chassis", ConsoleSystem.SYSTEM_SP, R.string.skin_sp_aurora_chassis),
    SP_AMUSEMENT_PINK("sp_amusement_pink", ConsoleSystem.SYSTEM_SP, R.string.skin_sp_amusement_pink),
    SP_COBALT_STEEL("sp_cobalt_steel", ConsoleSystem.SYSTEM_SP, R.string.skin_sp_cobalt_steel),
    SP_SLATE_BLACK("sp_slate_black", ConsoleSystem.SYSTEM_SP, R.string.skin_sp_slate_black),
    SP_LIME_POP("sp_lime_pop", ConsoleSystem.SYSTEM_SP, R.string.skin_sp_lime_pop),
    SP_PEARL_CABINET("sp_pearl_cabinet", ConsoleSystem.SYSTEM_SP, R.string.skin_sp_pearl_cabinet),
    SP_GOLD_EDITION("sp_gold_edition", ConsoleSystem.SYSTEM_SP, R.string.skin_sp_gold_edition),
    SP_CRYSTAL_PCB("sp_crystal_pcb", ConsoleSystem.SYSTEM_SP, R.string.skin_sp_crystal_pcb),
    SP_STORM_AURORA("sp_storm_aurora", ConsoleSystem.SYSTEM_SP, R.string.skin_sp_storm_aurora),
    SP_STORM_STYLE("sp_storm_style", ConsoleSystem.SYSTEM_SP, R.string.skin_sp_storm_style);

    fun localizedLabel(@Suppress("UNUSED_PARAMETER") context: Context): String =
        StormDreamApplication.appString(labelRes)

    @Composable
    fun localizedLabel(): String = stringResource(labelRes)

    companion object {
        fun forSystem(system: ConsoleSystem): List<DreamSkinId> =
            entries.filter { it.system == system } + listOf(NONE)

        fun fromKey(key: String?, system: ConsoleSystem): DreamSkinId {
            val found = entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
            if (found == NONE) return NONE
            if (found != null && found.system == system) return found
            return entries.first { it.system == system }
        }
    }
}

private enum class HardwareShellForm {
    DREAMCAST_CONSOLE,
    VMU_HANDHELD,
    ARCADE_CAB,
    AURORA,
}

private data class SkinColors(
    val bodyTop: Color,
    val bodyBottom: Color,
    val bezelOuter: Color,
    val bezelInner: Color,
    val accent: Color,
    val secondaryTrim: Color,
    val brandText: Color,
    val powerLed: Color,
    val form: HardwareShellForm,
    val translucent: Boolean = false,
    val metallic: Boolean = false,
    val title: String,
)

private fun resolvePalette(id: DreamSkinId): SkinColors = when (id) {
    DreamSkinId.DC_PEARL_WHITE -> SkinColors(Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFFF97316), Color(0xFF0A0E17), Color(0xFFF97316), Color(0xFF0284C7), Color(0xFFF8FAFC), Color(0xFFF97316), HardwareShellForm.DREAMCAST_CONSOLE, false, false, "DREAMCAST")
    DreamSkinId.DC_SPORTS_BLACK -> SkinColors(Color(0xFF1E222A), Color(0xFF0B0D12), Color(0xFFEF4444), Color(0xFF0A0E17), Color(0xFFEF4444), Color(0xFF94A3B8), Color(0xFFF8FAFC), Color(0xFFEF4444), HardwareShellForm.DREAMCAST_CONSOLE, false, false, "DREAMCAST")
    DreamSkinId.DC_AQUA_BLUE -> SkinColors(Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFFBAE6FD), Color(0xFF0A0E17), Color(0xFFBAE6FD), Color(0xFF0369A1), Color(0xFFF8FAFC), Color(0xFFBAE6FD), HardwareShellForm.DREAMCAST_CONSOLE, true, false, "DREAMCAST")
    DreamSkinId.DC_CRIMSON_RED -> SkinColors(Color(0xFFDC2626), Color(0xFF7F1D1D), Color(0xFFFCA5A5), Color(0xFF0A0E17), Color(0xFFFCA5A5), Color(0xFF450A0A), Color(0xFFF8FAFC), Color(0xFFFCA5A5), HardwareShellForm.DREAMCAST_CONSOLE, false, false, "DREAMCAST")
    DreamSkinId.DC_SEAMAN_CLEAR -> SkinColors(Color(0xFFFB7185), Color(0xFFBE123C), Color(0xFFFECDD3), Color(0xFF0A0E17), Color(0xFFFECDD3), Color(0xFF881337), Color(0xFFF8FAFC), Color(0xFFFECDD3), HardwareShellForm.DREAMCAST_CONSOLE, true, false, "DREAMCAST")
    DreamSkinId.DC_RX78_EDITION -> SkinColors(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFFEF4444), Color(0xFF0A0E17), Color(0xFFEF4444), Color(0xFF2563EB), Color(0xFFF8FAFC), Color(0xFFEF4444), HardwareShellForm.DREAMCAST_CONSOLE, false, true, "DREAMCAST")
    DreamSkinId.DC_SONIC_COBALT -> SkinColors(Color(0xFF2563EB), Color(0xFF1E3A8A), Color(0xFFFACC15), Color(0xFF0A0E17), Color(0xFFFACC15), Color(0xFF60A5FA), Color(0xFFF8FAFC), Color(0xFFFACC15), HardwareShellForm.DREAMCAST_CONSOLE, false, false, "DREAMCAST")
    DreamSkinId.DC_GOLD_EDITION -> SkinColors(Color(0xFFFACC15), Color(0xFFB45309), Color(0xFFFEF08A), Color(0xFF0A0E17), Color(0xFFFEF08A), Color(0xFF92400E), Color(0xFFF8FAFC), Color(0xFFFEF08A), HardwareShellForm.DREAMCAST_CONSOLE, false, true, "DREAMCAST")
    DreamSkinId.DC_STORM_AURORA -> SkinColors(Color(0xFF0E1526), Color(0xFF050810), Color(0xFF00E5FF), Color(0xFF0A0E17), Color(0xFF00E5FF), Color(0xFF22C55E), Color(0xFFF8FAFC), Color(0xFF00E5FF), HardwareShellForm.AURORA, false, false, "DREAMCAST")
    DreamSkinId.DC_STORM_STYLE -> SkinColors(Color(0xFF18102C), Color(0xFF090612), Color(0xFFEC4899), Color(0xFF0A0E17), Color(0xFFEC4899), Color(0xFF38BDF8), Color(0xFFF8FAFC), Color(0xFFEC4899), HardwareShellForm.AURORA, false, false, "DREAMCAST")
    DreamSkinId.VMU_CLASSIC_WHITE -> SkinColors(Color(0xFFE2E8F0), Color(0xFF94A3B8), Color(0xFF10B981), Color(0xFF0A0E17), Color(0xFF10B981), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFF10B981), HardwareShellForm.VMU_HANDHELD, false, false, "VMU")
    DreamSkinId.VMU_EMERALD_CLEAR -> SkinColors(Color(0xFF10B981), Color(0xFF047857), Color(0xFFA7F3D0), Color(0xFF0A0E17), Color(0xFFA7F3D0), Color(0xFF065F46), Color(0xFFF8FAFC), Color(0xFFA7F3D0), HardwareShellForm.VMU_HANDHELD, true, false, "VMU")
    DreamSkinId.VMU_SONIC_BLUE -> SkinColors(Color(0xFF3B82F6), Color(0xFF1D4ED8), Color(0xFF93C5FD), Color(0xFF0A0E17), Color(0xFF93C5FD), Color(0xFF1E3A8A), Color(0xFFF8FAFC), Color(0xFF93C5FD), HardwareShellForm.VMU_HANDHELD, true, false, "VMU")
    DreamSkinId.VMU_SAKURA_PINK -> SkinColors(Color(0xFFF472B6), Color(0xFFBE185D), Color(0xFFFBCFE8), Color(0xFF0A0E17), Color(0xFFFBCFE8), Color(0xFF9D174D), Color(0xFFF8FAFC), Color(0xFFFBCFE8), HardwareShellForm.VMU_HANDHELD, true, false, "VMU")
    DreamSkinId.VMU_SMOKE_BLACK -> SkinColors(Color(0xFF334155), Color(0xFF0F172A), Color(0xFF94A3B8), Color(0xFF0A0E17), Color(0xFF94A3B8), Color(0xFF475569), Color(0xFFF8FAFC), Color(0xFF94A3B8), HardwareShellForm.VMU_HANDHELD, true, false, "VMU")
    DreamSkinId.VMU_CANARY_YELLOW -> SkinColors(Color(0xFFFACC15), Color(0xFFCA8A04), Color(0xFFFEF08A), Color(0xFF0A0E17), Color(0xFFFEF08A), Color(0xFF854D0E), Color(0xFFF8FAFC), Color(0xFFFEF08A), HardwareShellForm.VMU_HANDHELD, true, false, "VMU")
    DreamSkinId.VMU_GOLD_EDITION -> SkinColors(Color(0xFFFDE047), Color(0xFFB45309), Color(0xFFFEF08A), Color(0xFF0A0E17), Color(0xFFFEF08A), Color(0xFF78350F), Color(0xFFF8FAFC), Color(0xFFFEF08A), HardwareShellForm.VMU_HANDHELD, false, true, "VMU")
    DreamSkinId.VMU_CYBER_CYAN -> SkinColors(Color(0xFF0E7490), Color(0xFF083344), Color(0xFF22D3EE), Color(0xFF0A0E17), Color(0xFF22D3EE), Color(0xFF06B6D4), Color(0xFFF8FAFC), Color(0xFF22D3EE), HardwareShellForm.VMU_HANDHELD, false, false, "VMU")
    DreamSkinId.VMU_STORM_AURORA -> SkinColors(Color(0xFF0A1D18), Color(0xFF040B09), Color(0xFF00E5FF), Color(0xFF0A0E17), Color(0xFF00E5FF), Color(0xFF10B981), Color(0xFFF8FAFC), Color(0xFF00E5FF), HardwareShellForm.AURORA, false, false, "VMU")
    DreamSkinId.VMU_STORM_STYLE -> SkinColors(Color(0xFF121526), Color(0xFF060810), Color(0xFF22C55E), Color(0xFF0A0E17), Color(0xFF22C55E), Color(0xFFA855F7), Color(0xFFF8FAFC), Color(0xFF22C55E), HardwareShellForm.AURORA, false, false, "VMU")
    DreamSkinId.NAOMI_UNIVERSAL_WHITE -> SkinColors(Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFF2563EB), Color(0xFF0A0E17), Color(0xFF2563EB), Color(0xFF475569), Color(0xFFF8FAFC), Color(0xFF2563EB), HardwareShellForm.ARCADE_CAB, false, false, "NAOMI")
    DreamSkinId.NAOMI_CYBER_BLUE -> SkinColors(Color(0xFF1E3A8A), Color(0xFF0F172A), Color(0xFF38BDF8), Color(0xFF0A0E17), Color(0xFF38BDF8), Color(0xFF1D4ED8), Color(0xFFF8FAFC), Color(0xFF38BDF8), HardwareShellForm.ARCADE_CAB, false, false, "NAOMI")
    DreamSkinId.NAOMI_CRIMSON_BLAST -> SkinColors(Color(0xFFDC2626), Color(0xFF7F1D1D), Color(0xFFFACC15), Color(0xFF0A0E17), Color(0xFFFACC15), Color(0xFF991B1B), Color(0xFFF8FAFC), Color(0xFFFACC15), HardwareShellForm.ARCADE_CAB, false, false, "NAOMI")
    DreamSkinId.NAOMI_CARBON_NET -> SkinColors(Color(0xFF27272A), Color(0xFF09090B), Color(0xFF38BDF8), Color(0xFF0A0E17), Color(0xFF38BDF8), Color(0xFF52525B), Color(0xFFF8FAFC), Color(0xFF38BDF8), HardwareShellForm.ARCADE_CAB, false, true, "NAOMI")
    DreamSkinId.NAOMI_GDROM_SILVER -> SkinColors(Color(0xFF94A3B8), Color(0xFF475569), Color(0xFFE2E8F0), Color(0xFF0A0E17), Color(0xFFE2E8F0), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFFE2E8F0), HardwareShellForm.ARCADE_CAB, false, true, "NAOMI")
    DreamSkinId.NAOMI_AMBER_CRT -> SkinColors(Color(0xFF92400E), Color(0xFF451A03), Color(0xFFFBBF24), Color(0xFF0A0E17), Color(0xFFFBBF24), Color(0xFF78350F), Color(0xFFF8FAFC), Color(0xFFFBBF24), HardwareShellForm.ARCADE_CAB, false, false, "NAOMI")
    DreamSkinId.NAOMI_GOLD_EDITION -> SkinColors(Color(0xFFFACC15), Color(0xFFA16207), Color(0xFFFEF08A), Color(0xFF0A0E17), Color(0xFFFEF08A), Color(0xFF854D0E), Color(0xFFF8FAFC), Color(0xFFFEF08A), HardwareShellForm.ARCADE_CAB, false, true, "NAOMI")
    DreamSkinId.NAOMI_CRYSTAL_SHELL -> SkinColors(Color(0xFF67E8F9), Color(0xFF0891B2), Color(0xFFA5F3FC), Color(0xFF0A0E17), Color(0xFFA5F3FC), Color(0xFF0E7490), Color(0xFFF8FAFC), Color(0xFFA5F3FC), HardwareShellForm.ARCADE_CAB, true, false, "NAOMI")
    DreamSkinId.NAOMI_STORM_AURORA -> SkinColors(Color(0xFF0E1526), Color(0xFF050810), Color(0xFF00E5FF), Color(0xFF0A0E17), Color(0xFF00E5FF), Color(0xFF2563EB), Color(0xFFF8FAFC), Color(0xFF00E5FF), HardwareShellForm.AURORA, false, false, "NAOMI")
    DreamSkinId.NAOMI_STORM_STYLE -> SkinColors(Color(0xFF13182B), Color(0xFF060810), Color(0xFF38BDF8), Color(0xFF0A0E17), Color(0xFF38BDF8), Color(0xFFEC4899), Color(0xFFF8FAFC), Color(0xFF38BDF8), HardwareShellForm.AURORA, false, false, "NAOMI")
    DreamSkinId.NAOMI2_DUAL_INDIGO -> SkinColors(Color(0xFF312E81), Color(0xFF1E1B4B), Color(0xFF818CF8), Color(0xFF0A0E17), Color(0xFF818CF8), Color(0xFF4338CA), Color(0xFFF8FAFC), Color(0xFF818CF8), HardwareShellForm.ARCADE_CAB, false, false, "NAOMI2")
    DreamSkinId.NAOMI2_TITANIUM_GRAY -> SkinColors(Color(0xFF64748B), Color(0xFF334155), Color(0xFFE2E8F0), Color(0xFF0A0E17), Color(0xFFE2E8F0), Color(0xFF475569), Color(0xFFF8FAFC), Color(0xFFE2E8F0), HardwareShellForm.ARCADE_CAB, false, true, "NAOMI2")
    DreamSkinId.NAOMI2_NEON_LIME -> SkinColors(Color(0xFF14532D), Color(0xFF052E16), Color(0xFF4ADE80), Color(0xFF0A0E17), Color(0xFF4ADE80), Color(0xFF16A34A), Color(0xFFF8FAFC), Color(0xFF4ADE80), HardwareShellForm.ARCADE_CAB, false, false, "NAOMI2")
    DreamSkinId.NAOMI2_OBSIDIAN -> SkinColors(Color(0xFF18181B), Color(0xFF09090B), Color(0xFFA855F7), Color(0xFF0A0E17), Color(0xFFA855F7), Color(0xFF3F3F46), Color(0xFFF8FAFC), Color(0xFFA855F7), HardwareShellForm.ARCADE_CAB, false, false, "NAOMI2")
    DreamSkinId.NAOMI2_CRIMSON_V4 -> SkinColors(Color(0xFF991B1B), Color(0xFF450A0A), Color(0xFFF87171), Color(0xFF0A0E17), Color(0xFFF87171), Color(0xFF7F1D1D), Color(0xFFF8FAFC), Color(0xFFF87171), HardwareShellForm.ARCADE_CAB, false, false, "NAOMI2")
    DreamSkinId.NAOMI2_ICE_SILVER -> SkinColors(Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF38BDF8), Color(0xFF0A0E17), Color(0xFF38BDF8), Color(0xFF475569), Color(0xFFF8FAFC), Color(0xFF38BDF8), HardwareShellForm.ARCADE_CAB, false, true, "NAOMI2")
    DreamSkinId.NAOMI2_GOLD_EDITION -> SkinColors(Color(0xFFFACC15), Color(0xFFA16207), Color(0xFFFEF08A), Color(0xFF0A0E17), Color(0xFFFEF08A), Color(0xFF854D0E), Color(0xFFF8FAFC), Color(0xFFFEF08A), HardwareShellForm.ARCADE_CAB, false, true, "NAOMI2")
    DreamSkinId.NAOMI2_CRYSTAL_PCB -> SkinColors(Color(0xFFA5B4FC), Color(0xFF4F46E5), Color(0xFFC7D2FE), Color(0xFF0A0E17), Color(0xFFC7D2FE), Color(0xFF4338CA), Color(0xFFF8FAFC), Color(0xFFC7D2FE), HardwareShellForm.ARCADE_CAB, true, false, "NAOMI2")
    DreamSkinId.NAOMI2_STORM_AURORA -> SkinColors(Color(0xFF18102C), Color(0xFF090612), Color(0xFF818CF8), Color(0xFF0A0E17), Color(0xFF818CF8), Color(0xFF00E5FF), Color(0xFFF8FAFC), Color(0xFF818CF8), HardwareShellForm.AURORA, false, false, "NAOMI2")
    DreamSkinId.NAOMI2_STORM_STYLE -> SkinColors(Color(0xFF10192D), Color(0xFF060A14), Color(0xFFA855F7), Color(0xFF0A0E17), Color(0xFFA855F7), Color(0xFF38BDF8), Color(0xFFF8FAFC), Color(0xFFA855F7), HardwareShellForm.AURORA, false, false, "NAOMI2")
    DreamSkinId.AW_SAMMY_ORANGE -> SkinColors(Color(0xFFEA580C), Color(0xFF9A3412), Color(0xFFFDBA74), Color(0xFF0A0E17), Color(0xFFFDBA74), Color(0xFFC2410C), Color(0xFFF8FAFC), Color(0xFFFDBA74), HardwareShellForm.ARCADE_CAB, false, false, "ATOMISWAVE")
    DreamSkinId.AW_COBALT_CAB -> SkinColors(Color(0xFF2563EB), Color(0xFF1E3A8A), Color(0xFF60A5FA), Color(0xFF0A0E17), Color(0xFF60A5FA), Color(0xFF1D4ED8), Color(0xFFF8FAFC), Color(0xFF60A5FA), HardwareShellForm.ARCADE_CAB, false, false, "ATOMISWAVE")
    DreamSkinId.AW_SNK_CRIMSON -> SkinColors(Color(0xFFDC2626), Color(0xFF7F1D1D), Color(0xFFFACC15), Color(0xFF0A0E17), Color(0xFFFACC15), Color(0xFF991B1B), Color(0xFFF8FAFC), Color(0xFFFACC15), HardwareShellForm.ARCADE_CAB, false, false, "ATOMISWAVE")
    DreamSkinId.AW_GRAPHITE_PRO -> SkinColors(Color(0xFF374151), Color(0xFF111827), Color(0xFFFB923C), Color(0xFF0A0E17), Color(0xFFFB923C), Color(0xFF4B5563), Color(0xFFF8FAFC), Color(0xFFFB923C), HardwareShellForm.ARCADE_CAB, false, false, "ATOMISWAVE")
    DreamSkinId.AW_MINT_JADE -> SkinColors(Color(0xFF059669), Color(0xFF064E3B), Color(0xFF6EE7B7), Color(0xFF0A0E17), Color(0xFF6EE7B7), Color(0xFF047857), Color(0xFFF8FAFC), Color(0xFF6EE7B7), HardwareShellForm.ARCADE_CAB, false, false, "ATOMISWAVE")
    DreamSkinId.AW_CHROME_STEEL -> SkinColors(Color(0xFFCBD5E1), Color(0xFF475569), Color(0xFFF8FAFC), Color(0xFF0A0E17), Color(0xFFF8FAFC), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFFF8FAFC), HardwareShellForm.ARCADE_CAB, false, true, "ATOMISWAVE")
    DreamSkinId.AW_GOLD_EDITION -> SkinColors(Color(0xFFFACC15), Color(0xFFB45309), Color(0xFFFEF08A), Color(0xFF0A0E17), Color(0xFFFEF08A), Color(0xFF92400E), Color(0xFFF8FAFC), Color(0xFFFEF08A), HardwareShellForm.ARCADE_CAB, false, true, "ATOMISWAVE")
    DreamSkinId.AW_CRYSTAL_CART -> SkinColors(Color(0xFFFDBA74), Color(0xFFEA580C), Color(0xFFFED7AA), Color(0xFF0A0E17), Color(0xFFFED7AA), Color(0xFFC2410C), Color(0xFFF8FAFC), Color(0xFFFED7AA), HardwareShellForm.ARCADE_CAB, true, false, "ATOMISWAVE")
    DreamSkinId.AW_STORM_AURORA -> SkinColors(Color(0xFF1F120A), Color(0xFF0B0603), Color(0xFFFB923C), Color(0xFF0A0E17), Color(0xFFFB923C), Color(0xFF00E5FF), Color(0xFFF8FAFC), Color(0xFFFB923C), HardwareShellForm.AURORA, false, false, "ATOMISWAVE")
    DreamSkinId.AW_STORM_STYLE -> SkinColors(Color(0xFF250D14), Color(0xFF0F0508), Color(0xFFEA580C), Color(0xFF0A0E17), Color(0xFFEA580C), Color(0xFFFACC15), Color(0xFFF8FAFC), Color(0xFFEA580C), HardwareShellForm.AURORA, false, false, "ATOMISWAVE")
    DreamSkinId.HIKARU_STAR_SILVER -> SkinColors(Color(0xFF94A3B8), Color(0xFF334155), Color(0xFFFACC15), Color(0xFF0A0E17), Color(0xFFFACC15), Color(0xFF475569), Color(0xFFF8FAFC), Color(0xFFFACC15), HardwareShellForm.ARCADE_CAB, false, true, "HIKARU")
    DreamSkinId.HIKARU_NAVY_DELUXE -> SkinColors(Color(0xFF1E3A8A), Color(0xFF090D16), Color(0xFF38BDF8), Color(0xFF0A0E17), Color(0xFF38BDF8), Color(0xFF1D4ED8), Color(0xFFF8FAFC), Color(0xFF38BDF8), HardwareShellForm.ARCADE_CAB, false, false, "HIKARU")
    DreamSkinId.HIKARU_FLAME_RED -> SkinColors(Color(0xFFB91C1C), Color(0xFF450A0A), Color(0xFFF87171), Color(0xFF0A0E17), Color(0xFFF87171), Color(0xFF7F1D1D), Color(0xFFF8FAFC), Color(0xFFF87171), HardwareShellForm.ARCADE_CAB, false, false, "HIKARU")
    DreamSkinId.HIKARU_EMERALD_MESH -> SkinColors(Color(0xFF047857), Color(0xFF022C22), Color(0xFF34D399), Color(0xFF0A0E17), Color(0xFF34D399), Color(0xFF065F46), Color(0xFFF8FAFC), Color(0xFF34D399), HardwareShellForm.ARCADE_CAB, false, false, "HIKARU")
    DreamSkinId.HIKARU_MIDNIGHT_RACK -> SkinColors(Color(0xFF1F242D), Color(0xFF090B10), Color(0xFFFACC15), Color(0xFF0A0E17), Color(0xFFFACC15), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFFFACC15), HardwareShellForm.ARCADE_CAB, false, false, "HIKARU")
    DreamSkinId.HIKARU_ARCTIC_WHITE -> SkinColors(Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFF0284C7), Color(0xFF0A0E17), Color(0xFF0284C7), Color(0xFF64748B), Color(0xFFF8FAFC), Color(0xFF0284C7), HardwareShellForm.ARCADE_CAB, false, false, "HIKARU")
    DreamSkinId.HIKARU_GOLD_EDITION -> SkinColors(Color(0xFFFACC15), Color(0xFFA16207), Color(0xFFFEF08A), Color(0xFF0A0E17), Color(0xFFFEF08A), Color(0xFF854D0E), Color(0xFFF8FAFC), Color(0xFFFEF08A), HardwareShellForm.ARCADE_CAB, false, true, "HIKARU")
    DreamSkinId.HIKARU_CRYSTAL_PCB -> SkinColors(Color(0xFF93C5FD), Color(0xFF2563EB), Color(0xFFBAE6FD), Color(0xFF0A0E17), Color(0xFFBAE6FD), Color(0xFF1D4ED8), Color(0xFFF8FAFC), Color(0xFFBAE6FD), HardwareShellForm.ARCADE_CAB, true, false, "HIKARU")
    DreamSkinId.HIKARU_STORM_AURORA -> SkinColors(Color(0xFF0A1628), Color(0xFF040912), Color(0xFFFACC15), Color(0xFF0A0E17), Color(0xFFFACC15), Color(0xFF00E5FF), Color(0xFFF8FAFC), Color(0xFFFACC15), HardwareShellForm.AURORA, false, false, "HIKARU")
    DreamSkinId.HIKARU_STORM_STYLE -> SkinColors(Color(0xFF13182B), Color(0xFF060810), Color(0xFFFACC15), Color(0xFF0A0E17), Color(0xFFFACC15), Color(0xFFA855F7), Color(0xFFF8FAFC), Color(0xFFFACC15), HardwareShellForm.AURORA, false, false, "HIKARU")
    DreamSkinId.SP_AURORA_CHASSIS -> SkinColors(Color(0xFF831843), Color(0xFF3B0764), Color(0xFFF472B6), Color(0xFF0A0E17), Color(0xFFF472B6), Color(0xFF00E5FF), Color(0xFFF8FAFC), Color(0xFFF472B6), HardwareShellForm.ARCADE_CAB, false, false, "SYSTEM SP")
    DreamSkinId.SP_AMUSEMENT_PINK -> SkinColors(Color(0xFFEC4899), Color(0xFF9D174D), Color(0xFFFBCFE8), Color(0xFF0A0E17), Color(0xFFFBCFE8), Color(0xFFBE185D), Color(0xFFF8FAFC), Color(0xFFFBCFE8), HardwareShellForm.ARCADE_CAB, false, false, "SYSTEM SP")
    DreamSkinId.SP_COBALT_STEEL -> SkinColors(Color(0xFF1D4ED8), Color(0xFF1E3A8A), Color(0xFF60A5FA), Color(0xFF0A0E17), Color(0xFF60A5FA), Color(0xFF334155), Color(0xFFF8FAFC), Color(0xFF60A5FA), HardwareShellForm.ARCADE_CAB, false, true, "SYSTEM SP")
    DreamSkinId.SP_SLATE_BLACK -> SkinColors(Color(0xFF27272A), Color(0xFF09090B), Color(0xFFA1A1AA), Color(0xFF0A0E17), Color(0xFFA1A1AA), Color(0xFF3F3F46), Color(0xFFF8FAFC), Color(0xFFA1A1AA), HardwareShellForm.ARCADE_CAB, false, false, "SYSTEM SP")
    DreamSkinId.SP_LIME_POP -> SkinColors(Color(0xFF16A34A), Color(0xFF14532D), Color(0xFF86EFAC), Color(0xFF0A0E17), Color(0xFF86EFAC), Color(0xFF15803D), Color(0xFFF8FAFC), Color(0xFF86EFAC), HardwareShellForm.ARCADE_CAB, false, false, "SYSTEM SP")
    DreamSkinId.SP_PEARL_CABINET -> SkinColors(Color(0xFFF1F5F9), Color(0xFFCBD5E1), Color(0xFFEC4899), Color(0xFF0A0E17), Color(0xFFEC4899), Color(0xFF64748B), Color(0xFFF8FAFC), Color(0xFFEC4899), HardwareShellForm.ARCADE_CAB, false, false, "SYSTEM SP")
    DreamSkinId.SP_GOLD_EDITION -> SkinColors(Color(0xFFFACC15), Color(0xFFB45309), Color(0xFFFEF08A), Color(0xFF0A0E17), Color(0xFFFEF08A), Color(0xFF92400E), Color(0xFFF8FAFC), Color(0xFFFEF08A), HardwareShellForm.ARCADE_CAB, false, true, "SYSTEM SP")
    DreamSkinId.SP_CRYSTAL_PCB -> SkinColors(Color(0xFFF9A8D4), Color(0xFFDB2777), Color(0xFFFDF2F8), Color(0xFF0A0E17), Color(0xFFFDF2F8), Color(0xFF9D174D), Color(0xFFF8FAFC), Color(0xFFFDF2F8), HardwareShellForm.ARCADE_CAB, true, false, "SYSTEM SP")
    DreamSkinId.SP_STORM_AURORA -> SkinColors(Color(0xFF1A0E1E), Color(0xFF08040A), Color(0xFFEC4899), Color(0xFF0A0E17), Color(0xFFEC4899), Color(0xFF00E5FF), Color(0xFFF8FAFC), Color(0xFFEC4899), HardwareShellForm.AURORA, false, false, "SYSTEM SP")
    DreamSkinId.SP_STORM_STYLE -> SkinColors(Color(0xFF0D1422), Color(0xFF05080F), Color(0xFF38BDF8), Color(0xFF0A0E17), Color(0xFF38BDF8), Color(0xFFF472B6), Color(0xFFF8FAFC), Color(0xFF38BDF8), HardwareShellForm.AURORA, false, false, "SYSTEM SP")
    DreamSkinId.NONE -> SkinColors(Color.Black, Color.Black, Color.Black, Color.Black, Color.Black, Color.Black, Color.White, Color.Green, HardwareShellForm.DREAMCAST_CONSOLE, false, false, "")
}

fun computeGameViewportRect(
    containerW: Int,
    containerH: Int,
    nativeW: Int,
    nativeH: Int,
    skinId: DreamSkinId,
    aspectMode: Int,
    customScreen: ScreenRectConfig? = null,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
    system: ConsoleSystem = skinId.system ?: ConsoleSystem.DREAMCAST,
): Rect {
    val rotated = customScreen != null && (customScreen.rotationDeg == 90 || customScreen.rotationDeg == 270)
    val srcW = (if (rotated) nativeH else nativeW).coerceAtLeast(64).toFloat()
    val srcH = (if (rotated) nativeW else nativeH).coerceAtLeast(64).toFloat()
    // Standalone VMU renders at 3:2 (48x32 -> 480x320); Dreamcast/Arcade platforms render at 4:3 DAR
    val dar = if (system == ConsoleSystem.VMU) (3f / 2f) else (4f / 3f)
    val srcAspect = if ((customScreen?.aspectMode ?: aspectMode) == 0) {
        if (rotated) (1f / dar) else dar
    } else {
        srcW / srcH
    }
    val cw = (containerW.toFloat() - safeLeftPx - safeRightPx).coerceAtLeast(64f)
    val ch = (containerH.toFloat() - safeTopPx - safeBottomPx).coerceAtLeast(64f)
    val originX = safeLeftPx
    val originY = safeTopPx
    val isLandscape = containerW > containerH

    if (customScreen != null && (customScreen.useCustom || customScreen.screenPreset == 4)) {
        val boxW = cw * customScreen.widthFraction.coerceIn(0.20f, 1.0f)
        val boxH = ch * customScreen.heightFraction.coerceIn(0.20f, 1.0f)
        var targetW: Float
        var targetH: Float
        when (customScreen.aspectMode) {
            2, 3 -> {
                targetW = boxW
                targetH = boxH
            }
            1 -> {
                val intScale = minOf((boxW / srcW).toInt(), (boxH / srcH).toInt()).coerceAtLeast(1)
                targetW = srcW * intScale
                targetH = srcH * intScale
            }
            else -> {
                if (boxW / boxH > srcAspect) {
                    targetH = boxH
                    targetW = targetH * srcAspect
                } else {
                    targetW = boxW
                    targetH = targetW / srcAspect
                }
            }
        }
        val cx = cw * customScreen.centerX.coerceIn(0.05f, 0.95f)
        val cy = ch * customScreen.centerY.coerceIn(0.05f, 0.95f)
        val left = originX + (cx - targetW / 2f).coerceIn(0f, (cw - targetW).coerceAtLeast(0f))
        val top = originY + (cy - targetH / 2f).coerceIn(0f, (ch - targetH).coerceAtLeast(0f))
        return Rect(left, top, left + targetW, top + targetH)
    }

    val preset = customScreen?.screenPreset ?: 0
    val effAspect = customScreen?.aspectMode ?: aspectMode

    if (preset == 2 || (skinId == DreamSkinId.NONE && effAspect == 2)) {
        return Rect(0f, 0f, containerW.toFloat().coerceAtLeast(1f), containerH.toFloat().coerceAtLeast(1f))
    }

    if (preset == 1) {
        val maxFitW = if (isLandscape) containerW.toFloat().coerceAtLeast(64f) else cw * 0.96f
        val maxFitH = if (isLandscape) containerH.toFloat().coerceAtLeast(64f) else ch * 0.44f
        var targetW: Float
        var targetH: Float
        if (maxFitW / maxFitH > srcAspect) {
            targetH = maxFitH
            targetW = targetH * srcAspect
        } else {
            targetW = maxFitW
            targetH = targetW / srcAspect
        }
        if (effAspect == 1) {
            val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
            targetW = srcW * intScale
            targetH = srcH * intScale
        }
        val left = if (isLandscape) (containerW.toFloat() - targetW) / 2f else originX + (cw - targetW) / 2f
        val top = if (isLandscape) (containerH.toFloat() - targetH) / 2f else originY + (ch * 0.105f).coerceAtMost((ch - targetH) / 2f)
        return Rect(left, top, left + targetW, top + targetH)
    }

    if (skinId == DreamSkinId.NONE) {
        val availW = if (isLandscape) containerW.toFloat().coerceAtLeast(64f) else cw * 0.94f
        val availH = if (isLandscape) containerH.toFloat().coerceAtLeast(64f) else ch * 0.43f
        var targetW: Float
        var targetH: Float
        if (availW / availH > srcAspect) {
            targetH = availH
            targetW = targetH * srcAspect
        } else {
            targetW = availW
            targetH = targetW / srcAspect
        }
        if (effAspect == 1) {
            val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
            targetW = srcW * intScale
            targetH = srcH * intScale
        }
        val left = if (isLandscape) (containerW.toFloat() - targetW) / 2f else originX + (cw - targetW) / 2f
        val top = if (isLandscape) (containerH.toFloat() - targetH) / 2f else originY + (ch * 0.095f).coerceAtLeast(24f)
        return Rect(left, top, left + targetW, top + targetH)
    }

    if (preset == 3) {
        val maxIntW = cw * (if (isLandscape) 0.64f else 0.94f)
        val maxIntH = ch * (if (isLandscape) 0.88f else 0.45f)
        val intScale = minOf((maxIntW / srcW).toInt(), (maxIntH / srcH).toInt()).coerceAtLeast(1)
        val targetW = srcW * intScale
        val targetH = srcH * intScale
        val left = originX + (cw - targetW) / 2f
        val top = originY + if (isLandscape) (ch - targetH) / 2f else (ch * 0.115f).coerceAtLeast(24f)
        return Rect(left, top, left + targetW, top + targetH)
    }

    val availW = cw * (if (isLandscape) 0.58f else 0.78f)
    val availH = ch * (if (isLandscape) 0.74f else 0.41f)
    var targetW: Float
    var targetH: Float
    if (availW / availH > srcAspect) {
        targetH = availH
        targetW = targetH * srcAspect
    } else {
        targetW = availW
        targetH = targetW / srcAspect
    }
    if (effAspect == 1) {
        val intScale = minOf((targetW / srcW).toInt(), (targetH / srcH).toInt()).coerceAtLeast(1)
        targetW = srcW * intScale
        targetH = srcH * intScale
    }
    val left = originX + (cw - targetW) / 2f
    val top = originY + if (isLandscape) (ch - targetH) / 2f else (ch * 0.125f).coerceAtLeast(28f)
    return Rect(left, top, left + targetW, top + targetH)
}


data class Skin3DCutout(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

internal data class Skin3DManifestEntry(
    val id: String,
    val platform: String,
    val style: String,
    val assetFile: String,
    val portraitAssetFile: String,
    val landscapeAssetFile: String,
    val dual: Boolean,
    val portraitCutout: Skin3DCutout,
    val landscapeCutout: Skin3DCutout,
)

object Skin3DRepository {
    val STYLES: List<String> = listOf(
        "classic_3d",
        "pearl_white_3d",
        "cobalt_matte_3d",
        "obsidian_3d",
        "atomic_smoke_3d",
    )

    internal class RefCountedBitmap(val bitmap: android.graphics.Bitmap) {
        private val refs = AtomicInteger(1)

        fun tryAcquire(): Boolean {
            while (true) {
                val cur = refs.get()
                if (cur <= 0 || bitmap.isRecycled) return false
                if (refs.compareAndSet(cur, cur + 1)) return true
            }
        }

        fun release() {
            if (refs.decrementAndGet() == 0 && !bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    internal class BitmapLease(
        val imageBitmap: ImageBitmap,
        private val entry: RefCountedBitmap,
    ) : AutoCloseable {
        @Volatile private var closed = false
        override fun close() {
            if (!closed) {
                closed = true
                entry.release()
            }
        }
    }

    private val bitmapCache = object : android.util.LruCache<String, RefCountedBitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: RefCountedBitmap): Int =
            value.bitmap.allocationByteCount.coerceAtLeast(1)

        override fun entryRemoved(evicted: Boolean, key: String, oldValue: RefCountedBitmap, newValue: RefCountedBitmap?) {
            oldValue.release()
        }
    }
    @Volatile private var manifestCache: Map<String, Skin3DManifestEntry>? = null

    fun is3DStyleKey(key: String?): Boolean {
        if (key.isNullOrBlank()) return false
        val low = key.trim().lowercase()
        return low in STYLES || STYLES.any { low.endsWith("__$it") }
    }

    fun styleTitleRes(style: String): Int = when (style.lowercase()) {
        "pearl_white_3d" -> R.string.skin_3d_pearl_white
        "cobalt_matte_3d" -> R.string.skin_3d_cobalt_matte
        "obsidian_3d" -> R.string.skin_3d_obsidian
        "atomic_smoke_3d" -> R.string.skin_3d_atomic_smoke
        else -> R.string.skin_3d_classic
    }

    fun extractStyle(skinKey: String?): String {
        val low = skinKey?.trim()?.lowercase().orEmpty()
        for (st in STYLES) {
            if (low == st || low.endsWith("__$st")) return st
        }
        return when {
            listOf("white", "pearl", "silver", "light", "beige").any { it in low } -> "pearl_white_3d"
            listOf("blue", "cobalt", "indigo", "cyan", "glacier", "ice", "teal", "sky", "aqua", "mint").any { it in low } -> "cobalt_matte_3d"
            listOf("black", "matte", "obsidian", "carbon", "graphite", "dark", "deluxe", "midnight").any { it in low } -> "obsidian_3d"
            listOf("clear", "transparent", "crystal", "atomic", "smoke", "aurora", "neon", "style").any { it in low } -> "atomic_smoke_3d"
            else -> "classic_3d"
        }
    }

    fun resolvePlatformDir(system: ConsoleSystem?, skinKey: String? = null): String {
        return when (system) {
            ConsoleSystem.VMU -> "vmu"
            ConsoleSystem.NAOMI, ConsoleSystem.NAOMI2 -> "naomi"
            ConsoleSystem.ATOMISWAVE -> "atomiswave"
            ConsoleSystem.HIKARU -> "hikaru"
            ConsoleSystem.SYSTEM_SP -> "system_sp"
            else -> "dreamcast"
        }
    }

    fun displayLabel(context: Context, system: ConsoleSystem, skinKey: String?): String {
        if (is3DStyleKey(skinKey)) {
            return context.getString(styleTitleRes(extractStyle(skinKey)))
        }
        return DreamSkinId.fromKey(skinKey, system).localizedLabel(context)
    }

    private fun parseCutoutArray(
        arr: org.json.JSONArray?,
        obj: org.json.JSONObject,
        prefix: String,
        defL: Double,
        defT: Double,
        defR: Double,
        defB: Double,
    ): Skin3DCutout {
        val c0 = arr?.optJSONObject(0)
        val l = c0?.optDouble("left", defL) ?: obj.optDouble("${prefix}Left", defL)
        val t = c0?.optDouble("top", defT) ?: obj.optDouble("${prefix}Top", defT)
        val r = c0?.optDouble("right", defR) ?: obj.optDouble("${prefix}Right", defR)
        val b = c0?.optDouble("bottom", defB) ?: obj.optDouble("${prefix}Bottom", defB)
        return Skin3DCutout(
            left = l.toFloat().coerceIn(0.01f, 0.45f),
            top = t.toFloat().coerceIn(0.01f, 0.45f),
            right = r.toFloat().coerceIn(0.55f, 0.99f),
            bottom = b.toFloat().coerceIn(0.25f, 0.98f),
        )
    }

    private fun ensureManifest(context: Context): Map<String, Skin3DManifestEntry> {
        manifestCache?.let { return it }
        synchronized(this) {
            manifestCache?.let { return it }
            val parsed = runCatching {
                val raw = context.assets.open("skins3d/skins3d_manifest.json").bufferedReader().use { it.readText() }
                val root = org.json.JSONObject(raw)
                val arr = root.optJSONArray("skins") ?: org.json.JSONArray()
                val map = LinkedHashMap<String, Skin3DManifestEntry>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val plat = obj.optString("platform").trim().lowercase()
                    val style = obj.optString("style").trim().lowercase()
                    val asset = obj.optString("assetFile").trim()
                    if (plat.isEmpty() || style.isEmpty() || asset.isEmpty()) continue
                    val portraitAsset = obj.optString("portraitAssetFile", obj.optString("portraitFile", asset)).trim()
                    val landscapeAsset = obj.optString("landscapeAssetFile", obj.optString("file", asset)).trim()
                    val entry = Skin3DManifestEntry(
                        id = obj.optString("id", "${plat}__${style}"),
                        platform = plat,
                        style = style,
                        assetFile = asset,
                        portraitAssetFile = portraitAsset.ifEmpty { asset },
                        landscapeAssetFile = landscapeAsset.ifEmpty { asset },
                        dual = obj.optBoolean("dual", false),
                        portraitCutout = parseCutoutArray(obj.optJSONArray("cutouts"), obj, "portraitCutout", 0.0597, 0.1125, 0.9403, 0.41),
                        landscapeCutout = parseCutoutArray(obj.optJSONArray("landscapeCutouts"), obj, "cutout", 0.185, 0.08, 0.815, 0.92),
                    )
                    map["$plat/$style"] = entry
                }
                map
            }.getOrElse { emptyMap() }
            if (parsed.isNotEmpty()) {
                manifestCache = parsed
            }
            return parsed
        }
    }

    internal fun getCutout(context: Context, platformDir: String, style: String, isLandscape: Boolean): Skin3DCutout {
        val entry = ensureManifest(context)["${platformDir.lowercase()}/${style.lowercase()}"]
        return if (isLandscape) {
            entry?.landscapeCutout ?: Skin3DCutout(0.185f, 0.08f, 0.815f, 0.92f)
        } else {
            entry?.portraitCutout ?: Skin3DCutout(0.0597f, 0.1125f, 0.9403f, 0.41f)
        }
    }

    internal fun acquireSkinLease(
        context: Context,
        platformDir: String,
        style: String,
        isLandscape: Boolean = false,
        maxW: Int = 1600,
        maxH: Int = 1600,
    ): BitmapLease? {
        val pLow = platformDir.lowercase()
        val sLow = style.lowercase()
        val orient = if (isLandscape) "L" else "P"
        val bucket = maxOf(maxW, maxH).coerceIn(256, 2400)
        val cacheKey = "$pLow/$sLow|$orient|$bucket"
        bitmapCache.get(cacheKey)?.let { existing ->
            if (existing.tryAcquire()) return BitmapLease(existing.bitmap.asImageBitmap(), existing)
        }
        val entry = ensureManifest(context)["$pLow/$sLow"]
        val candidates = if (isLandscape) {
            listOfNotNull(
                entry?.landscapeAssetFile?.takeIf { it.isNotBlank() },
                "$pLow/${sLow}_landscape.webp",
                entry?.assetFile?.takeIf { it.isNotBlank() },
                "$pLow/$sLow.webp",
            ).distinct()
        } else {
            listOfNotNull(
                entry?.portraitAssetFile?.takeIf { it.isNotBlank() },
                entry?.assetFile?.takeIf { it.isNotBlank() },
                "$pLow/$sLow.webp",
            ).distinct()
        }
        for (rel in candidates) {
            val rawBmp = runCatching {
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.assets.open("skins3d/$rel").use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                var sample = 1
                while ((bounds.outWidth / sample) > bucket || (bounds.outHeight / sample) > bucket) {
                    sample *= 2
                }
                val opts = android.graphics.BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                }
                context.assets.open("skins3d/$rel").use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
            }.getOrNull()
            if (rawBmp != null) {
                val rc = RefCountedBitmap(rawBmp)
                if (rc.tryAcquire()) {
                    bitmapCache.put(cacheKey, rc)
                    return BitmapLease(rawBmp.asImageBitmap(), rc)
                }
                rc.release()
            }
        }
        return null
    }

    fun loadSkinBitmap(context: Context, platformDir: String, style: String): ImageBitmap? =
        acquireSkinLease(context, platformDir, style, isLandscape = false, maxW = 1600, maxH = 1600)?.imageBitmap
}

private fun DrawScope.drawSkin3DWebpFrame(
    bmp: ImageBitmap,
    cw: Int,
    ch: Int,
    screenRect: Rect,
    cutout: Skin3DCutout,
    dimFactor: Float,
) {
    val bw = bmp.width.coerceAtLeast(4)
    val bh = bmp.height.coerceAtLeast(4)
    val cutL = cutout.left.coerceIn(0.01f, 0.45f)
    val cutR = cutout.right.coerceIn(0.55f, 0.99f)
    val cutT = cutout.top.coerceIn(0.01f, 0.45f)
    val cutB = cutout.bottom.coerceIn(0.25f, 0.98f)

    val srcCutL = (bw * cutL).roundToInt().coerceIn(4, bw / 2 - 4)
    val srcCutR = (bw * cutR).roundToInt().coerceIn(bw / 2 + 4, bw - 4)
    val srcCutT = (bh * cutT).roundToInt().coerceIn(4, bh / 2)
    val srcCutB = (bh * cutB).roundToInt().coerceIn(srcCutT + 4, bh - 4)

    val dstL = screenRect.left.roundToInt().coerceIn(0, cw)
    val dstR = screenRect.right.roundToInt().coerceIn(dstL, cw)
    val dstT = screenRect.top.roundToInt().coerceIn(0, ch)
    val dstB = screenRect.bottom.roundToInt().coerceIn(dstT, ch)
    val dstRightW = (cw - dstR).coerceAtLeast(0)
    val dstBotH = (ch - dstB).coerceAtLeast(0)
    val midDstW = (dstR - dstL).coerceAtLeast(0)
    val midSrcW = (srcCutR - srcCutL).coerceAtLeast(1)
    val midDstH = (dstB - dstT).coerceAtLeast(0)
    val midSrcH = (srcCutB - srcCutT).coerceAtLeast(1)

    val dimFilter = if (dimFactor < 0.999f) {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToScale(dimFactor, dimFactor, dimFactor, 1f) })
    } else null

    drawRect(color = Color(0xFF06080E), size = Size(cw.toFloat(), ch.toFloat()))
    if (dstL > 0 && dstT > 0) drawImage(bmp, IntOffset.Zero, IntSize(srcCutL, srcCutT), IntOffset.Zero, IntSize(dstL, dstT), colorFilter = dimFilter)
    if (midDstW > 0 && dstT > 0) drawImage(bmp, IntOffset(srcCutL, 0), IntSize(midSrcW, srcCutT), IntOffset(dstL, 0), IntSize(midDstW, dstT), colorFilter = dimFilter)
    if (dstRightW > 0 && dstT > 0) drawImage(bmp, IntOffset(srcCutR, 0), IntSize((bw - srcCutR).coerceAtLeast(1), srcCutT), IntOffset(dstR, 0), IntSize(dstRightW, dstT), colorFilter = dimFilter)
    if (dstL > 0 && midDstH > 0) drawImage(bmp, IntOffset(0, srcCutT), IntSize(srcCutL, midSrcH), IntOffset(0, dstT), IntSize(dstL, midDstH), colorFilter = dimFilter)
    if (dstRightW > 0 && midDstH > 0) drawImage(bmp, IntOffset(srcCutR, srcCutT), IntSize((bw - srcCutR).coerceAtLeast(1), midSrcH), IntOffset(dstR, dstT), IntSize(dstRightW, midDstH), colorFilter = dimFilter)
    if (dstL > 0 && dstBotH > 0) drawImage(bmp, IntOffset(0, srcCutB), IntSize(srcCutL, (bh - srcCutB).coerceAtLeast(1)), IntOffset(0, dstB), IntSize(dstL, dstBotH), colorFilter = dimFilter)
    if (midDstW > 0 && dstBotH > 0) drawImage(bmp, IntOffset(srcCutL, srcCutB), IntSize(midSrcW, (bh - srcCutB).coerceAtLeast(1)), IntOffset(dstL, dstB), IntSize(midDstW, dstBotH), colorFilter = dimFilter)
    if (dstRightW > 0 && dstBotH > 0) drawImage(bmp, IntOffset(srcCutR, srcCutB), IntSize((bw - srcCutR).coerceAtLeast(1), (bh - srcCutB).coerceAtLeast(1)), IntOffset(dstR, dstB), IntSize(dstRightW, dstBotH), colorFilter = dimFilter)
    if (cw > ch && bw > bh * 1.3f && dstL > 16 && dstRightW > 16) {
        // Landscape 3D studio frames bake placeholder controls inside the rounded wing rails.
        // Mask only the interior with the clean brushed strip from the same wing (keeping outer borders, title plate, and bevel intact).
        val inOuter = (18f / 1600f)
        val inInner = (264f / 1600f)
        val srcStripT = (bh * 0.216f).roundToInt().coerceIn(0, bh - 2)
        val srcStripB = (bh * 0.283f).roundToInt().coerceIn(srcStripT + 2, bh)
        val srcStripH = (srcStripB - srcStripT).coerceAtLeast(1)
        val dstInT = ch * (22f / 900f)
        val dstInB = ch * (878f / 900f)
        val dstInH = dstInB - dstInT
        val dstInHInt = dstInH.roundToInt().coerceAtLeast(1)
        val dstInTInt = dstInT.roundToInt()
        val ry = ch * (36f / 900f)

        val lSrc0 = (bw * inOuter).roundToInt().coerceIn(0, srcCutL - 2)
        val lSrc1 = (bw * inInner).roundToInt().coerceIn(lSrc0 + 2, srcCutL)
        val lDst0 = dstL * (lSrc0.toFloat() / srcCutL.toFloat())
        val lDst1 = dstL * (lSrc1.toFloat() / srcCutL.toFloat())
        val lDstW = lDst1 - lDst0
        val lRx = dstL * ((36f / 1600f) * bw / srcCutL.toFloat())
        if (lDstW > 4f && dstInH > 4f && lSrc1 > lSrc0) {
            val lPath = Path().apply {
                addRoundRect(RoundRect(left = lDst0, top = dstInT, right = lDst1, bottom = dstInB, cornerRadius = CornerRadius(lRx, ry)))
            }
            clipPath(lPath) {
                drawImage(
                    bmp,
                    IntOffset(lSrc0, srcStripT),
                    IntSize(lSrc1 - lSrc0, srcStripH),
                    IntOffset(lDst0.roundToInt(), dstInTInt),
                    IntSize(lDstW.roundToInt().coerceAtLeast(1), dstInHInt),
                    colorFilter = dimFilter,
                )
            }
        }

        val srcRw = (bw - srcCutR).coerceAtLeast(1)
        val rSrc0 = (bw * (1f - inInner)).roundToInt().coerceIn(srcCutR, bw - 2)
        val rSrc1 = (bw * (1f - inOuter)).roundToInt().coerceIn(rSrc0 + 2, bw)
        val rDst0 = dstR + dstRightW * ((rSrc0 - srcCutR).toFloat() / srcRw.toFloat())
        val rDst1 = dstR + dstRightW * ((rSrc1 - srcCutR).toFloat() / srcRw.toFloat())
        val rDstW = rDst1 - rDst0
        val rRx = dstRightW * ((36f / 1600f) * bw / srcRw.toFloat())
        if (rDstW > 4f && dstInH > 4f && rSrc1 > rSrc0) {
            val rPath = Path().apply {
                addRoundRect(RoundRect(left = rDst0, top = dstInT, right = rDst1, bottom = dstInB, cornerRadius = CornerRadius(rRx, ry)))
            }
            clipPath(rPath) {
                drawImage(
                    bmp,
                    IntOffset(rSrc0, srcStripT),
                    IntSize(rSrc1 - rSrc0, srcStripH),
                    IntOffset(rDst0.roundToInt(), dstInTInt),
                    IntSize(rDstW.roundToInt().coerceAtLeast(1), dstInHInt),
                    colorFilter = dimFilter,
                )
            }
        }
    }
}

@Composable
fun ConsoleSkinOverlayView(
    skinId: DreamSkinId,
    screenRect: Rect,
    dimmingPercent: Int = 100,
    modifier: Modifier = Modifier,
    skinKeyOverride: String? = null,
) {
    if (skinId == DreamSkinId.NONE && !Skin3DRepository.is3DStyleKey(skinKeyOverride)) return
    val context = LocalContext.current
    val effectiveKey = skinKeyOverride?.takeIf { it.isNotBlank() && !it.equals("none", ignoreCase = true) } ?: skinId.key
    val platformDir = remember(skinId.system, effectiveKey) {
        Skin3DRepository.resolvePlatformDir(skinId.system, effectiveKey)
    }
    val style3D = remember(effectiveKey) { Skin3DRepository.extractStyle(effectiveKey) }
    val palette = remember(skinId) { resolvePalette(skinId) }
    val dimFactor = (dimmingPercent.coerceIn(30, 100) / 100f)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wInt = constraints.maxWidth
        val hInt = constraints.maxHeight
        if (wInt <= 1 || hInt <= 1) return@BoxWithConstraints
        val isLandscape = wInt >= hInt

        val loadResult by produceState<Triple<Skin3DRepository.BitmapLease?, Skin3DCutout?, Boolean>>(
            initialValue = Triple(null, null, false),
            platformDir,
            style3D,
            isLandscape,
            wInt,
            hInt,
        ) {
            value = withContext(Dispatchers.IO) {
                val lease = Skin3DRepository.acquireSkinLease(context, platformDir, style3D, isLandscape, wInt, hInt)
                val cut = Skin3DRepository.getCutout(context, platformDir, style3D, isLandscape)
                Triple(lease, cut, true)
            }
        }
        val skinLease = loadResult.first
        val webpSkinBitmap = skinLease?.imageBitmap
        val skinCutout = loadResult.second ?: Skin3DCutout(0.0597f, 0.1125f, 0.9403f, 0.41f)
        val loadReady = loadResult.third

        DisposableEffect(skinLease) {
            onDispose { skinLease?.close() }
        }

        var cachedBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
        var renderedW by remember { mutableIntStateOf(0) }
        var renderedH by remember { mutableIntStateOf(0) }

        LaunchedEffect(wInt, hInt, skinId, screenRect, dimmingPercent, loadReady, webpSkinBitmap, skinCutout) {
            if (!loadReady) return@LaunchedEffect
            if (renderedW != 0 && (renderedW != wInt || renderedH != hInt)) {
                kotlinx.coroutines.delay(45L)
            }
            val built = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val imageBitmap = ImageBitmap(wInt, hInt, ImageBitmapConfig.Argb8888)
                val offscreenCanvas = ComposeCanvas(imageBitmap)
                val drawScope = CanvasDrawScope()
                drawScope.draw(
                    density = density,
                    layoutDirection = layoutDirection,
                    canvas = offscreenCanvas,
                    size = Size(wInt.toFloat(), hInt.toFloat()),
                ) {
                    val w = size.width
                    val h = size.height
                    val holePath = Path().apply {
                        addRoundRect(RoundRect(rect = screenRect, cornerRadius = CornerRadius(6f, 6f)))
                    }
                    val photoBmp = webpSkinBitmap
                    clipPath(holePath, clipOp = ClipOp.Difference) {
                        if (photoBmp != null) {
                            drawSkin3DWebpFrame(photoBmp, wInt, hInt, screenRect, skinCutout, dimFactor)
                        } else {
                            drawConsoleHardwareChassis(w, h, screenRect, palette, dimFactor)
                        }
                    }
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.85f),
                        topLeft = Offset(screenRect.left - 2.5f, screenRect.top - 2.5f),
                        size = Size(screenRect.width + 5f, screenRect.height + 5f),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(width = 3.5f),
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.14f * dimFactor),
                        topLeft = Offset(screenRect.left - 4f, screenRect.top - 4f),
                        size = Size(screenRect.width + 8f, screenRect.height + 8f),
                        cornerRadius = CornerRadius(10f, 10f),
                        style = Stroke(width = 1.2f),
                    )
                }
                imageBitmap.prepareToDraw()
                imageBitmap
            }
            cachedBitmap = built
            renderedW = wInt
            renderedH = hInt
        }

        val activeBmp = cachedBitmap
        if (activeBmp != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dw = size.width.roundToInt().coerceAtLeast(1)
                val dh = size.height.roundToInt().coerceAtLeast(1)
                if (activeBmp.width == dw && activeBmp.height == dh) {
                    drawImage(activeBmp)
                } else {
                    drawImage(activeBmp, dstSize = IntSize(dw, dh))
                }
            }
        }
    }
}

private fun DrawScope.drawConsoleHardwareChassis(
    w: Float,
    h: Float,
    screenRect: Rect,
    p: SkinColors,
    dim: Float,
) {
    drawRect(
        brush = Brush.verticalGradient(listOf(p.bodyTop.scaleRgb(dim), p.bodyBottom.scaleRgb(dim))),
        size = Size(w, h),
    )
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = (if (p.metallic) 0.28f else 0.14f) * dim),
                Color.Transparent,
                Color.Black.copy(alpha = 0.26f),
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
        size = Size(w, h),
    )
    if (p.metallic) {
        for (i in 0 until 24) {
            val y = (h / 24f) * i
            drawLine(
                color = Color.White.copy(alpha = (if (i % 3 == 0) 0.055f else 0.025f) * dim),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.4f,
            )
        }
    }
    if (p.translucent) {
        val traceCol = Color(0xFFD4AF37).copy(alpha = 0.16f * dim)
        drawRoundRect(
            color = Color(0xFF0A241A).copy(alpha = 0.20f * dim),
            topLeft = Offset(w * 0.07f, h * 0.06f),
            size = Size(w * 0.86f, h * 0.88f),
            cornerRadius = CornerRadius(16f, 16f),
        )
        for (i in 1..6) {
            val y = h * (0.12f * i)
            drawLine(traceCol, Offset(w * 0.10f, y), Offset(w * 0.90f, y), 1.4f)
        }
    }

    // Outer 3D molded bevel
    val edgeInset = (minOf(w, h) * 0.018f).coerceIn(4f, 12f)
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f * dim), Color.Black.copy(alpha = 0.38f))),
        topLeft = Offset(edgeInset, edgeInset),
        size = Size(w - edgeInset * 2f, h - edgeInset * 2f),
        cornerRadius = CornerRadius(24f, 24f),
        style = Stroke(width = 2.4f),
    )

    // Form-specific 3D hardware sculpting
    when (p.form) {
        HardwareShellForm.DREAMCAST_CONSOLE -> {
            drawCircle(
                color = p.accent.copy(alpha = 0.25f * dim),
                radius = minOf(w, h) * 0.08f,
                center = Offset(w * 0.14f, h * 0.08f),
            )
            drawLine(p.accent.copy(alpha = 0.70f * dim), Offset(w * 0.04f, h * 0.025f), Offset(w * 0.96f, h * 0.025f), 2.5f)
        }
        HardwareShellForm.VMU_HANDHELD -> {
            drawRect(
                color = p.secondaryTrim.copy(alpha = 0.28f * dim),
                topLeft = Offset(0f, 0f),
                size = Size(w, (h * 0.06f).coerceIn(14f, 36f)),
            )
        }
        HardwareShellForm.ARCADE_CAB -> {
            drawLine(p.accent.copy(alpha = 0.55f * dim), Offset(w * 0.04f, 0f), Offset(w * 0.04f, h), 3.0f)
            drawLine(p.accent.copy(alpha = 0.55f * dim), Offset(w * 0.96f, 0f), Offset(w * 0.96f, h), 3.0f)
        }
        HardwareShellForm.AURORA -> {
            drawLine(p.accent.copy(alpha = 0.85f * dim), Offset(w * 0.06f, h * 0.02f), Offset(w * 0.94f, h * 0.02f), 2.5f)
            drawLine(p.secondaryTrim.copy(alpha = 0.72f * dim), Offset(w * 0.06f, h * 0.98f), Offset(w * 0.94f, h * 0.98f), 2.5f)
        }
    }

    // Recessed CRT / Monitor Bezel Frame
    val padX = (screenRect.width * 0.095f).coerceIn(14f, 44f)
    val padTop = (screenRect.height * 0.11f).coerceIn(14f, 36f)
    val padBot = (screenRect.height * 0.16f).coerceIn(18f, 50f)
    val bezelRect = Rect(
        left = (screenRect.left - padX).coerceAtLeast(6f),
        top = (screenRect.top - padTop).coerceAtLeast(6f),
        right = (screenRect.right + padX).coerceAtMost(w - 6f),
        bottom = (screenRect.bottom + padBot).coerceAtMost(h - 6f),
    )

    drawRoundRect(
        color = Color.Black.copy(alpha = 0.48f),
        topLeft = Offset(bezelRect.left - 2f, bezelRect.top - 1f),
        size = Size(bezelRect.width + 4f, bezelRect.height + 5f),
        cornerRadius = CornerRadius(18f, 18f),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(p.bezelInner.scaleRgb(dim * 1.15f), p.bezelInner.scaleRgb(dim * 0.85f)),
            startY = bezelRect.top,
            endY = bezelRect.bottom,
        ),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(16f, 16f),
    )
    drawRoundRect(
        color = (if (p.form == HardwareShellForm.AURORA) p.accent else p.bezelOuter).copy(alpha = 0.72f * dim),
        topLeft = Offset(bezelRect.left, bezelRect.top),
        size = Size(bezelRect.width, bezelRect.height),
        cornerRadius = CornerRadius(16f, 16f),
        style = Stroke(width = if (p.form == HardwareShellForm.AURORA) 2.8f else 2.0f),
    )

    // Power LED
    val ledCenter = Offset(bezelRect.left + padX * 0.45f, screenRect.top + screenRect.height * 0.34f)
    drawCircle(p.powerLed.copy(alpha = 0.34f), 9.5f, ledCenter)
    drawCircle(p.powerLed, 4.2f, ledCenter)
    drawCircle(Color.White.copy(alpha = 0.65f), 1.4f, Offset(ledCenter.x - 1f, ledCenter.y - 1f))

    // Bottom bezel title
    drawIntoCanvas { canvas ->
        val fontSize = (padBot * 0.40f).coerceIn(9f, 20f)
        val baseY = screenRect.bottom + padBot * 0.68f
        val paint = Paint().apply {
            isAntiAlias = true
            color = p.brandText.copy(alpha = 0.90f * dim).toArgb()
            textAlign = Paint.Align.CENTER
            textSize = fontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            letterSpacing = 0.08f
        }
        canvas.nativeCanvas.drawText(p.title, bezelRect.center.x, baseY, paint)
    }
}

private fun Color.scaleRgb(factor: Float): Color {
    val f = factor.coerceIn(0f, 1.5f)
    return Color(
        red = (red * f).coerceIn(0f, 1f),
        green = (green * f).coerceIn(0f, 1f),
        blue = (blue * f).coerceIn(0f, 1f),
        alpha = alpha,
    )
}
