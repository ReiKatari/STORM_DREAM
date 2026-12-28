package com.stormdream.emulator.ui.emulator.overlay
import androidx.compose.material.IconButton
import com.stormdream.emulator.R
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.delay
import androidx.compose.ui.layout.positionInRoot
import com.stormdream.emulator.data.DreamPrefs

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.MotionEvent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Upload
import com.stormdream.emulator.model.CustomControlPos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.width
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.layout.boundsInRoot
import com.stormdream.emulator.model.LeftControlMode
import com.stormdream.emulator.model.ConsoleSystem
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.stormdream.emulator.model.OverlayLayoutPreset
import com.stormdream.emulator.model.RightStickMapping
import com.stormdream.emulator.model.SystemOverlayProfile
import com.stormdream.emulator.ui.theme.SpaceGrotesk
import com.stormdream.emulator.ui.theme.WatermelonMono
import ru.stormgames.dream.NativeCore
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import androidx.compose.material.icons.filled.ControlCamera
import androidx.compose.material.icons.filled.Gamepad

private const val DPAD_DIRECTION_MASK =
    NativeCore.KEY_UP or NativeCore.KEY_DOWN or NativeCore.KEY_LEFT or NativeCore.KEY_RIGHT

private fun resolveVibrator(context: Context): Vibrator? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}.getOrNull()

private fun triggerHapticTick(vibrator: Vibrator?, enabled: Boolean) {
    if (!enabled || vibrator == null) return
    runCatching {
        if (vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(14L, 90))
        }
    }
}

private enum class QuickActionId {
    REWIND,
    FAST_FORWARD,
    QUICK_SAVE,
    QUICK_LOAD,
    SCREENSHOT,
    MENU,
}

private const val VIRTUAL_KEY_2P_START = 1 shl 30

@Composable
private fun rememberInfiniteSpeedGlowAlpha(active: Boolean): Float {
    if (!active) return 0f
    val trans = rememberInfiniteTransition(label = "speedHotkeyGlow")
    val a by trans.animateFloat(
        initialValue = 0.50f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
        label = "speedHotkeyGlowAlpha",
    )
    return a
}

data class ResolvedControlRects(
    val dpadCenter: Offset,
    val dpadRadius: Float,
    val dpadAuxCenter: Offset = Offset.Zero,
    val dpadAuxRadius: Float = 0f,
    val rightStickCenter: Offset,
    val rightStickRadius: Float,
    val btnACenter: Offset,
    val btnARadius: Float,
    val btnBCenter: Offset,
    val btnBRadius: Float,
    val btnXCenter: Offset = Offset.Zero,
    val btnXRadius: Float = 0f,
    val btnYCenter: Offset = Offset.Zero,
    val btnYRadius: Float = 0f,
    val btnCCenter: Offset = Offset.Zero,
    val btnCRadius: Float = 0f,
    val btnZCenter: Offset = Offset.Zero,
    val btnZRadius: Float = 0f,
    val turboACenter: Offset,
    val turboARadius: Float,
    val turboBCenter: Offset,
    val turboBRadius: Float,
    val selectCenter: Offset,
    val selectW: Float,
    val selectH: Float,
    val startCenter: Offset,
    val startW: Float,
    val startH: Float,
    val shoulderLCenter: Offset,
    val shoulderLW: Float,
    val shoulderLH: Float,
    val shoulderRCenter: Offset,
    val shoulderRW: Float,
    val shoulderRH: Float,
    val testCenter: Offset = Offset.Zero,
    val testW: Float = 0f,
    val testH: Float = 0f,
    val serviceCenter: Offset = Offset.Zero,
    val serviceW: Float = 0f,
    val serviceH: Float = 0f,
    val menuCenter: Offset,
    val menuRadius: Float,
    val rewindCenter: Offset,
    val rewindRadius: Float,
    val fastForwardCenter: Offset,
    val fastForwardRadius: Float,
    val quickSaveCenter: Offset,
    val quickSaveRadius: Float,
    val quickLoadCenter: Offset,
    val quickLoadRadius: Float,
    val screenshotCenter: Offset,
    val screenshotRadius: Float,
)

private fun applySkin3DRegions(
    base: ResolvedControlRects,
    regions: Map<String, android.graphics.RectF>,
): ResolvedControlRects {
    if (regions.isEmpty()) return base
    fun circleCenter(key: String, fallbackC: Offset, fallbackR: Float): Pair<Offset, Float> {
        val r = regions[key] ?: return fallbackC to fallbackR
        return Offset(r.centerX(), r.centerY()) to (minOf(r.width(), r.height()) * 0.5f).coerceAtLeast(14f)
    }
    fun pillRect(key: String, fallbackC: Offset, fallbackW: Float, fallbackH: Float): Triple<Offset, Float, Float> {
        val r = regions[key] ?: return Triple(fallbackC, fallbackW, fallbackH)
        return Triple(Offset(r.centerX(), r.centerY()), r.width().coerceAtLeast(24f), r.height().coerceAtLeast(14f))
    }
    val (dpadC, dpadR) = circleCenter("dpad", base.dpadCenter, base.dpadRadius)
    val (aC, aR) = circleCenter("a", base.btnACenter, base.btnARadius)
    val (bC, bR) = circleCenter("b", base.btnBCenter, base.btnBRadius)
    val (xC, xR) = circleCenter("x", base.btnXCenter, base.btnXRadius)
    val (yC, yR) = circleCenter("y", base.btnYCenter, base.btnYRadius)
    val (selC, selW, selH) = pillRect("select", base.selectCenter, base.selectW, base.selectH)
    val (stC, stW, stH) = pillRect("start", base.startCenter, base.startW, base.startH)
    val (shLC, shLW, shLH) = pillRect("l", base.shoulderLCenter, base.shoulderLW, base.shoulderLH)
    val (shRC, shRW, shRH) = pillRect("r", base.shoulderRCenter, base.shoulderRW, base.shoulderRH)
    return base.copy(
        dpadCenter = dpadC, dpadRadius = dpadR,
        btnACenter = aC, btnARadius = aR,
        btnBCenter = bC, btnBRadius = bR,
        btnXCenter = xC, btnXRadius = xR,
        btnYCenter = yC, btnYRadius = yR,
        selectCenter = selC, selectW = selW, selectH = selH,
        startCenter = stC, startW = stW, startH = stH,
        shoulderLCenter = shLC, shoulderLW = shLW, shoulderLH = shLH,
        shoulderRCenter = shRC, shoulderRW = shRW, shoulderRH = shRH,
    )
}

