package com.stormdream.emulator.ui.emulator.skin

import com.stormdream.emulator.utils.StormUserStorage
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.stormdream.emulator.R
import com.stormdream.emulator.model.ConsoleSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

enum class SystemBezelStyle(
    val key: String,
    @StringRes val labelRes: Int,
    @StringRes val descRes: Int,
) {
    NONE("none", R.string.bezel_style_none, R.string.bezel_style_none_desc),
    HARDWARE_ART("hardware_art", R.string.bezel_style_hardware_art, R.string.bezel_style_hardware_art_desc),
    CLASSIC_CARTRIDGE("classic_cartridge", R.string.bezel_style_cartridge, R.string.bezel_style_cartridge_desc),
    SUPER_BORDER("super_border", R.string.bezel_style_super_border, R.string.bezel_style_super_border_desc),
    CYBER_ARCADE("cyber_arcade", R.string.bezel_style_cyber_arcade, R.string.bezel_style_cyber_arcade_desc),
    MUSEUM_DARK("museum_dark", R.string.bezel_style_museum_dark, R.string.bezel_style_museum_dark_desc),
    RETRO_MAGAZINE("retro_magazine", R.string.bezel_style_retro_magazine, R.string.bezel_style_retro_magazine_desc),
    CUSTOM("custom", R.string.bezel_style_custom, R.string.bezel_style_custom_desc);

    companion object {
        fun fromKey(key: String?): SystemBezelStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NONE
    }
}

data class BezelCutoutSpec(
    val left: Float = 0.1719f,
    val top: Float = 0.0622f,
    val right: Float = 0.8281f,
    val bottom: Float = 0.9378f,
    val portraitLeft: Float = 0.0597f,
    val portraitTop: Float = 0.17f,
    val portraitRight: Float = 0.9403f,
    val portraitBottom: Float = 0.4675f,
)

object BezelRepository {
    private const val STUDIO_CACHE_BYTES = 16 * 1024 * 1024
    private const val CUSTOM_CACHE_BYTES = 8 * 1024 * 1024

    internal class RefCountedBitmap(val bitmap: Bitmap) {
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

    private val studioCache = object : LruCache<String, RefCountedBitmap>(STUDIO_CACHE_BYTES) {
        override fun sizeOf(key: String, value: RefCountedBitmap): Int = value.bitmap.allocationByteCount.coerceAtLeast(1)
        override fun entryRemoved(evicted: Boolean, key: String, oldValue: RefCountedBitmap, newValue: RefCountedBitmap?) {
            oldValue.release()
        }
    }

    private val customCache = object : LruCache<String, RefCountedBitmap>(CUSTOM_CACHE_BYTES) {
        override fun sizeOf(key: String, value: RefCountedBitmap): Int = value.bitmap.allocationByteCount.coerceAtLeast(1)
        override fun entryRemoved(evicted: Boolean, key: String, oldValue: RefCountedBitmap, newValue: RefCountedBitmap?) {
            oldValue.release()
        }
    }

    @Volatile
    private var manifestCache: Map<String, BezelCutoutSpec>? = null

    fun bezelsDir(context: Context): File = StormUserStorage.resolveSubdir(context, "bezels")

    fun getCutoutSpec(context: Context, styleKey: String, system: ConsoleSystem? = null): BezelCutoutSpec? {
        if (styleKey.equals("none", ignoreCase = true) || styleKey.equals("custom", ignoreCase = true)) return null
        val map = manifestCache ?: loadManifest(context).also { manifestCache = it }
        if (system != null) {
            map["${system.bezelPlatformKey}__${styleKey.lowercase()}"]?.let { return it }
        }
        return map[styleKey.lowercase()] ?: BezelCutoutSpec()
    }

    private fun JSONObject.optFrac(primary: String, fallback: String, defaultVal: Double): Float = when {
        has(primary) -> optDouble(primary, defaultVal).toFloat()
        has(fallback) -> optDouble(fallback, defaultVal).toFloat()
        else -> defaultVal.toFloat()
    }

