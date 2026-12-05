package com.example.pdf

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object SpdfCrypto {

    private val MAGIC = byteArrayOf('S'.code.toByte(), 'P'.code.toByte(), 'D'.code.toByte(), 'F'.code.toByte(), '1'.code.toByte())
    const val MODE_CUSTOM_PASSWORD: Byte = 0x01
    const val MODE_APP_PROTECTED: Byte = 0x02

    const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    const val KEY_BITS = 256

    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 65_536
    private const val HEADER_LEN = 5 + 1 + SALT_LEN + IV_LEN
    private const val STREAM_BUFFER_BYTES = 64 * 1024

    // Domain passphrase for app-bound .spdf encryption when no user password is specified
    private const val SAYAN_APP_DOMAIN_SECRET = "SayanReader::SAYAN-Press::SPDF1::AES256"

    enum class HeaderMode {
        NONE,
        CUSTOM_PASSWORD,
        APP_PROTECTED,
    }

    fun inspectMode(headerBytes: ByteArray): HeaderMode {
        if (headerBytes.size < 6) return HeaderMode.NONE
        for (i in MAGIC.indices) {
            if (headerBytes[i] != MAGIC[i]) return HeaderMode.NONE
        }
        return when (headerBytes[5]) {
            MODE_CUSTOM_PASSWORD -> HeaderMode.CUSTOM_PASSWORD
            MODE_APP_PROTECTED -> HeaderMode.APP_PROTECTED
            else -> HeaderMode.NONE
        }
    }

    fun encryptPdfBytes(
        plainPdfBytes: ByteArray,
        password: String?,
    ): ByteArray {
        val baos = ByteArrayOutputStream(HEADER_LEN + plainPdfBytes.size + 16)
        ByteArrayInputStream(plainPdfBytes).use { input ->
            encryptStreamToStream(input, baos, password)
        }
        return baos.toByteArray()
    }

    fun encryptFileToFile(
        plainPdfFile: File,
        outputEncryptedFile: File,
        password: String?,
    ) {
        val tempOut = File(
            outputEncryptedFile.parentFile ?: plainPdfFile.parentFile,
            ".${outputEncryptedFile.name}.tmp",
        )
        try {
            FileInputStream(plainPdfFile).use { input ->
                FileOutputStream(tempOut).use { output ->
                    encryptStreamToStream(input, output, password)
                }
            }
            if (outputEncryptedFile.exists()) {
                outputEncryptedFile.delete()
            }
            if (!tempOut.renameTo(outputEncryptedFile)) {
                tempOut.copyTo(outputEncryptedFile, overwrite = true)
                tempOut.delete()
            }
        } catch (t: Throwable) {
            tempOut.delete()
            throw t
        }
    }

    fun encryptFileToStream(
        plainPdfFile: File,
        outputStream: OutputStream,
        password: String?,
    ) {
        FileInputStream(plainPdfFile).use { input ->
            encryptStreamToStream(input, outputStream, password)
        }
    }

    fun encryptStreamToStream(
        inputStream: InputStream,
        outputStream: OutputStream,
        password: String?,
    ) {
        val cleanPassword = password?.takeIf { it.isNotEmpty() }
        val mode = if (cleanPassword != null) MODE_CUSTOM_PASSWORD else MODE_APP_PROTECTED
        val passphrase = cleanPassword ?: SAYAN_APP_DOMAIN_SECRET

        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { random.nextBytes(it) }

        val keyBytes = deriveAes256Key(passphrase, salt)
        val keySpec = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))

        val aad = MAGIC + byteArrayOf(mode)
        cipher.updateAAD(aad)

        outputStream.write(MAGIC)
        outputStream.write(byteArrayOf(mode))
        outputStream.write(salt)
        outputStream.write(iv)

        val buffer = ByteArray(STREAM_BUFFER_BYTES)
        while (true) {
            val read = inputStream.read(buffer)
            if (read < 0) break
            if (read > 0) {
                val encryptedChunk = cipher.update(buffer, 0, read)
                if (encryptedChunk != null && encryptedChunk.isNotEmpty()) {
                    outputStream.write(encryptedChunk)
                }
            }
        }
        val finalChunk = cipher.doFinal()
        if (finalChunk != null && finalChunk.isNotEmpty()) {
            outputStream.write(finalChunk)
        }
        outputStream.flush()
    }

    fun decryptFileToFile(
        encryptedFile: File,
        outputPdfFile: File,
        password: String?,
    ) {
        if (encryptedFile.length() <= HEADER_LEN) {
            throw IllegalArgumentException("Encrypted SPDF payload is too short")
        }

        val tempPlain = File(
            outputPdfFile.parentFile ?: encryptedFile.parentFile,
            ".${outputPdfFile.name}.dec.tmp",
        )

        try {
            FileInputStream(encryptedFile).use { input ->
                val header = ByteArray(HEADER_LEN)
                var headerRead = 0
                while (headerRead < HEADER_LEN) {
                    val count = input.read(header, headerRead, HEADER_LEN - headerRead)
                    if (count < 0) {
                        throw IllegalArgumentException("Encrypted SPDF header truncated")
                    }
                    headerRead += count
                }

                val mode = when (inspectMode(header)) {
                    HeaderMode.CUSTOM_PASSWORD -> MODE_CUSTOM_PASSWORD
                    HeaderMode.APP_PROTECTED -> MODE_APP_PROTECTED
                    HeaderMode.NONE -> throw IllegalArgumentException("Invalid SPDF1 header")
                }

                val passphrase = if (mode == MODE_CUSTOM_PASSWORD) {
                    password ?: throw SecurityException("Password required")
                } else {
                    SAYAN_APP_DOMAIN_SECRET
                }

                val salt = header.copyOfRange(6, 6 + SALT_LEN)
                val iv = header.copyOfRange(6 + SALT_LEN, HEADER_LEN)

                val keyBytes = deriveAes256Key(passphrase, salt)
                val keySpec = SecretKeySpec(keyBytes, "AES")
                val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))

                val aad = MAGIC + byteArrayOf(mode)
                cipher.updateAAD(aad)

                FileOutputStream(tempPlain).use { output ->
                    val buffer = ByteArray(STREAM_BUFFER_BYTES)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read > 0) {
                            val decryptedChunk = cipher.update(buffer, 0, read)
                            if (decryptedChunk != null && decryptedChunk.isNotEmpty()) {
                                output.write(decryptedChunk)
                            }
                        }
                    }
                    val finalChunk = cipher.doFinal()
                    if (finalChunk != null && finalChunk.isNotEmpty()) {
                        output.write(finalChunk)
                    }
                    output.flush()
                }
            }

            if (outputPdfFile.exists()) {
                outputPdfFile.delete()
            }
            if (!tempPlain.renameTo(outputPdfFile)) {
                tempPlain.copyTo(outputPdfFile, overwrite = true)
                tempPlain.delete()
            }
        } catch (t: Throwable) {
            tempPlain.delete()
            outputPdfFile.delete()
            throw t
        }
    }

    internal fun deriveAes256Key(passphrase: String, salt: ByteArray): ByteArray {
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
            factory.generateSecret(spec).encoded
        } catch (_: NoSuchAlgorithmException) {
            pbkdf2HmacSha256(
                password = passphrase.toByteArray(Charsets.UTF_8),
                salt = salt,
                iterations = PBKDF2_ITERATIONS,
                keyLengthBytes = KEY_BITS / 8,
            )
        }
    }

    private fun pbkdf2HmacSha256(
        password: ByteArray,
        salt: ByteArray,
        iterations: Int,
        keyLengthBytes: Int,
    ): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(password, "HmacSHA256"))
        val hashLen = mac.macLength
        val blocks = (keyLengthBytes + hashLen - 1) / hashLen
        val dk = ByteArray(blocks * hashLen)
        val blockIndexBytes = ByteArray(4)

        for (block in 1..blocks) {
            blockIndexBytes[0] = (block shr 24).toByte()
            blockIndexBytes[1] = (block shr 16).toByte()
            blockIndexBytes[2] = (block shr 8).toByte()
            blockIndexBytes[3] = block.toByte()

            mac.update(salt)
            var u = mac.doFinal(blockIndexBytes)
            val t = u.copyOf()
            for (i in 2..iterations) {
                u = mac.doFinal(u)
                for (j in t.indices) {
                    t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                }
            }
            System.arraycopy(t, 0, dk, (block - 1) * hashLen, hashLen)
        }
        return dk.copyOf(keyLengthBytes)
    }
}
