package com.example

import com.example.data.GitHubUpdateChecker
import com.example.pdf.PdfTextSearcher
import com.example.pdf.SpdfCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import javax.crypto.AEADBadTagException

class ExampleUnitTest {

    @Test
    fun `encrypts and decrypts spdf with custom AES-256 password`() {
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
        assertFalse(GitHubUpdateChecker.isNewerVersion("v1.0", "1.0"))
    }
}

