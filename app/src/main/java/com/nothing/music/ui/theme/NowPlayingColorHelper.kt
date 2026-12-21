package com.nothing.music.ui.theme

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object ArtToneCache {
    val lru = LruCache<Long, Pair<Color, Color>>(64)
}

@Composable
fun rememberNowPlayingTones(albumId: Long): Pair<Color, Color> {
    val context = LocalContext.current
    val defaultPair = Color(0xFF141414) to Color(0xFF000000)
    var tones by remember(albumId) { mutableStateOf(ArtToneCache.lru.get(albumId) ?: defaultPair) }

    LaunchedEffect(albumId) {
        if (albumId <= 0L) {
            tones = defaultPair
            return@LaunchedEffect
        }
        ArtToneCache.lru.get(albumId)?.let {
            tones = it
            return@LaunchedEffect
        }
        val computed = extractTones(context, albumId) ?: defaultPair
        ArtToneCache.lru.put(albumId, computed)
        tones = computed
    }
    return tones
}

private suspend fun extractTones(context: Context, albumId: Long): Pair<Color, Color>? =
    withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse("content://media/external/audio/albumart/$albumId")
            val opts = BitmapFactory.Options().apply { inSampleSize = 16 }
            val bmp = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@runCatching null

            var rSum = 0L; var gSum = 0L; var bSum = 0L; var count = 0L
            for (x in 0 until bmp.width) {
                for (y in 0 until bmp.height) {
                    val px = bmp.getPixel(x, y)
                    val r = android.graphics.Color.red(px)
                    val g = android.graphics.Color.green(px)
                    val b = android.graphics.Color.blue(px)
                    val lum = (r + g + b) / 3
                    if (lum in 20..225) {
                        rSum += r; gSum += g; bSum += b; count++
                    }
                }
            }
            bmp.recycle()
            if (count == 0L) return@runCatching null
            val primary = Color(
                red = ((rSum / count) * 0.42f).toInt().coerceIn(10, 120),
                green = ((gSum / count) * 0.42f).toInt().coerceIn(10, 120),
                blue = ((bSum / count) * 0.42f).toInt().coerceIn(10, 120),
                alpha = 255
            )
            val secondary = Color(
                red = ((rSum / count) * 0.16f).toInt().coerceIn(0, 50),
                green = ((gSum / count) * 0.16f).toInt().coerceIn(0, 50),
                blue = ((bSum / count) * 0.16f).toInt().coerceIn(0, 50),
                alpha = 255
            )
            primary to secondary
        }.getOrNull()
    }


private object AmbientAlbumColorCache {
    val lru = LruCache<Long, Color>(64)
}

@Composable
fun rememberAmbientAlbumColor(albumId: Long, seedText: String = ""): Color {
    val context = LocalContext.current
    val fallback = remember(seedText) {
        val hue = ((seedText.hashCode() and 0x7FFFFFFF) % 360).toFloat()
        Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.24f, 0.34f)))
    }
    var color by remember(albumId) {
        mutableStateOf(AmbientAlbumColorCache.lru.get(albumId) ?: fallback)
    }

    LaunchedEffect(albumId) {
        if (albumId <= 0L) {
            color = fallback
            return@LaunchedEffect
        }
        AmbientAlbumColorCache.lru.get(albumId)?.let {
            color = it
            return@LaunchedEffect
        }
        val extracted = extractAmbientAlbumTone(context, albumId) ?: fallback
        AmbientAlbumColorCache.lru.put(albumId, extracted)
        color = extracted
    }
    return color
}

private suspend fun extractAmbientAlbumTone(context: Context, albumId: Long): Color? =
    withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse("content://media/external/audio/albumart/$albumId")
            val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
            val bmp = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@runCatching null

            // Saturation-weighted 24-bin Hue histogram so rich colors (red/blue/teal) win over grey/black/white
            val bins = 24
            val weightSum = FloatArray(bins)
            val hueSin = FloatArray(bins)
            val hueCos = FloatArray(bins)
            val satSum = FloatArray(bins)
            val hsv = FloatArray(3)
            var totalColorful = 0f

            for (x in 0 until bmp.width) {
                for (y in 0 until bmp.height) {
                    val px = bmp.getPixel(x, y)
                    android.graphics.Color.colorToHSV(px, hsv)
                    val s = hsv[1]
                    val v = hsv[2]
                    if (s >= 0.22f && v in 0.14f..0.95f) {
                        val bin = ((hsv[0] / 360f) * bins).toInt().coerceIn(0, bins - 1)
                        val w = s * s * (0.4f + v * 0.6f)
                        weightSum[bin] += w
                        val rad = Math.toRadians(hsv[0].toDouble())
                        hueSin[bin] += (kotlin.math.sin(rad) * w).toFloat()
                        hueCos[bin] += (kotlin.math.cos(rad) * w).toFloat()
                        satSum[bin] += s * w
                        totalColorful += w
                    }
                }
            }
            bmp.recycle()

            if (totalColorful <= 0.1f) {
                // Monochrome/greyscale cover fallback
                return@runCatching Color(0xFF34363C)
            }

            var bestBin = 0
            for (i in 1 until bins) {
                if (weightSum[i] > weightSum[bestBin]) bestBin = i
            }
            val bw = weightSum[bestBin].coerceAtLeast(0.001f)
            val avgAngle = Math.toDegrees(kotlin.math.atan2(hueSin[bestBin].toDouble(), hueCos[bestBin].toDouble())).toFloat()
            val normHue = (avgAngle + 360f) % 360f
            val avgSat = satSum[bestBin] / bw

            val finalSat = avgSat.coerceIn(0.54f, 0.72f)
            val finalVal = 0.48f
            Color(android.graphics.Color.HSVToColor(floatArrayOf(normHue, finalSat, finalVal)))
        }.getOrNull()
    }