    private fun loadManifest(context: Context): Map<String, BezelCutoutSpec> {
        val out = HashMap<String, BezelCutoutSpec>()
        runCatching {
            val raw = context.assets.open("bezels/bezel_manifest.json").bufferedReader().use { it.readText() }
            val root = JSONObject(raw)
            val arr = root.optJSONArray("bezels") ?: return out
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").lowercase()
                if (id.isBlank()) continue
                out[id] = BezelCutoutSpec(
                    left = obj.optFrac("cutoutLeft", "screenLeft", 0.1719),
                    top = obj.optFrac("cutoutTop", "screenTop", 0.0622),
                    right = obj.optFrac("cutoutRight", "screenRight", 0.8281),
                    bottom = obj.optFrac("cutoutBottom", "screenBottom", 0.9378),
                    portraitLeft = obj.optFrac("portraitCutoutLeft", "portraitScreenLeft", 0.0597),
                    portraitTop = obj.optFrac("portraitCutoutTop", "portraitScreenTop", 0.17),
                    portraitRight = obj.optFrac("portraitCutoutRight", "portraitScreenRight", 0.9403),
                    portraitBottom = obj.optFrac("portraitCutoutBottom", "portraitScreenBottom", 0.4675),
                )
            }
        }
        return out
    }

    internal fun acquireStudioBezelLease(
        context: Context,
        styleKey: String,
        isPortrait: Boolean,
        maxW: Int,
        maxH: Int,
        system: ConsoleSystem? = null,
    ): BitmapLease? {
        if (styleKey.isBlank() || styleKey.equals("none", ignoreCase = true) || styleKey.equals("custom", ignoreCase = true)) {
            return null
        }
        val normSys = system?.bezelPlatformKey.orEmpty()
        val suffix = if (isPortrait) "_portrait.webp" else "_landscape.webp"
        val targetMax = maxOf(maxW, maxH).coerceIn(256, 2400)
        val cacheKey = "${normSys}_${styleKey}${suffix}_$targetMax"
        studioCache.get(cacheKey)?.let { existing ->
            if (existing.tryAcquire()) return BitmapLease(existing.bitmap.asImageBitmap(), existing)
        }

        val candidates = buildList {
            if (normSys.isNotBlank()) {
                if (isPortrait) {
                    add("bezels/$normSys/${styleKey}_portrait.webp")
                    add("bezels/$normSys/${styleKey}.webp")
                } else {
                    add("bezels/$normSys/${styleKey}_landscape.webp")
                    add("bezels/$normSys/${styleKey}.webp")
                }
            }
            if (isPortrait) {
                add("bezels/${styleKey}_portrait.webp")
                add("bezels/${styleKey}.webp")
            } else {
                add("bezels/${styleKey}_landscape.webp")
                add("bezels/${styleKey}.webp")
            }
        }
        for (assetPath in candidates) {
            val bmp = runCatching {
                decodeSampledStream({ context.assets.open(assetPath) }, targetMax)
            }.getOrNull()
            if (bmp != null) {
                val rc = RefCountedBitmap(bmp)
                if (rc.tryAcquire()) {
                    studioCache.put(cacheKey, rc)
                    return BitmapLease(bmp.asImageBitmap(), rc)
                }
                rc.release()
            }
        }
        return null
    }

    fun loadStudioBezelBitmap(
        context: Context,
        styleKey: String,
        isPortrait: Boolean,
        maxW: Int,
        maxH: Int,
        system: ConsoleSystem? = null,
    ): ImageBitmap? = acquireStudioBezelLease(context, styleKey, isPortrait, maxW, maxH, system)?.imageBitmap

    suspend fun importCustomBezel(
        context: Context,
        uri: Uri,
        system: ConsoleSystem,
    ): String? = withContext(Dispatchers.IO) {
        val dst = File(bezelsDir(context), "custom_${system.bezelPlatformKey}.png")
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
            if (bytes.isEmpty()) return@runCatching null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return@runCatching null
            FileOutputStream(dst).use { it.write(bytes) }
            customCache.evictAll()
            dst.absolutePath
        }.getOrNull()
    }

    internal fun acquireScaledLease(path: String, maxW: Int, maxH: Int): BitmapLease? {
        if (path.isBlank()) return null
        val f = File(path)
        if (!f.isFile || f.length() <= 0L) return null
        val targetMax = maxOf(maxW, maxH).coerceIn(256, 2048)
        val cacheKey = "${f.absolutePath}_${f.lastModified()}_$targetMax"
        customCache.get(cacheKey)?.let { existing ->
            if (existing.tryAcquire()) return BitmapLease(existing.bitmap.asImageBitmap(), existing)
        }

        val bmp = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, targetMax)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(f.absolutePath, opts)
        }.getOrNull() ?: return null

        val rc = RefCountedBitmap(bmp)
        if (rc.tryAcquire()) {
            customCache.put(cacheKey, rc)
            return BitmapLease(bmp.asImageBitmap(), rc)
        }
        rc.release()
        return null
    }

    fun loadScaledBitmap(path: String, maxW: Int, maxH: Int): ImageBitmap? =
        acquireScaledLease(path, maxW, maxH)?.imageBitmap

    private fun decodeSampledStream(openStream: () -> java.io.InputStream?, targetMax: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream()?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, targetMax)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return openStream()?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    private fun computeInSampleSize(outW: Int, outH: Int, targetMax: Int): Int {
        var sample = 1
        val maxDim = maxOf(outW, outH)
        while (maxDim / sample > targetMax) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }
}

