package com.mualimi.app.data.backup.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class WrongKeyException : Exception("Recovery code does not match this backup")
class CorruptBackupException(message: String) : Exception(message)

/** 256-bit random backup key, shown to the teacher as hex groups ("recovery code"). */
object RecoveryCode {
    fun newKey(): ByteArray = ByteArray(32).also { SecureRandom().nextBytes(it) }

    fun format(key: ByteArray): String =
        key.joinToString("") { "%02X".format(it.toInt() and 0xFF) }.chunked(4).joinToString("-")

    /** Returns null if the text is not a well-formed code. */
    fun parse(text: String): ByteArray? {
        val hex = text.filterNot { it == '-' || it.isWhitespace() }
        if (hex.length != 64 || hex.any { Character.digit(it, 16) < 0 }) return null
        return ByteArray(32) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }
}

fun sha256Hex(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 0xFF) }

/**
 * File layout: "MUAL" | format(1) | keyCheck(32) | iv(12) | AES-256-GCM(gzip(database)).
 * The GCM associated data is the header plus the teacher id, so a backup cannot be
 * opened for another account or modified without detection.
 */
object BackupCodec {
    private val MAGIC = byteArrayOf('M'.code.toByte(), 'U'.code.toByte(), 'A'.code.toByte(), 'L'.code.toByte())
    private const val FORMAT = 1

    private fun keyCheck(key: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest("mualimi-key-check".toByteArray() + key)

    private fun cipher(mode: Int, key: ByteArray, iv: ByteArray, header: ByteArray, teacherId: String): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            updateAAD(header)
            updateAAD(teacherId.toByteArray())
        }

    fun encrypt(database: ByteArray, key: ByteArray, teacherId: String): ByteArray {
        require(key.size == 32)
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val header = ByteArrayOutputStream().also { bytes ->
            DataOutputStream(bytes).apply { write(MAGIC); writeByte(FORMAT); write(keyCheck(key)); write(iv) }
        }.toByteArray()
        val zipped = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(database) } }.toByteArray()
        return header + cipher(Cipher.ENCRYPT_MODE, key, iv, header, teacherId).doFinal(zipped)
    }

    fun decrypt(file: ByteArray, key: ByteArray, teacherId: String): ByteArray {
        val headerSize = 4 + 1 + 32 + 12
        if (file.size < headerSize + 16) throw CorruptBackupException("Backup is truncated")
        val input = DataInputStream(ByteArrayInputStream(file))
        val magic = ByteArray(4).also { input.readFully(it) }
        if (!magic.contentEquals(MAGIC)) throw CorruptBackupException("Not a backup file")
        if (input.readByte().toInt() != FORMAT) throw CorruptBackupException("Unknown backup format")
        val check = ByteArray(32).also { input.readFully(it) }
        if (!check.contentEquals(keyCheck(key))) throw WrongKeyException()
        val iv = ByteArray(12).also { input.readFully(it) }
        val header = file.copyOfRange(0, headerSize)
        return try {
            val zipped = cipher(Cipher.DECRYPT_MODE, key, iv, header, teacherId)
                .doFinal(file, headerSize, file.size - headerSize)
            GZIPInputStream(ByteArrayInputStream(zipped)).use { it.readBytes() }
        } catch (e: Exception) {
            throw CorruptBackupException("Backup failed authentication")
        }
    }
}
