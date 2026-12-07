package com.mualimi.app.domain.usecase

import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.academy.AcademyData
import com.mualimi.app.domain.academy.AcademyRepository
import com.mualimi.app.domain.backup.BackupCrypto
import com.mualimi.app.domain.backup.CorruptBackupException
import com.mualimi.app.domain.backup.InvalidBackupKeyException
import com.mualimi.app.domain.repository.AuthenticationRepository
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

class ObserveAcademyUseCase @Inject constructor(
    private val auth: AuthenticationRepository,
    private val repo: AcademyRepository,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<AcademyData> = auth.currentUser.flatMapLatest { user ->
        if (user == null) flowOf(AcademyData()) else repo.observe(user.uid)
    }
}

class UpdateAcademyUseCase @Inject constructor(
    private val auth: AuthenticationRepository,
    private val repo: AcademyRepository,
) {
    suspend operator fun invoke(transform: (AcademyData) -> AcademyData): AppResult<Unit> {
        val uid = auth.currentUser.first()?.uid ?: return AppResult.Failure(AppError.NotSignedIn)
        return repo.update(uid, transform)
    }
}

class CreateBackupUseCase @Inject constructor(
    private val auth: AuthenticationRepository,
    private val repo: AcademyRepository,
) {
    /** Returns the encrypted file content; nothing readable is ever produced without the password. */
    suspend operator fun invoke(password: CharArray): AppResult<ByteArray> {
        if (password.size < BackupCrypto.MIN_PASSWORD_LENGTH) return AppResult.Failure(AppError.WeakPassword)
        val uid = auth.currentUser.first()?.uid ?: return AppResult.Failure(AppError.NotSignedIn)
        return try {
            val json = repo.exportJson(uid)
            AppResult.Success(withContext(Dispatchers.Default) { BackupCrypto.encrypt(json.toByteArray(Charsets.UTF_8), password) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Failure(AppError.Unknown(e))
        }
    }
}

class RestoreBackupUseCase @Inject constructor(
    private val auth: AuthenticationRepository,
    private val repo: AcademyRepository,
) {
    suspend operator fun invoke(blob: ByteArray, password: CharArray): AppResult<Unit> {
        val uid = auth.currentUser.first()?.uid ?: return AppResult.Failure(AppError.NotSignedIn)
        return try {
            val plain = withContext(Dispatchers.Default) { BackupCrypto.decrypt(blob, password) }
            repo.importJson(uid, String(plain, Charsets.UTF_8))
        } catch (e: CancellationException) {
            throw e
        } catch (e: InvalidBackupKeyException) {
            AppResult.Failure(AppError.InvalidBackupKey)
        } catch (e: CorruptBackupException) {
            AppResult.Failure(AppError.CorruptBackup)
        } catch (e: Exception) {
            AppResult.Failure(AppError.Unknown(e))
        }
    }
}