fun computeOverlayControlRects(
    width: Float,
    height: Float,
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    safeLeftPx: Float = 0f,
    safeTopPx: Float = 0f,
    safeRightPx: Float = 0f,
    safeBottomPx: Float = 0f,
    densityPx: Float = 3.0f,
): ResolvedControlRects {
    val w = width.coerceAtLeast(1f)
    val h = height.coerceAtLeast(1f)
    val isLandscape = w > h
    val preset = OverlayLayoutPreset.fromKey(profile.layoutPreset)
    val baseScale = (profile.scalePercent.coerceIn(70, 140) / 100f)
    val activeControls = if (isLandscape) profile.landscapeControls else profile.portraitControls

    val safeW = (w - safeLeftPx - safeRightPx).coerceAtLeast(1f)
    val safeH = (h - safeTopPx - safeBottomPx).coerceAtLeast(1f)

    fun dpPx(v: Float): Float = v * densityPx.coerceIn(1.5f, 4.5f)
    // E295: Bezel-invariant outer-edge rail anchoring (D-Pad/L left edge, Face/R right edge regardless of bezel/3D-skin)
    val edgeAnchorMargin = dpPx(8f)
    val bezelInvariantRail = isLandscape && preset != OverlayLayoutPreset.CUSTOM
    fun ctrlScale(s: Float): Float = s.coerceIn(0.60f, 1.60f)
    val minDim = minOf(w, h)
    val isArcade = system == ConsoleSystem.NAOMI ||
        system == ConsoleSystem.NAOMI2 ||
        system == ConsoleSystem.ATOMISWAVE ||
        system == ConsoleSystem.HIKARU ||
        system == ConsoleSystem.SYSTEM_SP
    val isDreamcast = system == ConsoleSystem.DREAMCAST
    val isVmu = system == ConsoleSystem.VMU

    val dpadR = (minDim * (if (isLandscape) 0.144f else 0.158f) * baseScale * ctrlScale(activeControls.dpadPos.scale)).coerceIn(dpPx(46f), dpPx(84f))
    val rStickR = (minDim * 0.120f * baseScale * ctrlScale(activeControls.rightStickPos.scale)).coerceIn(dpPx(38f), dpPx(72f))
    val baseAbR = (minDim * (if (isLandscape) 0.072f else 0.076f) * baseScale).coerceIn(dpPx(22f), dpPx(32f))
    val abClusterScale = ctrlScale(activeControls.abPos.scale)
    val faceScaleFactor = when {
        isArcade -> 0.64f
        isDreamcast -> 0.72f
        else -> 1.0f
    }
    val btnAR = (baseAbR * faceScaleFactor * if (profile.separateABButtons) ctrlScale(activeControls.btnAPos.scale) else abClusterScale).coerceIn(dpPx(15f), dpPx(44f))
    val btnBR = (baseAbR * faceScaleFactor * if (profile.separateABButtons) ctrlScale(activeControls.btnBPos.scale) else abClusterScale).coerceIn(dpPx(15f), dpPx(44f))
    val basePillW = (minDim * (if (isLandscape) 0.122f else 0.142f) * baseScale).coerceIn(dpPx(40f), dpPx(58f))
    val selectW = (basePillW * ctrlScale(activeControls.selectPos.scale)).coerceIn(dpPx(32f), dpPx(78f))
    val selectH = selectW * 0.42f
    val startW = (basePillW * ctrlScale(activeControls.startPos.scale)).coerceIn(dpPx(32f), dpPx(78f))
    val startH = startW * 0.42f
    val baseShW = (minDim * (if (isLandscape) 0.125f else 0.185f) * baseScale).coerceIn(dpPx(42f), dpPx(72f))
    val shLW = (baseShW * ctrlScale(activeControls.lPos.scale)).coerceIn(dpPx(38f), dpPx(92f))
    val shLH = shLW * 0.44f
    val shRW = (baseShW * ctrlScale(activeControls.rPos.scale)).coerceIn(dpPx(38f), dpPx(92f))
    val shRH = shRW * 0.44f
    val baseQBtnR = (minDim * 0.044f * baseScale).coerceIn(dpPx(15f), dpPx(21f))

    val dpadC: Offset
    val abBase: Offset
    val selectC: Offset
    val startC: Offset
    val lC: Offset
    val rC: Offset

    if (isDreamcast && preset != OverlayLayoutPreset.CUSTOM) {
        dpadC = Offset(
            safeLeftPx + safeW * (if (isLandscape) 0.062f else 0.175f),
            safeTopPx + safeH * (if (isLandscape) 0.515f else 0.720f),
        )
        abBase = Offset(
            safeLeftPx + safeW * (if (isLandscape) 0.935f else 0.790f),
            safeTopPx + safeH * (if (isLandscape) 0.655f else 0.775f),
        )
        lC = Offset(
            safeLeftPx + safeW * (if (isLandscape) 0.034f else 0.170f),
            safeTopPx + safeH * (if (isLandscape) 0.255f else 0.575f),
        )
        selectC = Offset(
            safeLeftPx + safeW * (if (isLandscape) 0.114f else 0.175f),
            safeTopPx + safeH * (if (isLandscape) 0.255f else 0.935f),
        )
        rC = Offset(
            safeLeftPx + safeW * (if (isLandscape) 0.935f else 0.830f),
            safeTopPx + safeH * (if (isLandscape) 0.255f else 0.575f),
        )
        startC = Offset(
            safeLeftPx + safeW * (if (isLandscape) 0.935f else 0.650f),
            safeTopPx + safeH * (if (isLandscape) 0.920f else 0.935f),
        )
    } else if (isArcade && preset != OverlayLayoutPreset.CUSTOM) {
        dpadC = Offset(
            safeLeftPx + safeW * (if (isLandscape) 0.062f else 0.180f),
            safeTopPx + safeH * (if (isLandscape) 0.555f else 0.755f),
        )
        abBase = Offset(
            safeLeftPx + safeW * (if (isLandscape) 0.935f else 0.735f),
            safeTopPx + safeH * (if (isLandscape) 0.675f else 0.765f),
        )
        lC = Offset(
            safeLeftPx + safeW * (if (isLandscape) 0.034f else 0.170f),
            safeTopPx + safeH * (if (isLandscape) 0.255f else 0.575f),
        )
        selectC = Offset(
            safeLeftPx + safeW * (if (isLandscape) 0.935f else 0.340f),
            safeTopPx + safeH * (if (isLandscape) 0.920f else 0.935f),
        )
        rC = Offset(
            safeLeftPx + safeW * (if (isLandscape) 0.935f else 0.830f),
            safeTopPx + safeH * (if (isLandscape) 0.255f else 0.575f),
        )
        startC = Offset(
            safeLeftPx + safeW * (if (isLandscape) 0.114f else 0.660f),
            safeTopPx + safeH * (if (isLandscape) 0.895f else 0.935f),
        )
    } else {
        when (preset) {
            OverlayLayoutPreset.CUSTOM, OverlayLayoutPreset.CLASSIC_HANDHELD -> {
                dpadC = Offset(safeLeftPx + safeW * activeControls.dpadPos.xFraction, safeTopPx + safeH * activeControls.dpadPos.yFraction)
                abBase = Offset(safeLeftPx + safeW * activeControls.abPos.xFraction, safeTopPx + safeH * activeControls.abPos.yFraction)
                selectC = Offset(safeLeftPx + safeW * activeControls.selectPos.xFraction, safeTopPx + safeH * activeControls.selectPos.yFraction)
                startC = Offset(safeLeftPx + safeW * activeControls.startPos.xFraction, safeTopPx + safeH * activeControls.startPos.yFraction)
                lC = Offset(safeLeftPx + safeW * activeControls.lPos.xFraction, safeTopPx + safeH * activeControls.lPos.yFraction)
                rC = Offset(safeLeftPx + safeW * activeControls.rPos.xFraction, safeTopPx + safeH * activeControls.rPos.yFraction)
            }
            OverlayLayoutPreset.WIDE_GRIP -> {
                dpadC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.065f else 0.170f), safeTopPx + safeH * (if (isLandscape) 0.640f else 0.740f))
                abBase = Offset(safeLeftPx + safeW * (if (isLandscape) 0.935f else 0.830f), safeTopPx + safeH * (if (isLandscape) 0.700f else 0.740f))
                selectC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.065f else 0.330f), safeTopPx + safeH * (if (isLandscape) 0.910f else 0.922f))
                startC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.935f else 0.670f), safeTopPx + safeH * (if (isLandscape) 0.910f else 0.922f))
                lC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.065f else 0.170f), safeTopPx + safeH * (if (isLandscape) 0.275f else 0.560f))
                rC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.935f else 0.830f), safeTopPx + safeH * (if (isLandscape) 0.275f else 0.560f))
            }
            OverlayLayoutPreset.COMPACT_MINIMAL -> {
                dpadC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.072f else 0.185f), safeTopPx + safeH * (if (isLandscape) 0.650f else 0.760f))
                abBase = Offset(safeLeftPx + safeW * (if (isLandscape) 0.928f else 0.815f), safeTopPx + safeH * (if (isLandscape) 0.710f else 0.760f))
                selectC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.072f else 0.340f), safeTopPx + safeH * (if (isLandscape) 0.915f else 0.930f))
                startC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.928f else 0.660f), safeTopPx + safeH * (if (isLandscape) 0.915f else 0.930f))
                lC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.072f else 0.185f), safeTopPx + safeH * (if (isLandscape) 0.285f else 0.580f))
                rC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.928f else 0.815f), safeTopPx + safeH * (if (isLandscape) 0.285f else 0.580f))
            }
            OverlayLayoutPreset.FLOATING_GLASS -> {
                dpadC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.075f else 0.190f), safeTopPx + safeH * (if (isLandscape) 0.640f else 0.745f))
                abBase = Offset(safeLeftPx + safeW * (if (isLandscape) 0.925f else 0.810f), safeTopPx + safeH * (if (isLandscape) 0.700f else 0.745f))
                selectC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.075f else 0.335f), safeTopPx + safeH * (if (isLandscape) 0.905f else 0.920f))
                startC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.925f else 0.665f), safeTopPx + safeH * (if (isLandscape) 0.905f else 0.920f))
                lC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.075f else 0.190f), safeTopPx + safeH * (if (isLandscape) 0.275f else 0.565f))
                rC = Offset(safeLeftPx + safeW * (if (isLandscape) 0.925f else 0.810f), safeTopPx + safeH * (if (isLandscape) 0.275f else 0.565f))
            }
        }
    }

    val btnA: Offset
    val btnB: Offset
    var btnX = Offset.Zero
    var btnY = Offset.Zero
    var btnC = Offset.Zero
    var btnZ = Offset.Zero
    val faceR = minOf(btnAR, btnBR)

    if (isDreamcast) {
        val dx = faceR * 2.15f
        val dy = faceR * 2.00f
        val minCenterX = safeLeftPx + faceR + dx + 8f
        val maxCenterX = (w - safeRightPx - faceR - dx - 8f).coerceAtLeast(minCenterX)
        val cx = abBase.x.coerceIn(minCenterX, maxCenterX)
        val minCenterY = safeTopPx + faceR + dy + 8f
        val maxCenterY = (h - safeBottomPx - faceR - dy - 8f).coerceAtLeast(minCenterY)
        val cy = abBase.y.coerceIn(minCenterY, maxCenterY)
        btnA = Offset(cx, cy + dy)
        btnB = Offset(cx + dx, cy)
        btnX = Offset(cx - dx, cy)
        btnY = Offset(cx, cy - dy)
    } else if (isArcade) {
        val colStep = faceR * 2.24f
        val rowStep = faceR * 2.38f
        val minCenterX = safeLeftPx + faceR + colStep + 8f
        val maxCenterX = (w - safeRightPx - faceR - colStep - 8f).coerceAtLeast(minCenterX)
        val cx = abBase.x.coerceIn(minCenterX, maxCenterX)
        val minCenterY = safeTopPx + faceR + rowStep * 0.5f + 8f
        val maxCenterY = (h - safeBottomPx - faceR - rowStep * 0.5f - 8f).coerceAtLeast(minCenterY)
        val cy = abBase.y.coerceIn(minCenterY, maxCenterY)
        val topY = cy - rowStep * 0.5f
        val botY = cy + rowStep * 0.5f
        btnX = Offset(cx - colStep, topY)
        btnY = Offset(cx, topY)
        btnZ = Offset(cx + colStep, topY)
        btnA = Offset(cx - colStep, botY)
        btnB = Offset(cx, botY)
        btnC = Offset(cx + colStep, botY)
    } else if (profile.separateABButtons) {
        btnA = Offset(
            (safeLeftPx + safeW * activeControls.btnAPos.xFraction).coerceIn(safeLeftPx + btnAR + 8f, (w - safeRightPx - btnAR - 8f).coerceAtLeast(safeLeftPx + btnAR + 8f)),
            (safeTopPx + safeH * activeControls.btnAPos.yFraction).coerceIn(safeTopPx + btnAR + 8f, (h - safeBottomPx - btnAR - 8f).coerceAtLeast(safeTopPx + btnAR + 8f)),
        )
        btnB = Offset(
            (safeLeftPx + safeW * activeControls.btnBPos.xFraction).coerceIn(safeLeftPx + btnBR + 8f, (w - safeRightPx - btnBR - 8f).coerceAtLeast(safeLeftPx + btnBR + 8f)),
            (safeTopPx + safeH * activeControls.btnBPos.yFraction).coerceIn(safeTopPx + btnBR + 8f, (h - safeBottomPx - btnBR - 8f).coerceAtLeast(safeTopPx + btnBR + 8f)),
        )
    } else {
        val spacingFactor = (profile.abSpacingPercent.coerceIn(100, 180) / 100f)
        val halfDist = btnAR * 1.08f * spacingFactor
        val dx = halfDist * 0.90f
        val dy = halfDist * 0.38f
        val minCenterX = safeLeftPx + btnBR + dx + 10f
        val maxCenterX = (w - safeRightPx - btnAR - 10f - dx).coerceAtLeast(minCenterX)
        val clampedBaseX = abBase.x.coerceIn(minCenterX, maxCenterX)
        btnB = Offset(clampedBaseX - dx, (abBase.y + dy).coerceIn(safeTopPx + btnBR + 8f, (h - safeBottomPx - btnBR - 8f).coerceAtLeast(safeTopPx + btnBR + 8f)))
        btnA = Offset(clampedBaseX + dx, (abBase.y - dy).coerceIn(safeTopPx + btnAR + 8f, (h - safeBottomPx - btnAR - 8f).coerceAtLeast(safeTopPx + btnAR + 8f)))
    }

    fun clampQuick(pos: CustomControlPos): Pair<Offset, Float> {
        val r = (baseQBtnR * ctrlScale(pos.scale)).coerceIn(20f, 88f)
        val minX = safeLeftPx + r + 6f
        val maxX = (w - safeRightPx - r - 6f).coerceAtLeast(minX)
        val minY = safeTopPx + r + 6f
        val maxY = (h - safeBottomPx - r - 6f).coerceAtLeast(minY)
        return Offset(
            (safeLeftPx + safeW * pos.xFraction).coerceIn(minX, maxX),
            (safeTopPx + safeH * pos.yFraction).coerceIn(minY, maxY),
        ) to r
    }

    var (menuC, menuR) = clampQuick(activeControls.menuBtnPos)
    var (rewC, rewR) = clampQuick(activeControls.rewindBtnPos)
    var (ffC, ffR) = clampQuick(activeControls.fastForwardBtnPos)
    var (qsC, qsR) = clampQuick(activeControls.quickSaveBtnPos)
    var (qlC, qlR) = clampQuick(activeControls.quickLoadBtnPos)
    var (shC, shR) = clampQuick(activeControls.screenshotBtnPos)

    // Guarantee zero horizontal collision between adjacent top-bar quick buttons even on compact/cutout screens
    if (isLandscape) {
        val minGap = 6f
        if (rewC.x - rewR < menuC.x + menuR + minGap && kotlin.math.abs(rewC.y - menuC.y) < rewR + menuR) {
            rewC = rewC.copy(x = (menuC.x + menuR + minGap + rewR).coerceAtMost(w - safeRightPx - rewR - 6f))
        }
        if (ffC.x - ffR < rewC.x + rewR + minGap && kotlin.math.abs(ffC.y - rewC.y) < ffR + rewR) {
            ffC = ffC.copy(x = (rewC.x + rewR + minGap + ffR).coerceAtMost(w - safeRightPx - ffR - 6f))
        }
        if (qlC.x + qlR + minGap > shC.x - shR && kotlin.math.abs(qlC.y - shC.y) < qlR + shR) {
            qlC = qlC.copy(x = (shC.x - shR - minGap - qlR).coerceAtLeast(safeLeftPx + qlR + 6f))
        }
        if (qsC.x + qsR + minGap > qlC.x - qlR && kotlin.math.abs(qsC.y - qlC.y) < qsR + qlR) {
            qsC = qsC.copy(x = (qlC.x - qlR - minGap - qsR).coerceAtLeast(safeLeftPx + qsR + 6f))
        }
    }

    val baseTurboR = (baseAbR * 0.56f).coerceIn(dpPx(12f), dpPx(18f))
    val turboAR = (baseTurboR * ctrlScale(activeControls.turboAPos.scale)).coerceIn(dpPx(12f), dpPx(24f))
    val turboBR = (baseTurboR * ctrlScale(activeControls.turboBPos.scale)).coerceIn(dpPx(12f), dpPx(24f))
    val rawTurboA = when {
        preset == OverlayLayoutPreset.CUSTOM -> Offset(safeLeftPx + safeW * activeControls.turboAPos.xFraction, safeTopPx + safeH * activeControls.turboAPos.yFraction)
        isDreamcast -> Offset(btnB.x - faceR * 0.25f, btnY.y - faceR - turboAR - 12f)
        isArcade -> Offset(btnZ.x, btnZ.y - faceR - turboAR - 14f)
        else -> Offset(btnA.x, btnA.y - btnAR - turboAR - 18f)
    }
    val rawTurboB = when {
        preset == OverlayLayoutPreset.CUSTOM -> Offset(safeLeftPx + safeW * activeControls.turboBPos.xFraction, safeTopPx + safeH * activeControls.turboBPos.yFraction)
        isDreamcast -> Offset(btnX.x + faceR * 0.25f, btnY.y - faceR - turboBR - 12f)
        isArcade -> Offset(btnX.x, btnX.y - faceR - turboBR - 14f)
        else -> Offset(btnB.x, btnB.y - btnBR - turboBR - 18f)
    }
    // Reserve exact 2x2 landscape wing hotkey height (6 top + 46 max btn + 6 gap + 46 max btn) + 12dp clearance
    // so L, DISC, and R ALWAYS sit symmetrically >= 12dp below the hotkeys bar.
    val landscapeHotkeyReservePx = if (isLandscape && profile.showQuickStrip) dpPx(116f) else 0f
    val minShLY = safeTopPx + landscapeHotkeyReservePx + shLH * 0.5f + 8f
    val minShRY = safeTopPx + landscapeHotkeyReservePx + shRH * 0.5f + 8f
    val sidePad = if (bezelInvariantRail) edgeAnchorMargin else 8f
    val shLCenter = Offset(
        lC.x.coerceIn(safeLeftPx + shLW * 0.5f + sidePad, (w - safeRightPx - shLW * 0.5f - sidePad).coerceAtLeast(safeLeftPx + shLW * 0.5f + sidePad)),
        lC.y.coerceIn(minShLY, (h - safeBottomPx - shLH * 0.5f - 8f).coerceAtLeast(minShLY)),
    )
    val shRCenter = Offset(
        rC.x.coerceIn(safeLeftPx + shRW * 0.5f + sidePad, (w - safeRightPx - shRW * 0.5f - sidePad).coerceAtLeast(safeLeftPx + shRW * 0.5f + sidePad)),
        rC.y.coerceIn(minShRY, (h - safeBottomPx - shRH * 0.5f - 8f).coerceAtLeast(minShRY)),
    )

    val hasRightAction = (isDreamcast || isArcade || isVmu) && (profile.showPlatformActions || profile.showShoulders)
    val minTurboAY = if (hasRightAction && !isArcade) shRCenter.y + shRH * 0.5f + turboAR + 8f else safeTopPx + turboAR + 8f
    val turboA = Offset(
        rawTurboA.x.coerceIn(safeLeftPx + turboAR + 8f, (w - safeRightPx - turboAR - 8f).coerceAtLeast(safeLeftPx + turboAR + 8f)),
        rawTurboA.y.coerceIn(minTurboAY, (h - safeBottomPx - turboAR - 8f).coerceAtLeast(minTurboAY)),
    )
    val turboB = Offset(
        rawTurboB.x.coerceIn(safeLeftPx + turboBR + 8f, (w - safeRightPx - turboBR - 8f).coerceAtLeast(safeLeftPx + turboBR + 8f)),
        rawTurboB.y.coerceIn(minTurboAY, (h - safeBottomPx - turboBR - 8f).coerceAtLeast(minTurboAY)),
    )

    val minMainDpadY = if (isLandscape && hasRightAction) {
        shLCenter.y + shLH * 0.5f + dpadR + dpPx(10f)
    } else {
        safeTopPx + dpadR + 8f
    }
    val mainDpadClamped = Offset(
        dpadC.x.coerceIn(safeLeftPx + dpadR + 8f, (w - safeRightPx - dpadR - 8f).coerceAtLeast(safeLeftPx + dpadR + 8f)),
        dpadC.y.coerceIn(minMainDpadY, (h - safeBottomPx - dpadR - 8f).coerceAtLeast(minMainDpadY)),
    )
    val dpadAuxR = if (isDreamcast && profile.useAnalogStick) (dpadR * 0.56f).coerceIn(dpPx(24f), dpPx(38f)) else 0f
    val dpadAuxC = if (dpadAuxR > 0f) {
        val rawAux = if (isLandscape) {
            Offset(safeLeftPx + safeW * 0.062f, safeTopPx + safeH * 0.835f)
        } else {
            Offset(safeLeftPx + safeW * 0.365f, safeTopPx + safeH * 0.835f)
        }
        val clampedAuxX = rawAux.x.coerceIn(safeLeftPx + dpadAuxR + 8f, (w - safeRightPx - dpadAuxR - 8f).coerceAtLeast(safeLeftPx + dpadAuxR + 8f))
        val horizOverlap = kotlin.math.abs(clampedAuxX - mainDpadClamped.x) < (dpadR + dpadAuxR + dpPx(4f))
        val minAuxY = if (horizOverlap) {
            mainDpadClamped.y + dpadR + dpadAuxR + dpPx(6f)
        } else {
            safeTopPx + dpadAuxR + 8f
        }
        Offset(
            clampedAuxX,
            rawAux.y.coerceIn(minAuxY, (h - safeBottomPx - dpadAuxR - 8f).coerceAtLeast(minAuxY)),
        )
    } else Offset.Zero

    val testW = if (isArcade) shLW else 0f
    val testH = if (isArcade) shLH else 0f
    val testC = if (isArcade) {
        val rawT = if (isLandscape) {
            Offset(safeLeftPx + safeW * 0.114f, safeTopPx + safeH * 0.255f)
        } else {
            Offset(safeLeftPx + safeW * 0.420f, safeTopPx + safeH * 0.575f)
        }
        val minTestY = safeTopPx + landscapeHotkeyReservePx + testH * 0.5f + 6f
        Offset(
            rawT.x.coerceIn(safeLeftPx + testW * 0.5f + 6f, (w - safeRightPx - testW * 0.5f - 6f).coerceAtLeast(safeLeftPx + testW * 0.5f + 6f)),
            rawT.y.coerceIn(minTestY, (h - safeBottomPx - testH * 0.5f - 6f).coerceAtLeast(minTestY)),
        )
    } else Offset.Zero

    val serviceW = if (isArcade) shLW else 0f
    val serviceH = if (isArcade) shLH else 0f
    val serviceC = if (isArcade) {
        val rawS = if (isLandscape) {
            Offset(safeLeftPx + safeW * 0.034f, safeTopPx + safeH * 0.895f)
        } else {
            Offset(safeLeftPx + safeW * 0.670f, safeTopPx + safeH * 0.575f)
        }
        Offset(
            rawS.x.coerceIn(safeLeftPx + serviceW * 0.5f + 6f, (w - safeRightPx - serviceW * 0.5f - 6f).coerceAtLeast(safeLeftPx + serviceW * 0.5f + 6f)),
            rawS.y.coerceIn(safeTopPx + serviceH * 0.5f + 6f, (h - safeBottomPx - serviceH * 0.5f - 6f).coerceAtLeast(safeTopPx + serviceH * 0.5f + 6f)),
        )
    } else Offset.Zero

    val swapActive = profile.swapDpadAndStick && dpadAuxR > 0f
    val rawResolved = ResolvedControlRects(
        dpadCenter = if (swapActive) dpadAuxC else mainDpadClamped,
        dpadRadius = dpadR,
        dpadAuxCenter = if (swapActive) mainDpadClamped else dpadAuxC,
        dpadAuxRadius = dpadAuxR,
        rightStickCenter = Offset(
            (safeLeftPx + safeW * activeControls.rightStickPos.xFraction).coerceIn(safeLeftPx + rStickR + 8f, (w - safeRightPx - rStickR - 8f).coerceAtLeast(safeLeftPx + rStickR + 8f)),
            (safeTopPx + safeH * activeControls.rightStickPos.yFraction).coerceIn(safeTopPx + rStickR + 8f, (h - safeBottomPx - rStickR - 8f).coerceAtLeast(safeTopPx + rStickR + 8f)),
        ),
        rightStickRadius = rStickR,
        btnACenter = btnA,
        btnARadius = btnAR,
        btnBCenter = btnB,
        btnBRadius = btnBR,
        btnXCenter = btnX,
        btnXRadius = if (isDreamcast || isArcade) faceR else 0f,
        btnYCenter = btnY,
        btnYRadius = if (isDreamcast || isArcade) faceR else 0f,
        btnCCenter = btnC,
        btnCRadius = if (isArcade) faceR else 0f,
        btnZCenter = btnZ,
        btnZRadius = if (isArcade && system != ConsoleSystem.ATOMISWAVE) faceR else 0f,
        turboACenter = turboA,
        turboARadius = turboAR,
        turboBCenter = turboB,
        turboBRadius = turboBR,
        selectCenter = Offset(
            selectC.x.coerceIn(safeLeftPx + selectW * 0.55f + 6f, (w - safeRightPx - selectW * 0.55f - 6f).coerceAtLeast(safeLeftPx + selectW * 0.55f + 6f)),
            run {
                val minSelY = if (isLandscape && selectC.y < safeTopPx + safeH * 0.5f) {
                    maxOf(safeTopPx + landscapeHotkeyReservePx + selectH * 0.5f + 8f, shLCenter.y)
                } else {
                    safeTopPx + selectH + 6f
                }
                selectC.y.coerceIn(minSelY, (h - safeBottomPx - selectH - 6f).coerceAtLeast(minSelY))
            },
        ),
        selectW = selectW,
        selectH = selectH,
        startCenter = Offset(
            startC.x.coerceIn(safeLeftPx + startW * 0.55f + 6f, (w - safeRightPx - startW * 0.55f - 6f).coerceAtLeast(safeLeftPx + startW * 0.55f + 6f)),
            startC.y.coerceIn(safeTopPx + startH + 6f, (h - safeBottomPx - startH - 6f).coerceAtLeast(safeTopPx + startH + 6f)),
        ),
        startW = startW,
        startH = startH,
        shoulderLCenter = shLCenter,
        shoulderLW = shLW,
        shoulderLH = shLH,
        shoulderRCenter = shRCenter,
        shoulderRW = shRW,
        shoulderRH = shRH,
        testCenter = testC,
        testW = testW,
        testH = testH,
        serviceCenter = serviceC,
        serviceW = serviceW,
        serviceH = serviceH,
        menuCenter = menuC,
        menuRadius = menuR,
        rewindCenter = rewC,
        rewindRadius = rewR,
        fastForwardCenter = ffC,
        fastForwardRadius = ffR,
        quickSaveCenter = qsC,
        quickSaveRadius = qsR,
        quickLoadCenter = qlC,
        quickLoadRadius = qlR,
        screenshotCenter = shC,
        screenshotRadius = shR,
    )
    if (!profile.leftHandedMirror) return rawResolved
    val mirrorAxisX = safeLeftPx + safeW * 0.5f
    fun mx(o: Offset): Offset = if (o == Offset.Zero) Offset.Zero else Offset((2f * mirrorAxisX - o.x).coerceIn(safeLeftPx, w - safeRightPx), o.y)
    return rawResolved.copy(
        dpadCenter = mx(rawResolved.dpadCenter),
        dpadAuxCenter = mx(rawResolved.dpadAuxCenter),
        rightStickCenter = mx(rawResolved.rightStickCenter),
        btnACenter = mx(rawResolved.btnACenter),
        btnBCenter = mx(rawResolved.btnBCenter),
        btnXCenter = mx(rawResolved.btnXCenter),
        btnYCenter = mx(rawResolved.btnYCenter),
        btnCCenter = mx(rawResolved.btnCCenter),
        btnZCenter = mx(rawResolved.btnZCenter),
        turboACenter = mx(rawResolved.turboACenter),
        turboBCenter = mx(rawResolved.turboBCenter),
        selectCenter = mx(rawResolved.selectCenter),
        startCenter = mx(rawResolved.startCenter),
        shoulderLCenter = mx(rawResolved.shoulderLCenter),
        shoulderRCenter = mx(rawResolved.shoulderRCenter),
        testCenter = mx(rawResolved.testCenter),
        serviceCenter = mx(rawResolved.serviceCenter),
    )
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
internal fun computeDreamPortraitControlsTopPx(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    rects: ResolvedControlRects,
): Float {
    val isArcade = system == ConsoleSystem.NAOMI ||
        system == ConsoleSystem.NAOMI2 ||
        system == ConsoleSystem.ATOMISWAVE ||
        system == ConsoleSystem.HIKARU ||
        system == ConsoleSystem.SYSTEM_SP
    val isDreamcast = system == ConsoleSystem.DREAMCAST
    val isVmu = system == ConsoleSystem.VMU
    val showPlat = profile.showPlatformActions || profile.showShoulders
    return listOfNotNull(
        if (profile.showDpad) rects.dpadCenter.y - rects.dpadRadius else null,
        if (profile.showDpad && rects.dpadAuxRadius > 0f) rects.dpadAuxCenter.y - rects.dpadAuxRadius else null,
        if (profile.showRightStick) rects.rightStickCenter.y - rects.rightStickRadius else null,
        if (profile.showABButtons) rects.btnACenter.y - rects.btnARadius else null,
        if (profile.showABButtons) rects.btnBCenter.y - rects.btnBRadius else null,
        if (profile.showABButtons && (isDreamcast || isArcade) && rects.btnXRadius > 0f) rects.btnXCenter.y - rects.btnXRadius else null,
        if (profile.showABButtons && (isDreamcast || isArcade) && rects.btnYRadius > 0f) rects.btnYCenter.y - rects.btnYRadius else null,
        if (profile.showABButtons && isArcade && rects.btnCRadius > 0f) rects.btnCCenter.y - rects.btnCRadius else null,
        if (profile.showABButtons && isArcade && rects.btnZRadius > 0f) rects.btnZCenter.y - rects.btnZRadius else null,
        if (profile.showTurboButtons) rects.turboACenter.y - rects.turboARadius else null,
        if (profile.showTurboButtons) rects.turboBCenter.y - rects.turboBRadius else null,
        if (profile.showStartSelect && !isVmu) rects.startCenter.y - rects.startH * 0.5f else null,
        if (profile.showStartSelect && !isVmu && (isDreamcast || isArcade)) rects.selectCenter.y - rects.selectH * 0.5f else null,
        if (showPlat) rects.shoulderLCenter.y - rects.shoulderLH * 0.5f else null,
        if (showPlat && (isDreamcast || isVmu)) rects.shoulderRCenter.y - rects.shoulderRH * 0.5f else null,
        if (showPlat && isArcade && rects.testW > 0f) rects.testCenter.y - rects.testH * 0.5f else null,
        if (showPlat && isArcade && rects.serviceW > 0f) rects.serviceCenter.y - rects.serviceH * 0.5f else null,
    ).minOrNull() ?: 1200f
}

