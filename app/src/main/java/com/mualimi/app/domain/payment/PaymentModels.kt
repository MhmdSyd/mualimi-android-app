package com.mualimi.app.domain.payment

import com.mualimi.app.domain.model.Payment
import com.mualimi.app.domain.model.Student
import java.time.LocalDate
import java.time.YearMonth

/**
 * The status the teacher sees for one student in one subscription month.
 * Derived from the date, the payment type and the payment records; never stored (see [PaymentCalculator]).
 */
enum class PaymentState {
    /** تم الدفع */ PAID,
    /** مستحق الدفع */ DUE,
    /** متأخر */ OVERDUE,
    /** غير مستحق حالياً */ NOT_DUE,
}

/** Inclusive date range during which a month's payment is "due". */
data class DueWindow(val start: LocalDate, val end: LocalDate)

/** Payment methods. [key] is what gets stored in `Payment.method`; the UI maps keys to Arabic labels. */
enum class PaymentMethod(val key: String) {
    CASH("CASH"),
    BANK_TRANSFER("BANK_TRANSFER"),
    WALLET("WALLET"),
    OTHER("OTHER");

    companion object {
        fun fromKey(key: String?): PaymentMethod? = entries.firstOrNull { it.key == key }
    }
}

/** One student's payment situation for one subscription month. */
data class StudentMonthPayment(
    val student: Student,
    val yearMonth: YearMonth,
    /** The stored record for this student and month, if the teacher has recorded anything. */
    val payment: Payment?,
    val state: PaymentState,
    val expectedMinor: Long,
    val paidMinor: Long,
    val dueWindow: DueWindow,
) {
    val remainingMinor: Long get() = if (state == PaymentState.PAID) 0 else (expectedMinor - paidMinor).coerceAtLeast(0)
    val isPartiallyPaid: Boolean get() = state != PaymentState.PAID && paidMinor > 0
}

data class MonthSummary(
    val expectedMinor: Long = 0,
    val collectedMinor: Long = 0,
    val outstandingMinor: Long = 0,
    val paidCount: Int = 0,
    val dueCount: Int = 0,
    val overdueCount: Int = 0,
    val notDueCount: Int = 0,
)

data class MonthPaymentsOverview(
    val yearMonth: YearMonth,
    val today: LocalDate,
    val rows: List<StudentMonthPayment>,
    val summary: MonthSummary,
)

/** Unpaid, already-overdue months before the month being viewed (never silently cleared by a new month). */
data class Arrears(val students: Int = 0, val months: Int = 0, val totalMinor: Long = 0)

/** Overall status of one student: [nextDue] is the start of the first unsettled cycle's window (monthly), [lessonsRemaining] for lesson-based students. */
data class StudentStatus(
    val state: PaymentState,
    val nextDue: LocalDate?,
    val lessonsRemaining: Int?,
    /** Monthly: the cycle month a payment confirmed now would cover. */
    val month: java.time.YearMonth? = null,
)
