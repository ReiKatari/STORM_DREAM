package com.stormdream.emulator.ui.emulator.skin

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Slider
import androidx.compose.material.SliderDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormdream.emulator.R
import com.stormdream.emulator.data.DreamPrefs
import com.stormdream.emulator.model.ConsoleSystem
import com.stormdream.emulator.ui.common.StormDropdownOption
import com.stormdream.emulator.ui.common.StormDsDialogScaffold
import com.stormdream.emulator.ui.common.StormIconDropdown
import com.stormdream.emulator.ui.sgw.SgwPlatformIcons
import com.stormdream.emulator.ui.theme.Manrope
import com.stormdream.emulator.ui.theme.SpaceGrotesk
import com.stormdream.emulator.ui.theme.WatermelonMono
import com.stormdream.emulator.ui.theme.watermelon
import kotlin.math.roundToInt
import com.stormdream.emulator.ui.common.WatermelonSwitch

/**
 * Full-screen uniform-height zero-truncation 4K Bezel Picker for all 7 STORM DREAM platforms.
 */
@Composable
fun BezelPickerDialog(
    initialSystem: ConsoleSystem,
    onDismiss: () -> Unit,
    onImportCustomPng: (ConsoleSystem) -> Unit,
) {
    val colors = watermelon
    var activeTab by remember(initialSystem) { mutableStateOf(initialSystem) }
    val profile = DreamPrefs.overlayStateFor(activeTab).value
    val activeStyle = SystemBezelStyle.fromKey(profile.bezelStyle)
    val onAccent = if (colors.green.luminance() > 0.45f) Color(0xFF05060A) else Color.White

    StormDsDialogScaffold(
        onDismiss = onDismiss,
        title = stringResource(R.string.bezel_picker_title),
        subtitle = stringResource(R.string.bezel_auto_adapt_hint),
        icon = Icons.Filled.Wallpaper,
        fullScreen = true,
        showBottomBackButton = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Platform Dropdown Selector with left platform icon
            StormIconDropdown(
                options = ConsoleSystem.entries.map { sys ->
                    StormDropdownOption(
                        value = sys,
                        label = sys.fullName,
                        iconRes = SgwPlatformIcons.iconResForSystem(sys),
                    )
                },
                selectedValue = activeTab,
                onSelect = { activeTab = it },
                modifier = Modifier.fillMaxWidth(),
            )
        val autoSkinBezel = DreamPrefs.autoSkinBezelOrientationState.value
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 0.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface2)
                .border(1.dp, if (autoSkinBezel) colors.green.copy(alpha = 0.6f) else colors.line, RoundedCornerShape(12.dp))
                .clickable { DreamPrefs.setAutoSkinBezelOrientation(!autoSkinBezel) }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = stringResource(R.string.auto_skin_bezel_title),
                    color = colors.text,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.auto_skin_bezel_sub),
                    color = colors.text2,
                    fontSize = 10.5.sp,
                )
            }
            WatermelonSwitch(
                checked = autoSkinBezel,
                onCheckedChange = { c -> DreamPrefs.setAutoSkinBezelOrientation(c) },
            )
        }

            // Custom PNG/WebP Bezel Import
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.greenDim)
                    .border(1.dp, colors.green.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .clickable { onImportCustomPng(activeTab) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = colors.green, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bezel_import_png),
                        color = colors.text,
                        fontFamily = SpaceGrotesk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        softWrap = true,
                    )
                    Text(
                        text = stringResource(R.string.bezel_import_png_sub),
                        color = colors.text2,
                        fontSize = 10.5.sp,
                        maxLines = 2,
                        softWrap = true,
                    )
                }
            }

            // Dimming slider
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface2)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.bezel_dimming_title), color = colors.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("${profile.bezelDimmingPercent}%", color = colors.green, fontFamily = WatermelonMono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = profile.bezelDimmingPercent.toFloat(),
                    onValueChange = { v ->
                        DreamPrefs.updateOverlayProfile(activeTab) {
                            it.copy(bezelDimmingPercent = v.roundToInt().coerceIn(30, 100))
                        }
                    },
                    valueRange = 30f..100f,
                    colors = SliderDefaults.colors(thumbColor = colors.green, activeTrackColor = colors.green),
                    modifier = Modifier.height(32.dp),
                )
            }

            // 2-column uniform-height zero-truncation grid
            val rows = remember(profile.customBezelPath) {
                val base = SystemBezelStyle.entries.filter { it != SystemBezelStyle.CUSTOM || profile.customBezelPath.isNotBlank() }
                base.chunked(2)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { style ->
                            val selected = style == activeStyle
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) colors.greenDim else colors.surface2)
                                    .border(
                                        width = if (selected) 1.6.dp else 1.dp,
                                        color = if (selected) colors.green else colors.line,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable {
                                        if (style != SystemBezelStyle.NONE) {
                                            DreamPrefs.setConsoleSkinEnabled(false)
                                        }
                                        DreamPrefs.updateOverlayProfile(activeTab) {
                                            it.copy(bezelStyle = style.key)
                                        }
                                    }
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    BezelMiniPreview(
                                        system = activeTab,
                                        style = style,
                                        customPath = profile.customBezelPath,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(8.dp)),
                                    )
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(colors.green),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null, tint = onAccent, modifier = Modifier.size(13.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = stringResource(style.labelRes),
                                    color = if (selected) colors.green else colors.text,
                                    fontFamily = Manrope,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp,
                                    maxLines = 2,
                                    softWrap = true,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    text = stringResource(style.descRes),
                                    color = colors.text2,
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.5.sp,
                                    maxLines = 2,
                                    softWrap = true,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