internal fun computeDreamPortraitDockRect(
    screenRect: Rect,
    controlsTopPx: Float,
    viewportW: Float,
    viewportH: Float,
    safeLeftPx: Float,
    safeTopPx: Float,
    safeRightPx: Float,
    densityPx: Float,
): Rect {
    val dockH = 46f * densityPx
    val gapPx = 6f * densityPx
    val minTop = safeTopPx + 4f * densityPx
    val maxTop = (controlsTopPx - dockH - gapPx).coerceAtLeast(minTop)
    val baseTop = if (!screenRect.isEmpty && screenRect.bottom > 1f) {
        screenRect.bottom + gapPx
    } else {
        minOf(viewportH * 0.44f, maxTop)
    }
    val dockTop = baseTop.coerceIn(minTop, maxTop)
    return Rect(
        left = safeLeftPx,
        top = dockTop,
        right = (viewportW - safeRightPx).coerceAtLeast(safeLeftPx + 100f),
        bottom = dockTop + dockH,
    )
}

@Composable
fun VirtualGamepadOverlay(
    system: ConsoleSystem,
    profile: SystemOverlayProfile,
    fastForwardActive: Boolean,
    fastForwardSpeed: Float = 2.0f,
    onSelectFastForwardSpeed: (Float) -> Unit = {},
    rewindActive: Boolean = false,
    rewindSpeed: Float = 1.0f,
    onSelectRewindSpeed: (Float) -> Unit = {},
    onKeyMaskChanged: (Int) -> Unit,
    onPlayer2StartChanged: (Boolean) -> Unit = {},
    onAnalogStickChanged: (Float, Float) -> Unit = { _, _ -> },
    onQuickSave: () -> Unit,
    onQuickLoad: () -> Unit,
    onToggleFastForward: () -> Unit,
    onRewindTap: () -> Unit,
    onOpenMenu: () -> Unit,
    onTakeScreenshot: () -> Unit = {},
    modifier: Modifier = Modifier,
    onTurboMaskChanged: (Int) -> Unit = {},
    hideGameplayControls: Boolean = false,
    onSetFastForwardActive: ((Boolean) -> Unit)? = null,
    onSetRewindActive: ((Boolean) -> Unit)? = null,
    screenRect: Rect = Rect.Zero,
) {
    val context = LocalContext.current
    val vibrator = remember(context) { resolveVibrator(context) }
    val style = remember(profile.buttonStyle, profile.customAccentColorHex) { OverlayCustomizationKit.applyAccentTint(ButtonThemeManager.resolve(profile.buttonStyle), profile.customAccentColorHex) }
    val alpha = (profile.opacityPercent.coerceIn(20, 100) / 100f)
    val baseScale = (profile.scalePercent.coerceIn(70, 140) / 100f)
    val preset = OverlayLayoutPreset.fromKey(profile.layoutPreset)
    val showPlatActions = profile.showPlatformActions || profile.showShoulders
    val isArcadeSystem = system == ConsoleSystem.NAOMI ||
        system == ConsoleSystem.NAOMI2 ||
        system == ConsoleSystem.ATOMISWAVE ||
        system == ConsoleSystem.HIKARU ||
        system == ConsoleSystem.SYSTEM_SP
    val isDreamcast = system == ConsoleSystem.DREAMCAST
    val isVmu = system == ConsoleSystem.VMU
    val leftActionBit = when (system) {
        ConsoleSystem.VMU -> NativeCore.KEY_VMU_MODE
        ConsoleSystem.NAOMI, ConsoleSystem.NAOMI2, ConsoleSystem.ATOMISWAVE, ConsoleSystem.HIKARU, ConsoleSystem.SYSTEM_SP -> NativeCore.KEY_COIN
        else -> NativeCore.KEY_L
    }
    val leftActionLabel = when (system) {
        ConsoleSystem.VMU -> "MODE"
        ConsoleSystem.NAOMI, ConsoleSystem.NAOMI2, ConsoleSystem.ATOMISWAVE, ConsoleSystem.HIKARU, ConsoleSystem.SYSTEM_SP -> "COIN"
        else -> "L"
    }
    val rightActionBit = when {
        isVmu -> NativeCore.KEY_VMU_SLEEP
        isDreamcast -> NativeCore.KEY_R
        else -> 0
    }
    val rightActionLabel = when {
        isVmu -> "SLEEP"
        isDreamcast -> "R"
        else -> ""
    }
    val rightStickMapping = remember(profile.rightStickMapping) { RightStickMapping.fromKey(profile.rightStickMapping) }

    var activeTouchMask by remember { mutableIntStateOf(0) }
    val touchMaskProvider = remember { { activeTouchMask } }
    var activeTurboMask by remember { mutableIntStateOf(0) }
    val turboMaskProvider = remember { { activeTurboMask } }
    val pointerButtons = remember { mutableMapOf<Int, Int>() }
    val pointerTurboButtons = remember { mutableMapOf<Int, Int>() }
    val quickBounds = remember { mutableStateMapOf<QuickActionId, Rect>() }
    val pointerQuickButtons = remember { mutableMapOf<Int, QuickActionId>() }
    val quickCallbacks = remember { mutableMapOf<QuickActionId, () -> Unit>() }

    var stickDx by remember { mutableFloatStateOf(0f) }
    var stickDy by remember { mutableFloatStateOf(0f) }
    var stickPointerId by remember { mutableIntStateOf(-1) }
    var auxDpadPointerId by remember { mutableIntStateOf(-1) }
    val stickDxProvider = remember { { stickDx } }
    val stickDyProvider = remember { { stickDy } }

    var rightStickDx by remember { mutableFloatStateOf(0f) }
    var rightStickDy by remember { mutableFloatStateOf(0f) }
    var rightStickPointerId by remember { mutableIntStateOf(-1) }
    var rightStickHotkeyDir by remember { mutableIntStateOf(0) }
    val rightStickDxProvider = remember { { rightStickDx } }
    val rightStickDyProvider = remember { { rightStickDy } }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val viewportW = w
        val viewportH = h
        val isLandscape = w > h
        val activeControls = if (isLandscape) profile.landscapeControls else profile.portraitControls

        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val safeDrawing = WindowInsets.safeDrawing
        val safeLeftPx = safeDrawing.getLeft(density, layoutDirection).toFloat()
        val safeTopPx = safeDrawing.getTop(density).toFloat()
        val safeRightPx = safeDrawing.getRight(density, layoutDirection).toFloat()
        val safeBottomPx = safeDrawing.getBottom(density).toFloat()

        val densityPx = density.density
        // E295: Keep overlay rects bezel- and 3D-skin-invariant so shoulders/DISC stay below hotkeys and stick/DPAD/ABXY match VMU geometry.
        val rects = remember(
            w, h, system, isLandscape, preset, profile, baseScale, activeControls,
            safeLeftPx, safeTopPx, safeRightPx, safeBottomPx, densityPx,
        ) {
            computeOverlayControlRects(
                width = w,
                height = h,
                system = system,
                profile = profile,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                safeBottomPx = safeBottomPx,
                densityPx = densityPx,
            )
        }
        val leftMode = profile.effectiveLeftControlModeFor(system)
        val isFloatingStickMode = leftMode == LeftControlMode.FLOATING_STICK
        val useStickOrLever = isArcadeSystem || leftMode != LeftControlMode.DPAD
        var floatingAnchor by remember { mutableStateOf<Offset?>(null) }
        val ffRadialState = remember { StormFastForwardRadialState() }
        var ffButtonAnchor by remember { mutableStateOf(Offset.Zero) }
        val rwRadialState = remember { StormRewindRadialState() }
        var rwButtonAnchor by remember { mutableStateOf(Offset.Zero) }
        var activePlayer2Start by remember { mutableStateOf(false) }
        val rewindGlowAlpha = rememberInfiniteSpeedGlowAlpha(rewindActive)
        val fastForwardGlowAlpha = rememberInfiniteSpeedGlowAlpha(fastForwardActive)
        val wheelRadiusPx = with(density) { STORM_FF_WHEEL_RADIUS_DP.toPx() }
        val isPortraitLayout = viewportH > viewportW

        fun resolveDirectionalMask(dx: Float, dy: Float): Int {
            // CRITICAL: 8-way arcade lever MUST send BOTH digital STORM_KEY_* AND analog axes!
            // Dreamcast pure analog mode sends analog axes unless D-Pad mode is active.
            if (useStickOrLever && !isArcadeSystem) return 0
            val dead = rects.dpadRadius * 0.22f
            var mask = 0
            if (dx < -dead) mask = mask or NativeCore.KEY_LEFT
            if (dx > dead) mask = mask or NativeCore.KEY_RIGHT
            if (dy < -dead) mask = mask or NativeCore.KEY_UP
            if (dy > dead) mask = mask or NativeCore.KEY_DOWN
            return mask
        }

        fun resolveAuxDpadMask(dx: Float, dy: Float): Int {
            if (rects.dpadAuxRadius <= 0f) return 0
            val dead = rects.dpadAuxRadius * 0.22f
            var mask = 0
            if (dx < -dead) mask = mask or NativeCore.KEY_LEFT
            if (dx > dead) mask = mask or NativeCore.KEY_RIGHT
            if (dy < -dead) mask = mask or NativeCore.KEY_UP
            if (dy > dead) mask = mask or NativeCore.KEY_DOWN
            return mask
        }

        fun updateStickDisplacement(dx: Float, dy: Float) {
            val maxTravel = rects.dpadRadius * 0.44f
            val dist = hypot(dx, dy)
            if (dist > maxTravel && dist > 0.001f) {
                val s = maxTravel / dist
                stickDx = dx * s
                stickDy = dy * s
            } else {
                stickDx = dx
                stickDy = dy
            }
            val normX = (stickDx / maxTravel).coerceIn(-1f, 1f)
            val normY = (stickDy / maxTravel).coerceIn(-1f, 1f)
            onAnalogStickChanged(normX, normY)
        }

        fun updateRightStickDisplacement(dx: Float, dy: Float) {
            val maxTravel = rects.rightStickRadius * 0.44f
            val dist = hypot(dx, dy)
            if (dist > maxTravel && dist > 0.001f) {
                val s = maxTravel / dist
                rightStickDx = dx * s
                rightStickDy = dy * s
            } else {
                rightStickDx = dx
                rightStickDy = dy
            }
        }

        fun resolveRightStickKeyMasks(dx: Float, dy: Float): Pair<Int, Int> {
            val dist = hypot(dx, dy)
            val deadzone = rects.rightStickRadius * 0.18f
            if (dist < deadzone) {
                rightStickHotkeyDir = 0
                return 0 to 0
            }
            var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
            if (angle < 0.0) angle += 360.0

            return when (rightStickMapping) {
                RightStickMapping.DPAD -> {
                    val m = when {
                        angle >= 337.5 || angle < 22.5 -> NativeCore.KEY_RIGHT
                        angle < 67.5 -> NativeCore.KEY_RIGHT or NativeCore.KEY_DOWN
                        angle < 112.5 -> NativeCore.KEY_DOWN
                        angle < 157.5 -> NativeCore.KEY_DOWN or NativeCore.KEY_LEFT
                        angle < 202.5 -> NativeCore.KEY_LEFT
                        angle < 247.5 -> NativeCore.KEY_LEFT or NativeCore.KEY_UP
                        angle < 292.5 -> NativeCore.KEY_UP
                        else -> NativeCore.KEY_UP or NativeCore.KEY_RIGHT
                    }
                    m to 0
                }
                RightStickMapping.AB_LR -> {
                    val leftBit = if (leftActionBit != 0) leftActionBit else NativeCore.KEY_A
                    val upBit = if (rightActionBit != 0) rightActionBit else NativeCore.KEY_B
                    val m = when {
                        angle >= 337.5 || angle < 22.5 -> NativeCore.KEY_A
                        angle < 67.5 -> NativeCore.KEY_A or NativeCore.KEY_B
                        angle < 112.5 -> NativeCore.KEY_B
                        angle < 157.5 -> NativeCore.KEY_B or leftBit
                        angle < 202.5 -> leftBit
                        angle < 247.5 -> leftBit or upBit
                        angle < 292.5 -> upBit
                        else -> upBit or NativeCore.KEY_A
                    }
                    m to 0
                }
                RightStickMapping.TURBO_AB -> {
                    val leftBit = if (leftActionBit != 0) leftActionBit else NativeCore.KEY_A
                    val upBit = if (rightActionBit != 0) rightActionBit else NativeCore.KEY_B
                    val t = when {
                        angle >= 337.5 || angle < 22.5 -> NativeCore.KEY_A
                        angle < 67.5 -> NativeCore.KEY_A or NativeCore.KEY_B
                        angle < 112.5 -> NativeCore.KEY_B
                        angle < 157.5 -> NativeCore.KEY_B or leftBit
                        angle < 202.5 -> leftBit
                        angle < 247.5 -> leftBit or upBit
                        angle < 292.5 -> upBit
                        else -> upBit or NativeCore.KEY_A
                    }
                    0 to t
                }
                RightStickMapping.HOTKEYS -> {
                    val activateThreshold = rects.rightStickRadius * 0.50f
                    val releaseThreshold = rects.rightStickRadius * 0.24f
                    if (dist < releaseThreshold) {
                        rightStickHotkeyDir = 0
                    } else if (dist >= activateThreshold) {
                        val dir = if (abs(dx) >= abs(dy)) {
                            if (dx >= 0f) 1 else 2
                        } else {
                            if (dy < 0f) 3 else 4
                        }
                        if (rightStickHotkeyDir != dir) {
                            rightStickHotkeyDir = dir
                            triggerHapticTick(vibrator, profile.hapticsEnabled)
                            when (dir) {
                                1 -> onToggleFastForward()
                                2 -> onRewindTap()
                                3 -> onQuickSave()
                                4 -> onQuickLoad()
                                5 -> onTakeScreenshot()
                            }
                        }
                    }
                    0 to 0
                }
            }
        }

        fun resolveNonDpadMaskAt(pt: Offset): Int {
            fun distSqTo(c: Offset): Float {
                val cx = pt.x - c.x
                val cy = pt.y - c.y
                return cx * cx + cy * cy
            }
            if (profile.showABButtons) {
                var bestBit = 0
                var bestDist = Float.MAX_VALUE
                fun checkCircle(center: Offset, rad: Float, bit: Int) {
                    if (rad <= 0f) return
                    val hitR = rad * 1.16f
                    val d = distSqTo(center)
                    if (d <= hitR * hitR && d < bestDist) {
                        bestDist = d
                        bestBit = bit
                    }
                }
                checkCircle(rects.btnACenter, rects.btnARadius, NativeCore.KEY_A)
                checkCircle(rects.btnBCenter, rects.btnBRadius, NativeCore.KEY_B)
                if (isDreamcast || isArcadeSystem) {
                    checkCircle(rects.btnXCenter, rects.btnXRadius, NativeCore.KEY_X)
                    checkCircle(rects.btnYCenter, rects.btnYRadius, NativeCore.KEY_Y)
                }
                if (isArcadeSystem) {
                    checkCircle(rects.btnCCenter, rects.btnCRadius, NativeCore.KEY_C)
                    checkCircle(rects.btnZCenter, rects.btnZRadius, NativeCore.KEY_Z)
                }
                if (bestBit != 0) return bestBit
            }

            fun insideRect(c: Offset, rw: Float, rh: Float): Boolean {
                return rw > 0f && rh > 0f && abs(pt.x - c.x) <= rw * 0.60f && abs(pt.y - c.y) <= rh * 0.85f
            }
            if (profile.showStartSelect && !isVmu) {
                if (isDreamcast && insideRect(rects.selectCenter, rects.selectW, rects.selectH)) return NativeCore.KEY_DISC_NEXT
                if (isArcadeSystem && insideRect(rects.selectCenter, rects.selectW, rects.selectH)) return VIRTUAL_KEY_2P_START
                if (insideRect(rects.startCenter, rects.startW, rects.startH)) return NativeCore.KEY_START
            }
            if (showPlatActions && leftActionBit != 0 && insideRect(rects.shoulderLCenter, rects.shoulderLW, rects.shoulderLH)) return leftActionBit
            if (showPlatActions && rightActionBit != 0 && insideRect(rects.shoulderRCenter, rects.shoulderRW, rects.shoulderRH)) return rightActionBit
            if (showPlatActions && isArcadeSystem) {
                if (insideRect(rects.testCenter, rects.testW, rects.testH)) return NativeCore.KEY_TEST
                if (insideRect(rects.serviceCenter, rects.serviceW, rects.serviceH)) return NativeCore.KEY_SERVICE
            }
            return 0
        }

        fun resolveTurboMaskAt(pt: Offset): Int {
            if (!profile.showTurboButtons) return 0
            fun distSqTo(c: Offset): Float {
                val cx = pt.x - c.x
                val cy = pt.y - c.y
                return cx * cx + cy * cy
            }
            val hitR2A = (rects.turboARadius * 1.24f) * (rects.turboARadius * 1.24f)
            val hitR2B = (rects.turboBRadius * 1.24f) * (rects.turboBRadius * 1.24f)
            if (distSqTo(rects.turboACenter) <= hitR2A) return NativeCore.KEY_A
            if (distSqTo(rects.turboBCenter) <= hitR2B) return NativeCore.KEY_B
            return 0
        }

        fun isInsideDpadArea(pt: Offset, radiusMultiplier: Float = 1.25f): Boolean {
            if (!profile.showDpad) return false
            val dx = pt.x - rects.dpadCenter.x
            val dy = pt.y - rects.dpadCenter.y
            val hitR = rects.dpadRadius * radiusMultiplier
            return dx * dx + dy * dy <= hitR * hitR
        }

        fun isInsideAuxDpadArea(pt: Offset, radiusMultiplier: Float = 1.25f): Boolean {
            if (!profile.showDpad || rects.dpadAuxRadius <= 0f) return false
            val dx = pt.x - rects.dpadAuxCenter.x
            val dy = pt.y - rects.dpadAuxCenter.y
            val hitR = rects.dpadAuxRadius * radiusMultiplier
            return dx * dx + dy * dy <= hitR * hitR
        }

        fun isInsideRightStickArea(pt: Offset, radiusMultiplier: Float = 1.25f): Boolean {
            if (!profile.showRightStick) return false
            val dx = pt.x - rects.rightStickCenter.x
            val dy = pt.y - rects.rightStickCenter.y
            val hitR = rects.rightStickRadius * radiusMultiplier
            return dx * dx + dy * dy <= hitR * hitR
        }

        fun dispatchQuickActionAt(pt: Offset): QuickActionId? {
            for ((id, rect) in quickBounds) {
                if (rect.contains(pt)) {
                    quickCallbacks[id]?.invoke()
                    return id
                }
            }
            return null
        }

        // Multi-touch surface capturing all physical-style virtual buttons
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(alpha)
                .pointerInteropFilter { ev ->
                    val action = ev.actionMasked
                    val idx = ev.actionIndex
                    var changed = false
                    when (action) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                            val pid = ev.getPointerId(idx)
                            val pt = Offset(ev.getX(idx), ev.getY(idx))
                            val quickId = dispatchQuickActionAt(pt)
                            if (quickId != null) {
                                pointerQuickButtons[pid] = quickId
                            } else if (!hideGameplayControls) {
                                if (stickPointerId == -1 && isFloatingStickMode &&
                                    ((!profile.leftHandedMirror && pt.x < viewportW * 0.48f) || (profile.leftHandedMirror && pt.x > viewportW * 0.52f)) &&
                                    pt.y > (if (isPortraitLayout) viewportH * 0.46f else viewportH * 0.24f) &&
                                    resolveNonDpadMaskAt(pt) == 0 && resolveTurboMaskAt(pt) == 0
                                ) {
                                    stickPointerId = pid
                                    floatingAnchor = pt
                                    updateStickDisplacement(0f, 0f)
                                } else if (stickPointerId == -1 && !isFloatingStickMode && isInsideDpadArea(pt, 1.25f)) {
                                    stickPointerId = pid
                                    val dx = pt.x - rects.dpadCenter.x
                                    val dy = pt.y - rects.dpadCenter.y
                                    updateStickDisplacement(dx, dy)
                                    val dMask = resolveDirectionalMask(dx, dy)
                                    if (dMask != 0) {
                                        pointerButtons[pid] = dMask
                                        changed = true
                                    }
                                } else if (auxDpadPointerId == -1 && isInsideAuxDpadArea(pt, 1.25f)) {
                                    auxDpadPointerId = pid
                                    val dx = pt.x - rects.dpadAuxCenter.x
                                    val dy = pt.y - rects.dpadAuxCenter.y
                                    pointerButtons[pid] = resolveAuxDpadMask(dx, dy)
                                    changed = true
                                } else if (rightStickPointerId == -1 && isInsideRightStickArea(pt, 1.25f)) {
                                    rightStickPointerId = pid
                                    val dx = pt.x - rects.rightStickCenter.x
                                    val dy = pt.y - rects.rightStickCenter.y
                                    updateRightStickDisplacement(dx, dy)
                                    val (rm, rtm) = resolveRightStickKeyMasks(dx, dy)
                                    if (rm != 0) pointerButtons[pid] = rm
                                    if (rtm != 0) pointerTurboButtons[pid] = rtm
                                    changed = true
                                } else {
                                    val mask = resolveNonDpadMaskAt(pt)
                                    if (mask != 0) {
                                        pointerButtons[pid] = mask
                                        changed = true
                                    } else {
                                        val tMask = resolveTurboMaskAt(pt)
                                        if (tMask != 0) {
                                            pointerTurboButtons[pid] = tMask
                                            changed = true
                                        }
                                    }
                                }
                            }
                        }
                        MotionEvent.ACTION_MOVE -> {
                            for (i in 0 until ev.pointerCount) {
                                val pid = ev.getPointerId(i)
                                if (pid in pointerQuickButtons || hideGameplayControls) continue
                                val pt = Offset(ev.getX(i), ev.getY(i))
                                if (pid == stickPointerId) {
                                    val stickCenter = if (isFloatingStickMode) (floatingAnchor ?: rects.dpadCenter) else rects.dpadCenter
                                    val dx = pt.x - stickCenter.x
                                    val dy = pt.y - stickCenter.y
                                    if (useStickOrLever || isInsideDpadArea(pt, 1.32f)) {
                                        updateStickDisplacement(dx, dy)
                                        val mask = resolveDirectionalMask(dx, dy)
                                        val prev = pointerButtons[pid] ?: 0
                                        if (mask != prev) {
                                            if (mask == 0) pointerButtons.remove(pid) else pointerButtons[pid] = mask
                                            changed = true
                                        }
                                    } else {
                                        stickPointerId = -1
                                        floatingAnchor = null
                                        stickDx = 0f
                                        stickDy = 0f
                                        onAnalogStickChanged(0f, 0f)
                                        val mask = resolveNonDpadMaskAt(pt)
                                        val prev = pointerButtons[pid] ?: 0
                                        if (mask != prev) {
                                            if (mask == 0) pointerButtons.remove(pid) else pointerButtons[pid] = mask
                                            changed = true
                                        }
                                    }
                                } else if (pid == auxDpadPointerId) {
                                    val dx = pt.x - rects.dpadAuxCenter.x
                                    val dy = pt.y - rects.dpadAuxCenter.y
                                    if (isInsideAuxDpadArea(pt, 1.32f)) {
                                        val mask = resolveAuxDpadMask(dx, dy)
                                        val prev = pointerButtons[pid] ?: 0
                                        if (mask != prev) {
                                            if (mask == 0) pointerButtons.remove(pid) else pointerButtons[pid] = mask
                                            changed = true
                                        }
                                    } else {
                                        auxDpadPointerId = -1
                                        if (pointerButtons.remove(pid) != null) changed = true
                                    }
                                } else if (pid == rightStickPointerId) {
                                    val dx = pt.x - rects.rightStickCenter.x
                                    val dy = pt.y - rects.rightStickCenter.y
                                    updateRightStickDisplacement(dx, dy)
                                    val (rm, rtm) = resolveRightStickKeyMasks(dx, dy)
                                    val prevRm = pointerButtons[pid] ?: 0
                                    if (rm != prevRm) {
                                        if (rm == 0) pointerButtons.remove(pid) else pointerButtons[pid] = rm
                                        changed = true
                                    }
                                    val prevRtm = pointerTurboButtons[pid] ?: 0
                                    if (rtm != prevRtm) {
                                        if (rtm == 0) pointerTurboButtons.remove(pid) else pointerTurboButtons[pid] = rtm
                                        changed = true
                                    }
                                } else if (stickPointerId == -1 && !isFloatingStickMode && isInsideDpadArea(pt, 1.25f)) {
                                    stickPointerId = pid
                                    val dx = pt.x - rects.dpadCenter.x
                                    val dy = pt.y - rects.dpadCenter.y
                                    updateStickDisplacement(dx, dy)
                                    val mask = resolveDirectionalMask(dx, dy)
                                    val prev = pointerButtons[pid] ?: 0
                                    if (mask != prev) {
                                        pointerButtons[pid] = mask
                                        changed = true
                                    }
                                } else {
                                    val mask = resolveNonDpadMaskAt(pt)
                                    val prev = pointerButtons[pid] ?: 0
                                    if (mask != prev) {
                                        if (mask == 0) pointerButtons.remove(pid) else pointerButtons[pid] = mask
                                        changed = true
                                    }
                                    val tMask = if (mask == 0) resolveTurboMaskAt(pt) else 0
                                    val prevTurbo = pointerTurboButtons[pid] ?: 0
                                    if (tMask != prevTurbo) {
                                        if (tMask == 0) pointerTurboButtons.remove(pid) else pointerTurboButtons[pid] = tMask
                                        changed = true
                                    }
                                }
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                            val pid = ev.getPointerId(idx)
                            pointerQuickButtons.remove(pid)
                            if (pid == stickPointerId) {
                                stickPointerId = -1
                                floatingAnchor = null
                                stickDx = 0f
                                stickDy = 0f
                                onAnalogStickChanged(0f, 0f)
                            }
                            if (pid == auxDpadPointerId) {
                                auxDpadPointerId = -1
                            }
                            if (pid == rightStickPointerId) {
                                rightStickPointerId = -1
                                rightStickDx = 0f
                                rightStickDy = 0f
                                rightStickHotkeyDir = 0
                            }
                            if (pointerButtons.remove(pid) != null) changed = true
                            if (pointerTurboButtons.remove(pid) != null) changed = true
                        }
                        MotionEvent.ACTION_CANCEL -> {
                            pointerQuickButtons.clear()
                            stickPointerId = -1
                            floatingAnchor = null
                            stickDx = 0f
                            stickDy = 0f
                            onAnalogStickChanged(0f, 0f)
                            auxDpadPointerId = -1
                            rightStickPointerId = -1
                            rightStickDx = 0f
                            rightStickDy = 0f
                            rightStickHotkeyDir = 0
                            if (pointerButtons.isNotEmpty()) {
                                pointerButtons.clear()
                                changed = true
                            }
                            if (pointerTurboButtons.isNotEmpty()) {
                                pointerTurboButtons.clear()
                                changed = true
                            }
                        }
                    }
                    if (changed) {
                        var combined = 0
                        for (m in pointerButtons.values) combined = combined or m
                        val p2Start = (combined and VIRTUAL_KEY_2P_START) != 0
                        val p1Combined = combined and VIRTUAL_KEY_2P_START.inv()
                        if (p2Start != activePlayer2Start) {
                            if (p2Start) triggerHapticTick(vibrator, profile.hapticsEnabled)
                            activePlayer2Start = p2Start
                            onPlayer2StartChanged(p2Start)
                        }
                        val prevCombined = activeTouchMask
                        if (p1Combined != prevCombined) {
                            val newlyPressed = p1Combined and prevCombined.inv()
                            if (newlyPressed != 0) {
                                triggerHapticTick(vibrator, profile.hapticsEnabled)
                            }
                            activeTouchMask = p1Combined
                            onKeyMaskChanged(p1Combined)
                        }
                        var combinedTurbo = 0
                        for (m in pointerTurboButtons.values) combinedTurbo = combinedTurbo or m
                        if (combinedTurbo != activeTurboMask) {
                            if ((combinedTurbo and activeTurboMask.inv()) != 0) {
                                triggerHapticTick(vibrator, profile.hapticsEnabled)
                            }
                            activeTurboMask = combinedTurbo
                            onTurboMaskChanged(combinedTurbo)
                        }
                    }
                    pointerButtons.isNotEmpty() || pointerTurboButtons.isNotEmpty() || stickPointerId != -1 || auxDpadPointerId != -1 || rightStickPointerId != -1 || pointerQuickButtons.isNotEmpty()
                },
        ) {
            val gameplayAlpha by animateFloatAsState(
                targetValue = if (hideGameplayControls) 0f else 1f,
                animationSpec = tween(200),
                label = "gameplayOverlayFade",
            )
            if (gameplayAlpha > 0.01f) {
            Box(modifier = Modifier.fillMaxSize().alpha(gameplayAlpha)) {
            if (profile.showDpad) {
                if (isFloatingStickMode) {
                    floatingAnchor?.let { anchor ->
                        ModernAnalogStick(
                            center = anchor,
                            isArcadeLever = isArcadeSystem,
                            radius = rects.dpadRadius,
                            stickDxProvider = stickDxProvider,
                            stickDyProvider = stickDyProvider,
                            style = style,
                            touchMaskProvider = touchMaskProvider,
                            stickStyle = profile.stickStyle,
                        )
                    }
                } else if (useStickOrLever) {
                    ModernAnalogStick(
                        center = rects.dpadCenter,
                        isArcadeLever = isArcadeSystem,
                        radius = rects.dpadRadius,
                        stickDxProvider = stickDxProvider,
                        stickDyProvider = stickDyProvider,
                        style = style,
                        touchMaskProvider = touchMaskProvider,
                        stickStyle = profile.stickStyle,
                    )
                    if (rects.dpadAuxRadius > 0f) {
                        Modern3DDpad(
                            center = rects.dpadAuxCenter,
                            radius = rects.dpadAuxRadius,
                            style = style,
                            touchMaskProvider = touchMaskProvider,
                        )
                    }
                } else {
                    Modern3DDpad(
                        center = rects.dpadCenter,
                        radius = rects.dpadRadius,
                        style = style,
                        touchMaskProvider = touchMaskProvider,
                    )
                }
            }

            if (profile.showRightStick) {
                val rBadge = when (rightStickMapping) {
                    RightStickMapping.DPAD -> "D"
                    RightStickMapping.AB_LR -> "R"
                    RightStickMapping.TURBO_AB -> "T"
                    RightStickMapping.HOTKEYS -> "H"
                }
                ModernAnalogStick(
                    center = rects.rightStickCenter,
                    radius = rects.rightStickRadius,
                    stickDxProvider = rightStickDxProvider,
                    stickDyProvider = rightStickDyProvider,
                    style = style,
                    touchMaskProvider = touchMaskProvider,
                        stickStyle = profile.stickStyle,
                    centerBadge = rBadge,
                )
            }

            if (profile.showABButtons) {
                ConcaveCircleButton(
                    label = "B",
                    center = rects.btnBCenter,
                    radius = rects.btnBRadius,
                    topColor = style.btnBTop,
                    bottomColor = style.btnBBottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_B,
                    touchMaskProvider = touchMaskProvider,
                    overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["B"]),
                )
                ConcaveCircleButton(
                    label = "A",
                    center = rects.btnACenter,
                    radius = rects.btnARadius,
                    topColor = style.btnATop,
                    bottomColor = style.btnABottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_A,
                    touchMaskProvider = touchMaskProvider,
                    overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["A"]),
                )
                if ((isDreamcast || isArcadeSystem) && rects.btnXRadius > 0f) {
                    ConcaveCircleButton(
                        label = "X",
                        center = rects.btnXCenter,
                        radius = rects.btnXRadius,
                        topColor = style.shoulderTop,
                        bottomColor = style.shoulderBottom,
                        borderGlow = style.glow,
                        textColor = style.labelColor,
                        keyBit = NativeCore.KEY_X,
                        touchMaskProvider = touchMaskProvider,
                    overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["X"]),
                    )
                    ConcaveCircleButton(
                        label = "Y",
                        center = rects.btnYCenter,
                        radius = rects.btnYRadius,
                        topColor = style.btnATop.copy(alpha = 0.92f),
                        bottomColor = style.btnABottom.copy(alpha = 0.92f),
                        borderGlow = style.glow,
                        textColor = style.labelColor,
                        keyBit = NativeCore.KEY_Y,
                        touchMaskProvider = touchMaskProvider,
                    overrideIcon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["Y"]),
                    )
                }
                if (isArcadeSystem && rects.btnCRadius > 0f) {
                    ConcaveCircleButton(
                        label = "C",
                        center = rects.btnCCenter,
                        radius = rects.btnCRadius,
                        topColor = style.btnBTop.copy(alpha = 0.92f),
                        bottomColor = style.btnBBottom.copy(alpha = 0.92f),
                        borderGlow = style.glow,
                        textColor = style.labelColor,
                        keyBit = NativeCore.KEY_C,
                        touchMaskProvider = touchMaskProvider,
                    )
                    if (rects.btnZRadius > 0f) {
                        ConcaveCircleButton(
                            label = "Z",
                            center = rects.btnZCenter,
                            radius = rects.btnZRadius,
                            topColor = style.shoulderTop.copy(alpha = 0.92f),
                            bottomColor = style.shoulderBottom.copy(alpha = 0.92f),
                            borderGlow = style.glow,
                            textColor = style.labelColor,
                            keyBit = NativeCore.KEY_Z,
                            touchMaskProvider = touchMaskProvider,
                        )
                    }
                }
            }

            if (profile.showTurboButtons) {
                ConcaveCircleButton(
                    label = "TB",
                    center = rects.turboBCenter,
                    radius = rects.turboBRadius,
                    topColor = style.btnBTop.copy(alpha = 0.88f),
                    bottomColor = style.btnBBottom.copy(alpha = 0.88f),
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_B,
                    touchMaskProvider = turboMaskProvider,
                )
                ConcaveCircleButton(
                    label = "TA",
                    center = rects.turboACenter,
                    radius = rects.turboARadius,
                    topColor = style.btnATop.copy(alpha = 0.88f),
                    bottomColor = style.btnABottom.copy(alpha = 0.88f),
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_A,
                    touchMaskProvider = turboMaskProvider,
                )
            }

            if (profile.showStartSelect && !isVmu) {
                if (isDreamcast) {
                    PillButton(
                        label = "DISC",
                        center = rects.selectCenter,
                        widthPx = rects.selectW,
                        heightPx = rects.selectH,
                        bgColor = style.pillBg,
                        borderColor = style.dpadBorder,
                        glowColor = style.glow,
                        textColor = style.labelColor,
                        keyBit = NativeCore.KEY_DISC_NEXT,
                        touchMaskProvider = touchMaskProvider,
                    )
                } else if (isArcadeSystem) {
                    PillButton(
                        label = "2P",
                        center = rects.selectCenter,
                        widthPx = rects.selectW,
                        heightPx = rects.selectH,
                        bgColor = style.pillBg,
                        borderColor = style.dpadBorder,
                        glowColor = Color(0xFF10B981),
                        textColor = style.labelColor,
                        keyBit = VIRTUAL_KEY_2P_START,
                        touchMaskProvider = { if (activePlayer2Start) VIRTUAL_KEY_2P_START else 0 },
                    )
                }
                PillButton(
                    label = if (isArcadeSystem) "1P" else "START",
                    center = rects.startCenter,
                    widthPx = rects.startW,
                    heightPx = rects.startH,
                    bgColor = style.pillBg,
                    borderColor = style.dpadBorder,
                    glowColor = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_START,
                    touchMaskProvider = touchMaskProvider,
                )
            }

            if (showPlatActions && leftActionBit != 0) {
                ShoulderButton(
                    label = leftActionLabel,
                    isLeft = true,
                    center = rects.shoulderLCenter,
                    widthPx = rects.shoulderLW,
                    heightPx = rects.shoulderLH,
                    topColor = style.shoulderTop,
                    bottomColor = style.shoulderBottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = leftActionBit,
                    touchMaskProvider = touchMaskProvider,
                )
            }
            if (showPlatActions && rightActionBit != 0) {
                ShoulderButton(
                    label = rightActionLabel,
                    isLeft = false,
                    center = rects.shoulderRCenter,
                    widthPx = rects.shoulderRW,
                    heightPx = rects.shoulderRH,
                    topColor = style.shoulderTop,
                    bottomColor = style.shoulderBottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = rightActionBit,
                    touchMaskProvider = touchMaskProvider,
                )
            }
            if (showPlatActions && isArcadeSystem && rects.testW > 0f) {
                ShoulderButton(
                    label = "TEST",
                    isLeft = true,
                    center = rects.testCenter,
                    widthPx = rects.testW,
                    heightPx = rects.testH,
                    topColor = style.shoulderTop,
                    bottomColor = style.shoulderBottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_TEST,
                    touchMaskProvider = touchMaskProvider,
                )
                ShoulderButton(
                    label = "SERV",
                    isLeft = false,
                    center = rects.serviceCenter,
                    widthPx = rects.serviceW,
                    heightPx = rects.serviceH,
                    topColor = style.shoulderTop,
                    bottomColor = style.shoulderBottom,
                    borderGlow = style.glow,
                    textColor = style.labelColor,
                    keyBit = NativeCore.KEY_SERVICE,
                    touchMaskProvider = touchMaskProvider,
                )
            }
            }
            }
        }

        // Unified Portrait Full-Width Rectangular DockBar + Landscape Symmetric 2x2 Wing Hotkeys Grid
        quickBounds.clear()
        quickCallbacks.clear()
        val showAnyQuick = profile.showQuickStrip || isArcadeSystem
        val hotkeyScale = (profile.scalePercent.coerceIn(70, 140) / 100f)
        val desiredBtnDp = (46.dp * hotkeyScale).coerceIn(38.dp, 54.dp)
        val symmetricBtnDp = minOf(desiredBtnDp, 48.dp).coerceIn(36.dp, 54.dp)
        val controlsTopPx = remember(system, profile, rects) {
            computeDreamPortraitControlsTopPx(system, profile, rects)
        }
        val dockBarRect = remember(screenRect, controlsTopPx, viewportW, viewportH, safeLeftPx, safeTopPx, safeRightPx, densityPx) {
            computeDreamPortraitDockRect(
                screenRect = screenRect,
                controlsTopPx = controlsTopPx,
                viewportW = viewportW,
                viewportH = viewportH,
                safeLeftPx = safeLeftPx,
                safeTopPx = safeTopPx,
                safeRightPx = safeRightPx,
                densityPx = densityPx,
            )
        }
        val toggleStickMode: () -> Unit = {
            triggerHapticTick(vibrator, profile.hapticsEnabled)
            val nextMode = if (isArcadeSystem) {
                if (leftMode == LeftControlMode.FLOATING_STICK) LeftControlMode.STICK else LeftControlMode.FLOATING_STICK
            } else {
                when (leftMode) {
                    LeftControlMode.DPAD -> LeftControlMode.STICK
                    LeftControlMode.STICK -> LeftControlMode.FLOATING_STICK
                    LeftControlMode.FLOATING_STICK -> LeftControlMode.DPAD
                }
            }
            DreamPrefs.saveOverlayProfile(
                system,
                profile.copy(
                    leftControlMode = nextMode.key,
                    useAnalogStick = isArcadeSystem || nextMode != LeftControlMode.DPAD,
                ),
            )
        }
        val toggleLeftHanded: () -> Unit = {
            triggerHapticTick(vibrator, profile.hapticsEnabled)
            DreamPrefs.saveOverlayProfile(system, profile.copy(leftHandedMirror = !profile.leftHandedMirror))
        }

        val crimsonAccent = Color(0xFFEF4444)
        val stickModeIcon = when (leftMode) {
            LeftControlMode.FLOATING_STICK -> Icons.Filled.ControlCamera
            LeftControlMode.STICK -> Icons.Filled.SportsEsports
            LeftControlMode.DPAD -> Icons.Filled.Gamepad
        }
        val a11yMenuDesc = stringResource(R.string.a11y_hotkey_menu)
        val a11ySaveDesc = stringResource(R.string.a11y_hotkey_save)
        val a11yLoadDesc = stringResource(R.string.a11y_hotkey_load)
        val a11yFfDesc = stringResource(R.string.a11y_hotkey_ff)
        val a11yRewindDesc = stringResource(R.string.a11y_hotkey_rewind)
        val a11yScreenshotDesc = stringResource(R.string.a11y_hotkey_screenshot)
        val a11yModeDesc = stringResource(R.string.a11y_hotkey_mode)
        val a11ySwapDesc = stringResource(R.string.a11y_hotkey_swap)

        val portraitSlots = listOfNotNull(
            "MENU".takeIf { profile.showMenuBtn || !showAnyQuick },
            "QUICK_SAVE".takeIf { showAnyQuick && profile.showQuickSaveBtn },
            "QUICK_LOAD".takeIf { showAnyQuick && profile.showQuickLoadBtn },
            "FAST_FORWARD".takeIf { showAnyQuick && profile.showFastForwardBtn },
            "REWIND".takeIf { showAnyQuick && profile.showRewindBtn },
            "SCREENSHOT".takeIf { showAnyQuick && profile.showScreenshotBtn },
            "MODE".takeIf { showAnyQuick },
            "SWAP".takeIf { showAnyQuick },
        ).take(8).toSet()

        if (isPortraitLayout) {
            // PortraitDockBar: full-width edge-to-edge rectangular bar strictly BELOW gameRect.bottom (STORM NES / SNES standard)
            val dockWDp = with(density) { dockBarRect.width.toDp() }
            val dockHDp = with(density) { dockBarRect.height.toDp() }
            val portraitCount = (
                (if (profile.showMenuBtn || !showAnyQuick) 1 else 0) +
                    (if (showAnyQuick && profile.showQuickSaveBtn) 1 else 0) +
                    (if (showAnyQuick && profile.showQuickLoadBtn) 1 else 0) +
                    (if (showAnyQuick && profile.showFastForwardBtn) 1 else 0) +
                    (if (showAnyQuick && profile.showRewindBtn) 1 else 0) +
                    (if (showAnyQuick && profile.showScreenshotBtn) 1 else 0) +
                    (if (showAnyQuick) 2 else 0)
                ).coerceIn(1, 8)
            val availW = (dockWDp - 16.dp).coerceAtLeast(80.dp)
            val desiredGap = (6.dp * hotkeyScale).coerceIn(4.dp, 8.dp)
            val desiredPortBtn = (34.dp * hotkeyScale).coerceIn(28.dp, 38.dp)
            val portGap = if (portraitCount <= 1) 0.dp else ((availW - desiredPortBtn * portraitCount) / (portraitCount - 1)).coerceIn(4.dp, desiredGap)
            val maxFitPortBtn = if (portraitCount <= 1) availW else (availW - portGap * (portraitCount - 1)) / portraitCount
            val portBtnDp = if (maxFitPortBtn >= 28.dp) minOf(desiredPortBtn, maxFitPortBtn).coerceIn(28.dp, 38.dp) else maxFitPortBtn.coerceAtLeast(22.dp)

            Row(
                modifier = Modifier
                    .offset { IntOffset(dockBarRect.left.roundToInt(), dockBarRect.top.roundToInt()) }
                    .size(dockWDp, dockHDp)
                    .background(Color(0xEB0B0F1A))
                    .drawBehind {
                        val strokePx = 0.8.dp.toPx()
                        val hairline = crimsonAccent.copy(alpha = 0.34f)
                        drawRect(color = hairline, topLeft = Offset.Zero, size = Size(size.width, strokePx))
                        drawRect(color = hairline, topLeft = Offset(0f, size.height - strokePx), size = Size(size.width, strokePx))
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .alpha(alpha.coerceIn(0.55f, 1.0f)),
                horizontalArrangement = Arrangement.spacedBy(portGap, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if ("MENU" in portraitSlots) {
                    StormDrawerIconButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["MENU"]) ?: Icons.Filled.Menu,
                        accent = Color.White,
                        borderGlow = crimsonAccent,
                        active = false,
                        sizeDp = portBtnDp,
                        contentDescription = a11yMenuDesc,
                        onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onOpenMenu() },
                    )
                }
                if ("QUICK_SAVE" in portraitSlots) {
                    StormDrawerIconButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["QUICK_SAVE"]) ?: Icons.Filled.Save,
                        accent = Color(0xFF38BDF8),
                        borderGlow = crimsonAccent,
                        active = false,
                        sizeDp = portBtnDp,
                        contentDescription = a11ySaveDesc,
                        onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onQuickSave() },
                    )
                }
                if ("QUICK_LOAD" in portraitSlots) {
                    StormDrawerIconButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["QUICK_LOAD"]) ?: Icons.Filled.Upload,
                        accent = Color(0xFFA855F7),
                        borderGlow = crimsonAccent,
                        active = false,
                        sizeDp = portBtnDp,
                        contentDescription = a11yLoadDesc,
                        onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onQuickLoad() },
                    )
                }
                if ("FAST_FORWARD" in portraitSlots) {
                    StormSpeedHotkeyDrawerButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["FAST_FORWARD"]) ?: Icons.Filled.FastForward,
                        accent = crimsonAccent,
                        borderGlow = crimsonAccent,
                        active = fastForwardActive || ffRadialState.visible,
                        sizeDp = portBtnDp,
                        contentDescription = a11yFfDesc,
                        onAnchorUpdated = { ffButtonAnchor = it },
                        onSetActive = { active ->
                            triggerHapticTick(vibrator, profile.hapticsEnabled)
                            if (onSetFastForwardActive != null) {
                                onSetFastForwardActive(active)
                            } else if (active != fastForwardActive) {
                                onToggleFastForward()
                            }
                        },
                        onOpenRadialWheel = {
                            triggerHapticTick(vibrator, profile.hapticsEnabled)
                            val anchor = if (ffButtonAnchor != Offset.Zero) ffButtonAnchor else Offset(viewportW * 0.5f, dockBarRect.bottom + 40f)
                            ffRadialState.openFromDoubleTap(anchor)
                        },
                        onRadialDrag = { rootPt ->
                            ffRadialState.updateDragPointer(rootPt, wheelRadiusPx) { triggerHapticTick(vibrator, profile.hapticsEnabled) }
                        },
                        onRadialRelease = {
                            ffRadialState.finishDragRelease { speed ->
                                triggerHapticTick(vibrator, profile.hapticsEnabled)
                                onSelectFastForwardSpeed(speed)
                            }
                        },
                    )
                }
                if ("REWIND" in portraitSlots) {
                    StormSpeedHotkeyDrawerButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["REWIND"]) ?: Icons.Filled.History,
                        accent = Color(0xFFA855F7),
                        borderGlow = crimsonAccent,
                        activeGlow = Color(0xFF00E5FF),
                        active = rewindActive || rwRadialState.visible,
                        sizeDp = portBtnDp,
                        contentDescription = a11yRewindDesc,
                        onAnchorUpdated = { rwButtonAnchor = it },
                        onSetActive = { active ->
                            triggerHapticTick(vibrator, profile.hapticsEnabled)
                            if (onSetRewindActive != null) {
                                onSetRewindActive(active)
                            } else if (active) {
                                onRewindTap()
                            }
                        },
                        onOpenRadialWheel = {
                            triggerHapticTick(vibrator, profile.hapticsEnabled)
                            val anchor = if (rwButtonAnchor != Offset.Zero) rwButtonAnchor else Offset(viewportW * 0.5f, dockBarRect.bottom + 40f)
                            rwRadialState.openFromDoubleTap(anchor)
                        },
                        onRadialDrag = { rootPt ->
                            rwRadialState.updateDragPointer(rootPt, wheelRadiusPx) { triggerHapticTick(vibrator, profile.hapticsEnabled) }
                        },
                        onRadialRelease = {
                            rwRadialState.finishDragRelease { speed ->
                                triggerHapticTick(vibrator, profile.hapticsEnabled)
                                onSelectRewindSpeed(speed)
                            }
                        },
                    )
                }
                if ("SCREENSHOT" in portraitSlots) {
                    StormDrawerIconButton(
                        icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["SCREENSHOT"]) ?: Icons.Filled.CameraAlt,
                        accent = Color(0xFF00E5FF),
                        borderGlow = crimsonAccent,
                        active = false,
                        sizeDp = portBtnDp,
                        contentDescription = a11yScreenshotDesc,
                        onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onTakeScreenshot() },
                    )
                }
                if ("MODE" in portraitSlots) {
                    StormDrawerIconButton(
                        icon = stickModeIcon,
                        accent = crimsonAccent,
                        borderGlow = crimsonAccent,
                        active = if (isArcadeSystem) leftMode == LeftControlMode.FLOATING_STICK else leftMode != LeftControlMode.DPAD,
                        sizeDp = portBtnDp,
                        contentDescription = a11yModeDesc,
                        onClick = toggleStickMode,
                    )
                }
                if ("SWAP" in portraitSlots) {
                    StormDrawerIconButton(
                        icon = Icons.Filled.SwapHoriz,
                        accent = crimsonAccent,
                        borderGlow = crimsonAccent,
                        active = profile.leftHandedMirror,
                        sizeDp = portBtnDp,
                        contentDescription = a11ySwapDesc,
                        onClick = toggleLeftHanded,
                    )
                }
            }
        } else {
            // LandscapeWingHotkeysGrid: Symmetric 2x2 top-left and top-right wings (>= 44dp base, 0 platform overlap)
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp)
                    .padding(top = 6.dp)
                    .alpha(alpha.coerceIn(0.55f, 1.0f)),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if ("MENU" in portraitSlots) {
                        StormDrawerIconButton(
                            icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["MENU"]) ?: Icons.Filled.Menu,
                            accent = Color.White,
                            borderGlow = crimsonAccent,
                            active = false,
                            sizeDp = symmetricBtnDp,
                            contentDescription = a11yMenuDesc,
                            onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onOpenMenu() },
                        )
                    }
                    if ("QUICK_SAVE" in portraitSlots) {
                        StormDrawerIconButton(
                            icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["QUICK_SAVE"]) ?: Icons.Filled.Save,
                            accent = Color(0xFF38BDF8),
                            borderGlow = crimsonAccent,
                            active = false,
                            sizeDp = symmetricBtnDp,
                            contentDescription = a11ySaveDesc,
                            onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onQuickSave() },
                        )
                    }
                }
                if (showAnyQuick) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (profile.showQuickLoadBtn) {
                            StormDrawerIconButton(
                                icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["QUICK_LOAD"]) ?: Icons.Filled.Upload,
                                accent = Color(0xFFA855F7),
                                borderGlow = crimsonAccent,
                                active = false,
                                sizeDp = symmetricBtnDp,
                                contentDescription = a11yLoadDesc,
                                onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onQuickLoad() },
                            )
                        }
                        if (profile.showFastForwardBtn) {
                            StormSpeedHotkeyDrawerButton(
                                icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["FAST_FORWARD"]) ?: Icons.Filled.FastForward,
                                accent = crimsonAccent,
                                borderGlow = crimsonAccent,
                                active = fastForwardActive || ffRadialState.visible,
                                sizeDp = symmetricBtnDp,
                                contentDescription = a11yFfDesc,
                                onAnchorUpdated = { ffButtonAnchor = it },
                                onSetActive = { active ->
                                    triggerHapticTick(vibrator, profile.hapticsEnabled)
                                    if (onSetFastForwardActive != null) {
                                        onSetFastForwardActive(active)
                                    } else if (active != fastForwardActive) {
                                        onToggleFastForward()
                                    }
                                },
                                onOpenRadialWheel = {
                                    triggerHapticTick(vibrator, profile.hapticsEnabled)
                                    val anchor = if (ffButtonAnchor != Offset.Zero) ffButtonAnchor else Offset(viewportW * 0.12f, viewportH * 0.25f)
                                    ffRadialState.openFromDoubleTap(anchor)
                                },
                                onRadialDrag = { rootPt ->
                                    ffRadialState.updateDragPointer(rootPt, wheelRadiusPx) { triggerHapticTick(vibrator, profile.hapticsEnabled) }
                                },
                                onRadialRelease = {
                                    ffRadialState.finishDragRelease { speed ->
                                        triggerHapticTick(vibrator, profile.hapticsEnabled)
                                        onSelectFastForwardSpeed(speed)
                                    }
                                },
                            )
                        }
                    }
                }
            }
            if (showAnyQuick) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp)
                        .padding(top = 6.dp)
                        .alpha(alpha.coerceIn(0.55f, 1.0f)),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (profile.showRewindBtn) {
                            StormSpeedHotkeyDrawerButton(
                                icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["REWIND"]) ?: Icons.Filled.History,
                                accent = Color(0xFFA855F7),
                                borderGlow = crimsonAccent,
                                activeGlow = Color(0xFF00E5FF),
                                active = rewindActive || rwRadialState.visible,
                                sizeDp = symmetricBtnDp,
                                contentDescription = a11yRewindDesc,
                                onAnchorUpdated = { rwButtonAnchor = it },
                                onSetActive = { active ->
                                    triggerHapticTick(vibrator, profile.hapticsEnabled)
                                    if (onSetRewindActive != null) {
                                        onSetRewindActive(active)
                                    } else if (active) {
                                        onRewindTap()
                                    }
                                },
                                onOpenRadialWheel = {
                                    triggerHapticTick(vibrator, profile.hapticsEnabled)
                                    val anchor = if (rwButtonAnchor != Offset.Zero) rwButtonAnchor else Offset(viewportW * 0.88f, viewportH * 0.25f)
                                    rwRadialState.openFromDoubleTap(anchor)
                                },
                                onRadialDrag = { rootPt ->
                                    rwRadialState.updateDragPointer(rootPt, wheelRadiusPx) { triggerHapticTick(vibrator, profile.hapticsEnabled) }
                                },
                                onRadialRelease = {
                                    rwRadialState.finishDragRelease { speed ->
                                        triggerHapticTick(vibrator, profile.hapticsEnabled)
                                        onSelectRewindSpeed(speed)
                                    }
                                },
                            )
                        }
                        if (profile.showScreenshotBtn) {
                            StormDrawerIconButton(
                                icon = OverlayCustomizationKit.resolveIcon(profile.buttonIconOverrides["SCREENSHOT"]) ?: Icons.Filled.CameraAlt,
                                accent = Color(0xFF00E5FF),
                                borderGlow = crimsonAccent,
                                active = false,
                                sizeDp = symmetricBtnDp,
                                contentDescription = a11yScreenshotDesc,
                                onClick = { triggerHapticTick(vibrator, profile.hapticsEnabled); onTakeScreenshot() },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StormDrawerIconButton(
                            icon = stickModeIcon,
                            accent = crimsonAccent,
                            borderGlow = crimsonAccent,
                            active = if (isArcadeSystem) leftMode == LeftControlMode.FLOATING_STICK else leftMode != LeftControlMode.DPAD,
                            sizeDp = symmetricBtnDp,
                            contentDescription = a11yModeDesc,
                            onClick = toggleStickMode,
                        )
                        StormDrawerIconButton(
                            icon = Icons.Filled.SwapHoriz,
                            accent = crimsonAccent,
                            borderGlow = crimsonAccent,
                            active = profile.leftHandedMirror,
                            sizeDp = symmetricBtnDp,
                            contentDescription = a11ySwapDesc,
                            onClick = toggleLeftHanded,
                        )
                    }
                }
            }
        }

        StormFastForwardRadialMenu(
            state = ffRadialState,
            currentSpeed = fastForwardSpeed,
            accentColor = crimsonAccent,
            viewportW = viewportW,
            viewportH = viewportH,
            safeLeftPx = safeLeftPx,
            safeTopPx = safeTopPx,
            safeRightPx = safeRightPx,
            safeBottomPx = safeBottomPx,
            onSelectSpeed = { speed ->
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                onSelectFastForwardSpeed(speed)
            },
        )
        StormRewindRadialMenu(
            state = rwRadialState,
            currentSpeed = rewindSpeed,
            accentColor = Color(0xFF00E5FF),
            viewportW = viewportW,
            viewportH = viewportH,
            safeLeftPx = safeLeftPx,
            safeTopPx = safeTopPx,
            safeRightPx = safeRightPx,
            safeBottomPx = safeBottomPx,
            onSelectSpeed = { speed ->
                triggerHapticTick(vibrator, profile.hapticsEnabled)
                onSelectRewindSpeed(speed)
            },
        )
    }
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StormDrawerIconButton(
    icon: ImageVector,
    accent: Color,
    borderGlow: Color,
    active: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    sizeDp: androidx.compose.ui.unit.Dp = 42.dp,
    pulseWhenActive: Boolean = false,
    contentDescription: String? = null,
) {
    val shape = CircleShape
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val highlighted = active || isPressed
    val activeAccent = lerp(borderGlow, accent, 0.35f)
    val idleBg = Color(0xCC111827)
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) lerp(idleBg, activeAccent, 0.30f) else idleBg,
        animationSpec = tween(durationMillis = 220),
        label = "dreamHkBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) activeAccent else borderGlow.copy(alpha = 0.44f),
        animationSpec = tween(durationMillis = 220),
        label = "dreamHkBorder",
    )
    val tintColor by animateColorAsState(
        targetValue = if (highlighted) lerp(activeAccent, Color.White, 0.25f) else accent,
        animationSpec = tween(durationMillis = 220),
        label = "dreamHkTint",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "dreamHkGlow",
    )
    val scaleAnim by animateFloatAsState(
        targetValue = when {
            isPressed -> 1.08f
            active -> 1.05f
            else -> 1.0f
        },
        animationSpec = tween(durationMillis = 220),
        label = "dreamHkScale",
    )
    val pulseAlpha = if (active && pulseWhenActive) {
        val pulseTrans = rememberInfiniteTransition(label = "dreamHkPulse")
        val p by pulseTrans.animateFloat(
            initialValue = 0.48f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dreamHkPulsePhase",
        )
        p
    } else {
        1.0f
    }
    Box(
        modifier = modifier
            .size(sizeDp)
            .semantics {
                if (!contentDescription.isNullOrBlank()) {
                    this.contentDescription = contentDescription
                }
            }
            .graphicsLayer {
                scaleX = scaleAnim
                scaleY = scaleAnim
            }
            .drawBehind {
                if (glowAlpha > 0.01f) {
                    val haloR = size.minDimension * (0.68f + 0.14f * pulseAlpha)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(activeAccent.copy(alpha = 0.42f * glowAlpha * pulseAlpha), Color.Transparent),
                            center = center,
                            radius = haloR,
                        ),
                        radius = haloR,
                        center = center,
                    )
                }
            }
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (highlighted) 1.6.dp else 1.0.dp,
                color = borderColor,
                shape = shape,
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tintColor,
            modifier = Modifier.size((sizeDp * 0.52f).coerceIn(16.dp, 22.dp)),
        )
    }
}

