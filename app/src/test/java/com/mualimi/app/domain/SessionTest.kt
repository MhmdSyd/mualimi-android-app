package com.mualimi.app.domain

import com.mualimi.app.domain.model.SessionState
import com.mualimi.app.domain.usecase.ObserveSessionUseCase
import com.mualimi.app.domain.usecase.SignOutUseCase
import com.mualimi.app.fakes.FakeAuthRepository
import com.mualimi.app.fakes.FakeTeacherRepository
import com.mualimi.app.fakes.FakeTokenProvider
import com.mualimi.app.fakes.MainDispatcherRule
import com.mualimi.app.fakes.TestData
import com.mualimi.app.presentation.SessionViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SessionTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val auth = FakeAuthRepository()
    private val teachers = FakeTeacherRepository()
    private val tokens = FakeTokenProvider()
    private fun viewModel() = SessionViewModel(ObserveSessionUseCase(auth, teachers), SignOutUseCase(tokens, auth))

    @Test fun `no authenticated user means signed out`() {
        assertEquals(SessionState.SignedOut, viewModel().sessionState.value)
    }

    @Test fun `first time google user needs profile setup`() {
        auth.user.value = TestData.googleUser
        assertEquals(SessionState.NeedsProfile(TestData.googleUser), viewModel().sessionState.value)
    }

    @Test fun `returning teacher goes straight to signed in`() {
        teachers.store.value = mapOf(TestData.teacher.uid to TestData.teacher)
        auth.user.value = TestData.googleUser
        assertEquals(SessionState.SignedIn(TestData.teacher), viewModel().sessionState.value)
    }

    @Test fun `logout clears session and credential state but keeps profile`() {
        teachers.store.value = mapOf(TestData.teacher.uid to TestData.teacher)
        auth.user.value = TestData.googleUser
        val vm = viewModel()
        vm.signOut()
        assertEquals(SessionState.SignedOut, vm.sessionState.value)
        assertTrue(tokens.cleared)
        assertTrue(teachers.store.value.containsKey(TestData.teacher.uid))
    }

    @Test fun `saving a profile moves session to signed in`() {
        auth.user.value = TestData.googleUser
        val vm = viewModel()
        teachers.store.value = mapOf(TestData.teacher.uid to TestData.teacher)
        assertEquals(SessionState.SignedIn(TestData.teacher), vm.sessionState.value)
    }
}
