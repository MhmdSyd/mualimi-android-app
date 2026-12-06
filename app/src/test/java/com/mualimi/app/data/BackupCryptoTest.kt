package com.mualimi.app.data

import com.mualimi.app.data.backup.core.BackupCodec
import com.mualimi.app.data.backup.core.CorruptBackupException
import com.mualimi.app.data.backup.core.RecoveryCode
import com.mualimi.app.data.backup.core.WrongKeyException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCryptoTest {
    private val key = RecoveryCode.newKey()
    private val data = "student Ahmed 0100".repeat(50).toByteArray()

    @Test fun roundTrip() =
        assertArrayEquals(data, BackupCodec.decrypt(BackupCodec.encrypt(data, key, "t1"), key, "t1"))

    @Test fun plaintextIsNotVisible() =
        assertFalse(String(BackupCodec.encrypt(data, key, "t1"), Charsets.ISO_8859_1).contains("Ahmed"))

    @Test fun wrongKeyIsReported() {
        val file = BackupCodec.encrypt(data, key, "t1")
        assertThrows(WrongKeyException::class.java) { BackupCodec.decrypt(file, RecoveryCode.newKey(), "t1") }
    }

    @Test fun anotherTeacherCannotOpen() {
        val file = BackupCodec.encrypt(data, key, "t1")
        assertThrows(CorruptBackupException::class.java) { BackupCodec.decrypt(file, key, "t2") }
    }

    @Test fun tamperingAndTruncationAreDetected() {
        val file = BackupCodec.encrypt(data, key, "t1")
        val tampered = file.copyOf().also { it[it.size - 1] = (it.last() + 1).toByte() }
        assertThrows(CorruptBackupException::class.java) { BackupCodec.decrypt(tampered, key, "t1") }
        assertThrows(CorruptBackupException::class.java) { BackupCodec.decrypt(file.copyOf(file.size / 2), key, "t1") }
        assertThrows(CorruptBackupException::class.java) { BackupCodec.decrypt(ByteArray(3), key, "t1") }
    }

    @Test fun recoveryCodeRoundTrip() {
        assertArrayEquals(key, RecoveryCode.parse(RecoveryCode.format(key).lowercase()))
        assertNull(RecoveryCode.parse("1234"))
        assertNull(RecoveryCode.parse("Z".repeat(64)))
    }
}