@Composable
private fun StormSpeedHotkeyDrawerButton(
    icon: ImageVector,
    accent: Color,
    borderGlow: Color,
    active: Boolean,
    onAnchorUpdated: (Offset) -> Unit,
    onSetActive: (Boolean) -> Unit,
    onOpenRadialWheel: () -> Unit,
    onRadialDrag: (Offset) -> Unit,
    onRadialRelease: () -> Unit,
    modifier: Modifier = Modifier,
    sizeDp: androidx.compose.ui.unit.Dp = 42.dp,
    activeGlow: Color = borderGlow,
    contentDescription: String? = null,
) {
    val shape = CircleShape
    val controller = remember { SpeedHotkeyGestureController() }
    var pressToken by remember { mutableIntStateOf(0) }
    var isCurrentlyDown by remember { mutableStateOf(false) }
    var topLeftInRoot by remember { mutableStateOf(Offset.Zero) }

    val latestActive by rememberUpdatedState(active)
    val latestSetActive by rememberUpdatedState(onSetActive)
    val latestOpenRadial by rememberUpdatedState(onOpenRadialWheel)
    val latestRadialDrag by rememberUpdatedState(onRadialDrag)
    val latestRadialRelease by rememberUpdatedState(onRadialRelease)

    LaunchedEffect(pressToken, isCurrentlyDown) {
        if (isCurrentlyDown && pressToken > 0) {
            delay(SPEED_HOTKEY_HOLD_THRESHOLD_MS + 4L)
            controller.onHoldThresholdReached(SystemClock.uptimeMillis()) { en ->
                latestSetActive(en)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            controller.onCancel { en -> latestSetActive(en) }
        }
    }

    val highlighted = active || isCurrentlyDown
    val activeAccent = lerp(activeGlow, accent, 0.35f)
    val idleBg = Color(0xCC111827)
    val bgColor by animateColorAsState(
        targetValue = if (highlighted) lerp(idleBg, activeAccent, 0.30f) else idleBg,
        animationSpec = tween(durationMillis = 220),
        label = "dreamSpeedBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) activeAccent else borderGlow.copy(alpha = 0.44f),
        animationSpec = tween(durationMillis = 220),
        label = "dreamSpeedBorder",
    )
    val tintColor by animateColorAsState(
        targetValue = if (highlighted) lerp(activeAccent, Color.White, 0.25f) else accent,
        animationSpec = tween(durationMillis = 220),
        label = "dreamSpeedTint",
    )
    val scaleAnim by animateFloatAsState(
        targetValue = when {
            isCurrentlyDown -> 1.08f
            active -> 1.05f
            else -> 1.0f
        },
        animationSpec = tween(durationMillis = 220),
        label = "dreamSpeedScale",
    )
    val pulseAlpha = if (active) {
        val pulseTrans = rememberInfiniteTransition(label = "dreamSpeedPulse")
        val p by pulseTrans.animateFloat(
            initialValue = 0.48f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dreamSpeedPulsePhase",
        )
        p
    } else {
        1.0f
    }
    Box(
        modifier = modifier
            .size(sizeDp)
            .semantics {
                if (!contentDescription.isNullOrBlank()) {
                    this.contentDescription = contentDescription
                }
            }
            .graphicsLayer {
                scaleX = scaleAnim
                scaleY = scaleAnim
            }
            .drawBehind {
                if (highlighted) {
                    val haloR = size.minDimension * (0.68f + 0.14f * pulseAlpha)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(activeAccent.copy(alpha = 0.44f * pulseAlpha), Color.Transparent),
                            center = center,
                            radius = haloR,
                        ),
                        radius = haloR,
                        center = center,
                    )
                }
            }
            .onGloballyPositioned { coords ->
                topLeftInRoot = coords.positionInRoot()
                onAnchorUpdated(coords.boundsInRoot().center)
            }
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (highlighted) 1.6.dp else 1.0.dp,
                color = borderColor,
                shape = shape,
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val nowDown = SystemClock.uptimeMillis()
                    isCurrentlyDown = true
                    pressToken++
                    controller.onPressDown(
                        nowMs = nowDown,
                        currentActive = latestActive,
                        onSetActive = { en -> latestSetActive(en) },
                        onOpenRadialWheel = { latestOpenRadial() },
                    )
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                isCurrentlyDown = false
                                val outcome = controller.onRelease(
                                    nowMs = SystemClock.uptimeMillis(),
                                    currentActive = latestActive,
                                    onSetActive = { en -> latestSetActive(en) },
                                )
                                if (outcome == SpeedHotkeyReleaseOutcome.RADIAL_RELEASED) {
                                    latestRadialRelease()
                                }
                                break
                            }
                            if (controller.radialOpenedThisGesture && event.type == PointerEventType.Move) {
                                latestRadialDrag(topLeftInRoot + change.position)
                            }
                            change.consume()
                        }
                    } catch (t: Throwable) {
                        isCurrentlyDown = false
                        controller.onCancel { en -> latestSetActive(en) }
                        throw t
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tintColor,
            modifier = Modifier.size((sizeDp * 0.52f).coerceIn(16.dp, 22.dp)),
        )
    }
}

