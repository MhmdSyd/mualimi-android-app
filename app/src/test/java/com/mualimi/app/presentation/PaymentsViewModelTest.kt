package com.mualimi.app.presentation

import com.mualimi.app.R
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
import com.mualimi.app.fakes.MainDispatcherRule
import com.mualimi.app.fakes.student
import com.mualimi.app.presentation.features.payments.PaymentFilter
import com.mualimi.app.presentation.features.payments.PaymentsViewModel
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PaymentsViewModelTest {
    @get:Rule val mainRule = MainDispatcherRule()

    private val students = FakeStudentRepository()
    private val payments = FakePaymentRepository()
    private val dates = FakeDateProvider(LocalDate.of(2026, 3, 10))
    private val calculator = PaymentCalculator()
    private val viewModel = PaymentsViewModel(
        ObserveMonthPaymentsUseCase(students, payments, dates, calculator),
        ObserveArrearsUseCase(students, payments, dates, calculator),
        RecordPaymentUseCase(students, payments, dates, calculator),
        MarkPaymentPaidUseCase(students, payments, dates),
        ClearPaymentUseCase(payments),
        dates,
    )

    private fun seed() = runBlocking {
        students.save(student("a", "Ali"))
        students.save(student("b", "Basel", type = PaymentType.POSTPAID))
        viewModel.bind("t1")
    }

    @Test fun startsOnTheCurrentMonthAndLoadsEveryStudent() {
        seed()
        val ui = viewModel.state.value
        assertEquals(YearMonth.of(2026, 3), ui.month)
        assertFalse(ui.isLoading)
        assertEquals(listOf("Ali", "Basel"), ui.visibleRows.map { it.student.name })
    }

    @Test fun emptyTeacherShowsAnEmptyListNotAnError() {
        viewModel.bind("t1")
        val ui = viewModel.state.value
        assertFalse(ui.isLoading)
        assertFalse(ui.loadFailed)
        assertTrue(ui.visibleRows.isEmpty())
    }

    @Test fun filtersNarrowTheList() {
        seed()
        viewModel.setFilter(PaymentFilter.OVERDUE)
        assertEquals(listOf("Ali"), viewModel.state.value.visibleRows.map { it.student.name })
        viewModel.setFilter(PaymentFilter.NOT_DUE)
        assertEquals(listOf("Basel"), viewModel.state.value.visibleRows.map { it.student.name })
        assertEquals(1, viewModel.state.value.count(PaymentFilter.OVERDUE))
        assertEquals(2, viewModel.state.value.count(PaymentFilter.ALL))
    }

    @Test fun switchingMonthsReloadsAndCanReturnToTheCurrentMonth() {
        seed()
        viewModel.nextMonth()
        assertEquals(YearMonth.of(2026, 4), viewModel.state.value.month)
        assertEquals(PaymentState.NOT_DUE, viewModel.state.value.visibleRows.first { it.student.id == "a" }.state)
        viewModel.previousMonth()
        viewModel.previousMonth()
        assertEquals(YearMonth.of(2026, 2), viewModel.state.value.month)
        viewModel.goToCurrentMonth()
        assertEquals(YearMonth.of(2026, 3), viewModel.state.value.month)
    }

    @Test fun markPaidUpdatesTheRowAndReportsSuccess() {
        seed()
        var done = false
        viewModel.markPaid("a") { done = true }
        assertTrue(done)
        assertEquals(PaymentState.PAID, viewModel.state.value.visibleRows.first { it.student.id == "a" }.state)
        assertFalse(viewModel.state.value.isSaving)
    }

    @Test fun recordingAPartialPaymentKeepsTheStudentUnpaid() {
        seed()
        var done = false
        viewModel.record("a", "40", PaymentMethod.CASH, "") { done = true }
        assertTrue(done)
        val row = viewModel.state.value.visibleRows.first { it.student.id == "a" }
        assertEquals(PaymentState.OVERDUE, row.state)
        assertEquals(4_000L, row.paidMinor)
        assertEquals(6_000L, row.remainingMinor)
    }

    @Test fun invalidAmountShowsAnErrorAndSavesNothing() {
        seed()
        var done = false
        viewModel.record("a", "abc", PaymentMethod.CASH, "") { done = true }
        assertFalse(done)
        assertEquals(R.string.err_invalid_amount, viewModel.state.value.actionError)
        assertTrue(payments.store.value.isEmpty())
        viewModel.clearError()
        assertNull(viewModel.state.value.actionError)
    }

    @Test fun failedSaveShowsAnErrorAndStaysRetryable() {
        seed()
        payments.failSaves = true
        var done = false
        viewModel.markPaid("a") { done = true }
        assertFalse(done)
        assertEquals(R.string.err_unknown, viewModel.state.value.actionError)
        assertFalse(viewModel.state.value.isSaving)
    }

    @Test fun clearingAPaymentRestoresTheDateBasedStatus() {
        seed()
        viewModel.markPaid("a")
        val id = payments.store.value.single().id
        viewModel.clearPayment(id)
        assertEquals(PaymentState.OVERDUE, viewModel.state.value.visibleRows.first { it.student.id == "a" }.state)
    }

    @Test fun theUiFollowsTheDateWhenItChanges() {
        seed()
        dates.date.value = LocalDate.of(2026, 3, 25)
        assertEquals(PaymentState.DUE, viewModel.state.value.visibleRows.first { it.student.id == "b" }.state)
        dates.date.value = LocalDate.of(2026, 4, 1)
        assertEquals(YearMonth.of(2026, 4), viewModel.state.value.currentMonth)
        assertEquals(PaymentState.OVERDUE, viewModel.state.value.visibleRows.first { it.student.id == "b" }.state)
    }
}
