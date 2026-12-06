package com.mualimi.app.data.repository

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.data.local.AppDatabase
import com.mualimi.app.data.local.BusySlotEntity
import com.mualimi.app.data.local.LectureEntity
import com.mualimi.app.data.local.LectureRow
import com.mualimi.app.data.local.LectureStudentEntity
import com.mualimi.app.data.local.MeetingLinkEntity
import com.mualimi.app.data.local.PaymentEntity
import com.mualimi.app.data.local.SettingsEntity
import com.mualimi.app.data.local.StudentEntity
import com.mualimi.app.data.local.TeacherDatabases
import com.mualimi.app.domain.model.BusySlot
import com.mualimi.app.domain.model.Lecture
import com.mualimi.app.domain.model.LectureWithStudents
import com.mualimi.app.domain.model.MeetingLink
import com.mualimi.app.domain.model.Payment
import com.mualimi.app.domain.model.PaymentStatus
import com.mualimi.app.domain.model.PaymentType
import com.mualimi.app.domain.model.Student
import com.mualimi.app.domain.model.TeacherSettings
import com.mualimi.app.domain.repository.BusySlotRepository
import com.mualimi.app.domain.repository.LectureRepository
import com.mualimi.app.domain.repository.MeetingLinkRepository
import com.mualimi.app.domain.repository.PaymentRepository
import com.mualimi.app.domain.repository.SettingsRepository
import com.mualimi.app.domain.repository.StudentRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.map

/** Records that data changed so that it gets backed up. */
interface ChangeTracker {
    fun onDataChanged(teacherId: String)
}

/** Single write path: one transaction, change tracking, errors as AppResult. */
@Singleton
class DataWriter @Inject constructor(
    private val databases: TeacherDatabases,
    private val tracker: ChangeTracker,
) {
    suspend fun write(teacherId: String, block: suspend (AppDatabase) -> Unit): AppResult<Unit> = try {
        databases.write(teacherId, block)
        tracker.onDataChanged(teacherId)
        AppResult.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppResult.Failure(AppError.Unknown(e))
    }
}

/** An existing row with this id must already belong to the caller. */
private fun requireOwner(existingOwner: String?, teacherId: String) {
    require(existingOwner == null || existingOwner == teacherId) { "Record belongs to another teacher" }
}

private fun StudentEntity.toModel() = Student(
    id, teacherId, name, age, phone, parentName, parentPhone, monthlyFeeMinor,
    PaymentType.valueOf(paymentType), notes, active, createdAt, updatedAt,
)

private fun PaymentEntity.toModel() = Payment(
    id, studentId, teacherId, month, year, amountMinor, PaymentStatus.valueOf(status), paidOnEpochDay, method, notes,
)

private fun LectureRow.toModel() = LectureWithStudents(
    with(lecture) {
        Lecture(id, teacherId, title, dateEpochDay, startMinute, durationMinutes, meetingLinkId, notes, createdAt)
    },
    students.map { it.toModel() }.sortedBy { it.name },
)

private fun BusySlotEntity.toModel() = BusySlot(id, teacherId, title, dateEpochDay, startMinute, durationMinutes, notes)

private fun MeetingLinkEntity.toModel() = MeetingLink(id, teacherId, name, url, createdAt, active)

private fun requireTime(startMinute: Int, durationMinutes: Int) {
    require(startMinute in 0 until 24 * 60) { "Invalid start time" }
    require(durationMinutes > 0) { "Invalid duration" }
}

