package com.example.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.crypto.AEADBadTagException

enum class DocumentFormat(val badge: String) {
    PDF("PDF"),
    SPDF("SPDF"),
}

enum class DocumentError {
    UNSUPPORTED_FORMAT,
    PASSWORD_PROTECTED,
    CORRUPT_OR_UNREADABLE,
}

data class DocumentMetadata(
    val uri: Uri,
    val displayName: String,
    val format: DocumentFormat,
    val fileSizeBytes: Long,
)

interface DocumentSession : Closeable {
    val metadata: DocumentMetadata
    val pageCount: Int
    val isZipSpdfContainer: Boolean
    val isEncryptedSpdf: Boolean
    val isTextSearchSupported: Boolean
    val sourcePdfFile: File?

    suspend fun getPageAspectRatio(pageIndex: Int): Float
    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap?
    suspend fun searchText(query: String): PdfSearchOutcome
    suspend fun extractSearchableIndex(): String
}

sealed interface OpenDocumentResult {
    data class Success(val session: DocumentSession) : OpenDocumentResult
    data class PasswordRequired(
        val uri: Uri,
        val displayName: String,
        val isWrongPassword: Boolean = false,
    ) : OpenDocumentResult
    data class Failure(val error: DocumentError) : OpenDocumentResult
}

class DocumentEngine(private val context: Context) {

    private val sessionDir: File
        get() = File(context.cacheDir, "active_document").apply { mkdirs() }

    suspend fun openUri(uri: Uri, password: String? = null): OpenDocumentResult = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val queriedMeta = queryUriMetadata(uri)
            val rawName = queriedMeta.first
            val rawSize = queriedMeta.second

            val lowerName = rawName.lowercase(Locale.ROOT)
            val mimeType = resolver.getType(uri)?.lowercase(Locale.ROOT).orEmpty()

            val detectedFormat = when {
                lowerName.endsWith(".spdf") || mimeType == "application/spdf" -> DocumentFormat.SPDF
                lowerName.endsWith(".pdf") || mimeType == "application/pdf" -> DocumentFormat.PDF
                else -> null
            }