private fun buildUnifiedCrossPath(
    cx: Float,
    cy: Float,
    armWidth: Float,
    armLen: Float,
    outerCornerRadius: Float,
    innerFilletRadius: Float,
): Path {
    val hw = armWidth * 0.5f
    val hl = armLen * 0.5f
    val maxCorner = (hl - hw) * 0.45f
    val rOut = outerCornerRadius.coerceIn(1f, minOf(hw * 0.85f, maxCorner))
    val rIn = innerFilletRadius.coerceIn(1f, (hl - hw - rOut).coerceAtLeast(1f))

    val x0 = cx - hl
    val x1 = cx - hw
    val x2 = cx + hw
    val x3 = cx + hl
    val y0 = cy - hl
    val y1 = cy - hw
    val y2 = cy + hw
    val y3 = cy + hl

    return Path().apply {
        moveTo(x1 + rOut, y0)
        lineTo(x2 - rOut, y0)
        quadraticTo(x2, y0, x2, y0 + rOut)
        lineTo(x2, y1 - rIn)
        quadraticTo(x2, y1, x2 + rIn, y1)
        lineTo(x3 - rOut, y1)
        quadraticTo(x3, y1, x3, y1 + rOut)
        lineTo(x3, y2 - rOut)
        quadraticTo(x3, y2, x3 - rOut, y2)
        lineTo(x2 + rIn, y2)
        quadraticTo(x2, y2, x2, y2 + rIn)
        lineTo(x2, y3 - rOut)
        quadraticTo(x2, y3, x2 - rOut, y3)
        lineTo(x1 + rOut, y3)
        quadraticTo(x1, y3, x1, y3 - rOut)
        lineTo(x1, y2 + rIn)
        quadraticTo(x1, y2, x1 - rIn, y2)
        lineTo(x0 + rOut, y2)
        quadraticTo(x0, y2, x0, y2 - rOut)
        lineTo(x0, y1 + rOut)
        quadraticTo(x0, y1, x0 + rOut, y1)
        lineTo(x1 - rIn, y1)
        quadraticTo(x1, y1, x1, y1 - rIn)
        lineTo(x1, y0 + rOut)
        quadraticTo(x1, y0, x1 + rOut, y0)
        close()
    }
}

