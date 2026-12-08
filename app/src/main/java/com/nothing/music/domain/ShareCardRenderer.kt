package com.nothing.music.domain

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore

object ShareCardRenderer {

    fun saveAndShareInsightsCard(context: Context, summary: MonthlyStatsSummary): Uri? {
        val width = 1080
        val height = 1350
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.BLACK)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(32, 32, 32) }
        var x = 36f
        while (x < width) {
            var y = 36f
            while (y < height) {
                c.drawCircle(x, y, 2f, dotPaint)
                y += 42f
            }
            x += 42f
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(70, 70, 70)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        c.drawRoundRect(48f, 48f, width - 48f, height - 48f, 36f, 36f, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(160, 160, 160)
            textSize = 28f
            typeface = Typeface.MONOSPACE
        }
        val bigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 96f
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
        }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 32f
            typeface = Typeface.MONOSPACE
        }

        c.drawText("MONOTONE // INSIGHTS", 96f, 150f, titlePaint)
        c.drawText(summary.periodLabel, 96f, 200f, subPaint)

        val hrs = summary.totalListenedMs / 3_600_000L
        val mins = (summary.totalListenedMs % 3_600_000L) / 60_000L
        c.drawText("${hrs}H ${"%02d".format(mins)}M", 96f, 330f, bigPaint)
        c.drawText("${summary.uniqueSongsCount} UNIQUE TRACKS · ${summary.totalPlays} PLAYS", 96f, 385f, subPaint)

        var cy = 490f
        c.drawText("TOP ARTISTS", 96f, cy, subPaint)
        cy += 48f
        summary.topArtists.take(5).forEach { a ->
            c.drawText("0${a.rank}  ${a.name.take(28)}", 96f, cy, rowPaint)
            cy += 48f
        }

        cy += 44f
        c.drawText("TOP SONGS", 96f, cy, subPaint)
        cy += 48f
        summary.topSongs.take(5).forEach { s ->
            c.drawText("0${s.rank}  ${s.title.take(28)}", 96f, cy, rowPaint)
            cy += 48f
        }

        c.drawText("OFFLINE // MONOTONE PLAYER", 96f, height - 96f, subPaint)

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "monotone_insights_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Monotone")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return null
        context.contentResolver.openOutputStream(uri)?.use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Share Monotone Insights"))
        return uri
    }
}