            sessionDir.listFiles()?.forEach { it.deleteRecursively() }
            val rawFile = File(sessionDir, "source.bin")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(rawFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext OpenDocumentResult.Failure(DocumentError.CORRUPT_OR_UNREADABLE)

            val actualSize = if (rawSize > 0L) rawSize else rawFile.length()
            if (actualSize == 0L) {
                return@withContext OpenDocumentResult.Failure(DocumentError.CORRUPT_OR_UNREADABLE)
            }

            val headerBytes = ByteArray(minOf(4096, rawFile.length().toInt()))
            FileInputStream(rawFile).use { it.read(headerBytes) }

            // 1. Check for protected SPDF1 container first
            val spdfMode = SpdfCrypto.inspectMode(headerBytes)
            if (spdfMode != SpdfCrypto.HeaderMode.NONE) {
                if (spdfMode == SpdfCrypto.HeaderMode.CUSTOM_PASSWORD && password.isNullOrEmpty()) {
                    return@withContext OpenDocumentResult.PasswordRequired(
                        uri = uri,
                        displayName = rawName,
                        isWrongPassword = false,
                    )
                }

                val decryptedPdf = File(sessionDir, "decrypted.pdf")
                try {
                    SpdfCrypto.decryptFileToFile(
                        encryptedFile = rawFile,
                        outputPdfFile = decryptedPdf,
                        password = password,
                    )
                } catch (badTag: AEADBadTagException) {
                    return@withContext if (spdfMode == SpdfCrypto.HeaderMode.CUSTOM_PASSWORD) {
                        OpenDocumentResult.PasswordRequired(
                            uri = uri,
                            displayName = rawName,
                            isWrongPassword = true,
                        )
                    } else {
                        OpenDocumentResult.Failure(DocumentError.CORRUPT_OR_UNREADABLE)
                    }
                }
                rawFile.delete()

                val metadata = DocumentMetadata(
                    uri = uri,
                    displayName = rawName,
                    format = DocumentFormat.SPDF,
                    fileSizeBytes = actualSize,
                )
                return@withContext openPdfRenderer(
                    pdfFile = decryptedPdf,
                    metadata = metadata,
                    isZipSpdfContainer = false,
                    isEncryptedSpdf = true,
                )
            }

            val pdfOffset = findPdfHeaderOffset(headerBytes)
            val isZip = headerBytes.size >= 4 &&
                headerBytes[0] == 0x50.toByte() &&
                headerBytes[1] == 0x4B.toByte() &&
                headerBytes[2] == 0x03.toByte() &&
                headerBytes[3] == 0x04.toByte()

            val resolvedFormat = detectedFormat ?: when {
                pdfOffset >= 0 -> DocumentFormat.PDF
                isZip -> DocumentFormat.SPDF
                else -> return@withContext OpenDocumentResult.Failure(DocumentError.UNSUPPORTED_FORMAT)
            }

            val metadata = DocumentMetadata(
                uri = uri,
                displayName = rawName,
                format = resolvedFormat,
                fileSizeBytes = actualSize,
            )

            // 2. Direct PDF or PDF-with-preamble (.pdf and unencrypted .spdf files)
            if (pdfOffset >= 0) {
                val pdfFile = if (pdfOffset == 0) {
                    val renamed = File(sessionDir, "document.pdf")
                    if (!rawFile.renameTo(renamed)) {
                        rawFile.copyTo(renamed, overwrite = true)
                    }
                    renamed
                } else {
                    val trimmed = File(sessionDir, "document.pdf")
                    FileInputStream(rawFile).use { input ->
                        input.skip(pdfOffset.toLong())
                        FileOutputStream(trimmed).use { output ->
                            input.copyTo(output)
                        }
                    }
                    rawFile.delete()
                    trimmed
                }

                return@withContext openPdfRenderer(
                    pdfFile = pdfFile,
                    metadata = metadata,
                    isZipSpdfContainer = false,
                    isEncryptedSpdf = false,
                )
            }

            // 3. ZIP-based .spdf container (extract embedded PDF or page images)
            if (isZip) {
                val extractDir = File(sessionDir, "spdf_extracted").apply { mkdirs() }
                var embeddedPdf: File? = null
                val imagePages = mutableListOf<File>()

                ZipInputStream(FileInputStream(rawFile)).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val safeName = File(entry.name).name
                            val lowerEntry = safeName.lowercase(Locale.ROOT)
                            val target = File(extractDir, "${imagePages.size}_$safeName")
                            if (lowerEntry.endsWith(".pdf") && embeddedPdf == null) {
                                val pdfOut = File(sessionDir, "extracted.pdf")
                                FileOutputStream(pdfOut).use { out -> zip.copyTo(out) }
                                embeddedPdf = pdfOut
                            } else if (
                                lowerEntry.endsWith(".png") ||
                                lowerEntry.endsWith(".jpg") ||
                                lowerEntry.endsWith(".jpeg") ||
                                lowerEntry.endsWith(".webp")
                            ) {
                                FileOutputStream(target).use { out -> zip.copyTo(out) }
                                imagePages.add(target)
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
                rawFile.delete()

                val pdfInside = embeddedPdf
                if (pdfInside != null && pdfInside.length() > 0L) {
                    return@withContext openPdfRenderer(
                        pdfFile = pdfInside,
                        metadata = metadata,
                        isZipSpdfContainer = true,
                        isEncryptedSpdf = false,
                    )
                }

                if (imagePages.isNotEmpty()) {
                    imagePages.sortWith(naturalFileComparator())
                    return@withContext OpenDocumentResult.Success(
                        ImagePagesSession(
                            metadata = metadata,
                            pageFiles = imagePages,
                        )
                    )
                }
            }

            OpenDocumentResult.Failure(
                if (detectedFormat == null) DocumentError.UNSUPPORTED_FORMAT
                else DocumentError.CORRUPT_OR_UNREADABLE
            )
        } catch (sec: SecurityException) {
            OpenDocumentResult.Failure(DocumentError.PASSWORD_PROTECTED)
        } catch (e: Exception) {
            OpenDocumentResult.Failure(DocumentError.CORRUPT_OR_UNREADABLE)
        }
    }