private data class BezelColorTheme(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
)

private fun bezelThemeFor(system: ConsoleSystem): BezelColorTheme = when (system) {
    ConsoleSystem.DREAMCAST -> BezelColorTheme(Color(0xFF1A1E2A), Color(0xFF0A0D16), Color(0xFFF97316))
    ConsoleSystem.VMU -> BezelColorTheme(Color(0xFF0C221A), Color(0xFF06130E), Color(0xFF10B981))
    ConsoleSystem.NAOMI -> BezelColorTheme(Color(0xFF122244), Color(0xFF080E1C), Color(0xFF38BDF8))
    ConsoleSystem.NAOMI2 -> BezelColorTheme(Color(0xFF1C1742), Color(0xFF0B091D), Color(0xFF818CF8))
    ConsoleSystem.ATOMISWAVE -> BezelColorTheme(Color(0xFF28160E), Color(0xFF120A06), Color(0xFFFB923C))
    ConsoleSystem.HIKARU -> BezelColorTheme(Color(0xFF231D12), Color(0xFF0F0D09), Color(0xFFFACC15))
    ConsoleSystem.SYSTEM_SP -> BezelColorTheme(Color(0xFF261221), Color(0xFF10070E), Color(0xFFF472B6))
}

internal fun DrawScope.drawStudioImageBezelFrame(
    bmp: ImageBitmap,
    screenRect: Rect,
    cw: Int,
    ch: Int,
    cutout: BezelCutoutSpec?,
) {
    val bw = bmp.width.coerceAtLeast(4)
    val bh = bmp.height.coerceAtLeast(4)
    val isLandscape = cw >= ch
    if (isLandscape) {
        val leftFrac = cutout?.left ?: 0.1719f
        val rightFrac = cutout?.right ?: 0.8281f
        val srcCutLeft = (bw * leftFrac).roundToInt().coerceIn(8, bw / 2 - 4)
        val srcCutRight = (bw * rightFrac).roundToInt().coerceIn(bw / 2 + 4, bw - 8)
        val leftDstW = screenRect.left.roundToInt().coerceAtLeast(0)
        val rightDstX = screenRect.right.roundToInt().coerceAtMost(cw)
        val rightDstW = (cw - rightDstX).coerceAtLeast(0)

        if (leftDstW > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(0, 0),
                srcSize = IntSize(srcCutLeft, bh),
                dstOffset = IntOffset(0, 0),
                dstSize = IntSize(leftDstW, ch),
            )
        }
        if (rightDstW > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(srcCutRight, 0),
                srcSize = IntSize(bw - srcCutRight, bh),
                dstOffset = IntOffset(rightDstX, 0),
                dstSize = IntSize(rightDstW, ch),
            )
        }
        val topDstH = screenRect.top.roundToInt().coerceAtLeast(0)
        val botDstY = screenRect.bottom.roundToInt().coerceIn(topDstH, ch)
        val botDstH = (ch - botDstY).coerceAtLeast(0)
        val srcTopH = (bh * (cutout?.top ?: 0.0622f)).roundToInt().coerceIn(4, bh / 3)
        val srcBotY = (bh * (cutout?.bottom ?: 0.9378f)).roundToInt().coerceIn(bh * 2 / 3, bh - 4)
        if (topDstH > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(srcCutLeft, 0),
                srcSize = IntSize((srcCutRight - srcCutLeft).coerceAtLeast(4), srcTopH),
                dstOffset = IntOffset(leftDstW, 0),
                dstSize = IntSize((rightDstX - leftDstW).coerceAtLeast(1), topDstH),
            )
        }
        if (botDstH > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(srcCutLeft, srcBotY),
                srcSize = IntSize((srcCutRight - srcCutLeft).coerceAtLeast(4), (bh - srcBotY).coerceAtLeast(4)),
                dstOffset = IntOffset(leftDstW, botDstY),
                dstSize = IntSize((rightDstX - leftDstW).coerceAtLeast(1), botDstH),
            )
        }
    } else {
        val topFrac = cutout?.portraitTop ?: 0.17f
        val botFrac = cutout?.portraitBottom ?: 0.4675f
        val srcCutTop = (bh * topFrac).roundToInt().coerceIn(8, bh / 2)
        val srcCutBot = (bh * botFrac).roundToInt().coerceIn(bh / 2, bh - 8)
        val dstTopH = screenRect.top.roundToInt().coerceAtLeast(0)
        val dstBotY = screenRect.bottom.roundToInt().coerceIn(dstTopH, ch)
        val dstBotH = (ch - dstBotY).coerceAtLeast(0)
        if (dstTopH > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(0, 0),
                srcSize = IntSize(bw, srcCutTop),
                dstOffset = IntOffset(0, 0),
                dstSize = IntSize(cw, dstTopH),
            )
        }
        if (dstBotH > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(0, srcCutBot),
                srcSize = IntSize(bw, (bh - srcCutBot).coerceAtLeast(4)),
                dstOffset = IntOffset(0, dstBotY),
                dstSize = IntSize(cw, dstBotH),
            )
        }
        val dstLeftW = screenRect.left.roundToInt().coerceAtLeast(0)
        val dstRightX = screenRect.right.roundToInt().coerceAtMost(cw)
        val dstRightW = (cw - dstRightX).coerceAtLeast(0)
        val midH = (dstBotY - dstTopH).coerceAtLeast(1)
        val srcSideW = (bw * 0.06f).roundToInt().coerceIn(4, bw / 4)
        if (dstLeftW > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(0, srcCutTop),
                srcSize = IntSize(srcSideW, (srcCutBot - srcCutTop).coerceAtLeast(4)),
                dstOffset = IntOffset(0, dstTopH),
                dstSize = IntSize(dstLeftW, midH),
            )
        }
        if (dstRightW > 0) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset(bw - srcSideW, srcCutTop),
                srcSize = IntSize(srcSideW, (srcCutBot - srcCutTop).coerceAtLeast(4)),
                dstOffset = IntOffset(dstRightX, dstTopH),
                dstSize = IntSize(dstRightW, midH),
            )
        }
    }
}

