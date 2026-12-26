package com.nothing.music.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import android.util.LruCache
import androidx.core.content.res.ResourcesCompat
import com.nothing.music.R
import java.io.File
import java.io.FileOutputStream
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class WidgetGlyph {
    PREV,
    NEXT,
    PLAY,
    PAUSE,
    SHUFFLE,
    REPEAT_OFF,
    REPEAT_ALL,
    REPEAT_ONE,
    LIVE_DOT
}

object WidgetBitmapRenderer {

    private const val MAX_CACHE_BYTES = 12 * 1024 * 1024
    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    @Volatile
    private var dotoTypeface: Typeface? = null

    fun getDotoTypeface(context: Context): Typeface {
        dotoTypeface?.let { return it }
        val loaded = runCatching { ResourcesCompat.getFont(context, R.font.doto_regular) }.getOrNull()
            ?: runCatching { ResourcesCompat.getFont(context, R.font.dotgothic16_regular) }.getOrNull()
            ?: Typeface.MONOSPACE
        dotoTypeface = loaded
        return loaded
    }

    fun dpToPx(context: Context, dp: Float): Int {
        return (dp * context.resources.displayMetrics.density).toInt().coerceAtLeast(1)
    }

    fun spToPx(context: Context, sp: Float): Float {
        return sp * context.resources.displayMetrics.scaledDensity
    }

    fun clearCache() {
        cache.evictAll()
    }

    fun renderDotoText(
        context: Context,
        text: String,
        sizeSp: Float,
        colorInt: Int,
        maxWidthDp: Float,
        letterSpacing: Float = 0.05f,
        centered: Boolean = false
    ): Bitmap {
        val safeText = text.ifBlank { " " }
        val maxW = dpToPx(context, maxWidthDp)
        val key = "txt|$safeText|$sizeSp|$colorInt|$maxW|$letterSpacing|$centered"
        cache.get(key)?.let { if (!it.isRecycled) return it }

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = getDotoTypeface(context)
            textSize = spToPx(context, sizeSp)
            color = colorInt
            this.letterSpacing = letterSpacing
        }

        val ellipsized = TextUtils.ellipsize(safeText, paint, maxW.toFloat(), TextUtils.TruncateAt.END).toString()
        val measuredW = paint.measureText(ellipsized).toInt().coerceIn(4, maxW)
        val fm = paint.fontMetrics
        val h = (fm.descent - fm.ascent + 2f).toInt().coerceAtLeast(8)
        val outW = if (centered) maxW else measuredW

        val bmp = Bitmap.createBitmap(outW, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val x = if (centered) ((outW - measuredW) / 2f).coerceAtLeast(0f) else 0f
        canvas.drawText(ellipsized, x, -fm.ascent, paint)
        cache.put(key, bmp)
        return bmp
    }

    fun renderHalftoneArt(
        context: Context,
        albumId: Long,
        sizeDp: Float,
        palette: WidgetPalette,
        gridCount: Int = 28
    ): Bitmap {
        val sizePx = dpToPx(context, sizeDp).coerceIn(48, 360)
        val key = "art|$albumId|${palette.key}|$sizePx|$gridCount"
        cache.get(key)?.let { if (!it.isRecycled) return it }

        val diskDir = File(context.cacheDir, "widget_halftone")
        if (!diskDir.exists()) diskDir.mkdirs()
        val diskFile = File(diskDir, "h_${albumId}_${palette.key}_${sizePx}_$gridCount.png")
        if (albumId > 0L && diskFile.exists()) {
            BitmapFactory.decodeFile(diskFile.absolutePath)?.let { loaded ->
                cache.put(key, loaded)
                return loaded
            }
        }

        val source = if (albumId > 0L) decodeSmallAlbumArt(context, albumId, gridCount) else null
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        if (!palette.isTransparent) {
            canvas.drawColor(palette.bgColorInt)
        }

        val cell = sizePx.toFloat() / gridCount.toFloat()
        val maxR = cell * 0.46f
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = palette.fgColorInt
        }

