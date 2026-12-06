package com.mualimi.app.domain.payment

import com.mualimi.app.domain.model.Payment
import com.mualimi.app.domain.model.PaymentStatus
import com.mualimi.app.domain.model.PaymentType
import com.mualimi.app.domain.model.Student
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/**
 * Pure payment rules; no I/O, no clock. Status is **derived** on every call from
 * (payment type, subscription month, today, payment record), so it updates by itself when the date changes
 * and nothing about an old month is ever overwritten by a new one.
 *
 * Due windows (java.time handles 28/29/30/31-day months, leap years and the December → January transition):
 *  - PREPAID : due 1st..5th of the month, overdue from the 6th.
 *  - POSTPAID: due 25th..last day of the month, overdue from the 1st of the next month.
 * Before the window opens the month is [PaymentState.NOT_DUE]. A month that is settled is always [PaymentState.PAID].
 *
 * Settled means: the stored status is PAID (the teacher's explicit "paid", which also keeps history stable if the
 * fee changes later) or the recorded amount covers the fee. Stored DUE/OVERDUE/PENDING values are ignored.
 *
 * Students added mid-month: months before the enrolment month do not exist for the student. For a PREPAID student
 * enrolled after day 5, the first month's window is the 5 days starting on the enrolment date (capped at month end)
 * instead of an immediate "overdue".
 */
class PaymentCalculator @Inject constructor() {

    fun dueWindow(type: PaymentType, month: YearMonth, enrolledOn: LocalDate? = null): DueWindow = when (type) {
        PaymentType.PREPAID -> {
            val standardEnd = month.atDay(PREPAID_LAST_DAY)
            if (enrolledOn != null && YearMonth.from(enrolledOn) == month && enrolledOn.isAfter(standardEnd)) {
                DueWindow(enrolledOn, minOf(enrolledOn.plusDays(PREPAID_GRACE_DAYS - 1), month.atEndOfMonth()))
            } else {
                DueWindow(month.atDay(1), standardEnd)
            }
        }
        PaymentType.POSTPAID -> DueWindow(month.atDay(POSTPAID_FIRST_DAY), month.atEndOfMonth())
    }

    fun isSettled(student: Student, payment: Payment?): Boolean {
        if (payment == null) return false
        if (payment.status == PaymentStatus.PAID) return true
        return student.monthlyFeeMinor > 0 && payment.amountMinor >= student.monthlyFeeMinor
    }

    fun state(
        student: Student,
        month: YearMonth,
        today: LocalDate,
        payment: Payment?,
        enrolledOn: LocalDate? = null,
    ): PaymentState {
        if (isSettled(student, payment)) return PaymentState.PAID
        if (student.monthlyFeeMinor <= 0) return PaymentState.NOT_DUE // nothing to collect
        val window = dueWindow(student.paymentType, month, enrolledOn)
        return when {
            today.isBefore(window.start) -> PaymentState.NOT_DUE
            today.isAfter(window.end) -> PaymentState.OVERDUE
            else -> PaymentState.DUE
        }
    }

    /**
     * Whether [student] has a subscription in [month]: from the enrolment month on, and only while active.
     * A month that already has a payment record always counts, so history is never hidden.
     */
    fun appliesTo(student: Student, month: YearMonth, enrolledOn: LocalDate?, hasPayment: Boolean): Boolean {
        if (hasPayment) return true
        if (!student.active) return false
        return enrolledOn == null || !month.isBefore(YearMonth.from(enrolledOn))
    }

    /** All students that have a subscription in [month], with their derived status. Sorted by name. */
    fun monthRows(
        students: List<Student>,
        payments: List<Payment>,
        month: YearMonth,
        today: LocalDate,
        enrolledOn: (Student) -> LocalDate?,
    ): List<StudentMonthPayment> {
        val byStudent = payments.filter { it.year == month.year && it.month == month.monthValue }.associateBy { it.studentId }
        return students.mapNotNull { student ->
            val payment = byStudent[student.id]
            val enrolled = enrolledOn(student)
            if (!appliesTo(student, month, enrolled, payment != null)) return@mapNotNull null
            StudentMonthPayment(
                student = student,
                yearMonth = month,
                payment = payment,
                state = state(student, month, today, payment, enrolled),
                expectedMinor = student.monthlyFeeMinor,
                paidMinor = payment?.amountMinor ?: 0,
                dueWindow = dueWindow(student.paymentType, month, enrolled),
            )
        }.sortedBy { it.student.name }
    }

    fun summarize(rows: List<StudentMonthPayment>): MonthSummary = MonthSummary(
        expectedMinor = rows.sumOf { it.expectedMinor },
        collectedMinor = rows.sumOf { if (it.state == PaymentState.PAID) maxOf(it.paidMinor, it.expectedMinor) else it.paidMinor },
        outstandingMinor = rows.sumOf { it.remainingMinor },
        paidCount = rows.count { it.state == PaymentState.PAID },
        dueCount = rows.count { it.state == PaymentState.DUE },
        overdueCount = rows.count { it.state == PaymentState.OVERDUE },
        notDueCount = rows.count { it.state == PaymentState.NOT_DUE },
    )

    /**
     * Unpaid overdue months strictly before [before], for active students. Walks month by month from each student's
     * enrolment month (or earliest payment record when the enrolment date is unknown).
     */
    fun arrears(
        students: List<Student>,
        payments: List<Payment>,
        before: YearMonth,
        today: LocalDate,
        enrolledOn: (Student) -> LocalDate?,
    ): Arrears {
        val paymentsByStudent = payments.groupBy { it.studentId }
        var studentCount = 0
        var monthCount = 0
        var total = 0L
        for (student in students) {
            if (!student.active) continue
            val own = paymentsByStudent[student.id].orEmpty()
            val enrolled = enrolledOn(student)
            val first = enrolled?.let { YearMonth.from(it) }
                ?: own.minOfOrNull { YearMonth.of(it.year, it.month) }
                ?: continue
            val byMonth = own.associateBy { YearMonth.of(it.year, it.month) }
            var studentMonths = 0
            var month = first
            while (month.isBefore(before)) {
                val payment = byMonth[month]
                if (state(student, month, today, payment, enrolled) == PaymentState.OVERDUE) {
                    studentMonths++
                    total += (student.monthlyFeeMinor - (payment?.amountMinor ?: 0)).coerceAtLeast(0)
                }
                month = month.plusMonths(1)
            }
            if (studentMonths > 0) {
                studentCount++
                monthCount += studentMonths
            }
        }
        return Arrears(studentCount, monthCount, total)
    }

    private companion object {
        const val PREPAID_LAST_DAY = 5
        const val PREPAID_GRACE_DAYS = 5L
        const val POSTPAID_FIRST_DAY = 25
    }
}
