package com.example

import com.example.pdf.SpdfCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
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
}
