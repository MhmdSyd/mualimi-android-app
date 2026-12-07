package com.mualimi.app.domain.repository

import com.mualimi.app.core.result.AppResult
import com.mualimi.app.domain.model.BusySlot
import com.mualimi.app.domain.model.Lecture
import com.mualimi.app.domain.model.LectureWithStudents
import com.mualimi.app.domain.model.MeetingLink
import com.mualimi.app.domain.model.Payment
import com.mualimi.app.domain.model.Student
import com.mualimi.app.domain.model.TeacherSettings
import kotlinx.coroutines.flow.Flow

/*
 * Every call is scoped by teacherId (= Teacher.uid). save() inserts or updates by id.
 * A save that references a missing record, or another teacher's record, returns Failure.
 */

interface StudentRepository {
    fun observeAll(teacherId: String): Flow<List<Student>>
    fun observe(teacherId: String, id: String): Flow<Student?>
    suspend fun save(student: Student): AppResult<Unit>
    suspend fun setActive(teacherId: String, id: String, active: Boolean): AppResult<Unit>
    /** Fails if the student has payment records: deactivate instead. */
    suspend fun delete(teacherId: String, id: String): AppResult<Unit>
}

interface PaymentRepository {
    /** Every payment record of the teacher (all students, all months): used to find unpaid earlier months. */
    fun observeAll(teacherId: String): Flow<List<Payment>>
    fun observeForMonth(teacherId: String, year: Int, month: Int): Flow<List<Payment>>
    fun observeForStudent(teacherId: String, studentId: String): Flow<List<Payment>>
    suspend fun save(payment: Payment): AppResult<Unit>
    suspend fun delete(teacherId: String, id: String): AppResult<Unit>

    /**
     * Lesson-based students: stores [payment] (covering `lessonsPaid` lessons) and sets the student's counter to
     * [counterAfter] in one transaction; the next cycle starts automatically.
     */
    suspend fun recordLessonsCycle(payment: Payment, counterAfter: Int): AppResult<Unit>
}

interface LectureRepository {
    /** Both bounds inclusive. */
    fun observeBetween(teacherId: String, fromEpochDay: Long, toEpochDay: Long): Flow<List<LectureWithStudents>>
    fun observe(teacherId: String, id: String): Flow<LectureWithStudents?>
    /** Saves the lecture and replaces its student list atomically. */
    suspend fun save(lecture: Lecture, studentIds: Set<String>): AppResult<Unit>
    suspend fun delete(teacherId: String, id: String): AppResult<Unit>

    /** Cancels one lesson: it stays in the schedule (disabled) and is not counted; an already counted lesson is un-counted. */
    suspend fun cancel(teacherId: String, id: String): AppResult<Unit>

    suspend fun restore(teacherId: String, id: String): AppResult<Unit>

    /** Cancels every active lesson of one day in a single step. Returns how many were cancelled. */
    suspend fun cancelDay(teacherId: String, epochDay: Long): AppResult<Int>

    /**
     * Counts lessons that have ended and were not cancelled: +1 on each lesson-based student's counter, once per lesson.
     * Returns how many lessons were counted.
     */
    suspend fun completeElapsed(teacherId: String, todayEpochDay: Long, nowMinute: Int): AppResult<Int>
}

interface BusySlotRepository {
    fun observeBetween(teacherId: String, fromEpochDay: Long, toEpochDay: Long): Flow<List<BusySlot>>
    suspend fun save(slot: BusySlot): AppResult<Unit>
    suspend fun delete(teacherId: String, id: String): AppResult<Unit>
}

interface MeetingLinkRepository {
    fun observeAll(teacherId: String): Flow<List<MeetingLink>>
    suspend fun save(link: MeetingLink): AppResult<Unit>
    suspend fun delete(teacherId: String, id: String): AppResult<Unit>
}

interface SettingsRepository {
    /** Emits defaults until something is saved. */
    fun observe(teacherId: String): Flow<TeacherSettings>
    suspend fun save(settings: TeacherSettings): AppResult<Unit>
}
