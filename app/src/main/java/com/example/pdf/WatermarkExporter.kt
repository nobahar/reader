package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

class WatermarkExporter(private val context: Context) {

    suspend fun exportEncryptedSpdf(
        session: DocumentSession,
        targetUri: Uri,
        watermark: WatermarkConfig,
        password: String?,
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val pdfBytes = buildPdfBytes(session, watermark) ?: return@withContext false
            val encryptedBytes = SpdfCrypto.encryptPdfBytes(pdfBytes, password)
            context.contentResolver.openOutputStream(targetUri)?.use { outputStream ->
                outputStream.write(encryptedBytes)
            } ?: return@withContext false
            true
        } catch (e: Exception) {
            false
        }
    }

    private suspend fun buildPdfBytes(
        session: DocumentSession,
        watermark: WatermarkConfig,
    ): ByteArray? {
        val pdfDocument = PdfDocument()
        val logoBitmap: Bitmap? = if (watermark.enabled && watermark.includeLogo) {
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_sayan_logo)
        } else {
            null
        }

        return try {
            val exportWidth = 1240
            for (pageIndex in 0 until session.pageCount) {
                val bitmap = session.renderPage(pageIndex, exportWidth) ?: continue
                val pageInfo = PdfDocument.PageInfo.Builder(
                    bitmap.width,
                    bitmap.height,
                    pageIndex + 1,
                ).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas

                canvas.drawBitmap(bitmap, 0f, 0f, null)

                if (watermark.enabled) {
                    drawWatermark(
                        canvas = canvas,
                        width = bitmap.width.toFloat(),
                        height = bitmap.height.toFloat(),
                        watermark = watermark,
                        logoBitmap = logoBitmap,
                    )
                }

                pdfDocument.finishPage(page)
            }

            val baos = ByteArrayOutputStream()
            pdfDocument.writeTo(baos)
            baos.toByteArray()
        } catch (e: Exception) {
            null
        } finally {
            runCatching { pdfDocument.close() }
            if (logoBitmap != null && !logoBitmap.isRecycled) {
                logoBitmap.recycle()
            }
        }
    }

    private fun drawWatermark(
        canvas: Canvas,
        width: Float,
        height: Float,
        watermark: WatermarkConfig,
        logoBitmap: Bitmap?,
    ) {
        val alphaInt = (watermark.opacity.coerceIn(0.05f, 0.6f) * 255).roundToInt()
        val label = watermark.text.trim().ifEmpty { "SAYAN Press" }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 48, 74)
            alpha = alphaInt
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (alphaInt * 0.9f).roundToInt().coerceIn(10, 255)
        }

        when (watermark.style) {
            WatermarkStyle.DIAGONAL -> {
                textPaint.textSize = (width * 0.075f).coerceIn(36f, 110f)
                canvas.save()
                canvas.translate(width / 2f, height / 2f)
                canvas.rotate(-34f)

                if (logoBitmap != null) {
                    val logoSize = (width * 0.18f).coerceIn(90f, 220f)
                    val dst = RectF(-logoSize / 2f, -logoSize - 16f, logoSize / 2f, -16f)
                    canvas.drawBitmap(logoBitmap, null, dst, logoPaint)
                    canvas.drawText(label, 0f, textPaint.textSize * 0.95f, textPaint)
                } else {
                    canvas.drawText(label, 0f, textPaint.textSize * 0.35f, textPaint)
                }
                canvas.restore()
            }

            WatermarkStyle.TILED -> {
                textPaint.textSize = (width * 0.042f).coerceIn(24f, 56f)
                val stepX = width * 0.44f
                val stepY = height * 0.24f
                val logoSize = (width * 0.085f).coerceIn(48f, 100f)

                var row = 0
                var y = stepY * 0.4f
                while (y < height + stepY * 0.5f) {
                    val offsetX = if (row % 2 == 1) stepX * 0.45f else 0f
                    var x = -stepX * 0.2f + offsetX
                    while (x < width + stepX * 0.3f) {
                        canvas.save()
                        canvas.translate(x, y)
                        canvas.rotate(-30f)
                        if (logoBitmap != null) {
                            val dst = RectF(-logoSize / 2f, -logoSize - 8f, logoSize / 2f, -8f)
                            canvas.drawBitmap(logoBitmap, null, dst, logoPaint)
                            canvas.drawText(label, 0f, textPaint.textSize * 0.9f, textPaint)
                        } else {
                            canvas.drawText(label, 0f, 0f, textPaint)
                        }
                        canvas.restore()
                        x += stepX
                    }
                    y += stepY
                    row++
                }
            }

            WatermarkStyle.STAMP -> {
                textPaint.textSize = (width * 0.032f).coerceIn(22f, 44f)
                textPaint.textAlign = Paint.Align.LEFT
                val padding = width * 0.045f
                val bounds = Rect()
                textPaint.getTextBounds(label, 0, label.length, bounds)
                val logoSize = if (logoBitmap != null) textPaint.textSize * 1.6f else 0f
                val gap = if (logoBitmap != null) 14f else 0f
                val totalW = logoSize + gap + bounds.width()
                val startX = width - padding - totalW
                val baseY = height - padding

                if (logoBitmap != null) {
                    val dst = RectF(
                        startX,
                        baseY - logoSize * 0.85f,
                        startX + logoSize,
                        baseY + logoSize * 0.15f,
                    )
                    canvas.drawBitmap(logoBitmap, null, dst, logoPaint)
                }
                canvas.drawText(label, startX + logoSize + gap, baseY, textPaint)
            }
        }
    }
}
