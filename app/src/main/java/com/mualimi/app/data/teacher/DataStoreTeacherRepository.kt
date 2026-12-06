package com.mualimi.app.data.teacher

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.domain.repository.TeacherRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Local implementation (DataStore) of [TeacherRepository]. Holds non-sensitive profile data only.
 * A later phase can swap this binding (see RepositoryModule) for a cloud-backed implementation
 * without touching callers.
 */
@Singleton
class DataStoreTeacherRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : TeacherRepository {

    private fun key(uid: String, field: String) = stringPreferencesKey("teacher.$uid.$field")

    private fun Preferences.toTeacher(uid: String): Teacher? {
        val name = this[key(uid, "name")] ?: return null
        return Teacher(
            uid = uid,
            name = name,
            email = this[key(uid, "email")].orEmpty(),
            photoUrl = this[key(uid, "photo")]?.takeIf { it.isNotEmpty() },
            subject = this[key(uid, "subject")].orEmpty(),
            phone = this[key(uid, "phone")].orEmpty(),
            defaultMeetingLink = this[key(uid, "meeting")].orEmpty(),
        )
    }

    override fun observeTeacher(uid: String): Flow<Teacher?> =
        dataStore.data.catch { if (it is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw it }
            .map { it.toTeacher(uid) }

    override suspend fun getTeacher(uid: String): AppResult<Teacher?> = try {
        AppResult.Success(observeTeacher(uid).first())
    } catch (e: Exception) {
        AppResult.Failure(AppError.Unknown(e))
    }

    override suspend fun saveTeacher(teacher: Teacher): AppResult<Unit> = try {
        dataStore.edit { p ->
            val u = teacher.uid
            p[key(u, "email")] = teacher.email
            p[key(u, "photo")] = teacher.photoUrl.orEmpty()
            p[key(u, "subject")] = teacher.subject
            p[key(u, "phone")] = teacher.phone
            p[key(u, "meeting")] = teacher.defaultMeetingLink
            p[key(u, "name")] = teacher.name // written last: its presence marks the profile as complete
        }
        AppResult.Success(Unit)
    } catch (e: Exception) {
        AppResult.Failure(AppError.Unknown(e))
    }
}
