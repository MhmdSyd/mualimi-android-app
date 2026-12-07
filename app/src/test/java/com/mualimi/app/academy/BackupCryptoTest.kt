package com.mualimi.app.academy

import com.mualimi.app.domain.backup.BackupCrypto
import com.mualimi.app.domain.backup.CorruptBackupException
import com.mualimi.app.domain.backup.InvalidBackupKeyException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {
    private val plain = """{"students":[{"name":"سارة أحمد"}]}""".toByteArray()
    private val key = "correct horse".toCharArray()

    @Test fun `round trip with the right key`() {
        assertArrayEquals(plain, BackupCrypto.decrypt(BackupCrypto.encrypt(plain, key), key))
    }

    @Test fun `ciphertext does not reveal the content and is randomized`() {
        val a = BackupCrypto.encrypt(plain, key)
        val b = BackupCrypto.encrypt(plain, key)
        assertFalse(String(a, Charsets.ISO_8859_1).contains("students"))
        assertFalse(a.contentEquals(b))
    }

    @Test fun `wrong key is rejected`() {
        val blob = BackupCrypto.encrypt(plain, key)
        try { BackupCrypto.decrypt(blob, "wrong key!!".toCharArray()); assertTrue("must fail", false) } catch (_: InvalidBackupKeyException) { }
    }

    @Test fun `tampering is detected`() {
        val blob = BackupCrypto.encrypt(plain, key)
        blob[blob.size - 1] = (blob[blob.size - 1].toInt() xor 1).toByte()
        try { BackupCrypto.decrypt(blob, key); assertTrue("must fail", false) } catch (_: InvalidBackupKeyException) { }
    }

    @Test fun `non backup files are reported as corrupt`() {
        try { BackupCrypto.decrypt("not a backup file at all, definitely".toByteArray(), key); assertTrue("must fail", false) } catch (_: CorruptBackupException) { }
        try { BackupCrypto.decrypt(ByteArray(3), key); assertTrue("must fail", false) } catch (_: CorruptBackupException) { }
    }
}
