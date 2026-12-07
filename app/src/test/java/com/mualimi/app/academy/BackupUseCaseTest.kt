package com.mualimi.app.academy

import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.usecase.CreateBackupUseCase
import com.mualimi.app.domain.usecase.RestoreBackupUseCase
import com.mualimi.app.domain.usecase.UpdateAcademyUseCase
import com.mualimi.app.fakes.FakeAcademyRepository
import com.mualimi.app.fakes.FakeAuthRepository
import com.mualimi.app.fakes.TestData
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupUseCaseTest {
    private val auth = FakeAuthRepository().apply { user.value = TestData.googleUser }
    private val repo = FakeAcademyRepository().apply { json = """{"version":1,"students":[]}""" }

    @Test fun `backup is encrypted and restores only with the same key`() = runTest {
        val blob = (CreateBackupUseCase(auth, repo)("my secret key".toCharArray()) as AppResult.Success).data
        assertTrue(!String(blob, Charsets.ISO_8859_1).contains("version"))

        repo.json = "changed"
        val bad = RestoreBackupUseCase(auth, repo)(blob, "another key!!".toCharArray())
        assertEquals(AppResult.Failure(AppError.InvalidBackupKey), bad)
        assertEquals("changed", repo.json) // nothing restored

        val ok = RestoreBackupUseCase(auth, repo)(blob, "my secret key".toCharArray())
        assertTrue(ok is AppResult.Success)
        assertEquals("""{"version":1,"students":[]}""", repo.json)
    }

    @Test fun `short keys are refused and files that are not backups are corrupt`() = runTest {
        assertEquals(AppResult.Failure(AppError.WeakPassword), CreateBackupUseCase(auth, repo)("short".toCharArray()))
        assertEquals(AppResult.Failure(AppError.CorruptBackup), RestoreBackupUseCase(auth, repo)(ByteArray(64), "my secret key".toCharArray()))
    }

    @Test fun `updates require a signed in teacher`() = runTest {
        auth.user.value = null
        assertEquals(AppResult.Failure(AppError.NotSignedIn), UpdateAcademyUseCase(auth, repo)({ it }))
    }
}