    /**
     * Background helper used to index unencrypted PDFs or app-protected SPDFs already in the dock.
     */
    suspend fun indexUriTextInBackground(uri: Uri): String = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "bg_index_${uri.toString().hashCode()}.bin")
        val outPdf = File(context.cacheDir, "bg_index_${uri.toString().hashCode()}.pdf")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: return@withContext ""
            if (tempFile.length() == 0L) return@withContext ""

            val header = ByteArray(minOf(4096, tempFile.length().toInt()))
            FileInputStream(tempFile).use { it.read(header) }

            val mode = SpdfCrypto.inspectMode(header)
            val pdfToRead: File? = when (mode) {
                SpdfCrypto.HeaderMode.CUSTOM_PASSWORD -> null // Never persist plain text of password-locked files
                SpdfCrypto.HeaderMode.APP_PROTECTED -> {
                    runCatching {
                        SpdfCrypto.decryptFileToFile(tempFile, outPdf, null)
                        outPdf
                    }.getOrNull()
                }
                SpdfCrypto.HeaderMode.NONE -> {
                    val pdfOffset = findPdfHeaderOffset(header)
                    if (pdfOffset >= 0) {
                        if (pdfOffset == 0) {
                            tempFile
                        } else {
                            FileInputStream(tempFile).use { input ->
                                input.skip(pdfOffset.toLong())
                                FileOutputStream(outPdf).use { output -> input.copyTo(output) }
                            }
                            outPdf
                        }
                    } else null
                }
            }

            if (pdfToRead == null) return@withContext ""
            val pages = PdfTextSearcher.extractPagesText(context, pdfToRead)
            PdfTextSearcher.buildSearchableIndex(pages)
        } catch (_: Exception) {
            ""
        } finally {
            tempFile.delete()
            outPdf.delete()
        }
    }

    private fun openPdfRenderer(
        pdfFile: File,
        metadata: DocumentMetadata,
        isZipSpdfContainer: Boolean,
        isEncryptedSpdf: Boolean,
    ): OpenDocumentResult {
        return try {
            val descriptor = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(descriptor)
            if (renderer.pageCount <= 0) {
                renderer.close()
                descriptor.close()
                OpenDocumentResult.Failure(DocumentError.CORRUPT_OR_UNREADABLE)
            } else {
                OpenDocumentResult.Success(
                    PdfRendererSession(
                        appContext = context.applicationContext,
                        pdfFile = pdfFile,
                        metadata = metadata,
                        descriptor = descriptor,
                        renderer = renderer,
                        isZipSpdfContainer = isZipSpdfContainer,
                        isEncryptedSpdf = isEncryptedSpdf,
                    )
                )
            }
        } catch (sec: SecurityException) {
            OpenDocumentResult.Failure(DocumentError.PASSWORD_PROTECTED)
        } catch (e: Exception) {
            OpenDocumentResult.Failure(DocumentError.CORRUPT_OR_UNREADABLE)
        }
    }

    private fun queryUriMetadata(uri: Uri): Pair<String, Long> {
        var name: String? = null
        var size = -1L
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) name = cursor.getString(nameIndex)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
            }
        }
        val fallbackName = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null } ?: "document.pdf"
        return (name?.ifBlank { null } ?: fallbackName) to size
    }

    private fun findPdfHeaderOffset(bytes: ByteArray): Int {
        val signature = byteArrayOf('%'.code.toByte(), 'P'.code.toByte(), 'D'.code.toByte(), 'F'.code.toByte(), '-'.code.toByte())
        if (bytes.size < signature.size) return -1
        for (i in 0..(bytes.size - signature.size)) {
            var matched = true
            for (j in signature.indices) {
                if (bytes[i + j] != signature[j]) {
                    matched = false
                    break
                }
            }
            if (matched) return i
        }
        return -1
    }

    private fun naturalFileComparator(): Comparator<File> {
        val digitsRegex = Regex("(\\d+)|(\\D+)")
        return Comparator { a, b ->
            val partsA = digitsRegex.findAll(a.name).map { it.value }.toList()
            val partsB = digitsRegex.findAll(b.name).map { it.value }.toList()
            val count = minOf(partsA.size, partsB.size)
            for (i in 0 until count) {
                val pA = partsA[i]
                val pB = partsB[i]
                val numA = pA.toLongOrNull()
                val numB = pB.toLongOrNull()
                val cmp = if (numA != null && numB != null) {
                    numA.compareTo(numB)
                } else {
                    pA.compareTo(pB, ignoreCase = true)
                }
                if (cmp != 0) return@Comparator cmp
            }
            partsA.size.compareTo(partsB.size)
        }
    }
}

