package com.example.pdf

import android.os.Build
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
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

    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 65_536
    private const val KEY_BITS = 256
    private const val HEADER_LEN = 5 + 1 + SALT_LEN + IV_LEN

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
        val cleanPassword = password?.takeIf { it.isNotEmpty() }
        val mode = if (cleanPassword != null) MODE_CUSTOM_PASSWORD else MODE_APP_PROTECTED
        val passphrase = cleanPassword ?: SAYAN_APP_DOMAIN_SECRET

        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { random.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { random.nextBytes(it) }

        val keyBytes = deriveAes256Key(passphrase, salt)
        val keySpec = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))

        val aad = MAGIC + byteArrayOf(mode)
        cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(plainPdfBytes)

        val output = ByteArray(HEADER_LEN + ciphertext.size)
        System.arraycopy(MAGIC, 0, output, 0, MAGIC.size)
        output[5] = mode
        System.arraycopy(salt, 0, output, 6, SALT_LEN)
        System.arraycopy(iv, 0, output, 6 + SALT_LEN, IV_LEN)
        System.arraycopy(ciphertext, 0, output, HEADER_LEN, ciphertext.size)
        return output
    }

    fun decryptFileToFile(
        encryptedFile: File,
        outputPdfFile: File,
        password: String?,
    ) {
        val allBytes = FileInputStream(encryptedFile).use { it.readBytes() }
        if (allBytes.size <= HEADER_LEN) {
            throw IllegalArgumentException("Encrypted SPDF payload is too short")
        }

        val mode = when (inspectMode(allBytes)) {
            HeaderMode.CUSTOM_PASSWORD -> MODE_CUSTOM_PASSWORD
            HeaderMode.APP_PROTECTED -> MODE_APP_PROTECTED
            HeaderMode.NONE -> throw IllegalArgumentException("Invalid SPDF1 header")
        }

        val passphrase = if (mode == MODE_CUSTOM_PASSWORD) {
            password ?: throw SecurityException("Password required")
        } else {
            SAYAN_APP_DOMAIN_SECRET
        }

        val salt = allBytes.copyOfRange(6, 6 + SALT_LEN)
        val iv = allBytes.copyOfRange(6 + SALT_LEN, HEADER_LEN)
        val ciphertext = allBytes.copyOfRange(HEADER_LEN, allBytes.size)

        val keyBytes = deriveAes256Key(passphrase, salt)
        val keySpec = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))

        val aad = MAGIC + byteArrayOf(mode)
        cipher.updateAAD(aad)
        val plainBytes = cipher.doFinal(ciphertext)

        FileOutputStream(outputPdfFile).use { out ->
            out.write(plainBytes)
        }
    }

    private fun deriveAes256Key(passphrase: String, salt: ByteArray): ByteArray {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
            return factory.generateSecret(spec).encoded
        }
        return pbkdf2HmacSha256(
            password = passphrase.toByteArray(Charsets.UTF_8),
            salt = salt,
            iterations = PBKDF2_ITERATIONS,
            keyLengthBytes = KEY_BITS / 8,
        )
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
