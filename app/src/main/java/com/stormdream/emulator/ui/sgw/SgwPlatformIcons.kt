package com.stormdream.emulator.ui.sgw

import androidx.annotation.DrawableRes
import com.stormdream.emulator.R
import com.stormdream.emulator.model.ConsoleSystem
import com.stormdream.emulator.model.RomFilter
import com.stormdream.emulator.sgw.SgwPlatform

internal object SgwPlatformIcons {
    fun iconNameForPlatform(platform: SgwPlatform?): String = when (platform) {
        null -> "ic_plat_all"
        SgwPlatform.DREAMCAST -> "ic_plat_dreamcast"
        SgwPlatform.VMU -> "ic_plat_vmu"
        SgwPlatform.NAOMI -> "ic_plat_naomi"
        SgwPlatform.NAOMI2 -> "ic_plat_naomi2"
        SgwPlatform.ATOMISWAVE -> "ic_plat_atomiswave"
        SgwPlatform.HIKARU -> "ic_plat_hikaru"
        SgwPlatform.SYSTEM_SP -> "ic_plat_system_sp"
    }

    @DrawableRes
    fun iconResForPlatform(platform: SgwPlatform?): Int = when (platform) {
        null -> R.drawable.ic_plat_all
        SgwPlatform.DREAMCAST -> R.drawable.ic_plat_dreamcast
        SgwPlatform.VMU -> R.drawable.ic_plat_vmu
        SgwPlatform.NAOMI -> R.drawable.ic_plat_naomi
        SgwPlatform.NAOMI2 -> R.drawable.ic_plat_naomi2
        SgwPlatform.ATOMISWAVE -> R.drawable.ic_plat_atomiswave
        SgwPlatform.HIKARU -> R.drawable.ic_plat_hikaru
        SgwPlatform.SYSTEM_SP -> R.drawable.ic_plat_system_sp
    }

    @DrawableRes
    fun iconResForSystem(system: ConsoleSystem?): Int = when (system) {
        null -> R.drawable.ic_plat_all
        ConsoleSystem.DREAMCAST -> R.drawable.ic_plat_dreamcast
        ConsoleSystem.VMU -> R.drawable.ic_plat_vmu
        ConsoleSystem.NAOMI -> R.drawable.ic_plat_naomi
        ConsoleSystem.NAOMI2 -> R.drawable.ic_plat_naomi2
        ConsoleSystem.ATOMISWAVE -> R.drawable.ic_plat_atomiswave
        ConsoleSystem.HIKARU -> R.drawable.ic_plat_hikaru
        ConsoleSystem.SYSTEM_SP -> R.drawable.ic_plat_system_sp
    }

    @DrawableRes
    fun iconResForRomFilter(filter: RomFilter?): Int = when (filter) {
        null -> R.drawable.ic_plat_all
        RomFilter.DREAMCAST -> R.drawable.ic_plat_dreamcast
        RomFilter.VMU -> R.drawable.ic_plat_vmu
        RomFilter.NAOMI -> R.drawable.ic_plat_naomi
        RomFilter.NAOMI2 -> R.drawable.ic_plat_naomi2
        RomFilter.ATOMISWAVE -> R.drawable.ic_plat_atomiswave
        RomFilter.HIKARU -> R.drawable.ic_plat_hikaru
        RomFilter.SYSTEM_SP -> R.drawable.ic_plat_system_sp
        RomFilter.ALL -> R.drawable.ic_cat_all_games
        RomFilter.FAVORITES -> R.drawable.ic_cat_favorites
        RomFilter.RECENTLY_PLAYED -> R.drawable.ic_cat_recent
        RomFilter.UNPLAYED -> R.drawable.ic_cat_unplayed
        RomFilter.HAS_SAVES -> R.drawable.ic_cat_saves
        RomFilter.RUS_TRANSLATIONS -> R.drawable.ic_cat_translations
        RomFilter.RETRO_ACHIEVEMENTS -> R.drawable.ic_cat_achievements
    }

    @DrawableRes
    fun iconResForTab(tab: SgwStoreTab): Int? = when (tab) {
        SgwStoreTab.ALL -> R.drawable.ic_plat_all
        SgwStoreTab.DREAMCAST -> R.drawable.ic_plat_dreamcast
        SgwStoreTab.VMU -> R.drawable.ic_plat_vmu
        SgwStoreTab.NAOMI -> R.drawable.ic_plat_naomi
        SgwStoreTab.NAOMI2 -> R.drawable.ic_plat_naomi2
        SgwStoreTab.ATOMISWAVE -> R.drawable.ic_plat_atomiswave
        SgwStoreTab.HIKARU -> R.drawable.ic_plat_hikaru
        SgwStoreTab.SYSTEM_SP -> R.drawable.ic_plat_system_sp
        SgwStoreTab.TRANSLATIONS -> R.drawable.ic_cat_translations
        SgwStoreTab.UPDATES -> null
    }

    @DrawableRes
    fun iconResForRegion(regionCode: String?): Int = when (regionCode?.trim()?.uppercase()) {
        null, "", "ALL" -> R.drawable.ic_reg_all
        "US", "USA" -> R.drawable.ic_reg_usa
        "EU", "EUR", "EUROPE" -> R.drawable.ic_reg_eur
        "JP", "JPN", "JAPAN" -> R.drawable.ic_reg_jpn
        "WW", "WORLD", "WLD" -> R.drawable.ic_reg_ww
        "BR", "BRA", "BRAZIL" -> R.drawable.ic_reg_bra
        "KR", "KOR", "KOREA" -> R.drawable.ic_reg_kor
        else -> R.drawable.ic_reg_ww
    }

    @DrawableRes
    fun iconResForSourceFilter(sourceKeyOrTeam: String?): Int {
        val norm = sourceKeyOrTeam?.trim()?.uppercase()
        return when {
            norm.isNullOrEmpty() || norm == "ALL" -> R.drawable.ic_src_all
            norm == "STORM_TEAM" || norm == "STORM TEAM" -> R.drawable.ic_src_storm_team
            norm == "TRANSLATIONS" -> R.drawable.ic_cat_translations
            norm == "INSTALLED" -> R.drawable.ic_src_installed
            else -> R.drawable.ic_src_other_team
        }
    }
}
