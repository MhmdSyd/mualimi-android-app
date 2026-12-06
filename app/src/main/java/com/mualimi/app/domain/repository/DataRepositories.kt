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
}

interface LectureRepository {
    /** Both bounds inclusive. */
    fun observeBetween(teacherId: String, fromEpochDay: Long, toEpochDay: Long): Flow<List<LectureWithStudents>>
    fun observe(teacherId: String, id: String): Flow<LectureWithStudents?>
    /** Saves the lecture and replaces its student list atomically. */
    suspend fun save(lecture: Lecture, studentIds: Set<String>): AppResult<Unit>
    suspend fun delete(teacherId: String, id: String): AppResult<Unit>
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
