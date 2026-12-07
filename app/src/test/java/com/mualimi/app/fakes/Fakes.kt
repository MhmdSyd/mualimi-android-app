package com.mualimi.app.fakes

import android.content.Context
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.auth.GoogleIdTokenProvider
import com.mualimi.app.domain.model.AuthUser
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.domain.repository.AuthenticationRepository
import com.mualimi.app.domain.repository.TeacherRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

object TestData {
    val googleUser = AuthUser(uid = "u1", displayName = "حذيفة", email = "hodhaifa@gmail.com", photoUrl = "https://example.com/p.jpg")
    val teacher = Teacher(uid = "u1", name = "حذيفة", email = "hodhaifa@gmail.com", photoUrl = null, subject = "الرياضيات")
}

class FakeAuthRepository : AuthenticationRepository {
    val user = MutableStateFlow<AuthUser?>(null)
    var signInResult: AppResult<AuthUser> = AppResult.Success(TestData.googleUser)
    var lastIdToken: String? = null
    override val currentUser: Flow<AuthUser?> = user
    override suspend fun signInWithGoogleIdToken(idToken: String): AppResult<AuthUser> {
        lastIdToken = idToken
        val r = signInResult
        if (r is AppResult.Success) user.value = r.data
        return r
    }
    override suspend fun signOut() { user.value = null }
}

class FakeTeacherRepository : TeacherRepository {
    val store = MutableStateFlow<Map<String, Teacher>>(emptyMap())
    var saveResult: AppResult<Unit> = AppResult.Success(Unit)
    override fun observeTeacher(uid: String): Flow<Teacher?> = store.map { it[uid] }
    override suspend fun getTeacher(uid: String): AppResult<Teacher?> = AppResult.Success(store.value[uid])
    override suspend fun saveTeacher(teacher: Teacher): AppResult<Unit> {
        if (saveResult is AppResult.Success) store.value = store.value + (teacher.uid to teacher)
        return saveResult
    }
}

class FakeTokenProvider : GoogleIdTokenProvider {
    var result: AppResult<String> = AppResult.Success("fake-token")
    var gate: CompletableDeferred<Unit>? = null
    var cleared = false
    override suspend fun fetchIdToken(activityContext: Context): AppResult<String> {
        gate?.await()
        return result
    }
    override suspend fun clearState() { cleared = true }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(private val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

class FakeAcademyRepository : com.mualimi.app.domain.academy.AcademyRepository {
    val state = MutableStateFlow(com.mualimi.app.domain.academy.AcademyData())
    var json: String = "{}"
    override fun observe(uid: String): Flow<com.mualimi.app.domain.academy.AcademyData> = state
    override suspend fun update(uid: String, transform: (com.mualimi.app.domain.academy.AcademyData) -> com.mualimi.app.domain.academy.AcademyData): AppResult<Unit> {
        state.value = transform(state.value)
        return AppResult.Success(Unit)
    }
    override suspend fun exportJson(uid: String): String = json
    override suspend fun importJson(uid: String, json: String): AppResult<Unit> { this.json = json; return AppResult.Success(Unit) }
}