private class PdfRendererSession(
    private val appContext: Context,
    private val pdfFile: File,
    override val metadata: DocumentMetadata,
    private val descriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    override val isZipSpdfContainer: Boolean,
    override val isEncryptedSpdf: Boolean,
) : DocumentSession {

    override val pageCount: Int = renderer.pageCount
    override val isTextSearchSupported: Boolean = true
    override val sourcePdfFile: File?
        get() = if (closed) null else pdfFile
    private val mutex = Mutex()
    private val textMutex = Mutex()
    private val aspectRatios = FloatArray(pageCount) { -1f }

    @Volatile
    private var cachedPagesText: List<String>? = null

    private val bitmapCache = object : LruCache<Int, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceAtLeast(8 * 1024)
    ) {
        override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount / 1024
    }

    @Volatile
    private var closed = false

    override suspend fun getPageAspectRatio(pageIndex: Int): Float {
        if (pageIndex !in 0 until pageCount) return 0.707f
        val cached = aspectRatios[pageIndex]
        if (cached > 0f) return cached
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                if (closed) return@withLock 0.707f
                if (aspectRatios[pageIndex] > 0f) return@withLock aspectRatios[pageIndex]
                renderer.openPage(pageIndex).use { page ->
                    val ratio = if (page.height > 0) page.width.toFloat() / page.height.toFloat() else 0.707f
                    aspectRatios[pageIndex] = ratio
                    ratio
                }
            }
        }
    }

    override suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap? {
        if (pageIndex !in 0 until pageCount || closed) return null
        val desiredWidth = targetWidthPx.coerceIn(480, 1800)
        bitmapCache.get(pageIndex)?.let { existing ->
            if (!existing.isRecycled && existing.width >= (desiredWidth * 0.85f).toInt()) {
                return existing
            }
        }

        return withContext(Dispatchers.IO) {
            mutex.withLock {
                if (closed) return@withLock null
                bitmapCache.get(pageIndex)?.let { existing ->
                    if (!existing.isRecycled && existing.width >= (desiredWidth * 0.85f).toInt()) {
                        return@withLock existing
                    }
                }
                renderer.openPage(pageIndex).use { page ->
                    val ratio = if (page.height > 0) page.width.toFloat() / page.height.toFloat() else 0.707f
                    aspectRatios[pageIndex] = ratio
                    val width = desiredWidth
                    val height = (width / ratio).toInt().coerceIn(240, 3200)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    Canvas(bitmap).drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmapCache.put(pageIndex, bitmap)
                    bitmap
                }
            }
        }
    }

    override suspend fun searchText(query: String): PdfSearchOutcome {
        if (closed) return PdfSearchOutcome(emptyList(), hasSelectableText = true)
        val pages = ensurePagesTextExtracted()
        return PdfTextSearcher.searchInPagesOutcome(pages, query)
    }

    override suspend fun extractSearchableIndex(): String {
        if (closed) return ""
        val pages = ensurePagesTextExtracted()
        return PdfTextSearcher.buildSearchableIndex(pages)
    }

    private suspend fun ensurePagesTextExtracted(): List<String> {
        cachedPagesText?.let { return it }
        return textMutex.withLock {
            cachedPagesText ?: PdfTextSearcher.extractPagesText(appContext, pdfFile).also { extracted ->
                if (extracted.isNotEmpty()) {
                    cachedPagesText = extracted
                }
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        bitmapCache.evictAll()
        runCatching { renderer.close() }
        runCatching { descriptor.close() }
    }
}

private class ImagePagesSession(
    override val metadata: DocumentMetadata,
    private val pageFiles: List<File>,
) : DocumentSession {

    override val pageCount: Int = pageFiles.size
    override val isZipSpdfContainer: Boolean = true
    override val isEncryptedSpdf: Boolean = false
    override val isTextSearchSupported: Boolean = false
    override val sourcePdfFile: File? = null
    private val aspectRatios = FloatArray(pageCount) { -1f }

    private val bitmapCache = object : LruCache<Int, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceAtLeast(8 * 1024)
    ) {
        override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount / 1024
    }

    override suspend fun getPageAspectRatio(pageIndex: Int): Float {
        if (pageIndex !in 0 until pageCount) return 0.707f
        val cached = aspectRatios[pageIndex]
        if (cached > 0f) return cached
        return withContext(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(pageFiles[pageIndex].absolutePath, opts)
            val ratio = if (opts.outHeight > 0) opts.outWidth.toFloat() / opts.outHeight.toFloat() else 0.707f
            aspectRatios[pageIndex] = ratio
            ratio
        }
    }

    override suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap? {
        if (pageIndex !in 0 until pageCount) return null
        bitmapCache.get(pageIndex)?.let { if (!it.isRecycled) return it }
        return withContext(Dispatchers.IO) {
            val file = pageFiles[pageIndex]
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val desiredWidth = targetWidthPx.coerceIn(480, 1800)
            var sampleSize = 1
            while (bounds.outWidth / (sampleSize * 2) >= desiredWidth) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
            if (bmp != null) {
                bitmapCache.put(pageIndex, bmp)
            }
            bmp
        }
    }

    override suspend fun searchText(query: String): PdfSearchOutcome =
        PdfSearchOutcome(emptyList(), hasSelectableText = false)

    override suspend fun extractSearchableIndex(): String = ""

    override fun close() {
        bitmapCache.evictAll()
    }
}
