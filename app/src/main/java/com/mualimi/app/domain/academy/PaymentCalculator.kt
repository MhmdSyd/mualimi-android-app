package com.mualimi.app.domain.academy

import java.time.LocalDate

data class PaymentInfo(
    val status: PaymentStatus,
    /** Monthly: payment window of the first unpaid cycle (inclusive). */
    val dueFrom: LocalDate? = null,
    val dueUntil: LocalDate? = null,
    val cycleStart: LocalDate? = null,
    /** Lessons: lessons left before payment becomes due. */
    val lessonsRemaining: Int? = null,
)

/**
 * Pure payment rules.
 *
 * Monthly: cycles start at [firstCycleStart] and repeat every month (always computed from the first
 * start, so month lengths never cause drift). Payment window of a cycle:
 *  - مقدم (Advance):  days 1–5 of the cycle.
 *  - مؤخر (Deferred): day 25 until the end of the cycle.
 * Before the window → Paid (if the previous cycle is settled) or NotDue; inside → Due; after → Late.
 *
 * Lessons: Due when the completed-lesson counter reaches the agreed number.
 */
object PaymentCalculator {
    const val ADVANCE_WINDOW_DAYS = 5
    const val DEFERRED_START_DAY = 25

    fun info(student: Student, payments: List<Payment>, today: LocalDate): PaymentInfo =
        when (student.calcMethod) {
            CalcMethod.Monthly -> monthly(student, payments, today)
            CalcMethod.Lessons -> lessons(student)
        }

    /** First cycle owed. A recorded last payment already covers the period before it. */
    fun firstCycleStart(s: Student): LocalDate = when (s.anchorKind) {
        AnchorKind.FirstLesson -> s.anchorDate
        AnchorKind.LastPayment ->
            if (s.paymentType == PaymentType.Advance) s.anchorDate.plusMonths(1) else s.anchorDate.plusDays(1)
    }

    fun window(type: PaymentType, cycleStart: LocalDate): Pair<LocalDate, LocalDate> = when (type) {
        PaymentType.Advance -> cycleStart to cycleStart.plusDays((ADVANCE_WINDOW_DAYS - 1).toLong())
        PaymentType.Deferred ->
            cycleStart.plusDays((DEFERRED_START_DAY - 1).toLong()) to cycleStart.plusMonths(1).minusDays(1)
    }

    private fun monthly(s: Student, payments: List<Payment>, today: LocalDate): PaymentInfo {
        val first = firstCycleStart(s)
        val covered = payments.filter { it.studentId == s.id }.mapNotNull { it.coversCycle }.toSet()
        var k = 0L
        while (first.plusMonths(k) in covered) k++
        val cycle = first.plusMonths(k)
        val (from, to) = window(s.paymentType, cycle)
        val previousSettled = k > 0 || s.anchorKind == AnchorKind.LastPayment
        val status = when {
            today.isAfter(to) -> PaymentStatus.Late
            !today.isBefore(from) -> PaymentStatus.Due
            previousSettled -> PaymentStatus.Paid
            else -> PaymentStatus.NotDue
        }
        return PaymentInfo(status, from, to, cycle)
    }

    private fun lessons(s: Student): PaymentInfo {
        val remaining = (s.lessonsPerCycle - s.lessonCounter).coerceAtLeast(0)
        val status = when {
            s.lessonCounter >= s.lessonsPerCycle -> PaymentStatus.Due
            s.cyclePaid -> PaymentStatus.Paid
            else -> PaymentStatus.NotDue
        }
        return PaymentInfo(status, lessonsRemaining = remaining)
    }
}