@Singleton
class RoomStudentRepository @Inject constructor(
    private val databases: TeacherDatabases,
    private val writer: DataWriter,
) : StudentRepository {
    override fun observeAll(teacherId: String) =
        databases.observe(teacherId) { it.students().observeAll(teacherId) }.map { list -> list.map { it.toModel() } }

    override fun observe(teacherId: String, id: String) =
        databases.observe(teacherId) { it.students().observe(teacherId, id) }.map { it?.toModel() }

    override suspend fun save(student: Student) = writer.write(student.teacherId) { db ->
        require(student.name.isNotBlank() && student.age >= 0 && student.monthlyFeeMinor >= 0)
        val existing = db.students().find(student.id)
        requireOwner(existing?.teacherId, student.teacherId)
        val now = System.currentTimeMillis()
        with(student) {
            db.students().upsert(
                StudentEntity(
                    id, teacherId, name.trim(), age, phone, parentName, parentPhone, monthlyFeeMinor,
                    paymentType.name, notes, active, existing?.createdAt ?: now, now,
                ),
            )
        }
    }

    override suspend fun setActive(teacherId: String, id: String, active: Boolean) = writer.write(teacherId) {
        require(it.students().setActive(teacherId, id, active, System.currentTimeMillis()) == 1) { "Unknown student" }
    }

    override suspend fun delete(teacherId: String, id: String) = writer.write(teacherId) {
        require(it.payments().countForStudent(id) == 0) { "Student has payment records" }
        require(it.students().delete(teacherId, id) == 1) { "Unknown student" }
    }
}

@Singleton
class RoomPaymentRepository @Inject constructor(
    private val databases: TeacherDatabases,
    private val writer: DataWriter,
) : PaymentRepository {
    override fun observeAll(teacherId: String) =
        databases.observe(teacherId) { it.payments().observeAll(teacherId) }.map { list -> list.map { it.toModel() } }

    override fun observeForMonth(teacherId: String, year: Int, month: Int) =
        databases.observe(teacherId) { it.payments().observeForMonth(teacherId, year, month) }
            .map { list -> list.map { it.toModel() } }

    override fun observeForStudent(teacherId: String, studentId: String) =
        databases.observe(teacherId) { it.payments().observeForStudent(teacherId, studentId) }
            .map { list -> list.map { it.toModel() } }

    override suspend fun save(payment: Payment) = writer.write(payment.teacherId) { db ->
        require(payment.month in 1..12 && payment.amountMinor >= 0)
        requireOwner(db.payments().find(payment.id)?.teacherId, payment.teacherId)
        require(db.students().find(payment.studentId)?.teacherId == payment.teacherId) { "Unknown student" }
        with(payment) {
            db.payments().upsert(
                PaymentEntity(id, studentId, teacherId, month, year, amountMinor, status.name, paidOnEpochDay, method, notes),
            )
        }
        // @Upsert resolves a duplicate (student, month) as an update by primary key, which matches nothing.
        require(db.payments().find(payment.id) != null) { "A payment for this month already exists" }
    }

    override suspend fun delete(teacherId: String, id: String) = writer.write(teacherId) {
        require(it.payments().delete(teacherId, id) == 1) { "Unknown payment" }
    }
}

@Singleton
class RoomLectureRepository @Inject constructor(
    private val databases: TeacherDatabases,
    private val writer: DataWriter,
) : LectureRepository {
    override fun observeBetween(teacherId: String, fromEpochDay: Long, toEpochDay: Long) =
        databases.observe(teacherId) { it.lectures().observeBetween(teacherId, fromEpochDay, toEpochDay) }
            .map { list -> list.map { it.toModel() } }

    override fun observe(teacherId: String, id: String) =
        databases.observe(teacherId) { it.lectures().observe(teacherId, id) }.map { it?.toModel() }

    override suspend fun save(lecture: Lecture, studentIds: Set<String>) = writer.write(lecture.teacherId) { db ->
        require(lecture.title.isNotBlank())
        requireTime(lecture.startMinute, lecture.durationMinutes)
        val existing = db.lectures().find(lecture.id)
        requireOwner(existing?.teacherId, lecture.teacherId)
        lecture.meetingLinkId?.let {
            require(db.meetingLinks().find(it)?.teacherId == lecture.teacherId) { "Unknown meeting link" }
        }
        studentIds.forEach { require(db.students().find(it)?.teacherId == lecture.teacherId) { "Unknown student" } }
        with(lecture) {
            db.lectures().upsert(
                LectureEntity(
                    id, teacherId, title, dateEpochDay, startMinute, durationMinutes, meetingLinkId, notes,
                    existing?.createdAt ?: System.currentTimeMillis(),
                ),
            )
        }
        db.lectures().clearStudents(lecture.id)
        db.lectures().addStudents(studentIds.map { LectureStudentEntity(lecture.id, it) })
    }

    override suspend fun delete(teacherId: String, id: String) = writer.write(teacherId) {
        require(it.lectures().delete(teacherId, id) == 1) { "Unknown lecture" }
    }
}

