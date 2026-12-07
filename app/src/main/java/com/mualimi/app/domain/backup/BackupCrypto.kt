package com.mualimi.app.domain.backup

import java.security.SecureRandom
import javax.crypto.BadPaddingException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class InvalidBackupKeyException : Exception()
class CorruptBackupException : Exception()

/**
 * Password-based authenticated encryption for backup files.
 * Layout: MAGIC(4) | salt(16) | iv(12) | AES-256-GCM(ciphertext+tag).
 * Key = PBKDF2-HMAC-SHA256(password, random salt, 210k iterations). Wrong key or any tampering
 * fails the GCM tag check, so a downloaded file reveals nothing without the key.
 */
object BackupCrypto {
    const val MIN_PASSWORD_LENGTH = 8
    private val MAGIC = byteArrayOf('M'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte(), 1)
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val TAG_BITS = 128
    private const val ITERATIONS = 210_000
    private const val KEY_BITS = 256

    fun encrypt(plain: ByteArray, password: CharArray): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).also(random::nextBytes)
        val iv = ByteArray(IV_LEN).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(MAGIC)
        return MAGIC + salt + iv + cipher.doFinal(plain)
    }

    fun decrypt(blob: ByteArray, password: CharArray): ByteArray {
        val headerLen = MAGIC.size + SALT_LEN + IV_LEN
        if (blob.size < headerLen + TAG_BITS / 8 || !blob.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            throw CorruptBackupException()
        }
        val salt = blob.copyOfRange(MAGIC.size, MAGIC.size + SALT_LEN)
        val iv = blob.copyOfRange(MAGIC.size + SALT_LEN, headerLen)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(MAGIC)
        return try {
            cipher.doFinal(blob, headerLen, blob.size - headerLen)
        } catch (e: BadPaddingException) { // includes AEADBadTagException
            throw InvalidBackupKeyException()
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_BITS)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
