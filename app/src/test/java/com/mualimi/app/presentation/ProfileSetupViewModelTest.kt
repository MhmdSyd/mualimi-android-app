package com.mualimi.app.presentation

import com.mualimi.app.R
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.model.SessionState
import com.mualimi.app.domain.usecase.ObserveSessionUseCase
import com.mualimi.app.domain.usecase.SaveTeacherProfileUseCase
import com.mualimi.app.domain.usecase.SignOutUseCase
import com.mualimi.app.fakes.FakeAuthRepository
import com.mualimi.app.fakes.FakeTeacherRepository
import com.mualimi.app.fakes.FakeTokenProvider
import com.mualimi.app.fakes.MainDispatcherRule
import com.mualimi.app.fakes.TestData
import com.mualimi.app.presentation.profile.ProfileSetupViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ProfileSetupViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val auth = FakeAuthRepository().apply { user.value = TestData.googleUser }
    private val teachers = FakeTeacherRepository()
    private fun vm() = ProfileSetupViewModel(auth, SaveTeacherProfileUseCase(teachers))

    @Test fun `profile is pre-filled from the google account`() {
        val s = vm().state.value
        assertEquals("حذيفة", s.name)
        assertEquals("hodhaifa@gmail.com", s.email)
        assertEquals("https://example.com/p.jpg", s.photoUrl)
    }

    @Test fun `first time registration saves the profile and session becomes signed in`() {
        val session = SessionViewModel(ObserveSessionUseCase(auth, teachers), SignOutUseCase(FakeTokenProvider(), auth))
        assertTrue(session.sessionState.value is SessionState.NeedsProfile)

        val vm = vm()
        vm.onSubjectChange("الرياضيات")
        vm.onPhoneChange("01012345678")
        vm.onSave()

        val signedIn = session.sessionState.value as SessionState.SignedIn
        assertEquals("حذيفة", signedIn.teacher.name)
        assertEquals("الرياضيات", signedIn.teacher.subject)
        assertEquals("u1", signedIn.teacher.uid)
        assertEquals("https://example.com/p.jpg", signedIn.teacher.photoUrl)
    }

    @Test fun `missing name and subject are reported`() {
        val vm = vm()
        vm.onNameChange("  ")
        vm.onSave()
        assertEquals(R.string.err_name_required, vm.state.value.nameError)
        assertTrue(teachers.store.value.isEmpty())

        vm.onNameChange("حذيفة")
        vm.onSave()
        assertEquals(R.string.err_subject_required, vm.state.value.subjectError)
    }

    @Test fun `invalid phone is rejected`() {
        val vm = vm()
        vm.onSubjectChange("العربية")
        vm.onPhoneChange("12ab")
        vm.onSave()
        assertEquals(R.string.err_phone_invalid, vm.state.value.phoneError)
        assertTrue(teachers.store.value.isEmpty())
    }

    @Test fun `repository failure shows a general arabic error`() {
        teachers.saveResult = AppResult.Failure(AppError.Unknown())
        val vm = vm()
        vm.onSubjectChange("العربية")
        vm.onSave()
        assertEquals(R.string.err_unknown, vm.state.value.generalError)
        assertNull(vm.state.value.nameError)
    }
}
