package com.stormdream.emulator.ui.emulator.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormdream.emulator.R
import com.stormdream.emulator.ui.theme.SpaceGrotesk
import com.stormdream.emulator.ui.theme.WatermelonMono
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

val STORM_REWIND_SPEED_PRESETS: List<Float> = listOf(0.5f, 1.0f, 2.0f, 3.0f, 4.0f)

fun formatRewindSpeedLabel(speed: Float): String = when {
    speed < 0.75f -> "0.5x"
    else -> "${speed.roundToInt().coerceIn(1, 4)}x"
}

fun findClosestRewindPresetIndex(speed: Float): Int {
    var bestIdx = 1
    var bestDiff = Float.MAX_VALUE
    STORM_REWIND_SPEED_PRESETS.forEachIndexed { idx, preset ->
        val d = abs(preset - speed)
        if (d < bestDiff) {
            bestDiff = d
            bestIdx = idx
        }
    }
    return bestIdx
}

fun resolveRewindRadialSectorIndex(
    pointerInRoot: Offset,
    wheelCenterInRoot: Offset,
    wheelRadiusPx: Float,
): Int? {
    val dx = pointerInRoot.x - wheelCenterInRoot.x
    val dy = pointerInRoot.y - wheelCenterInRoot.y
    val dist = hypot(dx, dy)
    if (dist < wheelRadiusPx * STORM_FF_HUB_RATIO || dist > wheelRadiusPx * 1.45f) return null
    val deg = ((atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat() + 360f) % 360f
    val sectorSpan = 360f / STORM_REWIND_SPEED_PRESETS.size.toFloat()
    val startOffset = 270f - sectorSpan * 0.5f
    val shifted = (deg - startOffset + 360f) % 360f
    return ((shifted / sectorSpan).toInt()).coerceIn(0, STORM_REWIND_SPEED_PRESETS.lastIndex)
}

@Stable
class StormRewindRadialState {
    var visible by mutableStateOf(false)
        private set
    var anchorCenter by mutableStateOf(Offset.Zero)
        private set
    var clampedCenter by mutableStateOf(Offset.Zero)
    var hoveredSector by mutableStateOf<Int?>(null)
        private set
    var dragModeActive by mutableStateOf(false)
        private set

    fun openFromDoubleTap(anchor: Offset) = openFromLongPress(anchor)

    fun openFromLongPress(anchor: Offset) {
        anchorCenter = anchor
        clampedCenter = anchor
        hoveredSector = null
        dragModeActive = true
        visible = true
    }

    fun updateDragPointer(pointerInRoot: Offset, wheelRadiusPx: Float, onTickHaptic: () -> Unit) {
        if (!visible) return
        val next = resolveRewindRadialSectorIndex(pointerInRoot, clampedCenter, wheelRadiusPx)
        if (next != hoveredSector) {
            hoveredSector = next
            if (next != null) onTickHaptic()
        }
    }

    fun finishDragRelease(onSelectSpeed: (Float) -> Unit) {
        if (!visible) return
        val chosen = hoveredSector
        if (chosen != null && chosen in STORM_REWIND_SPEED_PRESETS.indices) {
            onSelectSpeed(STORM_REWIND_SPEED_PRESETS[chosen])
            dismiss()
        } else {
            dragModeActive = false
        }
    }

    fun dismiss() {
        visible = false
        hoveredSector = null
        dragModeActive = false
    }
}

@Composable
fun StormRewindRadialMenu(
    state: StormRewindRadialState,
    currentSpeed: Float,
    accentColor: Color,
    viewportW: Float,
    viewportH: Float,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeRightPx: Float,
    safeBottomPx: Float,
    onSelectSpeed: (Float) -> Unit,
) {
    if (!state.visible) return
    val density = LocalDensity.current
    val wheelRadiusPx = with(density) { STORM_FF_WHEEL_RADIUS_DP.toPx() }
    val marginPx = with(density) { 16.dp.toPx() }
    val wheelCenter = computeClampedRadialCenter(
        anchor = state.anchorCenter,
        viewportW = viewportW,
        viewportH = viewportH,
        wheelRadiusPx = wheelRadiusPx,
        safeLeftPx = safeLeftPx,
        safeTopPx = safeTopPx,
        safeRightPx = safeRightPx,
        safeBottomPx = safeBottomPx,
        marginPx = marginPx,
    )
    state.clampedCenter = wheelCenter

    val menuTitle = stringResource(R.string.rewind_speed_menu_title)
    val activePresetIdx = findClosestRewindPresetIndex(currentSpeed)

    val scaleAnim = remember { Animatable(0.55f) }
    val alphaAnim = remember { Animatable(0f) }
    LaunchedEffect(state.visible) {
        scaleAnim.snapTo(0.55f)
        alphaAnim.snapTo(0f)
        launch {
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
            )
        }
        launch {
            alphaAnim.animateTo(1f, animationSpec = tween(160))
        }
    }

    val wheelDiameterDp = with(density) { (wheelRadiusPx * 2.16f).toDp() }
    val wheelHalfPx = wheelRadiusPx * 1.08f
    val sectorSpan = 360f / STORM_REWIND_SPEED_PRESETS.size.toFloat()
    val startOffset = 270f - sectorSpan * 0.5f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(wheelCenter, wheelRadiusPx) {
                detectTapGestures { tapOffset ->
                    val hit = resolveRewindRadialSectorIndex(tapOffset, wheelCenter, wheelRadiusPx)
                    if (hit != null) {
                        onSelectSpeed(STORM_REWIND_SPEED_PRESETS[hit])
                    }
                    state.dismiss()
                }
            },
    ) {
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (wheelCenter.x - wheelHalfPx).roundToInt(),
                        (wheelCenter.y - wheelHalfPx).roundToInt(),
                    )
                }
                .size(wheelDiameterDp)
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    alpha = alphaAnim.value
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width * 0.5f, size.height * 0.5f)
                val ringOuterR = wheelRadiusPx
                val ringInnerR = wheelRadiusPx * STORM_FF_HUB_RATIO
                val ringMidR = (ringOuterR + ringInnerR) * 0.5f
                val strokeW = ringOuterR - ringInnerR

                drawCircle(
                    color = Color(0xEC080E18),
                    radius = ringOuterR + 4f,
                    center = c,
                )

                val arcRectTopLeft = Offset(c.x - ringMidR, c.y - ringMidR)
                val arcSize = Size(ringMidR * 2f, ringMidR * 2f)

                STORM_REWIND_SPEED_PRESETS.forEachIndexed { idx, _ ->
                    val startAngle = startOffset + idx * sectorSpan
                    val isHovered = state.hoveredSector == idx
                    val isSelected = idx == activePresetIdx
                    val fillColor = when {
                        isHovered -> accentColor.copy(alpha = 0.62f)
                        isSelected -> accentColor.copy(alpha = 0.34f)
                        else -> Color(0xAA162234)
                    }
                    drawArc(
                        color = fillColor,
                        startAngle = startAngle + 1.5f,
                        sweepAngle = sectorSpan - 3.0f,
                        useCenter = false,
                        topLeft = arcRectTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW - 4f, cap = StrokeCap.Butt),
                    )
                }

                drawCircle(
                    color = accentColor.copy(alpha = 0.65f),
                    radius = ringOuterR,
                    center = c,
                    style = Stroke(width = 2.4f),
                )
                drawCircle(
                    color = Color(0xFF0A111D),
                    radius = ringInnerR,
                    center = c,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.30f), Color.Transparent),
                        center = c,
                        radius = ringInnerR,
                    ),
                    radius = ringInnerR,
                    center = c,
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.80f),
                    radius = ringInnerR,
                    center = c,
                    style = Stroke(width = 2.0f),
                )
            }

            val labelOrbitR = wheelRadiusPx * ((STORM_FF_HUB_RATIO + 1f) * 0.5f)
            STORM_REWIND_SPEED_PRESETS.forEachIndexed { idx, preset ->
                val midAngleDeg = startOffset + (idx + 0.5f) * sectorSpan
                val rad = midAngleDeg * PI / 180.0
                val lx = (cos(rad) * labelOrbitR).toFloat()
                val ly = (sin(rad) * labelOrbitR).toFloat()
                val isHovered = state.hoveredSector == idx
                val isSelected = idx == activePresetIdx
                val labelColor = when {
                    isHovered -> Color.White
                    isSelected -> accentColor
                    else -> Color(0xFFE2E8F0)
                }
                Text(
                    text = formatRewindSpeedLabel(preset),
                    color = labelColor,
                    fontFamily = WatermelonMono,
                    fontSize = if (isHovered) 13.sp else 11.5.sp,
                    fontWeight = if (isHovered || isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                    modifier = Modifier.offset { IntOffset(lx.roundToInt(), ly.roundToInt()) },
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatRewindSpeedLabel(currentSpeed),
                    color = accentColor,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = menuTitle,
                    color = Color(0xFF94A3B8),
                    fontFamily = WatermelonMono,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
