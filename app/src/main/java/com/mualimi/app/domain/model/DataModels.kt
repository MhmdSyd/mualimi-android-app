package com.mualimi.app.domain.model

/*
 * Shared data contracts (see docs/DATABASE.md).
 * ids: UUID strings. Money: Long minor units (piasters). Dates: epoch day (LocalDate.toEpochDay()).
 * Times: minutes after local midnight. Timestamps: epoch milliseconds.
 */

enum class PaymentType { PREPAID, POSTPAID }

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
)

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
