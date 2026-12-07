package com.mualimi.app.data.academy

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.academy.AcademyData
import com.mualimi.app.domain.academy.AcademyRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** One JSON document per teacher in DataStore. Writes are atomic (read-modify-write in a single edit). */
@Singleton
class DataStoreAcademyRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : AcademyRepository {

    private fun key(uid: String) = stringPreferencesKey("academy.$uid")

    override fun observe(uid: String): Flow<AcademyData> =
        dataStore.data.map { AcademyJson.decode(it[key(uid)]) }
            .catch { emit(AcademyData()) } // unreadable data is never overwritten: update() fails instead
            .distinctUntilChanged()

    override suspend fun update(uid: String, transform: (AcademyData) -> AcademyData): AppResult<Unit> = try {
        dataStore.edit { p ->
            val current = AcademyJson.decode(p[key(uid)]) // throws on corrupt data => no overwrite
            val next = transform(current)
            if (next != current) p[key(uid)] = AcademyJson.encode(next)
        }
        AppResult.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppResult.Failure(AppError.Unknown(e))
    }

    override suspend fun exportJson(uid: String): String = AcademyJson.encode(observe(uid).first())

    override suspend fun importJson(uid: String, json: String): AppResult<Unit> {
        val data = try {
            AcademyJson.decode(json)
        } catch (e: Exception) {
            return AppResult.Failure(AppError.CorruptBackup)
        }
        return try {
            dataStore.edit { it[key(uid)] = AcademyJson.encode(data) }
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Failure(AppError.Unknown(e))
        }
    }
}
