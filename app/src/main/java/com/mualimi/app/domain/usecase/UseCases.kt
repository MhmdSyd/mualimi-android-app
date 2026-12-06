package com.mualimi.app.domain.usecase

import android.content.Context
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.core.result.ProfileField
import com.mualimi.app.domain.auth.GoogleIdTokenProvider
import com.mualimi.app.domain.model.AuthUser
import com.mualimi.app.domain.model.SessionState
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.domain.repository.AuthenticationRepository
import com.mualimi.app.domain.repository.TeacherRepository
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class SignInWithGoogleUseCase @Inject constructor(
    private val tokenProvider: GoogleIdTokenProvider,
    private val auth: AuthenticationRepository,
) {
    suspend operator fun invoke(activityContext: Context): AppResult<AuthUser> =
        when (val token = tokenProvider.fetchIdToken(activityContext)) {
            is AppResult.Failure -> token
            is AppResult.Success -> auth.signInWithGoogleIdToken(token.data)
        }
}

class SignOutUseCase @Inject constructor(
    private val tokenProvider: GoogleIdTokenProvider,
    private val auth: AuthenticationRepository,
) {
    suspend operator fun invoke() {
        auth.signOut()
        tokenProvider.clearState()
    }
}

/** Combines auth state with the teacher profile: signed out / needs profile / signed in. */
class ObserveSessionUseCase @Inject constructor(
    private val auth: AuthenticationRepository,
    private val teachers: TeacherRepository,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    operator fun invoke(): Flow<SessionState> = auth.currentUser.flatMapLatest { user ->
        if (user == null) {
            flowOf(SessionState.SignedOut)
        } else {
            teachers.observeTeacher(user.uid).map { teacher ->
                if (teacher != null) SessionState.SignedIn(teacher) else SessionState.NeedsProfile(user)
            }
        }
    }
}

/** Validates and persists the teacher profile (first-time registration). */
class SaveTeacherProfileUseCase @Inject constructor(
    private val teachers: TeacherRepository,
) {
    suspend operator fun invoke(teacher: Teacher): AppResult<Unit> {
        val trimmed = teacher.copy(
            name = teacher.name.trim(),
            subject = teacher.subject.trim(),
            phone = teacher.phone.trim(),
            defaultMeetingLink = teacher.defaultMeetingLink.trim(),
        )
        if (trimmed.name.isEmpty()) return AppResult.Failure(AppError.Validation(ProfileField.Name))
        if (trimmed.subject.isEmpty()) return AppResult.Failure(AppError.Validation(ProfileField.Subject))
        if (trimmed.phone.isNotEmpty() && !PHONE_REGEX.matches(trimmed.phone)) {
            return AppResult.Failure(AppError.Validation(ProfileField.Phone))
        }
        return teachers.saveTeacher(trimmed)
    }

    private companion object {
        val PHONE_REGEX = Regex("^\\+?[0-9\u0660-\u0669]{8,15}$")
    }
}
