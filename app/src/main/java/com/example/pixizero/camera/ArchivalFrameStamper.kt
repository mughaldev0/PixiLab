package com.example.pixizero.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.example.pixizero.state.ExifStampMetadata
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Renders an optional archival monochrome bottom frame border onto captured CC-graded photos
 * stamping `PIXI ZERO  •  ISO  •  SHUTTER  •  KELVIN  •  LUT`.
 */
object ArchivalFrameStamper {

    fun applyStamp(source: Bitmap, meta: ExifStampMetadata): Bitmap {
        val borderSide = (source.width * 0.022f).toInt().coerceIn(16, 48)
        val bottomBarHeight = (source.height * 0.095f).toInt().coerceIn(84, 210)

        val outWidth = source.width + borderSide * 2
        val outHeight = source.height + borderSide + bottomBarHeight

        val result = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)

        // Obsidian Canvas archival frame
        canvas.drawColor(Color.parseColor("#050505"))
        canvas.drawBitmap(source, borderSide.toFloat(), borderSide.toFloat(), null)

        // Crisp 1px hairline rule separating frame from archival data plate
        val ruleY = (borderSide + source.height).toFloat()
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2C2C30")
            strokeWidth = 2f
        }
        canvas.drawLine(borderSide.toFloat(), ruleY, (outWidth - borderSide).toFloat(), ruleY, linePaint)

        val brandTextSize = (bottomBarHeight * 0.28f).coerceIn(22f, 52f)
        val metaTextSize = (bottomBarHeight * 0.21f).coerceIn(16f, 38f)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = brandTextSize
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.14f
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8E8E93")
            textSize = metaTextSize
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.06f
        }
        val rightPaint = Paint(metaPaint).apply {
            textAlign = Paint.Align.RIGHT
        }

        val leftX = borderSide.toFloat() + 6f
        val rightX = (outWidth - borderSide).toFloat() - 6f
        val centerY = ruleY + bottomBarHeight * 0.48f
        val subY = ruleY + bottomBarHeight * 0.78f

        canvas.drawText("PIXI ZERO", leftX, centerY, brandPaint)

        val lutPart = meta.lutName?.let { " • $it" } ?: ""
        val telemetry = "ISO ${meta.iso} • ${meta.shutterSpeedFormatted} • ${meta.kelvin}K • ${meta.focalLabel}$lutPart"
        canvas.drawText(telemetry, leftX, subY, metaPaint)

        val dateStr = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date())
        canvas.drawText(dateStr, rightX, centerY, rightPaint)

        return result
    }
}