@Composable
private fun Modern3DDpad(
    center: Offset,
    radius: Float,
    style: DreamButtonStyle,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val upPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_UP) != 0 } }
    val downPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_DOWN) != 0 } }
    val leftPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_LEFT) != 0 } }
    val rightPressed by remember { derivedStateOf { (touchMaskProvider() and NativeCore.KEY_RIGHT) != 0 } }

    val dpadSpring = remember { spring<Float>(stiffness = 780f, dampingRatio = 0.72f) }
    val upAnim by animateFloatAsState(if (upPressed) 1f else 0f, dpadSpring, label = "dpadUp")
    val downAnim by animateFloatAsState(if (downPressed) 1f else 0f, dpadSpring, label = "dpadDown")
    val leftAnim by animateFloatAsState(if (leftPressed) 1f else 0f, dpadSpring, label = "dpadLeft")
    val rightAnim by animateFloatAsState(if (rightPressed) 1f else 0f, dpadSpring, label = "dpadRight")

    val skirtDepthPx = with(density) { 5.5.dp.toPx() }
    val armWidth = radius * 0.56f
    val armLen = radius * 1.80f
    val outerCornerR = armWidth * 0.21f
    val innerFilletR = armWidth * 0.16f
    val bevelInsetPx = with(density) { 2.8.dp.toPx() }
    val boxHalf = radius * 1.18f
    val boxDp = with(density) { (boxHalf * 2f).toDp() }
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.3.dp.toPx() }

    val crossPathLocal = remember(boxHalf, armWidth, armLen, outerCornerR, innerFilletR) {
        buildUnifiedCrossPath(boxHalf, boxHalf, armWidth, armLen, outerCornerR, innerFilletR)
    }
    val innerCrossPathLocal = remember(boxHalf, armWidth, armLen, outerCornerR, innerFilletR, bevelInsetPx) {
        buildUnifiedCrossPath(
            cx = boxHalf,
            cy = boxHalf,
            armWidth = (armWidth - bevelInsetPx * 2f).coerceAtLeast(8f),
            armLen = (armLen - bevelInsetPx * 2f).coerceAtLeast(16f),
            outerCornerRadius = (outerCornerR - bevelInsetPx * 0.4f).coerceAtLeast(1f),
            innerFilletRadius = (innerFilletR + bevelInsetPx * 0.3f).coerceAtLeast(1f),
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val tiltX = rightAnim - leftAnim
        val tiltY = downAnim - upAnim
        val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)

        val pad = (armWidth * 0.14f).coerceIn(4f, 11f)
        val sockPath = buildUnifiedCrossPath(
            cx = center.x,
            cy = center.y + 1.5f,
            armWidth = armWidth + pad * 2f,
            armLen = armLen + pad * 2f,
            outerCornerRadius = outerCornerR + pad * 0.35f,
            innerFilletRadius = (innerFilletR - pad * 0.15f).coerceAtLeast(1.5f),
        )
        drawPath(sockPath, Color(0xD805070B))
        drawPath(sockPath, Color.Black.copy(alpha = 0.72f), style = Stroke(width = 2.4f))
        drawPath(sockPath, lerp(style.dpadBorder.copy(alpha = 0.38f), style.glow.copy(alpha = 0.70f), press * 0.50f), style = Stroke(width = 1.5f))

        val capAnchor = Offset(
            center.x + tiltX * skirtDepthPx * 0.14f,
            center.y + press * skirtDepthPx * 0.36f + tiltY * skirtDepthPx * 0.22f,
        )
        val skirtBase = Offset(
            center.x - tiltX * skirtDepthPx * 0.24f,
            center.y + skirtDepthPx * (1f - 0.30f * downAnim + 0.22f * upAnim),
        )
        val skirtDark = lerp(style.dpadBgBottom, Color.Black, 0.62f)
        val skirtMid = lerp(style.dpadBgBottom, Color.Black, 0.38f)

        drawPath(buildUnifiedCrossPath(skirtBase.x, skirtBase.y + 3f, armWidth, armLen, outerCornerR, innerFilletR), Color.Black.copy(alpha = 0.56f))
        for (step in 5 downTo 1) {
            val t = step / 5f
            val lx = skirtBase.x + (capAnchor.x - skirtBase.x) * (1f - t)
            val ly = skirtBase.y + (capAnchor.y - skirtBase.y) * (1f - t)
            drawPath(buildUnifiedCrossPath(lx, ly, armWidth, armLen, outerCornerR, innerFilletR), lerp(skirtMid, skirtDark, t))
        }
    }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxHalf).roundToInt(), (center.y - boxHalf).roundToInt()) }
            .size(boxDp)
            .graphicsLayer {
                val tiltX = rightAnim - leftAnim
                val tiltY = downAnim - upAnim
                val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)
                rotationX = -tiltY * 8.5f
                rotationY = tiltX * 8.5f
                cameraDistance = 28f * density.density
                scaleX = 1f - 0.015f * press
                scaleY = 1f - 0.015f * press
                translationX = tiltX * skirtDepthPx * 0.14f
                translationY = press * skirtDepthPx * 0.36f + tiltY * skirtDepthPx * 0.22f
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(boxHalf, boxHalf)
            val tiltX = rightAnim - leftAnim
            val tiltY = downAnim - upAnim
            val press = maxOf(upAnim, downAnim, leftAnim, rightAnim)
            val halfArmL = armLen * 0.5f
            val armDist = armLen * 0.33f
            val lightTop = lerp(style.dpadBgTop, Color.White, 0.14f)
            val darkBot = lerp(style.dpadBgBottom, Color.Black, 0.20f)
            val lx = (-tiltX).coerceIn(-1f, 1f)
            val ly = (-1f - tiltY * 0.6f).coerceIn(-1.4f, 0.6f)

            clipPath(crossPathLocal) {
                drawPath(
                    path = crossPathLocal,
                    brush = Brush.linearGradient(
                        colors = listOf(lightTop, style.dpadBgTop, darkBot),
                        start = Offset(c.x + lx * halfArmL, c.y + ly * halfArmL),
                        end = Offset(c.x - lx * halfArmL, c.y - ly * halfArmL),
                    ),
                )
                if (press > 0.01f) {
                    val glowCenter = Offset(c.x + tiltX * halfArmL * 0.62f, c.y + tiltY * halfArmL * 0.62f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(style.glow.copy(alpha = 0.50f * press), Color.Transparent),
                            center = glowCenter,
                            radius = armLen * 0.50f,
                        ),
                        radius = armLen * 0.50f,
                        center = glowCenter,
                    )
                }
            }

            val satinTop = lerp(style.dpadBgTop, style.dpadBgBottom, 0.25f)
            val satinBot = lerp(style.dpadBgBottom, Color.Black, 0.12f)
            clipPath(innerCrossPathLocal) {
                drawPath(
                    path = innerCrossPathLocal,
                    brush = Brush.linearGradient(
                        colors = listOf(satinTop, satinBot),
                        start = Offset(c.x - tiltX * halfArmL * 0.4f, c.y - halfArmL * 0.85f - tiltY * 14f),
                        end = Offset(c.x + tiltX * halfArmL * 0.4f, c.y + halfArmL * 0.85f + tiltY * 14f),
                    ),
                )
            }
            drawPath(innerCrossPathLocal, color = Color.White.copy(alpha = 0.10f), style = Stroke(width = 1.2f, join = StrokeJoin.Round))
            val strokeW = normalStrokePx + (pressedStrokePx - normalStrokePx) * press
            drawPath(crossPathLocal, color = lerp(style.dpadBorder.copy(alpha = 0.68f), style.glow, press), style = Stroke(width = strokeW, join = StrokeJoin.Round))

            fun drawWedge(dirX: Float, dirY: Float, anim: Float) {
                val armCenter = Offset(c.x + dirX * armDist, c.y + dirY * armDist)
                val w = armWidth * 0.34f
                val d = armWidth * 0.21f
                val px = -dirY
                val py = dirX
                fun wedgePath(ac: Offset): Path {
                    val tip = Offset(ac.x + dirX * d * 0.72f, ac.y + dirY * d * 0.72f)
                    val baseL = Offset(ac.x - dirX * d * 0.48f + px * w * 0.5f, ac.y - dirY * d * 0.48f + py * w * 0.5f)
                    val baseR = Offset(ac.x - dirX * d * 0.48f - px * w * 0.5f, ac.y - dirY * d * 0.48f - py * w * 0.5f)
                    return Path().apply {
                        moveTo(tip.x, tip.y); lineTo(baseL.x, baseL.y); lineTo(baseR.x, baseR.y); close()
                    }
                }
                drawPath(wedgePath(Offset(armCenter.x, armCenter.y + 1.2f)), Color.Black.copy(alpha = 0.52f))
                val wedge = wedgePath(armCenter)
                drawPath(wedge, color = lerp(lerp(style.dpadBgBottom, style.labelColor, 0.24f), style.glow, anim))
                if (anim > 0.01f) {
                    drawPath(wedge, color = style.glow.copy(alpha = 0.85f * anim), style = Stroke(width = 1.6f, join = StrokeJoin.Round))
                }
            }
            drawWedge(0f, -1f, upAnim)
            drawWedge(0f, 1f, downAnim)
            drawWedge(-1f, 0f, leftAnim)
            drawWedge(1f, 0f, rightAnim)

            val cradleR = armWidth * 0.35f
            val focus = Offset(c.x - tiltX * cradleR * 0.24f, c.y + 1.4f - tiltY * cradleR * 0.24f)
            drawCircle(
                brush = Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.54f), style.dpadBgBottom.copy(alpha = 0.82f)), center = focus, radius = cradleR),
                radius = cradleR,
                center = c,
            )
            val crescentAngle = if (hypot(tiltX, tiltY) > 0.05f) {
                Math.toDegrees(atan2((-tiltY).toDouble(), (-tiltX).toDouble())).toFloat() - 55f
            } else 205f
            drawArc(
                color = lerp(Color.White.copy(alpha = 0.18f), style.glow.copy(alpha = 0.45f), press * 0.5f),
                startAngle = crescentAngle,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(c.x - cradleR, c.y - cradleR),
                size = Size(cradleR * 2f, cradleR * 2f),
                style = Stroke(width = 1.5f, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun ModernAnalogStick(
    center: Offset,
    radius: Float,
    stickDxProvider: () -> Float,
    stickDyProvider: () -> Float,
    style: DreamButtonStyle,
    touchMaskProvider: () -> Int,
    centerBadge: String? = null,
    stickStyle: String = "classic",
    isArcadeLever: Boolean = false,
) {
    val targetDx = stickDxProvider()
    val targetDy = stickDyProvider()
    val stickSpring = remember { spring<Float>(stiffness = 680f, dampingRatio = 0.68f) }
    val animDx by animateFloatAsState(targetDx, stickSpring, label = "stickDx")
    val animDy by animateFloatAsState(targetDy, stickSpring, label = "stickDy")

    val isDeflected by remember(radius, centerBadge) {
        derivedStateOf {
            hypot(stickDxProvider(), stickDyProvider()) > radius * 0.06f
        }
    }
    val activeGlowAnim by animateFloatAsState(
        targetValue = if (isDeflected) 1f else 0f,
        animationSpec = spring(stiffness = 680f, dampingRatio = 0.72f),
        label = "stickActiveGlow",
    )

    val socketR = radius * 0.98f
    val thumbR = radius * 0.52f

    val socketWellBrush = remember(center, socketR, style) {
        Brush.radialGradient(
            colors = listOf(
                Color(0xCC04060B),
                style.dpadBgBottom.copy(alpha = 0.66f),
                style.dpadBgBottom.copy(alpha = 0.34f),
            ),
            center = center,
            radius = socketR,
        )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val isArcadeBallTop = isArcadeLever || stickStyle == "arcade_octo"
        if (isArcadeBallTop) {
            // Authentic 8-Way Arcade Lever: metallic octagonal restrictor gate + dust washer + steel shaft + 3D glossy ball-top
            drawCircle(brush = socketWellBrush, radius = socketR, center = center)
            val octo = Path().apply {
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0 + 22.5)
                    val px = center.x + (kotlin.math.cos(a) * socketR * 0.94f).toFloat()
                    val py = center.y + (kotlin.math.sin(a) * socketR * 0.94f).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(octo, color = Color(0xCC060911))
            drawPath(
                octo,
                color = lerp(style.dpadBorder.copy(alpha = 0.75f), style.glow, 0.30f + 0.70f * activeGlowAnim),
                style = Stroke(width = 3.2f, join = StrokeJoin.Round),
            )
            // 8 directional gate notches (N, NE, E, SE, S, SW, W, NW)
            val deflDist8 = hypot(animDx, animDy)
            val deflAngle = if (deflDist8 > radius * 0.10f) {
                var deg = Math.toDegrees(kotlin.math.atan2(animDy.toDouble(), animDx.toDouble()))
                if (deg < 0.0) deg += 360.0
                deg
            } else -1.0
            for (i in 0 until 8) {
                val deg = i * 45.0
                val rad = Math.toRadians(deg)
                val cosA = kotlin.math.cos(rad).toFloat()
                val sinA = kotlin.math.sin(rad).toFloat()
                val diff = if (deflAngle >= 0.0) {
                    val d = kotlin.math.abs(deflAngle - deg)
                    minOf(d, 360.0 - d)
                } else 999.0
                val gateLit = diff < 26.0
                val notchIn = socketR * (if (i % 2 == 0) 0.74f else 0.80f)
                val notchOut = socketR * 0.92f
                drawLine(
                    color = if (gateLit) style.glow else style.dpadBorder.copy(alpha = 0.55f),
                    start = Offset(center.x + cosA * notchIn, center.y + sinA * notchIn),
                    end = Offset(center.x + cosA * notchOut, center.y + sinA * notchOut),
                    strokeWidth = if (gateLit) 3.8f else 2.2f,
                    cap = StrokeCap.Round,
                )
            }

            // Dark arcade dust-washer disc sliding subtly with lever
            val washerC = Offset(center.x + animDx * 0.24f, center.y + animDy * 0.24f)
            val washerR = socketR * 0.42f
            drawCircle(color = Color(0xE00A0D16), radius = washerR, center = washerC)
            drawCircle(color = Color.White.copy(alpha = 0.14f), radius = washerR, center = washerC, style = Stroke(width = 1.6f))
            drawCircle(color = Color(0xFF030508), radius = washerR * 0.42f, center = washerC)

            // Brushed chrome steel lever shaft from center pivot to tilted ball-top
            val ballCenter = Offset(center.x + animDx * 1.08f, center.y + animDy * 1.08f)
            val ballR = radius * 0.46f
            drawLine(
                color = Color.Black.copy(alpha = 0.55f),
                start = Offset(washerC.x + 2f, washerC.y + 4f),
                end = Offset(ballCenter.x + 2f, ballCenter.y + 5f),
                strokeWidth = radius * 0.20f,
                cap = StrokeCap.Round,
            )
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF475569), Color(0xFFE2E8F0), Color(0xFF64748B)),
                    start = washerC,
                    end = ballCenter,
                ),
                start = washerC,
                end = ballCenter,
                strokeWidth = radius * 0.17f,
                cap = StrokeCap.Round,
            )

            // Drop shadow under glossy arcade ball-top
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(ballCenter.x + animDx * 0.15f + 2f, ballCenter.y + 6f + animDy * 0.15f),
                    radius = ballR * 1.25f,
                ),
                radius = ballR * 1.25f,
                center = Offset(ballCenter.x + animDx * 0.15f + 2f, ballCenter.y + 6f + animDy * 0.15f),
            )
            // Active neon aura behind ball-top
            if (activeGlowAnim > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(style.glow.copy(alpha = 0.52f * activeGlowAnim), Color.Transparent),
                        center = ballCenter,
                        radius = ballR * 1.32f,
                    ),
                    radius = ballR * 1.32f,
                    center = ballCenter,
                )
            }
            // Glossy 3D spherical arcade ball-top
            val ballHighlight = Offset(ballCenter.x - ballR * 0.30f, ballCenter.y - ballR * 0.32f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        lerp(style.btnATop, Color.White, 0.35f),
                        style.btnATop,
                        style.btnABottom,
                        Color(0xFF0A0D16),
                    ),
                    center = ballHighlight,
                    radius = ballR * 1.55f,
                ),
                radius = ballR,
                center = ballCenter,
            )
            // Crisp glass specular reflection dot on top-left of arcade ball
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.72f), Color.Transparent),
                    center = ballHighlight,
                    radius = ballR * 0.42f,
                ),
                radius = ballR * 0.42f,
                center = ballHighlight,
            )
            drawCircle(
                color = lerp(style.dpadBorder.copy(alpha = 0.75f), style.glow, activeGlowAnim),
                radius = ballR,
                center = ballCenter,
                style = Stroke(width = 2.0f + 1.2f * activeGlowAnim),
            )
            return@Canvas
        }
        // 1. Socket ring (supports classic, neon_ring, arcade_octo, tactile_concave, minimal_dot)
        val isMinimalStick = stickStyle == "minimal_dot"
        val isNeonStick = stickStyle == "neon_ring"
        val isOctoStick = stickStyle == "arcade_octo"
        if (!isMinimalStick) {
            drawCircle(brush = socketWellBrush, radius = socketR, center = center)
        }
        if (isOctoStick) {
            val octo = Path().apply {
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0 + 22.5)
                    val px = center.x + (kotlin.math.cos(a) * socketR).toFloat()
                    val py = center.y + (kotlin.math.sin(a) * socketR).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(octo, color = lerp(style.dpadBorder, style.glow, 0.35f + 0.65f * activeGlowAnim), style = Stroke(width = 3.2f))
        } else if (isNeonStick) {
            drawCircle(
                color = style.glow.copy(alpha = 0.72f + 0.28f * activeGlowAnim),
                radius = socketR,
                center = center,
                style = Stroke(width = 3.6f),
            )
        }
        drawCircle(
            color = lerp(style.dpadBorder.copy(alpha = 0.52f), style.glow.copy(alpha = 0.85f), activeGlowAnim * 0.55f),
            radius = socketR,
            center = center,
            style = Stroke(width = 2.4f),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.10f),
            radius = socketR - 3f,
            center = center,
            style = Stroke(width = 1.1f),
        )

        val tickInner = socketR * 0.82f
        val tickOuter = socketR * 0.94f
        val tickColor = style.dpadBorder.copy(alpha = 0.68f)
        // North, South, East, West ticks
        drawLine(tickColor, Offset(center.x, center.y - tickInner), Offset(center.x, center.y - tickOuter), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawLine(tickColor, Offset(center.x, center.y + tickInner), Offset(center.x, center.y + tickOuter), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawLine(tickColor, Offset(center.x - tickInner, center.y), Offset(center.x - tickOuter, center.y), strokeWidth = 2.4f, cap = StrokeCap.Round)
        drawLine(tickColor, Offset(center.x + tickInner, center.y), Offset(center.x + tickOuter, center.y), strokeWidth = 2.4f, cap = StrokeCap.Round)

        // 2. Active directional radial rim glow along deflected direction
        val deflDist = hypot(animDx, animDy)
        if (activeGlowAnim > 0.02f && deflDist > 1f) {
            val nx = animDx / deflDist
            val ny = animDy / deflDist
            val rimGlowCenter = Offset(center.x + nx * socketR * 0.88f, center.y + ny * socketR * 0.88f)
            val rimGlowR = socketR * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(style.glow.copy(alpha = 0.42f * activeGlowAnim), Color.Transparent),
                    center = rimGlowCenter,
                    radius = rimGlowR,
                ),
                radius = rimGlowR,
                center = rimGlowCenter,
            )
        }

        // 3. 3D Thumb Cap at (c.x + animDx, c.y + animDy)
        val thumbCenter = Offset(center.x + animDx, center.y + animDy)

        // Dynamic offset drop shadow
        val shadowCenter = Offset(thumbCenter.x + animDx * 0.14f, thumbCenter.y + 5f + animDy * 0.14f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                center = shadowCenter,
                radius = thumbR * 1.15f,
            ),
            radius = thumbR * 1.15f,
            center = shadowCenter,
        )

        // Expanding active aura ring
        if (activeGlowAnim > 0.01f) {
            val auraR = thumbR * (1.08f + 0.12f * activeGlowAnim)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(style.glow.copy(alpha = 0.40f * activeGlowAnim), Color.Transparent),
                    center = thumbCenter,
                    radius = auraR,
                ),
                radius = auraR,
                center = thumbCenter,
            )
        }

        // 3D vertical dome gradient + glossy top bevel rim
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(style.dpadBgTop, style.dpadBgBottom),
                startY = thumbCenter.y - thumbR,
                endY = thumbCenter.y + thumbR,
            ),
            radius = thumbR,
            center = thumbCenter,
        )
        drawCircle(
            color = lerp(style.dpadBorder.copy(alpha = 0.72f), style.glow, activeGlowAnim),
            radius = thumbR,
            center = thumbCenter,
            style = Stroke(width = 2.0f + 1.0f * activeGlowAnim),
        )
        // Glossy top bevel highlight
        drawArc(
            color = Color.White.copy(alpha = 0.30f),
            startAngle = 210f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(thumbCenter.x - thumbR + 2f, thumbCenter.y - thumbR + 2f),
            size = Size((thumbR - 2f) * 2f, (thumbR - 2f) * 2f),
            style = Stroke(width = 2.2f, cap = StrokeCap.Round),
        )

        // Inner concave thumb dish + inner rim highlight
        val dishR = thumbR * 0.66f
        drawCircle(
            brush = Brush.verticalGradient(
                colors = listOf(style.dpadBgBottom, style.dpadBgTop.copy(alpha = 0.92f)),
                startY = thumbCenter.y - dishR,
                endY = thumbCenter.y + dishR,
            ),
            radius = dishR,
            center = thumbCenter,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = dishR,
            center = thumbCenter,
            style = Stroke(width = 1.2f),
        )

        // Central grip ring
        val gripR = thumbR * 0.24f
        drawCircle(
            color = lerp(style.dpadBorder.copy(alpha = 0.45f), style.glow.copy(alpha = 0.90f), activeGlowAnim),
            radius = gripR,
            center = thumbCenter,
            style = Stroke(width = 1.8f),
        )
        if (!centerBadge.isNullOrBlank()) {
            drawIntoCanvas { canvas ->
                val txtP = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = style.labelColor.copy(alpha = 0.85f).toArgb()
                    textAlign = android.graphics.Paint.Align.CENTER
                    textSize = (thumbR * 0.42f).coerceIn(10f, 22f)
                    typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
                }
                canvas.nativeCanvas.drawText(centerBadge, thumbCenter.x, thumbCenter.y + txtP.textSize * 0.36f, txtP)
            }
        }
    }
}