internal fun DrawScope.drawProceduralBezelArtwork(
    system: ConsoleSystem,
    style: SystemBezelStyle,
    screenRect: Rect,
    w: Float,
    h: Float,
) {
    val theme = bezelThemeFor(system)
    val bgTop = when (style) {
        SystemBezelStyle.CYBER_ARCADE -> Color(0xFF0C1226)
        SystemBezelStyle.MUSEUM_DARK -> Color(0xFF0F1014)
        SystemBezelStyle.RETRO_MAGAZINE -> Color(0xFF1A1526)
        else -> theme.primary
    }
    val bgBot = when (style) {
        SystemBezelStyle.CYBER_ARCADE -> Color(0xFF050712)
        SystemBezelStyle.MUSEUM_DARK -> Color(0xFF07080A)
        else -> theme.secondary
    }
    drawRect(Brush.verticalGradient(listOf(bgTop, bgBot)))

    val accent = when (style) {
        SystemBezelStyle.CYBER_ARCADE -> Color(0xFF00E5FF)
        SystemBezelStyle.SUPER_BORDER -> Color(0xFFFACC15)
        SystemBezelStyle.RETRO_MAGAZINE -> Color(0xFFFF2E93)
        else -> theme.accent
    }
    if (screenRect.left > 18f) {
        drawLine(accent.copy(alpha = 0.45f), Offset(screenRect.left - 8f, 0f), Offset(screenRect.left - 8f, h), strokeWidth = 2f)
    }
    if (w - screenRect.right > 18f) {
        drawLine(accent.copy(alpha = 0.45f), Offset(screenRect.right + 8f, 0f), Offset(screenRect.right + 8f, h), strokeWidth = 2f)
    }
}

internal fun DrawScope.drawBezelInnerFrame(screenRect: Rect) {
    val pad = 5f
    val outer = Rect(
        (screenRect.left - pad).coerceAtLeast(0f),
        (screenRect.top - pad).coerceAtLeast(0f),
        screenRect.right + pad,
        screenRect.bottom + pad,
    )
    drawRoundRect(
        color = Color(0xCC06080E),
        topLeft = outer.topLeft,
        size = outer.size,
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(width = 4.5f),
    )
    drawRoundRect(
        color = Color(0x44FFFFFF),
        topLeft = outer.topLeft,
        size = outer.size,
        cornerRadius = CornerRadius(8f, 8f),
        style = Stroke(width = 1.2f),
    )
}