        if (source != null) {
            val scaled = Bitmap.createScaledBitmap(source, gridCount, gridCount, true)
            if (scaled != source) source.recycle()
            for (y in 0 until gridCount) {
                for (x in 0 until gridCount) {
                    val px = scaled.getPixel(x, y)
                    val r = Color.red(px)
                    val g = Color.green(px)
                    val b = Color.blue(px)
                    val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                    val intensity = if (palette.isLight) (1f - lum) else lum
                    val radius = maxR * (0.12f + 0.88f * intensity)
                    if (radius >= 0.65f) {
                        dotPaint.alpha = (45 + (210 * intensity)).toInt().coerceIn(30, 255)
                        val cx = (x + 0.5f) * cell
                        val cy = (y + 0.5f) * cell
                        canvas.drawCircle(cx, cy, radius, dotPaint)
                    }
                }
            }
            scaled.recycle()
            runCatching {
                FileOutputStream(diskFile).use { fos ->
                    out.compress(Bitmap.CompressFormat.PNG, 90, fos)
                }
            }
        } else {
            // Geometric dot-matrix vinyl disc fallback with Nothing red center dot
            val center = (gridCount - 1) / 2f
            val outerR = gridCount * 0.44f
            val innerR = gridCount * 0.13f
            for (y in 0 until gridCount) {
                for (x in 0 until gridCount) {
                    val dist = hypot(x - center, y - center)
                    val cx = (x + 0.5f) * cell
                    val cy = (y + 0.5f) * cell
                    when {
                        dist <= innerR * 0.65f -> {
                            dotPaint.color = palette.accentRedInt
                            dotPaint.alpha = 255
                            canvas.drawCircle(cx, cy, maxR * 0.85f, dotPaint)
                        }
                        dist in (innerR * 1.15f)..outerR -> {
                            val ring = ((dist * 1.3f).toInt() % 2 == 0)
                            dotPaint.color = if (ring) palette.fgColorInt else palette.mutedColorInt
                            dotPaint.alpha = if (ring) 210 else 110
                            canvas.drawCircle(cx, cy, maxR * (if (ring) 0.72f else 0.45f), dotPaint)
                        }
                    }
                }
            }
        }