@Composable
private fun FloatingQuickActionButton(
    icon: ImageVector,
    center: Offset,
    radiusPx: Float,
    accent: Color,
    borderGlow: Color,
    active: Boolean,
    alpha: Float,
    onBoundsChanged: (Rect) -> Unit,
    hotkeyStyle: String = "circle",
    contentDescription: String? = null,
    onClick: () -> Unit,
) {
    val density = LocalDensity.current
    val diameterDp = with(density) { (radiusPx * 2f).toDp() }
    val iconDp = with(density) { (radiusPx * 1.05f).toDp() }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressAnim by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(stiffness = 900f, dampingRatio = 0.68f),
        label = "quickBtnPress",
    )
    val bgBrush = remember(active, accent) {
        Brush.verticalGradient(
            if (active) {
                listOf(accent.copy(alpha = 0.42f), Color(0xDD0A0E1A))
            } else {
                listOf(Color(0xCC161C2E), Color(0xCC090C14))
            },
        )
    }
    val hkShape = remember(hotkeyStyle) { OverlayCustomizationKit.resolveHotkeyShape(hotkeyStyle) }
    val isMinimalHk = hotkeyStyle == "minimal"
    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - radiusPx).roundToInt(), (center.y - radiusPx).roundToInt()) }
            .size(diameterDp)
            .onGloballyPositioned { coords -> onBoundsChanged(coords.boundsInParent()) }
            .graphicsLayer {
                val s = 1f - 0.13f * pressAnim
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                if (pressAnim > 0.01f) {
                    val ringR = radiusPx * (1.05f + 0.28f * pressAnim)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.42f * pressAnim), Color.Transparent),
                            center = Offset(radiusPx, radiusPx),
                            radius = ringR,
                        ),
                        radius = ringR,
                    )
                }
            }
            .alpha(if (active) 1f else alpha.coerceIn(0.45f, 0.96f))
            .shadow(if (isMinimalHk) 0.dp else if (active) 10.dp else 4.dp, hkShape, spotColor = if (active) accent else borderGlow)
            .clip(hkShape)
            .background(if (isMinimalHk && !active) Color(0x550A0E1A) else Color.Transparent)
            .then(if (isMinimalHk && !active) Modifier else Modifier.background(bgBrush))
            .border(
                width = if (active || isPressed) 1.8.dp else 1.1.dp,
                color = if (active || isPressed) accent else borderGlow.copy(alpha = 0.55f),
                shape = hkShape,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription ?: stringResource(R.string.a11y_hotkey_menu),
            tint = if (active || isPressed) accent else Color.White,
            modifier = Modifier.size(iconDp),
        )
    }
}

