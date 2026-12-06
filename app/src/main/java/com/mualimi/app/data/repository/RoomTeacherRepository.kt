package com.mualimi.app.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.data.local.TeacherDatabases
import com.mualimi.app.data.local.TeacherEntity
import com.mualimi.app.data.teacher.DataStoreTeacherRepository
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.domain.repository.TeacherRepository
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map

/** Room-backed [TeacherRepository]. Imports the profile saved by the earlier DataStore version once. */
@Singleton
class RoomTeacherRepository @Inject constructor(
    private val databases: TeacherDatabases,
    private val writer: DataWriter,
    private val legacy: DataStoreTeacherRepository,
    private val firebaseAuth: Provider<FirebaseAuth>,
) : TeacherRepository {

    override fun observeTeacher(uid: String): Flow<Teacher?> = flow {
        if (databases.observe(uid) { it.teachers().observe(uid) }.first() == null) {
            legacy.observeTeacher(uid).first()?.let { saveTeacher(it) }
        }
        emitAll(databases.observe(uid) { it.teachers().observe(uid) }.map { it?.toModel() })
    }.distinctUntilChanged()

    override suspend fun getTeacher(uid: String): AppResult<Teacher?> = try {
        AppResult.Success(observeTeacher(uid).first())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppResult.Failure(AppError.Unknown(e))
    }

    override suspend fun saveTeacher(teacher: Teacher): AppResult<Unit> = writer.write(teacher.uid) { db ->
        val existing = db.teachers().get(teacher.uid)
        val googleId = firebaseAuth.get().currentUser?.takeIf { it.uid == teacher.uid }
            ?.providerData?.firstOrNull { it.providerId == GoogleAuthProvider.PROVIDER_ID }?.uid
        db.teachers().upsert(
            TeacherEntity(
                teacher.uid, googleId ?: existing?.googleAccountId, teacher.name, teacher.email, teacher.photoUrl,
                teacher.subject, teacher.phone, teacher.defaultMeetingLink,
                existing?.createdAt ?: System.currentTimeMillis(),
            ),
        )
    }

    private fun TeacherEntity.toModel() = Teacher(id, name, email, photoUrl, subject, phone, defaultMeetingLink)
}