        cache.put(key, out)
        return out
    }

    private fun decodeSmallAlbumArt(context: Context, albumId: Long, target: Int): Bitmap? {
        return runCatching {
            val uri = Uri.parse("content://media/external/audio/albumart/$albumId")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            val minDim = min(bounds.outWidth, bounds.outHeight)
            while (minDim / (sample * 2) >= target * 2 && sample < 16) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }

    fun renderDottedProgress(
        context: Context,
        fraction: Float,
        dotCount: Int,
        widthDp: Float,
        heightDp: Float,
        palette: WidgetPalette
    ): Bitmap {
        val w = dpToPx(context, widthDp).coerceAtLeast(48)
        val h = dpToPx(context, heightDp).coerceAtLeast(8)
        val clamped = fraction.coerceIn(0f, 1f)
        val headIdx = (clamped * (dotCount - 1)).toInt().coerceIn(0, dotCount - 1)
        val key = "prog|$headIdx|$dotCount|$w|$h|${palette.key}"
        cache.get(key)?.let { if (!it.isRecycled) return it }

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        val step = w.toFloat() / dotCount.toFloat()
        val baseR = min(step * 0.28f, h * 0.34f).coerceAtLeast(1.5f)
        val headR = min(step * 0.40f, h * 0.46f).coerceAtLeast(2.2f)
        val cy = h / 2f

        for (i in 0 until dotCount) {
            val cx = (i + 0.5f) * step
            when {
                i == headIdx -> {
                    paint.color = palette.accentRedInt
                    canvas.drawCircle(cx, cy, headR, paint)
                }
                i < headIdx -> {
                    paint.color = palette.fgColorInt
                    canvas.drawCircle(cx, cy, baseR, paint)
                }
                else -> {
                    paint.color = palette.mutedColorInt
                    canvas.drawCircle(cx, cy, baseR * 0.85f, paint)
                }
            }
        }
        cache.put(key, bmp)
        return bmp
    }

    fun renderGlyph(
        context: Context,
        glyph: WidgetGlyph,
        sizeDp: Float,
        palette: WidgetPalette,
        active: Boolean = false
    ): Bitmap {
        val sizePx = dpToPx(context, sizeDp).coerceIn(16, 160)
        val key = "glyph|${glyph.name}|$sizePx|${palette.key}|$active"
        cache.get(key)?.let { if (!it.isRecycled) return it }

        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val fg = if (active) palette.accentRedInt else palette.fgColorInt
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = fg
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, sizePx * 0.08f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = fg
        }

        val s = sizePx.toFloat()
        when (glyph) {
            WidgetGlyph.LIVE_DOT -> {
                fillPaint.color = if (active) palette.accentRedInt else palette.mutedColorInt
                canvas.drawCircle(s * 0.5f, s * 0.5f, s * 0.34f, fillPaint)
            }
            WidgetGlyph.PLAY -> {
                val p = Path().apply {
                    moveTo(s * 0.30f, s * 0.22f)
                    lineTo(s * 0.78f, s * 0.50f)
                    lineTo(s * 0.30f, s * 0.78f)
                    close()
                }
                canvas.drawPath(p, fillPaint)
            }
            WidgetGlyph.PAUSE -> {
                val bw = s * 0.14f
                canvas.drawRect(s * 0.28f, s * 0.24f, s * 0.28f + bw, s * 0.76f, fillPaint)
                canvas.drawRect(s * 0.58f, s * 0.24f, s * 0.58f + bw, s * 0.76f, fillPaint)
            }
            WidgetGlyph.PREV -> {
                val barW = s * 0.09f
                canvas.drawRect(s * 0.22f, s * 0.26f, s * 0.22f + barW, s * 0.74f, fillPaint)
                val p = Path().apply {
                    moveTo(s * 0.74f, s * 0.26f)
                    lineTo(s * 0.36f, s * 0.50f)
                    lineTo(s * 0.74f, s * 0.74f)
                    close()
                }
                canvas.drawPath(p, fillPaint)
            }
            WidgetGlyph.NEXT -> {
                val barW = s * 0.09f
                canvas.drawRect(s * 0.69f, s * 0.26f, s * 0.69f + barW, s * 0.74f, fillPaint)
                val p = Path().apply {
                    moveTo(s * 0.26f, s * 0.26f)
                    lineTo(s * 0.64f, s * 0.50f)
                    lineTo(s * 0.26f, s * 0.74f)
                    close()
                }
                canvas.drawPath(p, fillPaint)
            }
            WidgetGlyph.SHUFFLE -> {
                val p1 = Path().apply {
                    moveTo(s * 0.20f, s * 0.32f)
                    lineTo(s * 0.42f, s * 0.32f)
                    lineTo(s * 0.60f, s * 0.68f)
                    lineTo(s * 0.80f, s * 0.68f)
                }
                val p2 = Path().apply {
                    moveTo(s * 0.20f, s * 0.68f)
                    lineTo(s * 0.42f, s * 0.68f)
                    lineTo(s * 0.60f, s * 0.32f)
                    lineTo(s * 0.80f, s * 0.32f)
                }
                canvas.drawPath(p1, strokePaint)
                canvas.drawPath(p2, strokePaint)
                canvas.drawCircle(s * 0.80f, s * 0.32f, s * 0.06f, fillPaint)
                canvas.drawCircle(s * 0.80f, s * 0.68f, s * 0.06f, fillPaint)
            }
            WidgetGlyph.REPEAT_OFF, WidgetGlyph.REPEAT_ALL, WidgetGlyph.REPEAT_ONE -> {
                if (glyph == WidgetGlyph.REPEAT_OFF) {
                    strokePaint.color = palette.secondaryColorInt
                    fillPaint.color = palette.secondaryColorInt
                }
                val p = Path().apply {
                    moveTo(s * 0.22f, s * 0.44f)
                    lineTo(s * 0.22f, s * 0.30f)
                    lineTo(s * 0.78f, s * 0.30f)
                    moveTo(s * 0.78f, s * 0.56f)
                    lineTo(s * 0.78f, s * 0.70f)
                    lineTo(s * 0.22f, s * 0.70f)
                }
                canvas.drawPath(p, strokePaint)
                canvas.drawCircle(s * 0.78f, s * 0.30f, s * 0.06f, fillPaint)
                canvas.drawCircle(s * 0.22f, s * 0.70f, s * 0.06f, fillPaint)
                if (glyph == WidgetGlyph.REPEAT_ONE) {
                    fillPaint.color = palette.accentRedInt
                    canvas.drawCircle(s * 0.50f, s * 0.50f, s * 0.09f, fillPaint)
                }
            }
        }
        cache.put(key, bmp)
        return bmp
    }

    fun renderSevenDayChart(
        context: Context,
        dailyMinutes: List<Long>,
        widthDp: Float,
        heightDp: Float,
        palette: WidgetPalette
    ): Bitmap {
        val w = dpToPx(context, widthDp).coerceAtLeast(60)
        val h = dpToPx(context, heightDp).coerceAtLeast(28)
        val vals = if (dailyMinutes.size == 7) dailyMinutes else List(7) { dailyMinutes.getOrElse(it) { 0L } }
        val key = "chart|${vals.joinToString(",")}|$w|$h|${palette.key}"
        cache.get(key)?.let { if (!it.isRecycled) return it }

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

        val cols = 7
        val rows = 5
        val maxVal = max(15L, vals.maxOrNull() ?: 15L)
        val colW = w.toFloat() / cols
        val rowH = h.toFloat() / rows
        val r = min(colW, rowH) * 0.30f

        for (c in 0 until cols) {
            val mins = vals[c]
            val filledRows = if (mins <= 0L) 0 else ((mins.toFloat() / maxVal) * rows).toInt().coerceIn(1, rows)
            val cx = (c + 0.5f) * colW
            for (row in 0 until rows) {
                val rowFromBottom = rows - 1 - row
                val cy = (row + 0.5f) * rowH
                when {
                    rowFromBottom < filledRows -> {
                        val isTodayTop = (c == cols - 1 && rowFromBottom == filledRows - 1)
                        paint.color = if (isTodayTop) palette.accentRedInt else palette.fgColorInt
                        canvas.drawCircle(cx, cy, r, paint)
                    }
                    else -> {
                        paint.color = palette.mutedColorInt
                        canvas.drawCircle(cx, cy, r * 0.72f, paint)
                    }
                }
            }
        }
        cache.put(key, bmp)
        return bmp
    }

    /**
     * Renders an expressive Material 3-style sinusoidal wavy progress bar for Glance widgets.
     */
    fun renderWavyProgressBar(
        context: Context,
        progress: Float,
        widthDp: Float,
        heightDp: Float = 14f,
        activeColorInt: Int,
        trackColorInt: Int,
        animatePhase: Float = 0f
    ): Bitmap {
        val w = dpToPx(context, widthDp).coerceAtLeast(40)
        val h = dpToPx(context, heightDp).coerceAtLeast(12)
        val clamped = progress.coerceIn(0f, 1f)
        val bucket = (clamped * 100f).toInt()
        val key = "wavy_${w}_${h}_${bucket}_${activeColorInt}_${trackColorInt}"
        cache.get(key)?.let { return it }

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cy = h / 2f
        val stroke = (h * 0.22f).coerceAtLeast(2.5f)
        val pad = stroke
        val usableW = (w - pad * 2f).coerceAtLeast(1f)
        val splitX = pad + usableW * clamped

        // Unplayed straight track
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = trackColorInt
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
        }
        if (splitX < w - pad) {
            canvas.drawLine(splitX, cy, w - pad, cy, trackPaint)
        }

        // Played wavy track
        val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = activeColorInt
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        if (clamped > 0.005f) {
            val amp = (h * 0.26f).coerceAtLeast(2f)
            val wavelength = (h * 1.9f).coerceAtLeast(12f)
            val path = Path()
            var x = pad
            val step = 2f
            var first = true
            while (x <= splitX) {
                val y = cy + (kotlin.math.sin(((x - pad) / wavelength * 2f * Math.PI) + animatePhase) * amp).toFloat()
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += step
            }
            canvas.drawPath(path, wavePaint)
        }

        // Soft glowing thumb dot
        val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = activeColorInt
            style = Paint.Style.FILL
        }
        canvas.drawCircle(splitX, cy, stroke * 1.15f, thumbPaint)

        cache.put(key, bmp)
        return bmp
    }

    /**
     * Renders a crisp rounded-corner album artwork bitmap for expressive widgets.
     */
    fun renderRoundedArtwork(
        context: Context,
        albumId: Long,
        sizeDp: Float,
        cornerDp: Float = 16f,
        grayscale: Boolean = false
    ): Bitmap {
        val px = dpToPx(context, sizeDp).coerceAtLeast(32)
        val r = dpToPx(context, cornerDp).toFloat()
        val key = "rart_${albumId}_${px}_${r.toInt()}_$grayscale"
        cache.get(key)?.let { return it }

        val src = decodeSmallAlbumArt(context, albumId, px)
        val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val path = Path().apply {
            addRoundRect(0f, 0f, px.toFloat(), px.toFloat(), r, r, Path.Direction.CW)
        }
        canvas.clipPath(path)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (grayscale) {
            val cm = android.graphics.ColorMatrix().apply { setSaturation(0f) }
            paint.colorFilter = android.graphics.ColorMatrixColorFilter(cm)
        }
        if (src != null) {
            val scale = max(px.toFloat() / src.width, px.toFloat() / src.height)
            val dw = src.width * scale
            val dh = src.height * scale
            val dx = (px - dw) / 2f
            val dy = (px - dh) / 2f
            canvas.drawBitmap(src, null, android.graphics.RectF(dx, dy, dx + dw, dy + dh), paint)
        } else {
            paint.color = Color.parseColor("#24242A")
            canvas.drawRect(0f, 0f, px.toFloat(), px.toFloat(), paint)
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#44444E") }
            canvas.drawCircle(px / 2f, px / 2f, px * 0.22f, dotPaint)
        }

        cache.put(key, out)
        return out
    }

    /**
     * Extracts a vibrant yet readable accent color from the album artwork for Adaptive widgets.
     */
    fun extractAdaptiveAccent(context: Context, albumId: Long, fallback: Int = Color.parseColor("#E6E6EE")): Int {
        if (albumId <= 0L) return fallback
        val src = decodeSmallAlbumArt(context, albumId, 48) ?: return fallback
        var bestColor = fallback
        var bestScore = -1f
        val hsv = FloatArray(3)
        for (y in 0 until src.height step 4) {
            for (x in 0 until src.width step 4) {
                val c = src.getPixel(x, y)
                Color.colorToHSV(c, hsv)
                val sat = hsv[1]
                val valB = hsv[2]
                val score = sat * (if (valB in 0.35f..0.95f) 1.3f else 0.5f)
                if (score > bestScore && sat > 0.18f && valB > 0.25f) {
                    bestScore = score
                    hsv[2] = valB.coerceIn(0.72f, 0.94f)
                    hsv[1] = sat.coerceIn(0.28f, 0.65f)
                    bestColor = Color.HSVToColor(hsv)
                }
            }
        }
        return bestColor
    }

    /**
     * Renders a circular vinyl record with concentric grooves and centered circular album artwork.
     */
    fun renderVinylRecord(
        context: Context,
        albumId: Long,
        sizeDp: Float = 136f,
        ringColorInt: Int = Color.parseColor("#E6C6A8")
    ): Bitmap {
        val px = dpToPx(context, sizeDp).coerceAtLeast(64)
        val key = "vinyl_${albumId}_${px}_$ringColorInt"
        cache.get(key)?.let { if (!it.isRecycled) return it }

        val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cx = px / 2f
        val cy = px / 2f
        val outerR = px * 0.48f

        // Base vinyl disc
        val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#181514")
        }
        canvas.drawCircle(cx, cy, outerR, discPaint)

        // Subtle outer rim highlight
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1.5f, px * 0.008f)
            color = Color.parseColor("#35302E")
        }
        canvas.drawCircle(cx, cy, outerR - rimPaint.strokeWidth, rimPaint)

        // Concentric vinyl grooves
        val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, px * 0.004f)
        }
        val labelR = outerR * 0.54f
        var r = labelR + (outerR - labelR) * 0.14f
        var idx = 0
        while (r < outerR * 0.96f) {
            groovePaint.color = if (idx % 3 == 0) Color.parseColor("#2B2624") else Color.parseColor("#211D1C")
            canvas.drawCircle(cx, cy, r, groovePaint)
            r += outerR * 0.045f
            idx++
        }

        // Accent ring around inner album label
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, px * 0.014f)
            color = ringColorInt
        }
        canvas.drawCircle(cx, cy, labelR + ringPaint.strokeWidth * 0.5f, ringPaint)

        // Centered circular album artwork
        canvas.save()
        val clipPath = Path().apply {
            addCircle(cx, cy, labelR, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        val artSize = (labelR * 2f).toInt().coerceAtLeast(32)
        val src = if (albumId > 0L) decodeSmallAlbumArt(context, albumId, artSize) else null
        val artPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (src != null) {
            val scale = max(artSize.toFloat() / src.width, artSize.toFloat() / src.height)
            val dw = src.width * scale
            val dh = src.height * scale
            val dx = cx - dw / 2f
            val dy = cy - dh / 2f
            canvas.drawBitmap(src, null, android.graphics.RectF(dx, dy, dx + dw, dy + dh), artPaint)
        } else {
            artPaint.color = Color.parseColor("#2A2625")
            canvas.drawCircle(cx, cy, labelR, artPaint)
            val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ringColorInt
                alpha = 180
            }
            canvas.drawCircle(cx, cy, labelR * 0.14f, holePaint)
        }
        canvas.restore()

        cache.put(key, out)
        return out
    }
}