@Composable
private fun ConcaveCircleButton(
    label: String,
    center: Offset,
    radius: Float,
    topColor: Color,
    bottomColor: Color,
    borderGlow: Color,
    textColor: Color,
    keyBit: Int,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 6.dp.toPx() }
    val boxR = radius + padPx
    val boxDp = with(density) { (boxR * 2f).toDp() }
    val skirtDepthPx = with(density) { 4.4.dp.toPx() }.coerceAtMost(radius * 0.20f)
    val pressed by remember(keyBit) { derivedStateOf { (touchMaskProvider() and keyBit) != 0 } }
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "circlePress_$label",
    )
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.5.dp.toPx() }
    val skirtDark = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.58f) }
    val skirtMid = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.34f) }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxR).roundToInt(), (center.y - boxR).roundToInt()) }
            .size(boxDp)
            .drawBehind {
                val c = Offset(boxR, boxR)
                val capY = c.y + skirtDepthPx * 0.80f * pressAnim
                val capR = radius * (1f - 0.032f * pressAnim)

                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xCC030509), Color(0x88070B12), Color.Transparent),
                        Offset(c.x, c.y + skirtDepthPx * 0.45f),
                        radius + padPx * 0.85f,
                    ),
                    radius = radius + padPx * 0.85f,
                    center = Offset(c.x, c.y + skirtDepthPx * 0.45f),
                )
                drawCircle(
                    lerp(Color.White.copy(alpha = 0.14f), borderGlow.copy(alpha = 0.55f), pressAnim),
                    radius + 1.8f,
                    Offset(c.x, c.y + skirtDepthPx * 0.35f),
                    style = Stroke(width = 1.6f),
                )

                if (pressAnim > 0.01f) {
                    val glowR = radius * (1.16f + 0.14f * pressAnim)
                    drawCircle(
                        Brush.radialGradient(listOf(borderGlow.copy(alpha = 0.44f * pressAnim), Color.Transparent), Offset(c.x, capY), glowR),
                        glowR,
                        Offset(c.x, capY),
                    )
                }

                val baseSkirtY = c.y + skirtDepthPx * (1f - 0.12f * pressAnim)
                drawCircle(Color.Black.copy(alpha = 0.56f), capR * 1.01f, Offset(c.x, baseSkirtY + 2f))
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawCircle(lerp(skirtMid, skirtDark, t), capR, Offset(c.x, capY + (baseSkirtY - capY) * t))
                }

                val capCenter = Offset(c.x, capY)
                drawCircle(Brush.verticalGradient(listOf(lerp(topColor, Color.White, 0.18f), bottomColor), capY - capR, capY + capR), capR, capCenter)
                val dishR = capR * 0.78f
                drawCircle(Brush.verticalGradient(listOf(lerp(bottomColor, Color.Black, 0.24f), lerp(bottomColor, topColor, 0.65f)), capY - dishR, capY + dishR), dishR, capCenter)
                drawArc(
                    color = lerp(Color.White.copy(alpha = 0.30f), borderGlow.copy(alpha = 0.75f), pressAnim),
                    startAngle = 205f, sweepAngle = 130f, useCenter = false,
                    topLeft = Offset(c.x - capR + 2.5f, capY - capR + 2.5f), size = Size((capR - 2.5f) * 2f, (capR - 2.5f) * 2f),
                    style = Stroke(width = 2.0f, cap = StrokeCap.Round),
                )
                drawCircle(lerp(borderGlow.copy(alpha = 0.70f), borderGlow, pressAnim), capR - 0.8f, capCenter, style = Stroke(width = normalStrokePx + (pressedStrokePx - normalStrokePx) * pressAnim))
                if (pressAnim > 0.01f) drawCircle(borderGlow.copy(alpha = 0.42f * pressAnim), dishR, capCenter, style = Stroke(width = 1.6f))
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val s = 1f - 0.032f * pressAnim
                scaleX = s
                scaleY = s
                translationY = skirtDepthPx * 0.80f * pressAnim
            },
            contentAlignment = Alignment.Center,
        ) {
            if (overrideIcon != null) {
                Icon(
                    imageVector = overrideIcon,
                    contentDescription = label,
                    tint = textColor,
                    modifier = Modifier.size(with(density) { (radius * 0.92f).toDp() }),
                )
            } else {
                Text(
                    text = label,
                    color = textColor,
                    fontFamily = SpaceGrotesk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun PillButton(
    label: String,
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    bgColor: Color,
    borderColor: Color,
    glowColor: Color,
    textColor: Color,
    keyBit: Int,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 4.dp.toPx() }
    val boxW = widthPx + padPx * 2f
    val boxH = heightPx + padPx * 2f
    val wDp = with(density) { boxW.toDp() }
    val hDp = with(density) { boxH.toDp() }
    val skirtPx = with(density) { 2.6.dp.toPx() }.coerceAtMost(heightPx * 0.22f)
    val pressed by remember(keyBit) { derivedStateOf { (touchMaskProvider() and keyBit) != 0 } }
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "pillPress_$label",
    )
    val corner = remember(heightPx) { CornerRadius(heightPx / 2f, heightPx / 2f) }
    val normalStroke = with(density) { 1.2.dp.toPx() }
    val pressedStroke = with(density) { 2.1.dp.toPx() }
    val skirtDark = remember(bgColor) { lerp(bgColor, Color.Black, 0.58f) }
    val skirtMid = remember(bgColor) { lerp(bgColor, Color.Black, 0.34f) }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxW / 2f).roundToInt(), (center.y - boxH / 2f).roundToInt()) }
            .size(wDp, hDp)
            .drawBehind {
                val capLeft = padPx
                val capTop = padPx + skirtPx * 0.80f * pressAnim
                val baseTop = padPx + skirtPx * (1f - 0.12f * pressAnim)

                drawRoundRect(
                    color = Color(0xCC030509),
                    topLeft = Offset(capLeft - 1.5f, padPx + skirtPx * 0.40f),
                    size = Size(widthPx + 3f, heightPx + skirtPx * 0.55f),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    color = lerp(Color.White.copy(alpha = 0.12f), glowColor.copy(alpha = 0.45f), pressAnim),
                    topLeft = Offset(capLeft - 1.5f, padPx + skirtPx * 0.35f),
                    size = Size(widthPx + 3f, heightPx + skirtPx * 0.55f),
                    cornerRadius = corner,
                    style = Stroke(width = 1.4f),
                )
                if (pressAnim > 0.01f) {
                    val glowR = widthPx * 0.62f
                    drawCircle(
                        Brush.radialGradient(listOf(glowColor.copy(alpha = 0.38f * pressAnim), Color.Transparent), Offset(boxW * 0.5f, capTop + heightPx * 0.5f), glowR),
                        glowR,
                        Offset(boxW * 0.5f, capTop + heightPx * 0.5f),
                    )
                }
                drawRoundRect(Color.Black.copy(alpha = 0.54f), Offset(capLeft, baseTop + 1.5f), Size(widthPx, heightPx), corner)
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawRoundRect(lerp(skirtMid, skirtDark, t), Offset(capLeft, capTop + (baseTop - capTop) * t), Size(widthPx, heightPx), corner)
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(lerp(bgColor, Color.White, 0.14f * (1f - pressAnim)), lerp(bgColor, glowColor, 0.42f * pressAnim)),
                        startY = capTop,
                        endY = capTop + heightPx,
                    ),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(widthPx, heightPx),
                    cornerRadius = corner,
                )
                drawLine(
                    color = lerp(Color.White.copy(alpha = 0.24f), glowColor.copy(alpha = 0.65f), pressAnim),
                    start = Offset(capLeft + heightPx * 0.38f, capTop + 1.8f),
                    end = Offset(capLeft + widthPx - heightPx * 0.38f, capTop + 1.8f),
                    strokeWidth = 1.5f,
                    cap = StrokeCap.Round,
                )
                drawRoundRect(
                    color = lerp(borderColor.copy(alpha = 0.85f), glowColor, pressAnim),
                    topLeft = Offset(capLeft, capTop),
                    size = Size(widthPx, heightPx),
                    cornerRadius = corner,
                    style = Stroke(width = normalStroke + (pressedStroke - normalStroke) * pressAnim),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val s = 1f - 0.032f * pressAnim
                scaleX = s
                scaleY = s
                translationY = skirtPx * 0.80f * pressAnim
            },
            contentAlignment = Alignment.Center,
        ) {
            if (overrideIcon != null) {
                Icon(
                    imageVector = overrideIcon,
                    contentDescription = label,
                    tint = textColor,
                    modifier = Modifier.size(with(density) { (minOf(widthPx, heightPx) * 0.65f).toDp() }),
                )
            } else {
                Text(
                    text = label,
                    color = textColor,
                    fontFamily = SpaceGrotesk,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ShoulderButton(
    label: String,
    isLeft: Boolean,
    center: Offset,
    widthPx: Float,
    heightPx: Float,
    topColor: Color,
    bottomColor: Color,
    borderGlow: Color,
    textColor: Color,
    keyBit: Int,
    touchMaskProvider: () -> Int,
    overrideIcon: ImageVector? = null,
) {
    val density = LocalDensity.current
    val padPx = with(density) { 4.dp.toPx() }
    val boxW = widthPx + padPx * 2f
    val boxH = heightPx + padPx * 2f
    val wDp = with(density) { boxW.toDp() }
    val hDp = with(density) { boxH.toDp() }
    val skirtPx = with(density) { 3.4.dp.toPx() }.coerceAtMost(heightPx * 0.22f)
    val pressed by remember(keyBit) { derivedStateOf { (touchMaskProvider() and keyBit) != 0 } }
    val pressAnim by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(stiffness = 780f, dampingRatio = 0.72f),
        label = "shoulderPress_$label",
    )
    val normalStrokePx = with(density) { 1.4.dp.toPx() }
    val pressedStrokePx = with(density) { 2.4.dp.toPx() }
    val skirtDark = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.58f) }
    val skirtMid = remember(bottomColor) { lerp(bottomColor, Color.Black, 0.34f) }

    fun buildBumperAt(x: Float, y: Float, w: Float, h: Float): Path {
        val outerTopR = h * 0.72f
        val innerTopR = h * 0.28f
        val bottomR = h * 0.26f
        val tl = if (isLeft) outerTopR else innerTopR
        val tr = if (isLeft) innerTopR else outerTopR
        return Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(x, y, x + w, y + h),
                    topLeft = CornerRadius(tl, tl),
                    topRight = CornerRadius(tr, tr),
                    bottomRight = CornerRadius(bottomR, bottomR),
                    bottomLeft = CornerRadius(bottomR, bottomR),
                ),
            )
        }
    }

    Box(
        modifier = Modifier
            .offset { IntOffset((center.x - boxW / 2f).roundToInt(), (center.y - boxH / 2f).roundToInt()) }
            .size(wDp, hDp)
            .drawBehind {
                val capLeft = padPx
                val capTop = padPx + skirtPx * 0.80f * pressAnim
                val baseTop = padPx + skirtPx * (1f - 0.12f * pressAnim)

                val sockPath = buildBumperAt(capLeft - 1.5f, padPx + skirtPx * 0.35f, widthPx + 3f, heightPx + skirtPx * 0.55f)
                drawPath(sockPath, Color(0xCC030509))
                drawPath(sockPath, lerp(Color.White.copy(alpha = 0.12f), borderGlow.copy(alpha = 0.45f), pressAnim), style = Stroke(width = 1.4f, join = StrokeJoin.Round))

                if (pressAnim > 0.01f) {
                    val glowR = widthPx * 0.60f
                    drawCircle(
                        Brush.radialGradient(listOf(borderGlow.copy(alpha = 0.38f * pressAnim), Color.Transparent), Offset(boxW * 0.5f, capTop + heightPx * 0.5f), glowR),
                        glowR,
                        Offset(boxW * 0.5f, capTop + heightPx * 0.5f),
                    )
                }

                drawPath(buildBumperAt(capLeft, baseTop + 1.5f, widthPx, heightPx), Color.Black.copy(alpha = 0.54f))
                for (step in 3 downTo 1) {
                    val t = step / 3f
                    drawPath(buildBumperAt(capLeft, capTop + (baseTop - capTop) * t, widthPx, heightPx), lerp(skirtMid, skirtDark, t))
                }

                val capPath = buildBumperAt(capLeft, capTop, widthPx, heightPx)
                val gradTop = lerp(lerp(topColor, Color.White, 0.14f), bottomColor, pressAnim * 0.65f)
                val gradBottom = lerp(bottomColor, borderGlow.copy(alpha = 0.45f), pressAnim * 0.40f)
                drawPath(
                    path = capPath,
                    brush = Brush.verticalGradient(listOf(gradTop, gradBottom), startY = capTop, endY = capTop + heightPx),
                )
                val lipLeft = capLeft + if (isLeft) heightPx * 0.48f else heightPx * 0.22f
                val lipRight = capLeft + widthPx - (if (isLeft) heightPx * 0.22f else heightPx * 0.48f)
                drawLine(
                    color = Color.White.copy(alpha = 0.28f * (1f - 0.4f * pressAnim)),
                    start = Offset(lipLeft, capTop + 2.2f),
                    end = Offset(lipRight, capTop + 2.2f),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round,
                )
                drawPath(
                    path = capPath,
                    color = lerp(borderGlow.copy(alpha = 0.72f), borderGlow, pressAnim),
                    style = Stroke(width = normalStrokePx + (pressedStrokePx - normalStrokePx) * pressAnim, join = StrokeJoin.Round),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                val s = 1f - 0.032f * pressAnim
                scaleX = s
                scaleY = s
                translationY = skirtPx * 0.80f * pressAnim
            },
            contentAlignment = Alignment.Center,
        ) {
            if (overrideIcon != null) {
                Icon(
                    imageVector = overrideIcon,
                    contentDescription = label,
                    tint = textColor,
                    modifier = Modifier.size(with(density) { (minOf(widthPx, heightPx) * 0.65f).toDp() }),
                )
            } else {
                Text(
                    text = label,
                    color = textColor,
                    fontFamily = SpaceGrotesk,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
