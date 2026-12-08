package com.nothing.music.ui.theme

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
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

@Composable
fun rememberArtworkTintColor(
    albumId: Long,
    customUri: String? = null,
    enabled: Boolean
): Color? {
    if (!enabled) return null
    val context = LocalContext.current
    var extracted by remember(albumId, customUri) { mutableStateOf<Color?>(null) }

    LaunchedEffect(albumId, customUri, enabled) {
        extracted = extractDominantColor(context, albumId, customUri)
    }
    return extracted
}

private suspend fun extractDominantColor(
    context: Context,
    albumId: Long,
    customUri: String?
): Color? = withContext(Dispatchers.IO) {
    val uri = when {
        !customUri.isNullOrBlank() -> Uri.parse(customUri)
        albumId > 0L -> Uri.parse("content://media/external/audio/albumart/$albumId")
        else -> return@withContext null
    }
    runCatching {
        val opts = BitmapFactory.Options().apply { inSampleSize = 16 }
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return@runCatching null

        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        for (x in 0 until bmp.width) {
            for (y in 0 until bmp.height) {
                val px = bmp.getPixel(x, y)
                val r = android.graphics.Color.red(px)
                val g = android.graphics.Color.green(px)
                val b = android.graphics.Color.blue(px)
                // Skip near-pure black/white pixels for richer tint
                val lum = (r + g + b) / 3
                if (lum in 24..232) {
                    rSum += r; gSum += g; bSum += b; count++
                }
            }
        }
        bmp.recycle()
        if (count == 0L) return@runCatching null
        Color(
            red = (rSum / count).toInt().coerceIn(0, 255),
            green = (gSum / count).toInt().coerceIn(0, 255),
            blue = (bSum / count).toInt().coerceIn(0, 255),
            alpha = 255
        )
    }.getOrNull()
}
