package com.stormdream.emulator.ui.emulator.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormdream.emulator.R
import com.stormdream.emulator.data.DreamPrefs
import com.stormdream.emulator.model.ConsoleSystem
import com.stormdream.emulator.ui.common.StormDsDialogScaffold
import com.stormdream.emulator.ui.common.StormDsPreferenceCard
import com.stormdream.emulator.ui.common.StormDsSwitchPreferenceCard
import com.stormdream.emulator.ui.settings.InterlockInlineHint
import com.stormdream.emulator.ui.theme.WatermelonMono
import com.stormdream.emulator.ui.theme.watermelon

@Composable
fun UnifiedSkinBezelDialog(
    initialSystem: ConsoleSystem,
    onImportCustomBezel: (ConsoleSystem) -> Unit,
    onConfigChanged: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val colors = watermelon
    val context = LocalContext.current
    var selectedSys by remember(initialSystem) { mutableStateOf(initialSystem) }
    var showSkinPicker by remember { mutableStateOf(false) }
    var showBezelPicker by remember { mutableStateOf(false) }

    val cfg = DreamPrefs.coreConfigState.value
    val ov = DreamPrefs.getOverlayProfile(selectedSys)
    val autoSkinBezel = DreamPrefs.autoSkinBezelOrientationState.value
    val bezelStyle = SystemBezelStyle.fromKey(ov.bezelStyle)
    val bezelIsActive = bezelStyle != SystemBezelStyle.NONE
    val skinLocked = (!autoSkinBezel && bezelIsActive) || cfg.aspectMode == 2 || cfg.depth3dMode != 0
    val bezelLocked = (!autoSkinBezel && cfg.consoleSkinEnabled) || cfg.aspectMode == 2

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.skin_bezel_unified_title),
        icon = Icons.Filled.Devices,
        maxWidth = 760.dp,
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (ConsoleSystem.entries.size > 1) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ConsoleSystem.entries.chunked(3).forEach { rowSystems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rowSystems.forEach { sys ->
                                val active = sys == selectedSys
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) colors.green else colors.surface2)
                                        .border(1.dp, if (active) colors.green else colors.line, RoundedCornerShape(10.dp))
                                        .clickable { selectedSys = sys }
                                        .padding(horizontal = 8.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = sys.label,
                                        color = if (active) Color(0xFF05060A) else colors.text,
                                        fontFamily = WatermelonMono,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            repeat(3 - rowSystems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.auto_skin_bezel_title),
                summary = stringResource(R.string.auto_skin_bezel_sub) + "\n" + stringResource(R.string.skin_bezel_auto_cascade_hint),
                checked = autoSkinBezel,
                horizontalPadding = 0.dp,
                onCheckedChange = { enabled ->
                    DreamPrefs.setAutoSkinBezelOrientation(enabled)
                    onConfigChanged()
                },
            )

            if (!autoSkinBezel && bezelIsActive) {
                InterlockInlineHint(
                    message = stringResource(R.string.video_interlock_locked_by_bezel),
                    actionLabel = stringResource(R.string.video_interlock_disable_bezel),
                    isWarning = true,
                    onAction = {
                        DreamPrefs.updateOverlayProfile(selectedSys) { it.copy(bezelStyle = "none") }
                        onConfigChanged()
                    },
                )
            } else if (!autoSkinBezel && cfg.consoleSkinEnabled) {
                InterlockInlineHint(
                    message = stringResource(R.string.video_interlock_locked_by_skin),
                    actionLabel = stringResource(R.string.video_interlock_disable_skin),
                    isWarning = false,
                    onAction = {
                        DreamPrefs.setConsoleSkinEnabled(false)
                        onConfigChanged()
                    },
                )
            }

            StormDsSwitchPreferenceCard(
                title = stringResource(R.string.ctrl_skin_enabled),
                summary = if (skinLocked) stringResource(R.string.video_interlock_locked_by_bezel) else stringResource(R.string.ctrl_skin_enabled_sub),
                checked = cfg.consoleSkinEnabled && (autoSkinBezel || !bezelIsActive),
                enabled = !skinLocked,
                horizontalPadding = 0.dp,
                onCheckedChange = { c ->
                    DreamPrefs.setConsoleSkinEnabled(c)
                    if (c && !autoSkinBezel) {
                        DreamPrefs.updateOverlayProfile(selectedSys) { it.copy(bezelStyle = "none") }
                    }
                    onConfigChanged()
                },
            )

            StormDsPreferenceCard(
                title = stringResource(R.string.ctrl_skin_fmt, selectedSys.label),
                summary = when {
                    skinLocked -> stringResource(R.string.video_interlock_locked_by_bezel)
                    !cfg.consoleSkinEnabled -> stringResource(R.string.disabled)
                    else -> "${Skin3DRepository.displayLabel(context, selectedSys, DreamPrefs.getSkinKey(selectedSys))} (${DreamPrefs.getSkinDimming(selectedSys)}%)"
                },
                enabled = !skinLocked,
                horizontalPadding = 0.dp,
                onClick = { showSkinPicker = true },
            )

            StormDsPreferenceCard(
                title = stringResource(R.string.ctrl_bezel_fmt, selectedSys.label),
                summary = if (bezelLocked) stringResource(R.string.video_interlock_locked_by_skin) else stringResource(bezelStyle.labelRes),
                enabled = !bezelLocked,
                horizontalPadding = 0.dp,
                onClick = { showBezelPicker = true },
            )

            Spacer(Modifier.height(4.dp))
        }
    }

    if (showSkinPicker) {
        ConsoleSkinPickerDialog(
            initialSystem = selectedSys,
            onDismiss = {
                showSkinPicker = false
                onConfigChanged()
            },
        )
    }

    if (showBezelPicker) {
        BezelPickerDialog(
            initialSystem = selectedSys,
            onDismiss = {
                showBezelPicker = false
                onConfigChanged()
            },
            onImportCustomPng = onImportCustomBezel,
        )
    }
}
