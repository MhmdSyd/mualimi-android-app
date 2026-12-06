package com.mualimi.app.domain

import com.mualimi.app.domain.model.Payment
import com.mualimi.app.domain.model.PaymentStatus
import com.mualimi.app.domain.model.PaymentType
import com.mualimi.app.domain.payment.Arrears
import com.mualimi.app.domain.payment.DueWindow
import com.mualimi.app.domain.payment.MonthSummary
import com.mualimi.app.domain.payment.PaymentCalculator
import com.mualimi.app.domain.payment.PaymentState
import com.mualimi.app.fakes.student
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class PaymentCalculatorTest {
    private val calc = PaymentCalculator()
    private val pre = PaymentType.PREPAID
    private val post = PaymentType.POSTPAID

    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)
    private fun ym(y: Int, m: Int) = YearMonth.of(y, m)
    private fun pay(amount: Long, status: PaymentStatus, y: Int, m: Int, studentId: String = "s1") =
        Payment("p-$studentId-$y-$m", studentId, "t1", m, y, amount, status)

    private fun state(type: PaymentType, month: YearMonth, today: LocalDate, p: Payment? = null, enrolled: LocalDate? = null) =
        calc.state(student(type = type), month, today, p, enrolled)

    // ---- Prepaid: due 1-5, overdue from 6 ----
    @Test fun prepaidBeforeMonthIsNotDue() = assertEquals(PaymentState.NOT_DUE, state(pre, ym(2026, 3), d(2026, 2, 28)))
    @Test fun prepaidDayOneIsDue() = assertEquals(PaymentState.DUE, state(pre, ym(2026, 3), d(2026, 3, 1)))
    @Test fun prepaidDayFiveIsDue() = assertEquals(PaymentState.DUE, state(pre, ym(2026, 3), d(2026, 3, 5)))
    @Test fun prepaidDaySixIsOverdue() = assertEquals(PaymentState.OVERDUE, state(pre, ym(2026, 3), d(2026, 3, 6)))
    @Test fun prepaidStaysOverdueInLaterMonths() = assertEquals(PaymentState.OVERDUE, state(pre, ym(2026, 3), d(2026, 7, 2)))

    // ---- Postpaid: due 25-end, overdue from the 1st of next month ----
    @Test fun postpaidDay24IsNotDue() = assertEquals(PaymentState.NOT_DUE, state(post, ym(2026, 3), d(2026, 3, 24)))
    @Test fun postpaidDay25IsDue() = assertEquals(PaymentState.DUE, state(post, ym(2026, 3), d(2026, 3, 25)))
    @Test fun postpaidLastDayIsDue() = assertEquals(PaymentState.DUE, state(post, ym(2026, 3), d(2026, 3, 31)))
    @Test fun postpaidNextMonthFirstIsOverdue() = assertEquals(PaymentState.OVERDUE, state(post, ym(2026, 3), d(2026, 4, 1)))

    // ---- Month lengths, leap years, year transition ----
    @Test fun leapFebruaryEndsOnThe29th() {
        assertEquals(PaymentState.DUE, state(post, ym(2028, 2), d(2028, 2, 29)))
        assertEquals(PaymentState.OVERDUE, state(post, ym(2028, 2), d(2028, 3, 1)))
    }

    @Test fun nonLeapFebruaryEndsOnThe28th() {
        assertEquals(PaymentState.DUE, state(post, ym(2027, 2), d(2027, 2, 28)))
        assertEquals(PaymentState.OVERDUE, state(post, ym(2027, 2), d(2027, 3, 1)))
    }

    @Test fun thirtyDayMonthEndsOnThe30th() {
        assertEquals(PaymentState.DUE, state(post, ym(2026, 4), d(2026, 4, 30)))
        assertEquals(PaymentState.OVERDUE, state(post, ym(2026, 4), d(2026, 5, 1)))
    }

    @Test fun decemberPostpaidBecomesOverdueOnJanuaryFirst() {
        assertEquals(PaymentState.DUE, state(post, ym(2026, 12), d(2026, 12, 31)))
        assertEquals(PaymentState.OVERDUE, state(post, ym(2026, 12), d(2027, 1, 1)))
    }

    @Test fun januaryPrepaidOpensOnJanuaryFirst() {
        assertEquals(PaymentState.NOT_DUE, state(pre, ym(2027, 1), d(2026, 12, 31)))
        assertEquals(PaymentState.DUE, state(pre, ym(2027, 1), d(2027, 1, 1)))
    }

    // ---- Payment records ----
    @Test fun paidRecordWins() =
        assertEquals(PaymentState.PAID, state(pre, ym(2026, 3), d(2026, 3, 20), pay(10_000, PaymentStatus.PAID, 2026, 3)))

    @Test fun partialPaymentFollowsTheDate() {
        val partial = pay(4_000, PaymentStatus.DUE, 2026, 3)
        assertEquals(PaymentState.DUE, state(pre, ym(2026, 3), d(2026, 3, 3), partial))
        assertEquals(PaymentState.OVERDUE, state(pre, ym(2026, 3), d(2026, 3, 9), partial))
    }

    @Test fun amountCoveringTheFeeCountsAsPaid() =
        assertEquals(PaymentState.PAID, state(pre, ym(2026, 3), d(2026, 3, 9), pay(10_000, PaymentStatus.DUE, 2026, 3)))

    @Test fun storedOverdueIsIgnoredWhileStillInsideTheWindow() =
        assertEquals(PaymentState.DUE, state(pre, ym(2026, 3), d(2026, 3, 2), pay(0, PaymentStatus.OVERDUE, 2026, 3)))

    @Test fun storedPaidSurvivesALaterFeeIncrease() {
        val raised = student(type = pre, fee = 20_000)
        assertEquals(PaymentState.PAID, calc.state(raised, ym(2026, 3), d(2026, 5, 1), pay(10_000, PaymentStatus.PAID, 2026, 3)))
    }

    @Test fun zeroFeeIsNeverDue() =
        assertEquals(PaymentState.NOT_DUE, calc.state(student(fee = 0), ym(2026, 3), d(2026, 3, 3), null))

    @Test fun payingANewMonthDoesNotClearAnOlderUnpaidMonth() {
        assertEquals(PaymentState.OVERDUE, state(pre, ym(2026, 3), d(2026, 4, 10), null))
        assertEquals(PaymentState.PAID, state(pre, ym(2026, 4), d(2026, 4, 10), pay(10_000, PaymentStatus.PAID, 2026, 4)))
    }

    // ---- Students added during a month ----
    @Test fun prepaidStudentAddedLateGetsFiveDaysFromEnrolment() {
        assertEquals(DueWindow(d(2026, 3, 20), d(2026, 3, 24)), calc.dueWindow(pre, ym(2026, 3), d(2026, 3, 20)))
        assertEquals(PaymentState.DUE, state(pre, ym(2026, 3), d(2026, 3, 21), null, d(2026, 3, 20)))
        assertEquals(PaymentState.OVERDUE, state(pre, ym(2026, 3), d(2026, 3, 25), null, d(2026, 3, 20)))
    }

    @Test fun lateEnrolmentWindowIsCappedAtMonthEnd() =
        assertEquals(DueWindow(d(2026, 3, 29), d(2026, 3, 31)), calc.dueWindow(pre, ym(2026, 3), d(2026, 3, 29)))

    @Test fun earlyEnrolmentKeepsTheStandardWindow() =
        assertEquals(DueWindow(d(2026, 3, 1), d(2026, 3, 5)), calc.dueWindow(pre, ym(2026, 3), d(2026, 3, 3)))

    @Test fun enrolmentOnlyChangesTheEnrolmentMonth() =
        assertEquals(DueWindow(d(2026, 4, 1), d(2026, 4, 5)), calc.dueWindow(pre, ym(2026, 4), d(2026, 3, 20)))

    @Test fun postpaidStudentAddedInsideTheWindowIsDueImmediately() =
        assertEquals(PaymentState.DUE, state(post, ym(2026, 3), d(2026, 3, 28), null, d(2026, 3, 27)))

    @Test fun monthsBeforeEnrolmentDoNotApply() {
        val s = student()
        assertEquals(false, calc.appliesTo(s, ym(2026, 2), d(2026, 3, 20), hasPayment = false))
        assertEquals(true, calc.appliesTo(s, ym(2026, 3), d(2026, 3, 20), hasPayment = false))
        assertEquals(true, calc.appliesTo(s, ym(2026, 2), d(2026, 3, 20), hasPayment = true)) // history is kept
    }

    @Test fun inactiveStudentsOnlyShowWhenTheyHaveARecord() {
        val s = student(active = false)
        assertEquals(false, calc.appliesTo(s, ym(2026, 3), null, hasPayment = false))
        assertEquals(true, calc.appliesTo(s, ym(2026, 3), null, hasPayment = true))
    }

    // ---- Month rows, summary, arrears ----
    @Test fun rowsAreSortedAndSummarised() {
        val a = student("a", "Ali", fee = 10_000)
        val b = student("b", "Basel", fee = 20_000)
        val c = student("c", "Chris", fee = 5_000, type = post)
        val payments = listOf(pay(10_000, PaymentStatus.PAID, 2026, 3, "a"), pay(5_000, PaymentStatus.DUE, 2026, 3, "b"))
        val rows = calc.monthRows(listOf(c, b, a), payments, ym(2026, 3), d(2026, 3, 10)) { null }
        assertEquals(listOf("a", "b", "c"), rows.map { it.student.id })
        assertEquals(listOf(PaymentState.PAID, PaymentState.OVERDUE, PaymentState.NOT_DUE), rows.map { it.state })
        assertEquals(15_000L, rows[1].remainingMinor)
        assertEquals(MonthSummary(35_000, 15_000, 20_000, 1, 0, 1, 1), calc.summarize(rows))
    }

    @Test fun otherMonthsPaymentsAreNotUsed() {
        val rows = calc.monthRows(listOf(student()), listOf(pay(10_000, PaymentStatus.PAID, 2026, 2)), ym(2026, 3), d(2026, 3, 10)) { null }
        assertEquals(PaymentState.OVERDUE, rows.single().state)
    }

    @Test fun arrearsCountUnpaidOverdueMonthsBeforeTheViewedMonth() {
        val a = student("a", "Ali", fee = 10_000)
        val b = student("b", "Basel", fee = 20_000)
        val arrears = calc.arrears(listOf(a, b), listOf(pay(10_000, PaymentStatus.PAID, 2026, 1, "a")), ym(2026, 4), d(2026, 4, 10)) { d(2026, 1, 10) }
        // Ali: Jan paid, Feb + Mar overdue. Basel: Jan, Feb, Mar overdue.
        assertEquals(Arrears(students = 2, months = 5, totalMinor = 20_000 + 60_000), arrears)
    }

    @Test fun arrearsSubtractPartialPayments() {
        val a = student("a")
        val arrears = calc.arrears(listOf(a), listOf(pay(4_000, PaymentStatus.DUE, 2026, 2, "a")), ym(2026, 3), d(2026, 3, 10)) { d(2026, 2, 1) }
        assertEquals(Arrears(1, 1, 6_000), arrears)
    }

    @Test fun noArrearsWhenEverythingBeforeIsPaidOrStudentIsNew() {
        val a = student("a")
        assertEquals(Arrears(), calc.arrears(listOf(a), emptyList(), ym(2026, 3), d(2026, 3, 10)) { d(2026, 3, 1) })
    }
}
