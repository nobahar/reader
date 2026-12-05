package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.R
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

class WatermarkExporter(private val context: Context) {

    suspend fun exportEncryptedSpdf(
        session: DocumentSession,
        targetUri: Uri,
        watermark: WatermarkConfig,
        password: String?,
    ): Boolean = withContext(Dispatchers.IO) {
        val tempPdf = File.createTempFile("spdf_export_", ".pdf", context.cacheDir)
        try {
            val sourcePdf = session.sourcePdfFile?.takeIf { it.exists() && it.length() > 0L }

            val readyPdfFile: File = if (sourcePdf != null) {
                if (!watermark.enabled) {
                    // Direct copy preserves 100% original PDF text layer, fonts, and searchability
                    sourcePdf
                } else {
                    PdfTextSearcher.ensureInitialized(context)
                    val stamped = runCatching {
                        val logoBitmap = if (watermark.includeLogo) {
                            BitmapFactory.decodeResource(context.resources, R.drawable.ic_sayan_logo)
                        } else {
                            null
                        }
                        try {
                            val imageCache = HashMap<WatermarkImageKey, PDImageXObject>()
                            stampWatermarkWithPdfBox(
                                sourcePdf = sourcePdf,
                                outputPdf = tempPdf,
                            ) { doc, page, box, targetW, targetH, rotation ->
                                val key = WatermarkImageKey(targetW, targetH, rotation)
                                val wmImage = imageCache[key] ?: run {
                                    val bmp = renderWatermarkOverlayBitmap(
                                        visualWidthPx = targetW,
                                        visualHeightPx = targetH,
                                        rotationDeg = rotation,
                                        watermark = watermark,
                                        logoBitmap = logoBitmap,
                                    ) ?: return@stampWatermarkWithPdfBox false
                                    try {
                                        LosslessFactory.createFromImage(doc, bmp).also {
                                            imageCache[key] = it
                                        }
                                    } finally {
                                        if (!bmp.isRecycled) bmp.recycle()
                                    }
                                }
                                PDPageContentStream(
                                    doc,
                                    page,
                                    PDPageContentStream.AppendMode.APPEND,
                                    true,
                                    true,
                                ).use { contentStream ->
                                    contentStream.drawImage(
                                        wmImage,
                                        box.lowerLeftX,
                                        box.lowerLeftY,
                                        box.width,
                                        box.height,
                                    )
                                }
                                true
                            }
                        } finally {
                            if (logoBitmap != null && !logoBitmap.isRecycled) {
                                logoBitmap.recycle()
                            }
                        }
                    }.getOrDefault(false)

                    if (stamped && tempPdf.length() > 0L) {
                        tempPdf
                    } else {
                        // Raster fallback only if source PDF cannot be modified by PDFBox
                        if (!buildRasterPdfFile(session, watermark, tempPdf)) {
                            return@withContext false
                        }
                        tempPdf
                    }
                }
            } else {
                // Image-only ZIP .spdf sessions have no vector PDF source
                if (!buildRasterPdfFile(session, watermark, tempPdf)) {
                    return@withContext false
                }
                tempPdf
            }

            context.contentResolver.openOutputStream(targetUri)?.use { outputStream ->
                SpdfCrypto.encryptFileToStream(
                    plainPdfFile = readyPdfFile,
                    outputStream = outputStream,
                    password = password,
                )
            } ?: return@withContext false

            true
        } catch (_: Exception) {
            false
        } finally {
            tempPdf.delete()
        }
    }

    private fun renderWatermarkOverlayBitmap(
        visualWidthPx: Int,
        visualHeightPx: Int,
        rotationDeg: Int,
        watermark: WatermarkConfig,
        logoBitmap: Bitmap?,
    ): Bitmap? {
        if (visualWidthPx <= 0 || visualHeightPx <= 0) return null
        val baseBitmap = Bitmap.createBitmap(visualWidthPx, visualHeightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(baseBitmap)
        drawWatermark(
            canvas = canvas,
            width = visualWidthPx.toFloat(),
            height = visualHeightPx.toFloat(),
            watermark = watermark,
            logoBitmap = logoBitmap,
        )

        return if (rotationDeg != 0) {
            val matrix = Matrix().apply { postRotate(-rotationDeg.toFloat()) }
            Bitmap.createBitmap(baseBitmap, 0, 0, baseBitmap.width, baseBitmap.height, matrix, true).also {
                if (it !== baseBitmap && !baseBitmap.isRecycled) baseBitmap.recycle()
            }
        } else {
            baseBitmap
        }
    }

    private suspend fun buildRasterPdfFile(
        session: DocumentSession,
        watermark: WatermarkConfig,
        outputPdf: File,
    ): Boolean {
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

            FileOutputStream(outputPdf).use { out ->
                pdfDocument.writeTo(out)
            }
            outputPdf.length() > 0L
        } catch (_: Exception) {
            false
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

    companion object {
        private data class WatermarkImageKey(
            val widthPx: Int,
            val heightPx: Int,
            val rotationDeg: Int,
        )

        /**
         * Appends a watermark overlay onto every PDF page via AppendMode.APPEND while keeping
         * all existing vector text, fonts, and ToUnicode CMaps completely intact for search.
         */
        fun stampWatermarkWithPdfBox(
            sourcePdf: File,
            outputPdf: File,
            appendOverlay: (
                doc: PDDocument,
                page: PDPage,
                box: PDRectangle,
                targetWidthPx: Int,
                targetHeightPx: Int,
                rotationDeg: Int,
            ) -> Boolean,
        ): Boolean {
            val document = runCatching {
                PDDocument.load(sourcePdf, "", MemoryUsageSetting.setupTempFileOnly())
            }.getOrElse {
                PDDocument.load(sourcePdf)
            }

            return document.use { doc ->
                doc.isAllSecurityToBeRemoved = true

                for (page in doc.pages) {
                    val box = page.cropBox ?: page.mediaBox ?: continue
                    if (box.width <= 0f || box.height <= 0f) continue

                    val rotation = ((page.rotation % 360) + 360) % 360
                    val isSideways = rotation == 90 || rotation == 270
                    val visualW = if (isSideways) box.height else box.width
                    val visualH = if (isSideways) box.width else box.height

                    val targetW = 1000
                    val targetH = (targetW * (visualH / visualW)).roundToInt().coerceIn(200, 2200)

                    if (!appendOverlay(doc, page, box, targetW, targetH, rotation)) {
                        return@use false
                    }
                }

                doc.save(outputPdf)
                outputPdf.exists() && outputPdf.length() > 0L
            }
        }
    }
}
