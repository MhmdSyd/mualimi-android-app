package com.mualimi.app.domain

import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.model.PaymentStatus
import com.mualimi.app.domain.model.PaymentType
import com.mualimi.app.domain.payment.ClearPaymentUseCase
import com.mualimi.app.domain.payment.MarkPaymentPaidUseCase
import com.mualimi.app.domain.payment.ObserveArrearsUseCase
import com.mualimi.app.domain.payment.ObserveMonthPaymentsUseCase
import com.mualimi.app.domain.payment.PaymentCalculator
import com.mualimi.app.domain.payment.PaymentMethod
import com.mualimi.app.domain.payment.PaymentState
import com.mualimi.app.domain.payment.RecordPaymentUseCase
import com.mualimi.app.fakes.FakeDateProvider
import com.mualimi.app.fakes.FakePaymentRepository
import com.mualimi.app.fakes.FakeStudentRepository
import com.mualimi.app.fakes.student
import com.mualimi.app.fakes.toEpochMillisUtc
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentUseCasesTest {
    private val students = FakeStudentRepository()
    private val payments = FakePaymentRepository()
    private val dates = FakeDateProvider(LocalDate.of(2026, 3, 3))
    private val calculator = PaymentCalculator()
    private val observeMonth = ObserveMonthPaymentsUseCase(students, payments, dates, calculator)
    private val observeArrears = ObserveArrearsUseCase(students, payments, dates, calculator)
    private val record = RecordPaymentUseCase(students, payments, dates, calculator)
    private val markPaid = MarkPaymentPaidUseCase(students, payments, dates)
    private val clear = ClearPaymentUseCase(payments)
    private val march = YearMonth.of(2026, 3)

    private suspend fun rows(month: YearMonth = march) = observeMonth("t1", month).first().rows

    @Test fun everyStudentIsListedWithTheirStatus() = runBlocking {
        students.save(student("a", "Ali"))
        students.save(student("b", "Basel", type = PaymentType.POSTPAID))
        val list = rows()
        assertEquals(listOf("Ali", "Basel"), list.map { it.student.name })
        assertEquals(listOf(PaymentState.DUE, PaymentState.NOT_DUE), list.map { it.state })
    }

    @Test fun statusesChangeByThemselvesWhenTheDateChanges() = runBlocking {
        students.save(student("a"))
        dates.date.value = LocalDate.of(2026, 3, 5)
        assertEquals(PaymentState.DUE, rows().single().state)
        dates.date.value = LocalDate.of(2026, 3, 6)
        assertEquals(PaymentState.OVERDUE, rows().single().state)
    }

    @Test fun otherTeachersStudentsAreNeverShown() = runBlocking {
        students.save(student("a", teacher = "t2"))
        assertTrue(rows().isEmpty())
    }

    @Test fun partialThenFullPaymentSettlesTheMonth() = runBlocking {
        students.save(student("a", fee = 10_000))
        assertTrue(record("t1", "a", march, 4_000, PaymentMethod.CASH) is AppResult.Success)
        var row = rows().single()
        assertEquals(PaymentState.DUE, row.state)
        assertEquals(6_000L, row.remainingMinor)
        assertEquals(PaymentStatus.DUE, row.payment!!.status)

        assertTrue(record("t1", "a", march, 6_000, PaymentMethod.WALLET) is AppResult.Success)
        row = rows().single()
        assertEquals(PaymentState.PAID, row.state)
        assertEquals(10_000L, row.paidMinor)
        assertEquals(PaymentStatus.PAID, row.payment!!.status)
        assertEquals(dates.today().toEpochDay(), row.payment!!.paidOnEpochDay)
        assertEquals("WALLET", row.payment!!.method)
        assertEquals(1, payments.store.value.size) // still one record for the month
    }

    @Test fun anUnpaidPartialRecordTurnsOverdueAfterTheWindow() = runBlocking {
        students.save(student("a", fee = 10_000))
        record("t1", "a", march, 4_000, PaymentMethod.CASH)
        dates.date.value = LocalDate.of(2026, 3, 20)
        val row = rows().single()
        assertEquals(PaymentState.OVERDUE, row.state)
        assertEquals(6_000L, row.remainingMinor)
    }

    @Test fun invalidAmountsAreRejected() = runBlocking {
        students.save(student("a"))
        assertEquals(AppResult.Failure(AppError.InvalidAmount), record("t1", "a", march, 0, PaymentMethod.CASH))
        assertEquals(AppResult.Failure(AppError.InvalidAmount), record("t1", "a", march, -5, PaymentMethod.CASH))
        assertTrue(payments.store.value.isEmpty())
    }

    @Test fun unknownOrForeignStudentsAreRejected() = runBlocking {
        students.save(student("a", teacher = "t2"))
        assertEquals(AppResult.Failure(AppError.NotFound), record("t1", "a", march, 100, PaymentMethod.CASH))
        assertEquals(AppResult.Failure(AppError.NotFound), markPaid("t1", "missing", march))
    }

    @Test fun markPaidSettlesInOneStep() = runBlocking {
        students.save(student("a", fee = 10_000))
        assertTrue(markPaid("t1", "a", march) is AppResult.Success)
        val row = rows().single()
        assertEquals(PaymentState.PAID, row.state)
        assertEquals(10_000L, row.payment!!.amountMinor)
        assertEquals("CASH", row.payment!!.method)
    }

    @Test fun markPaidKeepsEarlierDetailsAndUsesTheSameRecord() = runBlocking {
        students.save(student("a", fee = 10_000))
        record("t1", "a", march, 4_000, PaymentMethod.BANK_TRANSFER)
        markPaid("t1", "a", march)
        val saved = payments.store.value.single()
        assertEquals(PaymentStatus.PAID, saved.status)
        assertEquals(10_000L, saved.amountMinor)
        assertEquals("BANK_TRANSFER", saved.method)
    }

    @Test fun markPaidWorksOnAnOverdueMonthAndOnlyThatMonth() = runBlocking {
        students.save(student("a"))
        dates.date.value = LocalDate.of(2026, 5, 10)
        markPaid("t1", "a", YearMonth.of(2026, 5))
        assertEquals(PaymentState.PAID, rows(YearMonth.of(2026, 5)).single().state)
        assertEquals(PaymentState.OVERDUE, rows(YearMonth.of(2026, 4)).single().state)
    }

    @Test fun clearingARecordMakesTheStatusFollowTheDateAgain() = runBlocking {
        students.save(student("a"))
        markPaid("t1", "a", march)
        val id = payments.store.value.single().id
        assertTrue(clear("t1", id) is AppResult.Success)
        assertEquals(PaymentState.DUE, rows().single().state)
        assertNull(rows().single().payment)
    }

    @Test fun aNewMonthKeepsLastMonthsDebtVisible() = runBlocking {
        students.save(student("a"))
        dates.date.value = LocalDate.of(2026, 4, 2)
        val april = YearMonth.of(2026, 4)
        markPaid("t1", "a", april)
        assertEquals(PaymentState.PAID, rows(april).single().state)
        assertEquals(PaymentState.OVERDUE, rows(march).single().state)
        val arrears = observeArrears("t1", april).first()
        assertEquals(0, arrears.students) // student has no enrolment date in this fake, no records before April
    }

    @Test fun arrearsListUnpaidEarlierMonthsForEnrolledStudents() = runBlocking {
        students.save(student("a", fee = 10_000, createdAt = LocalDate.of(2026, 1, 10).toEpochMillisUtc()))
        dates.date.value = LocalDate.of(2026, 4, 2)
        val arrears = observeArrears("t1", YearMonth.of(2026, 4)).first()
        assertEquals(1, arrears.students)
        assertEquals(3, arrears.months) // Jan, Feb, Mar
        assertEquals(30_000L, arrears.totalMinor)
    }

    @Test fun studentsAddedMidMonthAreNotOverdueForEarlierMonths() = runBlocking {
        dates.date.value = LocalDate.of(2026, 3, 20)
        students.save(student("a", createdAt = LocalDate.of(2026, 3, 20).toEpochMillisUtc()))
        assertEquals(PaymentState.DUE, rows(march).single().state) // 5 days from enrolment, not instantly overdue
        assertTrue(rows(YearMonth.of(2026, 2)).isEmpty())
        assertEquals(0, observeArrears("t1", march).first().students)
        dates.date.value = LocalDate.of(2026, 3, 26)
        assertEquals(PaymentState.OVERDUE, rows(march).single().state)
    }

    @Test fun saveFailuresAreReported() = runBlocking {
        students.save(student("a"))
        payments.failSaves = true
        assertTrue(record("t1", "a", march, 100, PaymentMethod.CASH) is AppResult.Failure)
        assertTrue(markPaid("t1", "a", march) is AppResult.Failure)
    }

    @Test fun yearTransitionKeepsDecemberUnpaidInJanuary() = runBlocking {
        students.save(student("a", type = PaymentType.POSTPAID))
        dates.date.value = LocalDate.of(2027, 1, 1)
        assertEquals(PaymentState.OVERDUE, rows(YearMonth.of(2026, 12)).single().state)
        assertEquals(PaymentState.NOT_DUE, rows(YearMonth.of(2027, 1)).single().state)
    }
}
