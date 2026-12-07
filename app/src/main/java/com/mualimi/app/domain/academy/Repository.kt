package com.mualimi.app.domain.academy

import com.mualimi.app.core.result.AppResult
import kotlinx.coroutines.flow.Flow

interface AcademyRepository {
    fun observe(uid: String): Flow<AcademyData>

    /** Atomic read-modify-write. */
    suspend fun update(uid: String, transform: (AcademyData) -> AcademyData): AppResult<Unit>

    suspend fun exportJson(uid: String): String

    /** Replaces all data with the content of [json] (restore). Fails with CorruptBackup if invalid. */
    suspend fun importJson(uid: String, json: String): AppResult<Unit>
}
