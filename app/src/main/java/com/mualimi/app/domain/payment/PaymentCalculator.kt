package com.mualimi.app.domain.payment

import com.mualimi.app.domain.model.AnchorKind
import com.mualimi.app.domain.model.CalcMethod
import com.mualimi.app.domain.model.Payment
import com.mualimi.app.domain.model.PaymentStatus
import com.mualimi.app.domain.model.PaymentType
import com.mualimi.app.domain.model.Student
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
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
 *
 * Student-specific cycles (طريقة الحساب):
 *  - MONTHLY with an anchor date: cycles start at [firstCycleStart] and repeat monthly (always computed from the
 *    first start, so a 31st never drifts). A cycle is identified by the calendar month its start falls in.
 *    PREPAID: the first 5 days of the cycle; POSTPAID: day 25 of the cycle until its end.
 *    Anchor = last payment: the next cycle starts one month later (PREPAID) / the next day (POSTPAID).
 *    Anchor = first lesson: the first cycle starts on that date. Without an anchor, cycles are calendar months (older data).
 *  - LESSONS: not date based. DUE as soon as the lesson counter reaches the agreed number; PAID after a confirmed
 *    payment until then; otherwise NOT_DUE.
 */
class PaymentCalculator @Inject constructor() {

    // ---- student-specific cycles ------------------------------------------------------------------------------

    /** First cycle owed by an anchored monthly student, or null (calendar months / lesson based). */
    fun firstCycleStart(student: Student): LocalDate? {
        if (student.calcMethod != CalcMethod.MONTHLY) return null
        val anchor = student.anchorEpochDay?.let { LocalDate.ofEpochDay(it) } ?: return null
        return when (student.anchorKind) {
            AnchorKind.FIRST_LESSON -> anchor
            AnchorKind.LAST_PAYMENT ->
                if (student.paymentType == PaymentType.PREPAID) anchor.plusMonths(1) else anchor.plusDays(1)
            AnchorKind.NONE -> null
        }
    }

    /** Start date of the cycle that belongs to [month] (null when the student has no anchor or [month] is before it). */
    fun cycleStart(student: Student, month: YearMonth): LocalDate? {
        val first = firstCycleStart(student) ?: return null
        val k = ChronoUnit.MONTHS.between(YearMonth.from(first), month)
        return if (k < 0) null else first.plusMonths(k)
    }

    /** The first month a monthly student has a cycle in (anchor first, else enrolment month). */
    fun firstMonth(student: Student, enrolledOn: LocalDate?): YearMonth? =
        firstCycleStart(student)?.let { YearMonth.from(it) } ?: enrolledOn?.let { YearMonth.from(it) }

    fun dueWindow(student: Student, month: YearMonth, enrolledOn: LocalDate? = null): DueWindow {
        if (student.calcMethod == CalcMethod.LESSONS) return DueWindow(month.atDay(1), month.atEndOfMonth())
        val start = cycleStart(student, month) ?: return dueWindow(student.paymentType, month, enrolledOn)
        return when (student.paymentType) {
            PaymentType.PREPAID -> DueWindow(start, start.plusDays(PREPAID_LAST_DAY - 1L))
            PaymentType.POSTPAID -> DueWindow(start.plusDays(POSTPAID_FIRST_DAY - 1L), start.plusMonths(1).minusDays(1))
        }
    }

    fun lessonsState(student: Student): PaymentState = when {
        student.lessonCounter >= student.lessonsPerCycle -> PaymentState.DUE
        student.cyclePaid -> PaymentState.PAID
        else -> PaymentState.NOT_DUE
    }

    /** Lessons left before payment becomes due (0 when due). */
    fun lessonsRemaining(student: Student): Int = (student.lessonsPerCycle - student.lessonCounter).coerceAtLeast(0)

    /**
     * One overall status for a student (students list, home): the state of the first unsettled cycle. A student whose
     * previous cycle is settled and whose next window has not opened yet shows PAID.
     */
    fun overallStatus(student: Student, payments: List<Payment>, today: LocalDate, enrolledOn: LocalDate?): StudentStatus {
        if (student.calcMethod == CalcMethod.LESSONS) {
            return StudentStatus(lessonsState(student), null, lessonsRemaining(student))
        }
        val byMonth = payments.associateBy { YearMonth.of(it.year, it.month) }
        val first = firstMonth(student, enrolledOn) ?: byMonth.keys.minOrNull()
            ?: return StudentStatus(PaymentState.NOT_DUE, null, null)
        val limit = YearMonth.from(today).plusMonths(2)
        var month = first
        while (month.isBefore(limit) && isSettled(student, byMonth[month])) month = month.plusMonths(1)
        val window = dueWindow(student, month, enrolledOn)
        val raw = state(student, month, today, byMonth[month], enrolledOn)
        val previousSettled = month.isAfter(first) || student.anchorKind == AnchorKind.LAST_PAYMENT
        val state = if (raw == PaymentState.NOT_DUE && previousSettled && student.monthlyFeeMinor > 0) PaymentState.PAID else raw
        return StudentStatus(state, window.start, null, month)
    }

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
        if (student.calcMethod == CalcMethod.LESSONS) return lessonsState(student)
        if (isSettled(student, payment)) return PaymentState.PAID
        if (student.monthlyFeeMinor <= 0) return PaymentState.NOT_DUE // nothing to collect
        val window = dueWindow(student, month, enrolledOn)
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
        if (student.calcMethod == CalcMethod.LESSONS) return true
        val first = firstMonth(student, enrolledOn) ?: return true
        return !month.isBefore(first)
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
                dueWindow = dueWindow(student, month, enrolled),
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
            if (!student.active || student.calcMethod == CalcMethod.LESSONS) continue // lessons: no calendar arrears
            val own = paymentsByStudent[student.id].orEmpty()
            val enrolled = enrolledOn(student)
            val first = firstMonth(student, enrolled)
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
