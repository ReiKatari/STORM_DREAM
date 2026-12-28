package com.stormdream.emulator.ui.emulator

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormdream.emulator.R
import com.stormdream.emulator.ui.theme.WatermelonMono
import kotlin.math.roundToInt

/**
 * Live 48x32 Sega VMU LCD picture-in-picture overlay rendered with crisp nearest-neighbor scaling.
 * Supports drag-to-move with persisted coordinates and one-tap hide/show toggle.
 */
@Composable
fun VmuLcdPipOverlay(
    vmuBitmapState: androidx.compose.runtime.State<ImageBitmap?>,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    visible: Boolean = true,
    onToggleVisible: ((Boolean) -> Unit)? = null,
    containerW: Float = 0f,
    containerH: Float = 0f,
    savedXFraction: Float = -1f,
    savedYFraction: Float = -1f,
    defaultXFraction: Float = 0.5f,
    defaultYFraction: Float = 0.5f,
    minTopPx: Float = 0f,
    maxBottomPx: Float = Float.MAX_VALUE,
    minLeftPx: Float = 0f,
    maxRightPx: Float = Float.MAX_VALUE,
    onPositionCommitted: ((Float, Float) -> Unit)? = null,
) {
    if (!visible) {
        if (onToggleVisible != null) {
            Box(
                modifier = modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xCC0A111B))
                    .border(1.1.dp, Color(0x8810B981), RoundedCornerShape(10.dp))
                    .clickable { onToggleVisible(true) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = stringResource(R.string.dream_show_vmu_pip),
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "VMU",
                        color = Color(0xFF34D399),
                        fontFamily = WatermelonMono,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        return
    }
    val vmuBitmap = vmuBitmapState.value
    if (vmuBitmap == null) return

    val draggable = containerW > 1f && containerH > 1f
    var selfW by remember { mutableFloatStateOf(0f) }
    var selfH by remember { mutableFloatStateOf(0f) }
    val initX = if (savedXFraction in 0f..1f) savedXFraction else defaultXFraction
    val initY = if (savedYFraction in 0f..1f) savedYFraction else defaultYFraction
    var fracX by remember(savedXFraction, defaultXFraction, containerW > containerH) { mutableFloatStateOf(initX) }
    var fracY by remember(savedYFraction, defaultYFraction, containerW > containerH) { mutableFloatStateOf(initY) }
    val curCommit by rememberUpdatedState(onPositionCommitted)

    val posMod = if (draggable) {
        Modifier
            .onSizeChanged {
                selfW = it.width.toFloat()
                selfH = it.height.toFloat()
            }
            .offset {
                val maxL = (minOf(containerW, maxRightPx) - selfW).coerceAtLeast(minLeftPx)
                val maxT = (minOf(containerH, maxBottomPx) - selfH).coerceAtLeast(minTopPx)
                val px = (fracX * containerW - selfW * 0.5f).coerceIn(minLeftPx, maxL)
                val py = (fracY * containerH - selfH * 0.5f).coerceIn(minTopPx, maxT)
                IntOffset(px.roundToInt(), py.roundToInt())
            }
            .pointerInput(containerW, containerH) {
                detectDragGestures(
                    onDragEnd = {
                        curCommit?.invoke(fracX.coerceIn(0f, 1f), fracY.coerceIn(0f, 1f))
                    },
                    onDragCancel = {
                        curCommit?.invoke(fracX.coerceIn(0f, 1f), fracY.coerceIn(0f, 1f))
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val wSafe = containerW.coerceAtLeast(1f)
                        val hSafe = containerH.coerceAtLeast(1f)
                        val minFx = (minLeftPx + selfW * 0.5f) / wSafe
                        val maxFx = ((minOf(containerW, maxRightPx) - selfW * 0.5f) / wSafe).coerceAtLeast(minFx)
                        val minFy = (minTopPx + selfH * 0.5f) / hSafe
                        val maxFy = ((minOf(containerH, maxBottomPx) - selfH * 0.5f) / hSafe).coerceAtLeast(minFy)
                        fracX = (fracX + dragAmount.x / wSafe).coerceIn(minFx, maxFx)
                        fracY = (fracY + dragAmount.y / hSafe).coerceIn(minFy, maxFy)
                    },
                )
            }
    } else {
        Modifier
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .then(posMod)
            .clip(RoundedCornerShape(if (compact) 8.dp else 10.dp))
            .background(Color(0xD80A111B))
            .border(1.2.dp, Color(0x8810B981), RoundedCornerShape(if (compact) 8.dp else 10.dp))
            .padding(horizontal = if (compact) 5.dp else 6.dp, vertical = if (compact) 3.dp else 5.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "VMU",
                color = Color(0xFF34D399),
                fontFamily = WatermelonMono,
                fontSize = if (compact) 7.5.sp else 8.sp,
                fontWeight = FontWeight.Bold,
            )
            if (onToggleVisible != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0x55064E3B))
                        .clickable { onToggleVisible(false) },
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = Color(0xFFA7F3D0),
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(
                    width = if (compact) 66.dp else 78.dp,
                    height = if (compact) 44.dp else 52.dp,
                )
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF7FA67B))
                .border(1.dp, Color(0xFF064E3B), RoundedCornerShape(4.dp)),
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawImage(
                    image = vmuBitmap,
                    dstSize = IntSize(
                        size.width.roundToInt().coerceAtLeast(1),
                        size.height.roundToInt().coerceAtLeast(1),
                    ),
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }
}
