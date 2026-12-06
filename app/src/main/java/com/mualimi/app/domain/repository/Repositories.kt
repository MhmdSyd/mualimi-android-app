package com.mualimi.app.domain.repository

import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.model.AuthUser
import com.mualimi.app.domain.model.Teacher
import kotlinx.coroutines.flow.Flow

interface AuthenticationRepository {
    /** Emits the signed-in user, or null. Emits immediately on collection. */
    val currentUser: Flow<AuthUser?>

    /** Exchanges a Google ID token for an authenticated session. */
    suspend fun signInWithGoogleIdToken(idToken: String): AppResult<AuthUser>

    suspend fun signOut()
}

interface TeacherRepository {
    /** Emits the stored profile for [uid], or null if the teacher has not registered yet. */
    fun observeTeacher(uid: String): Flow<Teacher?>

    suspend fun getTeacher(uid: String): AppResult<Teacher?>

    suspend fun saveTeacher(teacher: Teacher): AppResult<Unit>
}
