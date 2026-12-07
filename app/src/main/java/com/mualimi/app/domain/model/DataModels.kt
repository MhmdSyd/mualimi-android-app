package com.mualimi.app.domain.model

/*
 * Shared data contracts (see docs/DATABASE.md).
 * ids: UUID strings. Money: Long minor units (piasters). Dates: epoch day (LocalDate.toEpochDay()).
 * Times: minutes after local midnight. Timestamps: epoch milliseconds.
 */

/** مقدم / مؤخر */
enum class PaymentType { PREPAID, POSTPAID }

/** طريقة الحساب: شهري / عدد حصص */
enum class CalcMethod { MONTHLY, LESSONS }

/** Where a monthly student's cycles start from: the last payment date or the first lesson date. NONE = calendar months (older data). */
enum class AnchorKind { NONE, LAST_PAYMENT, FIRST_LESSON }

enum class LectureStatus { SCHEDULED, CANCELLED }

enum class PaymentStatus { PAID, DUE, OVERDUE, PENDING }

data class Student(
    val id: String,
    val teacherId: String,
    val name: String,
    val age: Int,
    val phone: String? = null,
    val parentName: String? = null,
    val parentPhone: String? = null,
    val monthlyFeeMinor: Long,
    val paymentType: PaymentType,
    val notes: String? = null,
    val active: Boolean = true,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val qualification: String = "",
    val address: String = "",
    val calcMethod: CalcMethod = CalcMethod.MONTHLY,
    val anchorKind: AnchorKind = AnchorKind.NONE,
    /** Monthly: epoch day of the last payment / first lesson. */
    val anchorEpochDay: Long? = null,
    /** Lessons: lessons per payment cycle (default 8). */
    val lessonsPerCycle: Int = 8,
    /** Lessons: completed, non-cancelled lessons not yet paid for. Negative = lessons paid in advance. */
    val lessonCounter: Int = 0,
    /** Lessons: a payment was confirmed and the counter has not reached the target since. */
    val cyclePaid: Boolean = false,
)

/** At most one record per student per month. [month] is 1..12. */
data class Payment(
    val id: String,
    val studentId: String,
    val teacherId: String,
    val month: Int,
    val year: Int,
    val amountMinor: Long,
    val status: PaymentStatus,
    val paidOnEpochDay: Long? = null,
    val method: String? = null,
    val notes: String? = null,
    /** Lessons payments: how many lessons this payment covered. */
    val lessonsPaid: Int? = null,
)

data class Lecture(
    val id: String,
    val teacherId: String,
    val title: String,
    val dateEpochDay: Long,
    val startMinute: Int,
    val durationMinutes: Int,
    val meetingLinkId: String? = null,
    val notes: String = "",
    val createdAt: Long = 0,
    /** Where the lesson takes place (طنبشا، أونلاين، ...). */
    val location: String = "",
    /** A cancelled lesson stays in the schedule (shown disabled) and is never counted. */
    val status: LectureStatus = LectureStatus.SCHEDULED,
    /** The lesson ended and was added to its lesson-based students' counters (set by the app, once). */
    val counted: Boolean = false,
) {
    val cancelled: Boolean get() = status == LectureStatus.CANCELLED
    val endMinute: Int get() = startMinute + durationMinutes
}

data class LectureWithStudents(val lecture: Lecture, val students: List<Student>)

data class BusySlot(
    val id: String,
    val teacherId: String,
    val title: String,
    val dateEpochDay: Long,
    val startMinute: Int,
    val durationMinutes: Int,
    val notes: String? = null,
)

data class MeetingLink(
    val id: String,
    val teacherId: String,
    val name: String,
    val url: String,
    val createdAt: Long = 0,
    val active: Boolean = true,
)

data class TeacherSettings(
    val teacherId: String,
    val lectureReminderMinutes: Int = 30,
    val paymentNotificationsEnabled: Boolean = true,
    val lectureNotificationsEnabled: Boolean = true,
    /** Free-form key/value preferences for later features. */
    val preferences: Map<String, String> = emptyMap(),
)
