package com.stormdream.emulator.ui.emulator

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stormdream.emulator.ui.theme.WatermelonMono
import kotlin.math.roundToInt

/**
 * Live 48x32 Sega VMU LCD picture-in-picture overlay rendered with crisp nearest-neighbor scaling.
 */
@Composable
fun VmuLcdPipOverlay(
    vmuBitmap: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    if (vmuBitmap == null) return
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xD80A111B))
            .border(1.2.dp, Color(0x8810B981), RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp),
    ) {
        Text(
            text = "VMU",
            color = Color(0xFF34D399),
            fontFamily = WatermelonMono,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
        )
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(width = 78.dp, height = 52.dp)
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
