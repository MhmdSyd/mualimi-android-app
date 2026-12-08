package com.mualimi.app.presentation

import com.mualimi.app.domain.model.AnchorKind
import com.mualimi.app.domain.model.CalcMethod
import com.mualimi.app.domain.model.PaymentType
import com.mualimi.app.fakes.FakeStudentRepository
import com.mualimi.app.fakes.MainDispatcherRule
import com.mualimi.app.fakes.student
import com.mualimi.app.presentation.features.students.StudentFormViewModel
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class StudentFormViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()
    private val students = FakeStudentRepository()
    private fun vm() = StudentFormViewModel(students).also { it.bind("t1", null) }

    @Test fun invalidFormsAreNotSavedAndShowErrors() {
        val vm = vm()
        var saved = false
        vm.save { saved = true }
        assertFalse(saved)
        assertTrue(vm.state.value.nameError && vm.state.value.amountError)
        assertTrue(students.store.value.isEmpty())
    }

    @Test fun aMonthlyStudentIsSavedWithAllFieldsAndTheAnchorDate() {
        val vm = vm()
        val day = LocalDate.of(2026, 11, 3)
        vm.update { it.copy(name = " هدى سامي ", age = "13", qualification = "الصف الثاني الإعدادي", address = "طنبشا", phone = "01012345678",
            amount = "450", paymentType = PaymentType.POSTPAID, anchorKind = AnchorKind.FIRST_LESSON, anchorDate = day) }
        var saved = false
        vm.save { saved = true }
        assertTrue(saved)
        val s = students.store.value.single()
        assertEquals("هدى سامي", s.name); assertEquals(13, s.age); assertEquals("طنبشا", s.address); assertEquals("الصف الثاني الإعدادي", s.qualification)
        assertEquals("01012345678", s.phone); assertEquals(45_000L, s.monthlyFeeMinor)
        assertEquals(CalcMethod.MONTHLY, s.calcMethod); assertEquals(PaymentType.POSTPAID, s.paymentType)
        assertEquals(AnchorKind.FIRST_LESSON, s.anchorKind); assertEquals(day.toEpochDay(), s.anchorEpochDay)
    }

    @Test fun aLessonStudentKeepsTheCycleSizeAndCurrentLessonNumber() {
        val vm = vm()
        vm.update { it.copy(name = "سارة", amount = "600", calcMethod = CalcMethod.LESSONS, perCycle = "12", counter = "3") }
        vm.save { }
        val s = students.store.value.single()
        assertEquals(CalcMethod.LESSONS, s.calcMethod); assertEquals(12, s.lessonsPerCycle); assertEquals(3, s.lessonCounter)
        assertEquals(AnchorKind.NONE, s.anchorKind); assertNull(s.anchorEpochDay)
    }

    @Test fun editingKeepsTheStudentIdAndExistingCounters() {
        students.store.value = listOf(student("s1").copy(calcMethod = CalcMethod.LESSONS, lessonCounter = 5, cyclePaid = true))
        val vm = StudentFormViewModel(students).also { it.bind("t1", "s1") }
        vm.update { it.copy(name = "اسم جديد") }
        vm.save { }
        val s = students.store.value.single()
        assertEquals("s1", s.id); assertEquals("اسم جديد", s.name); assertEquals(5, s.lessonCounter); assertTrue(s.cyclePaid)
    }
}
