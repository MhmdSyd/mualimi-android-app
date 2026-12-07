package com.mualimi.app.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Junction
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class LectureRow(
    @Embedded val lecture: LectureEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(LectureStudentEntity::class, parentColumn = "lectureId", entityColumn = "studentId"),
    )
    val students: List<StudentEntity>,
)

@Dao
interface TeacherDao {
    @Query("SELECT * FROM teachers WHERE id = :id") fun observe(id: String): Flow<TeacherEntity?>
    @Query("SELECT * FROM teachers WHERE id = :id") suspend fun get(id: String): TeacherEntity?
    @Upsert suspend fun upsert(teacher: TeacherEntity)
}

@Dao
interface StudentDao {
    @Query("SELECT * FROM students WHERE teacherId = :teacherId ORDER BY name")
    fun observeAll(teacherId: String): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students WHERE teacherId = :teacherId AND id = :id")
    fun observe(teacherId: String, id: String): Flow<StudentEntity?>

    @Query("SELECT * FROM students WHERE id = :id") suspend fun find(id: String): StudentEntity?
    @Upsert suspend fun upsert(student: StudentEntity)

    @Query("UPDATE students SET active = :active, updatedAt = :now WHERE teacherId = :teacherId AND id = :id")
    suspend fun setActive(teacherId: String, id: String, active: Boolean, now: Long): Int

    @Query("DELETE FROM students WHERE teacherId = :teacherId AND id = :id")
    suspend fun delete(teacherId: String, id: String): Int

    /** Only lesson-based students have a counter. */
    @Query("UPDATE students SET lessonCounter = lessonCounter + :delta WHERE id = :id AND calcMethod = 'LESSONS'")
    suspend fun addToCounter(id: String, delta: Int): Int

    @Query("UPDATE students SET lessonCounter = :counter, cyclePaid = :paid WHERE id = :id")
    suspend fun setCounter(id: String, counter: Int, paid: Boolean): Int
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments WHERE teacherId = :teacherId")
    fun observeAll(teacherId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE teacherId = :teacherId AND year = :year AND month = :month")
    fun observeForMonth(teacherId: String, year: Int, month: Int): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE teacherId = :teacherId AND studentId = :studentId ORDER BY year DESC, month DESC")
    fun observeForStudent(teacherId: String, studentId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE id = :id") suspend fun find(id: String): PaymentEntity?
    @Query("SELECT COUNT(*) FROM payments WHERE studentId = :studentId") suspend fun countForStudent(studentId: String): Int
    @Upsert suspend fun upsert(payment: PaymentEntity)

    @Query("DELETE FROM payments WHERE teacherId = :teacherId AND id = :id")
    suspend fun delete(teacherId: String, id: String): Int
}

@Dao
interface LectureDao {
    @Transaction
    @Query("SELECT * FROM lectures WHERE teacherId = :teacherId AND dateEpochDay BETWEEN :from AND :to ORDER BY dateEpochDay, startMinute")
    fun observeBetween(teacherId: String, from: Long, to: Long): Flow<List<LectureRow>>

    @Transaction
    @Query("SELECT * FROM lectures WHERE teacherId = :teacherId AND id = :id")
    fun observe(teacherId: String, id: String): Flow<LectureRow?>

    @Query("SELECT * FROM lectures WHERE id = :id") suspend fun find(id: String): LectureEntity?
    @Upsert suspend fun upsert(lecture: LectureEntity)
    @Query("DELETE FROM lecture_students WHERE lectureId = :lectureId") suspend fun clearStudents(lectureId: String)
    @Insert suspend fun addStudents(rows: List<LectureStudentEntity>)

    @Query("DELETE FROM lectures WHERE teacherId = :teacherId AND id = :id")
    suspend fun delete(teacherId: String, id: String): Int

    @Query("SELECT * FROM lectures WHERE teacherId = :teacherId AND dateEpochDay = :day AND status = 'SCHEDULED'")
    suspend fun scheduledOn(teacherId: String, day: Long): List<LectureEntity>

    /** Ended, not cancelled, not yet counted. A lesson counts once it has ended (start + duration <= now). */
    @Query(
        "SELECT * FROM lectures WHERE teacherId = :teacherId AND status = 'SCHEDULED' AND counted = 0 AND " +
            "(dateEpochDay < :today OR (dateEpochDay = :today AND startMinute + durationMinutes <= :nowMinute))",
    )
    suspend fun elapsedUncounted(teacherId: String, today: Long, nowMinute: Int): List<LectureEntity>

    @Query("SELECT studentId FROM lecture_students WHERE lectureId = :lectureId")
    suspend fun studentIds(lectureId: String): List<String>

    @Query("UPDATE lectures SET status = :status, counted = :counted WHERE id = :id")
    suspend fun setState(id: String, status: String, counted: Boolean): Int
}

@Dao
interface BusySlotDao {
    @Query("SELECT * FROM busy_slots WHERE teacherId = :teacherId AND dateEpochDay BETWEEN :from AND :to ORDER BY dateEpochDay, startMinute")
    fun observeBetween(teacherId: String, from: Long, to: Long): Flow<List<BusySlotEntity>>

    @Query("SELECT * FROM busy_slots WHERE id = :id") suspend fun find(id: String): BusySlotEntity?
    @Upsert suspend fun upsert(slot: BusySlotEntity)

    @Query("DELETE FROM busy_slots WHERE teacherId = :teacherId AND id = :id")
    suspend fun delete(teacherId: String, id: String): Int
}

@Dao
interface MeetingLinkDao {
    @Query("SELECT * FROM meeting_links WHERE teacherId = :teacherId ORDER BY createdAt")
    fun observeAll(teacherId: String): Flow<List<MeetingLinkEntity>>

    @Query("SELECT * FROM meeting_links WHERE id = :id") suspend fun find(id: String): MeetingLinkEntity?
    @Upsert suspend fun upsert(link: MeetingLinkEntity)

    @Query("DELETE FROM meeting_links WHERE teacherId = :teacherId AND id = :id")
    suspend fun delete(teacherId: String, id: String): Int
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM teacher_settings WHERE teacherId = :teacherId")
    fun observe(teacherId: String): Flow<SettingsEntity?>

    @Upsert suspend fun upsert(settings: SettingsEntity)
}