@Singleton
class RoomBusySlotRepository @Inject constructor(
    private val databases: TeacherDatabases,
    private val writer: DataWriter,
) : BusySlotRepository {
    override fun observeBetween(teacherId: String, fromEpochDay: Long, toEpochDay: Long) =
        databases.observe(teacherId) { it.busySlots().observeBetween(teacherId, fromEpochDay, toEpochDay) }
            .map { list -> list.map { it.toModel() } }

    override suspend fun save(slot: BusySlot) = writer.write(slot.teacherId) { db ->
        requireTime(slot.startMinute, slot.durationMinutes)
        requireOwner(db.busySlots().find(slot.id)?.teacherId, slot.teacherId)
        with(slot) {
            db.busySlots().upsert(BusySlotEntity(id, teacherId, title, dateEpochDay, startMinute, durationMinutes, notes))
        }
    }

    override suspend fun delete(teacherId: String, id: String) = writer.write(teacherId) {
        require(it.busySlots().delete(teacherId, id) == 1) { "Unknown busy slot" }
    }
}

@Singleton
class RoomMeetingLinkRepository @Inject constructor(
    private val databases: TeacherDatabases,
    private val writer: DataWriter,
) : MeetingLinkRepository {
    override fun observeAll(teacherId: String) =
        databases.observe(teacherId) { it.meetingLinks().observeAll(teacherId) }.map { list -> list.map { it.toModel() } }

    override suspend fun save(link: MeetingLink) = writer.write(link.teacherId) { db ->
        require(link.name.isNotBlank() && link.url.startsWith("https://")) { "Meeting links must use https" }
        val existing = db.meetingLinks().find(link.id)
        requireOwner(existing?.teacherId, link.teacherId)
        with(link) {
            db.meetingLinks().upsert(
                MeetingLinkEntity(id, teacherId, name, url, existing?.createdAt ?: System.currentTimeMillis(), active),
            )
        }
    }

    override suspend fun delete(teacherId: String, id: String) = writer.write(teacherId) {
        require(it.meetingLinks().delete(teacherId, id) == 1) { "Unknown meeting link" }
    }
}

@Singleton
class RoomSettingsRepository @Inject constructor(
    private val databases: TeacherDatabases,
    private val writer: DataWriter,
) : SettingsRepository {
    private val gson = Gson()
    private val mapType = object : TypeToken<Map<String, String>>() {}.type

    override fun observe(teacherId: String) =
        databases.observe(teacherId) { it.settings().observe(teacherId) }.map { row ->
            if (row == null) {
                TeacherSettings(teacherId)
            } else {
                TeacherSettings(
                    teacherId, row.lectureReminderMinutes, row.paymentNotificationsEnabled,
                    row.lectureNotificationsEnabled, gson.fromJson<Map<String, String>>(row.preferencesJson, mapType),
                )
            }
        }

    override suspend fun save(settings: TeacherSettings) = writer.write(settings.teacherId) {
        with(settings) {
            it.settings().upsert(
                SettingsEntity(
                    teacherId, lectureReminderMinutes, paymentNotificationsEnabled,
                    lectureNotificationsEnabled, gson.toJson(preferences),
                ),
            )
        }
    }
}
