package com.mualimi.app.domain

import com.mualimi.app.domain.model.AnchorKind
import com.mualimi.app.domain.model.CalcMethod
import com.mualimi.app.domain.model.Payment
import com.mualimi.app.domain.model.PaymentStatus
import com.mualimi.app.domain.model.PaymentType
import com.mualimi.app.domain.model.Student
import com.mualimi.app.domain.payment.DueWindow
import com.mualimi.app.domain.payment.PaymentCalculator
import com.mualimi.app.domain.payment.PaymentState
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

private fun d(s: String) = LocalDate.parse(s)

private fun monthly(kind: AnchorKind, anchor: String, type: PaymentType) = Student(
    id = "s1", teacherId = "t1", name = "طالب", age = 12, monthlyFeeMinor = 50_000, paymentType = type,
    calcMethod = CalcMethod.MONTHLY, anchorKind = kind, anchorEpochDay = d(anchor).toEpochDay(),
)

private fun lessons(counter: Int, per: Int = 8, paid: Boolean = false) = Student(
    id = "s2", teacherId = "t1", name = "طالب", age = 12, monthlyFeeMinor = 60_000, paymentType = PaymentType.PREPAID,
    calcMethod = CalcMethod.LESSONS, lessonsPerCycle = per, lessonCounter = counter, cyclePaid = paid,
)

private fun paidFor(cycleStart: String) = d(cycleStart).let {
    Payment("p-$cycleStart", "s1", "t1", it.monthValue, it.year, 50_000, PaymentStatus.PAID, it.toEpochDay(), "cash", null)
}

class PaymentRulesV2Test {
    private val calc = PaymentCalculator()
    private fun status(s: Student, today: String, vararg p: Payment) = calc.overallStatus(s, p.toList(), d(today), null).state

    @Test fun advanceFromFirstLessonUsesTheFirstFiveDaysOfTheCycle() {
        val s = monthly(AnchorKind.FIRST_LESSON, "2026-12-03", PaymentType.PREPAID)
        assertEquals(PaymentState.NOT_DUE, status(s, "2026-12-02"))
        assertEquals(PaymentState.DUE, status(s, "2026-12-03"))
        assertEquals(PaymentState.DUE, status(s, "2026-12-07"))
        assertEquals(PaymentState.OVERDUE, status(s, "2026-12-08"))
        assertEquals(DueWindow(d("2026-12-03"), d("2026-12-07")), calc.dueWindow(s, YearMonth.of(2026, 12)))
    }

    @Test fun paidStaysPaidUntilTheNextWindowThenRepeatsMonthly() {
        val s = monthly(AnchorKind.FIRST_LESSON, "2026-12-03", PaymentType.PREPAID)
        val p = paidFor("2026-12-03")
        assertEquals(PaymentState.PAID, status(s, "2026-12-05", p))
        assertEquals(PaymentState.PAID, status(s, "2027-01-02", p))
        assertEquals(PaymentState.DUE, status(s, "2027-01-03", p))
        assertEquals(PaymentState.OVERDUE, status(s, "2027-01-08", p))
        assertEquals(d("2027-01-03"), calc.overallStatus(s, listOf(p), d("2026-12-20"), null).nextDue)
    }

    @Test fun postpaidUsesDay25UntilTheEndOfTheCycle() {
        val s = monthly(AnchorKind.FIRST_LESSON, "2026-12-01", PaymentType.POSTPAID)
        assertEquals(PaymentState.NOT_DUE, status(s, "2026-12-24"))
        assertEquals(PaymentState.DUE, status(s, "2026-12-25"))
        assertEquals(PaymentState.DUE, status(s, "2026-12-31"))
        assertEquals(PaymentState.OVERDUE, status(s, "2027-01-01"))
    }

    @Test fun lastPaymentAnchorStartsTheNextCycleLater() {
        val adv = monthly(AnchorKind.LAST_PAYMENT, "2026-11-03", PaymentType.PREPAID)
        assertEquals(PaymentState.PAID, status(adv, "2026-11-20"))
        assertEquals(PaymentState.DUE, status(adv, "2026-12-03"))
        assertEquals(PaymentState.OVERDUE, status(adv, "2026-12-08"))
        val post = monthly(AnchorKind.LAST_PAYMENT, "2026-11-28", PaymentType.POSTPAID)
        assertEquals(PaymentState.PAID, status(post, "2026-12-22"))
        assertEquals(PaymentState.DUE, status(post, "2026-12-23"))
        assertEquals(PaymentState.DUE, status(post, "2026-12-28"))
        assertEquals(PaymentState.OVERDUE, status(post, "2026-12-29"))
    }

    @Test fun monthEndAnchorsDoNotDrift() {
        val s = monthly(AnchorKind.FIRST_LESSON, "2027-01-31", PaymentType.PREPAID)
        assertEquals(d("2027-02-28"), calc.cycleStart(s, YearMonth.of(2027, 2)))
        assertEquals(d("2027-03-31"), calc.cycleStart(s, YearMonth.of(2027, 3)))
        assertEquals(null, calc.cycleStart(s, YearMonth.of(2026, 12)))
    }

    @Test fun anOverdueCycleStaysOverdueUntilPaid() {
        val s = monthly(AnchorKind.FIRST_LESSON, "2026-10-03", PaymentType.PREPAID)
        assertEquals(PaymentState.OVERDUE, status(s, "2026-12-20"))
        assertEquals(PaymentState.OVERDUE, status(s, "2026-12-20", paidFor("2026-10-03")))
        assertEquals(PaymentState.PAID, status(s, "2026-12-20", paidFor("2026-10-03"), paidFor("2026-11-03"), paidFor("2026-12-03")))
    }

    @Test fun studentsWithoutAnAnchorKeepTheCalendarMonthRules() {
        val s = Student("s1", "t1", "قديم", 12, monthlyFeeMinor = 50_000, paymentType = PaymentType.PREPAID)
        assertEquals(DueWindow(d("2026-03-01"), d("2026-03-05")), calc.dueWindow(s, YearMonth.of(2026, 3)))
        assertEquals(PaymentState.OVERDUE, calc.state(s, YearMonth.of(2026, 3), d("2026-03-06"), null))
    }

    @Test fun lessonsAreDueExactlyWhenTheCounterReachesTheAgreedNumber() {
        assertEquals(PaymentState.NOT_DUE, status(lessons(7), "2026-12-10"))
        assertEquals(PaymentState.DUE, status(lessons(8), "2026-12-10"))
        assertEquals(PaymentState.DUE, status(lessons(10), "2026-12-10"))
        assertEquals(PaymentState.DUE, status(lessons(12, per = 12), "2026-12-10"))
        assertEquals(PaymentState.PAID, status(lessons(3, paid = true), "2026-12-10"))
        assertEquals(5, calc.lessonsRemaining(lessons(3)))
        assertEquals(0, calc.lessonsRemaining(lessons(9)))
    }

    @Test fun lessonStudentsNeverProduceCalendarArrears() {
        val a = calc.arrears(listOf(lessons(9)), emptyList(), YearMonth.of(2027, 1), d("2026-12-10")) { d("2026-01-01") }
        assertEquals(0, a.months)
    }
}
