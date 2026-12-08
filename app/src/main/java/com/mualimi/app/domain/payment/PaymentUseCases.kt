package com.mualimi.app.domain.payment

import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.model.CalcMethod
import com.mualimi.app.domain.model.Payment
import com.mualimi.app.domain.model.PaymentStatus
import com.mualimi.app.domain.model.Student
import com.mualimi.app.domain.repository.PaymentRepository
import com.mualimi.app.domain.repository.StudentRepository
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * Every student with a subscription in [month], each with the status for that month.
 * Re-emits when students or payments change and when the local date changes.
 */
class ObserveMonthPaymentsUseCase @Inject constructor(
    private val students: StudentRepository,
    private val payments: PaymentRepository,
    private val dates: DateProvider,
    private val calculator: PaymentCalculator,
) {
    operator fun invoke(teacherId: String, month: YearMonth): Flow<MonthPaymentsOverview> = combine(
        students.observeAll(teacherId),
        payments.observeForMonth(teacherId, month.year, month.monthValue),
        dates.observeToday(),
    ) { studentList, paymentList, today ->
        val rows = calculator.monthRows(studentList, paymentList, month, today, dates::enrolledOn)
        MonthPaymentsOverview(month, today, rows, calculator.summarize(rows))
    }
}

/** Unpaid overdue months before [month]; a new month never clears them. */
class ObserveArrearsUseCase @Inject constructor(
    private val students: StudentRepository,
    private val payments: PaymentRepository,
    private val dates: DateProvider,
    private val calculator: PaymentCalculator,
) {
    operator fun invoke(teacherId: String, month: YearMonth): Flow<Arrears> = combine(
        students.observeAll(teacherId),
        payments.observeAll(teacherId),
        dates.observeToday(),
    ) { studentList, paymentList, today ->
        calculator.arrears(studentList, paymentList, month, today, dates::enrolledOn)
    }
}

/**
 * Records money received from a student for one subscription month. The amount is **added** to what was already
 * recorded for that month (one record per student and month). The record becomes PAID once the fee is covered;
 * otherwise its status keeps following the date (due → overdue) automatically.
 */
class RecordPaymentUseCase @Inject constructor(
    private val students: StudentRepository,
    private val payments: PaymentRepository,
    private val dates: DateProvider,
    private val calculator: PaymentCalculator,
) {
    suspend operator fun invoke(
        teacherId: String,
        studentId: String,
        month: YearMonth,
        amountMinor: Long,
        method: PaymentMethod,
        notes: String? = null,
    ): AppResult<Unit> {
        if (amountMinor <= 0) return AppResult.Failure(AppError.InvalidAmount)
        val student = students.observeAll(teacherId).first().firstOrNull { it.id == studentId }
            ?: return AppResult.Failure(AppError.NotFound)
        if (student.calcMethod == CalcMethod.LESSONS) {
            return settleLessonsCycle(payments, dates, student, amountMinor, method, notes)
        }
        val existing = existingPayment(payments, teacherId, studentId, month)
        val today = dates.today()
        val candidate = Payment(
            id = existing?.id ?: UUID.randomUUID().toString(),
            studentId = studentId,
            teacherId = teacherId,
            month = month.monthValue,
            year = month.year,
            amountMinor = (existing?.amountMinor ?: 0) + amountMinor,
            status = existing?.status ?: PaymentStatus.PENDING,
            paidOnEpochDay = today.toEpochDay(),
            method = method.key,
            notes = notes?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.notes,
        )
        val state = calculator.state(student, month, today, candidate, dates.enrolledOn(student))
        return payments.save(candidate.copy(status = state.toStoredStatus()))
    }
}

/** One-tap "تم الدفع": settles the month in full. Keeps any amount already recorded and tops it up to the fee. */
class MarkPaymentPaidUseCase @Inject constructor(
    private val students: StudentRepository,
    private val payments: PaymentRepository,
    private val dates: DateProvider,
) {
    suspend operator fun invoke(
        teacherId: String,
        studentId: String,
        month: YearMonth,
        method: PaymentMethod = PaymentMethod.CASH,
    ): AppResult<Unit> {
        val student = students.observeAll(teacherId).first().firstOrNull { it.id == studentId }
            ?: return AppResult.Failure(AppError.NotFound)
        if (student.calcMethod == CalcMethod.LESSONS) {
            return settleLessonsCycle(payments, dates, student, student.monthlyFeeMinor, method, null)
        }
        val existing = existingPayment(payments, teacherId, studentId, month)
        return payments.save(
            Payment(
                id = existing?.id ?: UUID.randomUUID().toString(),
                studentId = studentId,
                teacherId = teacherId,
                month = month.monthValue,
                year = month.year,
                amountMinor = maxOf(existing?.amountMinor ?: 0, student.monthlyFeeMinor),
                status = PaymentStatus.PAID,
                paidOnEpochDay = dates.today().toEpochDay(),
                method = existing?.method ?: method.key,
                notes = existing?.notes,
            ),
        )
    }
}

/** Removes a month's payment record (mistake correction). The month's status then follows the date again. */
class ClearPaymentUseCase @Inject constructor(private val payments: PaymentRepository) {
    suspend operator fun invoke(teacherId: String, paymentId: String): AppResult<Unit> =
        payments.delete(teacherId, paymentId)
}

/**
 * Lesson-based payment: records the payment and subtracts the paid lessons from the counter in one step, so lessons
 * beyond the cycle carry forward (10 → 2) and an early payment leaves a prepaid balance (5 → -3). The next cycle starts.
 */
private suspend fun settleLessonsCycle(
    payments: PaymentRepository,
    dates: DateProvider,
    student: Student,
    amountMinor: Long,
    method: PaymentMethod,
    notes: String?,
): AppResult<Unit> {
    val today = dates.today()
    val payment = Payment(
        id = UUID.randomUUID().toString(),
        studentId = student.id,
        teacherId = student.teacherId,
        month = today.monthValue,
        year = today.year,
        amountMinor = amountMinor,
        status = PaymentStatus.PAID,
        paidOnEpochDay = today.toEpochDay(),
        method = method.key,
        notes = notes?.trim()?.takeIf { it.isNotEmpty() },
        lessonsPaid = student.lessonsPerCycle,
    )
    return payments.recordLessonsCycle(payment, student.lessonCounter - student.lessonsPerCycle)
}

private suspend fun existingPayment(
    payments: PaymentRepository,
    teacherId: String,
    studentId: String,
    month: YearMonth,
): Payment? = payments.observeForMonth(teacherId, month.year, month.monthValue).first().firstOrNull { it.studentId == studentId }

/** What gets written to `Payment.status`. Only PAID is authoritative later; the rest is a snapshot for other readers. */
internal fun PaymentState.toStoredStatus(): PaymentStatus = when (this) {
    PaymentState.PAID -> PaymentStatus.PAID
    PaymentState.DUE -> PaymentStatus.DUE
    PaymentState.OVERDUE -> PaymentStatus.OVERDUE
    PaymentState.NOT_DUE -> PaymentStatus.PENDING
}
