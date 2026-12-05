package com.example

import com.example.data.GitHubUpdateChecker
import com.example.pdf.PdfTextSearcher
import com.example.pdf.SpdfCrypto
import com.example.pdf.WatermarkExporter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test
import java.io.File
import javax.crypto.AEADBadTagException

class ExampleUnitTest {

    @Test
    fun `encrypts and decrypts spdf with custom AES-256-GCM password and tamper detection`() {
        assertEquals("AES/GCM/NoPadding", SpdfCrypto.CIPHER_TRANSFORMATION)
        assertEquals(256, SpdfCrypto.KEY_BITS)

        val derivedKey = SpdfCrypto.deriveAes256Key("SayanSecret256", ByteArray(16) { it.toByte() })
        assertEquals(32, derivedKey.size) // 32 bytes = 256-bit key

        val samplePdf = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\n%%EOF".toByteArray()
        val encrypted = SpdfCrypto.encryptPdfBytes(samplePdf, "SayanSecret256")
        assertEquals(SpdfCrypto.HeaderMode.CUSTOM_PASSWORD, SpdfCrypto.inspectMode(encrypted))

        val encFile = File.createTempFile("test_enc_", ".spdf")
        val outFile = File.createTempFile("test_dec_", ".pdf")
        try {
            encFile.writeBytes(encrypted)
            SpdfCrypto.decryptFileToFile(encFile, outFile, "SayanSecret256")
            assertArrayEquals(samplePdf, outFile.readBytes())

            assertThrows(AEADBadTagException::class.java) {
                SpdfCrypto.decryptFileToFile(encFile, outFile, "WrongPassword")
            }

            // Flip 1 byte in ciphertext and confirm GCM authentication tag rejects tampering
            val tampered = encrypted.copyOf()
            tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0xFF).toByte()
            encFile.writeBytes(tampered)
            assertThrows(AEADBadTagException::class.java) {
                SpdfCrypto.decryptFileToFile(encFile, outFile, "SayanSecret256")
            }
            assertFalse("Tampered plaintext must not remain on disk", outFile.exists())
        } finally {
            encFile.delete()
            outFile.delete()
        }
    }

    @Test
    fun `encrypts and decrypts spdf in app-protected mode`() {
        val samplePdf = "%PDF-1.7\nSayanPressProtected".toByteArray()
        val encrypted = SpdfCrypto.encryptPdfBytes(samplePdf, null)
        assertEquals(SpdfCrypto.HeaderMode.APP_PROTECTED, SpdfCrypto.inspectMode(encrypted))

        val encFile = File.createTempFile("test_app_enc_", ".spdf")
        val outFile = File.createTempFile("test_app_dec_", ".pdf")
        try {
            encFile.writeBytes(encrypted)
            SpdfCrypto.decryptFileToFile(encFile, outFile, null)
            assertArrayEquals(samplePdf, outFile.readBytes())
        } finally {
            encFile.delete()
            outFile.delete()
        }
    }

    @Test
    fun `searches bilingual text with Persian normalization and accurate highlight spans`() {
        val pages = listOf(
            "Introduction to Sayan Reader document security.",
            "نشر سایان کتاب‌های آموزشی و pdfهای رمزگذاری‌شده منتشر می‌کند.",
        )

        val enMatches = PdfTextSearcher.searchInPages(pages, "sayan reader")
        assertEquals(1, enMatches.size)
        assertEquals(0, enMatches.first().pageIndex)
        val enMatchedSubstring = enMatches.first().snippet.substring(
            enMatches.first().highlightStart,
            enMatches.first().highlightEnd,
        )
        assertEquals("Sayan Reader", enMatchedSubstring)

        // Query uses Arabic Yeh/Kaf and skips ZWNJ, matching Persian text with ZWNJ
        val faMatches = PdfTextSearcher.searchInPages(pages, "كتابهاي")
        assertEquals(1, faMatches.size)
        assertEquals(1, faMatches.first().pageIndex)
        assertTrue(faMatches.first().highlightEnd > faMatches.first().highlightStart)

        // Invisible RLM/ZWSP, Persian digits, spaced glyphs, and visual-order reversed RTL text
        val trickyPages = listOf(
            "سال\u200F\u200B ۱۴۰۳ چاپ دوم",
            "انتشارات س ا ی ا ن",
            "این کتاب از نایاس منتشر شد",
        )
        assertEquals(1, PdfTextSearcher.searchInPages(trickyPages, "سال 1403").size)
        assertEquals(1, PdfTextSearcher.searchInPages(trickyPages, "سایان").count { it.pageIndex == 1 })
        assertEquals(1, PdfTextSearcher.searchInPages(trickyPages, "سایان").count { it.pageIndex == 2 })

        // Scanned PDF detection
        val scannedOutcome = PdfTextSearcher.searchInPagesOutcome(listOf("", "   "), "test")
        assertFalse(scannedOutcome.hasSelectableText)
        assertTrue(scannedOutcome.matches.isEmpty())
    }

    @Test
    fun `normalizes GitHub repo slug and compares release versions`() {
        assertEquals(
            "sayan-press/sayan-reader",
            GitHubUpdateChecker.normalizeRepoSlug("https://github.com/sayan-press/sayan-reader/"),
        )
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.0.5", "1.0"))
        assertTrue(GitHubUpdateChecker.isNewerVersion("v1.0.9", "1.0.8"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.0", "1.0"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.0.2", "1.0.2"))
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.0.8", "1.0.8"))
    }

    @Test
    fun `preserves Persian search references after watermarking and AES-256-GCM SPDF round-trip on attached book`() {
        val candidates = listOf(
            File("public/assets/aistudio/SAYAN-Press-Chapter-1-CCNP-and-CCIE-Security-SCOR-350-701-Final-Book_df600f30.pdf"),
            File("../public/assets/aistudio/SAYAN-Press-Chapter-1-CCNP-and-CCIE-Security-SCOR-350-701-Final-Book_df600f30.pdf"),
        )
        val bookPdf = candidates.firstOrNull { it.exists() }
        Assume.assumeTrue("Sample book PDF not present", bookPdf != null)

        val pdfPages = PdfTextSearcher.extractPagesTextFromFile(bookPdf!!)
        assertEquals(168, pdfPages.size)
        val pdfOutcome = PdfTextSearcher.searchInPagesOutcome(pdfPages, "نویسنده")
        assertTrue(pdfOutcome.hasSelectableText)
        assertEquals(listOf(4, 50, 59), pdfOutcome.matches.map { it.pageIndex })

        val watermarkedPdf = File.createTempFile("book_wm_", ".pdf")
        val spdfFile = File.createTempFile("book_enc_", ".spdf")
        val decryptedPdf = File.createTempFile("book_dec_", ".pdf")

        try {
            val stamped = WatermarkExporter.stampWatermarkWithPdfBox(
                sourcePdf = bookPdf,
                outputPdf = watermarkedPdf,
            ) { doc, page, box, _, _, _ ->
                val extGState = com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState().apply {
                    nonStrokingAlphaConstant = 0.16f
                }
                com.tom_roush.pdfbox.pdmodel.PDPageContentStream(
                    doc,
                    page,
                    com.tom_roush.pdfbox.pdmodel.PDPageContentStream.AppendMode.APPEND,
                    true,
                    true,
                ).use { cs ->
                    cs.setGraphicsStateParameters(extGState)
                    cs.setNonStrokingColor(18, 48, 74)
                    cs.addRect(box.lowerLeftX + 24f, box.lowerLeftY + 24f, 120f, 36f)
                    cs.fill()
                }
                true
            }
            assertTrue("PDFBox watermark stamping must succeed", stamped)

            SpdfCrypto.encryptFileToFile(
                plainPdfFile = watermarkedPdf,
                outputEncryptedFile = spdfFile,
                password = "SayanBookSecret256",
            )
            assertEquals(SpdfCrypto.HeaderMode.CUSTOM_PASSWORD, SpdfCrypto.inspectMode(spdfFile.inputStream().use { it.readNBytes(6) }))

            SpdfCrypto.decryptFileToFile(
                encryptedFile = spdfFile,
                outputPdfFile = decryptedPdf,
                password = "SayanBookSecret256",
            )

            val spdfPages = PdfTextSearcher.extractPagesTextFromFile(decryptedPdf)
            assertEquals(168, spdfPages.size)

            val spdfOutcome = PdfTextSearcher.searchInPagesOutcome(spdfPages, "نویسنده")
            assertTrue("Decrypted SPDF must keep selectable text layer", spdfOutcome.hasSelectableText)
            assertEquals(
                pdfOutcome.matches.map { it.pageIndex to it.snippet },
                spdfOutcome.matches.map { it.pageIndex to it.snippet },
            )

            // Verify Dock search index also retains late-book and early-book terms
            val dockIndex = PdfTextSearcher.buildSearchableIndex(spdfPages)
            assertTrue(dockIndex.contains("نویسنده"))
        } finally {
            watermarkedPdf.delete()
            spdfFile.delete()
            decryptedPdf.delete()
        }
    }
}
