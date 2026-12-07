package com.mualimi.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "teachers")
data class TeacherEntity(
    @PrimaryKey val id: String,
    val googleAccountId: String?,
    val name: String,
    val email: String,
    val photoUrl: String?,
    val subject: String,
    val phone: String,
    val defaultMeetingLink: String,
    val createdAt: Long,
)

@Entity(
    tableName = "students",
    foreignKeys = [ForeignKey(entity = TeacherEntity::class, parentColumns = ["id"], childColumns = ["teacherId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("teacherId"), Index(value = ["id", "teacherId"], unique = true)],
)
data class StudentEntity(
    @PrimaryKey val id: String,
    val teacherId: String,
    val name: String,
    val age: Int,
    val phone: String?,
    val parentName: String?,
    val parentPhone: String?,
    val monthlyFeeMinor: Long,
    val paymentType: String,
    val notes: String?,
    val active: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "''") val qualification: String,
    @ColumnInfo(defaultValue = "''") val address: String,
    @ColumnInfo(defaultValue = "'MONTHLY'") val calcMethod: String,
    @ColumnInfo(defaultValue = "'NONE'") val anchorKind: String,
    val anchorEpochDay: Long?,
    @ColumnInfo(defaultValue = "8") val lessonsPerCycle: Int,
    @ColumnInfo(defaultValue = "0") val lessonCounter: Int,
    @ColumnInfo(defaultValue = "0") val cyclePaid: Boolean,
)

/** Composite key to students guarantees a payment and its student share one teacher. */
@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = StudentEntity::class,
            parentColumns = ["id", "teacherId"],
            childColumns = ["studentId", "teacherId"],
            onDelete = ForeignKey.NO_ACTION,
            deferred = true,
        ),
    ],
    indices = [
        Index(value = ["studentId", "teacherId"]),
        Index(value = ["studentId", "year", "month"]), // not unique: lesson-based students can pay twice in a month
        Index(value = ["teacherId", "year", "month"]),
    ],
)
data class PaymentEntity(
    @PrimaryKey val id: String,
    val studentId: String,
    val teacherId: String,
    val month: Int,
    val year: Int,
    val amountMinor: Long,
    val status: String,
    val paidOnEpochDay: Long?,
    val method: String?,
    val notes: String?,
    val lessonsPaid: Int?,
)

@Entity(
    tableName = "meeting_links",
    foreignKeys = [ForeignKey(entity = TeacherEntity::class, parentColumns = ["id"], childColumns = ["teacherId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("teacherId")],
)
data class MeetingLinkEntity(
    @PrimaryKey val id: String,
    val teacherId: String,
    val name: String,
    val url: String,
    val createdAt: Long,
    val active: Boolean,
)

@Entity(
    tableName = "lectures",
    foreignKeys = [
        ForeignKey(entity = TeacherEntity::class, parentColumns = ["id"], childColumns = ["teacherId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = MeetingLinkEntity::class, parentColumns = ["id"], childColumns = ["meetingLinkId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index(value = ["teacherId", "dateEpochDay"]), Index("meetingLinkId")],
)
data class LectureEntity(
    @PrimaryKey val id: String,
    val teacherId: String,
    val title: String,
    val dateEpochDay: Long,
    val startMinute: Int,
    val durationMinutes: Int,
    val meetingLinkId: String?,
    val notes: String,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "''") val location: String,
    @ColumnInfo(defaultValue = "'SCHEDULED'") val status: String,
    @ColumnInfo(defaultValue = "0") val counted: Boolean,
)

@Entity(
    tableName = "lecture_students",
    primaryKeys = ["lectureId", "studentId"],
    foreignKeys = [
        ForeignKey(entity = LectureEntity::class, parentColumns = ["id"], childColumns = ["lectureId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = StudentEntity::class, parentColumns = ["id"], childColumns = ["studentId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("studentId")],
)
data class LectureStudentEntity(val lectureId: String, val studentId: String)

@Entity(
    tableName = "busy_slots",
    foreignKeys = [ForeignKey(entity = TeacherEntity::class, parentColumns = ["id"], childColumns = ["teacherId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["teacherId", "dateEpochDay"])],
)
data class BusySlotEntity(
    @PrimaryKey val id: String,
    val teacherId: String,
    val title: String,
    val dateEpochDay: Long,
    val startMinute: Int,
    val durationMinutes: Int,
    val notes: String?,
)

@Entity(
    tableName = "teacher_settings",
    foreignKeys = [ForeignKey(entity = TeacherEntity::class, parentColumns = ["id"], childColumns = ["teacherId"], onDelete = ForeignKey.CASCADE)],
)
data class SettingsEntity(
    @PrimaryKey val teacherId: String,
    val lectureReminderMinutes: Int,
    val paymentNotificationsEnabled: Boolean,
    val lectureNotificationsEnabled: Boolean,
    @ColumnInfo(defaultValue = "{}") val preferencesJson: String,
)
