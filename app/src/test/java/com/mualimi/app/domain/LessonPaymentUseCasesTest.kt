package com.mualimi.app.domain

import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.model.CalcMethod
import com.mualimi.app.domain.payment.MarkPaymentPaidUseCase
import com.mualimi.app.domain.payment.PaymentCalculator
import com.mualimi.app.domain.payment.PaymentMethod
import com.mualimi.app.domain.payment.PaymentState
import com.mualimi.app.domain.payment.RecordPaymentUseCase
import com.mualimi.app.fakes.FakeDateProvider
import com.mualimi.app.fakes.FakePaymentRepository
import com.mualimi.app.fakes.FakeStudentRepository
import com.mualimi.app.fakes.student
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonPaymentUseCasesTest {
    private val students = FakeStudentRepository()
    private val payments = FakePaymentRepository(students)
    private val dates = FakeDateProvider(LocalDate.of(2026, 12, 10))
    private val calc = PaymentCalculator()
    private val markPaid = MarkPaymentPaidUseCase(students, payments, dates)
    private val record = RecordPaymentUseCase(students, payments, dates, calc)
    private val month = YearMonth.of(2026, 12)

    private suspend fun lessonStudent(counter: Int, per: Int = 8) =
        student("l1").copy(calcMethod = CalcMethod.LESSONS, lessonsPerCycle = per, lessonCounter = counter).also { students.save(it) }

    private fun counter() = students.store.value.single().lessonCounter
    private fun state() = calc.lessonsState(students.store.value.single())

    @Test fun confirmingPaymentSubtractsThePaidLessonsAndStartsANewCycle() = runBlocking {
        lessonStudent(8)
        assertEquals(PaymentState.DUE, state())
        assertTrue(markPaid("t1", "l1", month) is AppResult.Success)
        assertEquals(0, counter())
        assertEquals(PaymentState.PAID, state())
        assertEquals(8, payments.store.value.single().lessonsPaid)
    }

    @Test fun lessonsBeyondTheCycleCarryForward() = runBlocking {
        lessonStudent(10)
        markPaid("t1", "l1", month)
        assertEquals(2, counter())
    }

    @Test fun payingEarlyLeavesPrepaidCreditUntilTheNextCycleIsReached() = runBlocking {
        lessonStudent(5)
        markPaid("t1", "l1", month)
        assertEquals(-3, counter())
        students.store.value = students.store.value.map { it.copy(lessonCounter = it.lessonCounter + 10) }
        assertEquals(PaymentState.PAID, state()) // 7 of 8
        students.store.value = students.store.value.map { it.copy(lessonCounter = it.lessonCounter + 1) }
        assertEquals(PaymentState.DUE, state()) // 8 of 8
    }

    @Test fun twoPaymentsInOneMonthAreBothKeptForLessonStudents() = runBlocking {
        lessonStudent(16)
        markPaid("t1", "l1", month)
        markPaid("t1", "l1", month)
        assertEquals(2, payments.store.value.size)
        assertEquals(0, counter())
    }

    @Test fun recordingAnAmountAlsoSettlesTheLessonCycle() = runBlocking {
        lessonStudent(8)
        assertTrue(record("t1", "l1", month, 55_000, PaymentMethod.CASH) is AppResult.Success)
        assertEquals(0, counter())
        assertEquals(55_000L, payments.store.value.single().amountMinor)
    }
}
