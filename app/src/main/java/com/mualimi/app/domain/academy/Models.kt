package com.mualimi.app.domain.academy

import java.time.LocalDate
import java.time.LocalDateTime

enum class CalcMethod { Monthly, Lessons }          // شهري / عدد حصص
enum class PaymentType { Advance, Deferred }        // مقدم / مؤخر
enum class AnchorKind { LastPayment, FirstLesson }  // تاريخ آخر دفعة / تاريخ أول حصة
enum class PaymentStatus { Paid, Due, Late, NotDue } // تم الدفع / مستحق الدفع / متأخر / غير مستحق الدفع

data class Student(
    val id: String,
    val name: String,
    val age: Int?,
    val qualification: String,
    val address: String,
    val phone: String,
    val amount: Double,
    val calcMethod: CalcMethod,
    val paymentType: PaymentType,
    /** Monthly: the date the monthly cycle is computed from. */
    val anchorKind: AnchorKind,
    val anchorDate: LocalDate,
    /** Lessons: lessons per payment cycle (default 8). */
    val lessonsPerCycle: Int = DEFAULT_LESSONS_PER_CYCLE,
    /** Lessons: completed lessons not yet paid for. May be negative = lessons paid in advance. */
    val lessonCounter: Int = 0,
    /** Lessons: a payment was confirmed and the counter has not reached the target since. */
    val cyclePaid: Boolean = false,
) {
    companion object { const val DEFAULT_LESSONS_PER_CYCLE = 8 }
}

/** حصة (or a busy slot when [isBusy], then [title] is the reason and [studentIds] is empty). */
data class Lesson(
    val id: String,
    val title: String,
    val studentIds: List<String>,
    val startAt: LocalDateTime,
    val durationMin: Int,
    val location: String,
    val meetLink: String?,
    val isBusy: Boolean = false,
    /** Set once the lesson has ended and was counted toward lesson-based payments. */
    val completed: Boolean = false,
) {
    val endAt: LocalDateTime get() = startAt.plusMinutes(durationMin.toLong())
}

data class Payment(
    val id: String,
    val studentId: String,
    val date: LocalDate,
    val amount: Double,
    /** Monthly: start date of the cycle this payment covers. */
    val coversCycle: LocalDate?,
    /** Lessons: number of lessons paid for. */
    val lessonsPaid: Int?,
)

val DEFAULT_LOCATIONS = listOf("طنبشا", "أونلاين", "بركة السبع")

/** Everything stored for one teacher (also the unit that is backed up / restored). */
data class AcademyData(
    val students: List<Student> = emptyList(),
    val lessons: List<Lesson> = emptyList(),
    val payments: List<Payment> = emptyList(),
    val locations: List<String> = DEFAULT_LOCATIONS,
    val meetLinks: List<String> = emptyList(),
)
