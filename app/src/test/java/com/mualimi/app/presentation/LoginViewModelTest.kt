package com.mualimi.app.presentation

import android.content.ContextWrapper
import com.mualimi.app.R
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.usecase.SignInWithGoogleUseCase
import com.mualimi.app.fakes.FakeAuthRepository
import com.mualimi.app.fakes.FakeTokenProvider
import com.mualimi.app.fakes.MainDispatcherRule
import com.mualimi.app.fakes.TestData
import com.mualimi.app.presentation.login.LoginViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LoginViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val auth = FakeAuthRepository()
    private val tokens = FakeTokenProvider()
    private val ctx = ContextWrapper(null)
    private fun vm() = LoginViewModel(SignInWithGoogleUseCase(tokens, auth))

    @Test fun `successful login authenticates with the google token and clears loading`() {
        val vm = vm()
        vm.onGoogleSignInClick(ctx)
        assertEquals("fake-token", auth.lastIdToken)
        assertEquals(TestData.googleUser, auth.user.value)
        assertFalse(vm.state.value.isLoading)
        assertNull(vm.state.value.errorRes)
    }

    @Test fun `loading state is shown while the sign in is in flight`() {
        val gate = CompletableDeferred<Unit>()
        tokens.gate = gate
        val vm = vm()
        vm.onGoogleSignInClick(ctx)
        assertTrue(vm.state.value.isLoading)
        gate.complete(Unit)
        assertFalse(vm.state.value.isLoading)
    }

    @Test fun `network failure shows an arabic network error`() {
        auth.signInResult = AppResult.Failure(AppError.Network)
        val vm = vm()
        vm.onGoogleSignInClick(ctx)
        assertEquals(R.string.err_network, vm.state.value.errorRes)
        assertFalse(vm.state.value.isLoading)
    }

    @Test fun `missing google account and misconfiguration map to their messages`() {
        tokens.result = AppResult.Failure(AppError.NoGoogleAccount)
        val a = vm(); a.onGoogleSignInClick(ctx)
        assertEquals(R.string.err_no_google_account, a.state.value.errorRes)
        tokens.result = AppResult.Failure(AppError.NotConfigured)
        val b = vm(); b.onGoogleSignInClick(ctx)
        assertEquals(R.string.err_not_configured, b.state.value.errorRes)
    }

    @Test fun `cancelling the account picker shows no error`() {
        tokens.result = AppResult.Failure(AppError.Cancelled)
        val vm = vm()
        vm.onGoogleSignInClick(ctx)
        assertNull(vm.state.value.errorRes)
        assertFalse(vm.state.value.isLoading)
        assertNull(auth.user.value)
    }

    @Test fun `error can be dismissed`() {
        auth.signInResult = AppResult.Failure(AppError.Unknown())
        val vm = vm()
        vm.onGoogleSignInClick(ctx)
        vm.onErrorShown()
        assertNull(vm.state.value.errorRes)
    }
}
