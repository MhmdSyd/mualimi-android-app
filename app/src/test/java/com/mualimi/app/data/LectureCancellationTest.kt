package com.mualimi.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.data.local.TeacherDatabases
import com.mualimi.app.data.local.TeacherEntity
import com.mualimi.app.data.repository.ChangeTracker
import com.mualimi.app.data.repository.DataWriter
import com.mualimi.app.data.repository.RoomLectureRepository
import com.mualimi.app.data.repository.RoomStudentRepository
import com.mualimi.app.domain.model.CalcMethod
import com.mualimi.app.domain.model.Lecture
import com.mualimi.app.domain.model.LectureStatus
import com.mualimi.app.domain.model.PaymentType
import com.mualimi.app.domain.model.Student
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Cancelling lessons and counting finished lessons, on a real Room database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LectureCancellationTest {
    private val databases = TeacherDatabases(ApplicationProvider.getApplicationContext<Application>())
    private var changes = 0
    private val writer = DataWriter(databases, object : ChangeTracker { override fun onDataChanged(teacherId: String) { changes++ } })
    private val students = RoomStudentRepository(databases, writer)
    private val lectures = RoomLectureRepository(databases, writer)
    private val day = 20_000L // any fixed epoch day

    private fun lessonStudent(id: String) =
        Student(id, "t1", id, 12, monthlyFeeMinor = 5000, paymentType = PaymentType.PREPAID, calcMethod = CalcMethod.LESSONS)
    private fun monthlyStudent(id: String) =
        Student(id, "t1", id, 12, monthlyFeeMinor = 5000, paymentType = PaymentType.PREPAID)
    private fun lecture(id: String, startMinute: Int, date: Long = day, duration: Int = 30) =
        Lecture(id, "t1", id, date, startMinute, duration)

    private suspend fun counter(id: String) = students.observe("t1", id).first()!!.lessonCounter
    private suspend fun stored(id: String) = lectures.observe("t1", id).first()!!.lecture

    @Before fun setUp() = runBlocking {
        databases.write("t1") { it.teachers().upsert(TeacherEntity("t1", null, "T", "t@example.com", null, "Math", "", "", 1)) }
        students.save(lessonStudent("a")); students.save(lessonStudent("b")); students.save(monthlyStudent("m"))
    }

    @After fun tearDown() = runBlocking { databases.close("t1") }

    @Test fun finishedLessonsCountOnceForLessonStudentsOnly() = runBlocking {
        lectures.save(lecture("l1", 600), setOf("a", "m")) // 10:00-10:30
        lectures.save(lecture("l2", 700), setOf("a", "b")) // 11:40-12:10
        assertEquals(AppResult.Success(0), lectures.completeElapsed("t1", day, 629)) // 1 minute before l1 ends
        assertEquals(AppResult.Success(1), lectures.completeElapsed("t1", day, 630)) // l1 ends exactly now
        assertEquals(1, counter("a")); assertEquals(0, counter("b")); assertEquals(0, counter("m"))
        assertEquals(AppResult.Success(0), lectures.completeElapsed("t1", day, 631)) // never twice
        assertEquals(1, counter("a"))
        assertEquals(AppResult.Success(1), lectures.completeElapsed("t1", day + 1, 0)) // l2 counted next day
        assertEquals(2, counter("a")); assertEquals(1, counter("b"))
        assertTrue(stored("l2").counted)
    }

    @Test fun aCancelledLessonIsNotCountedButStaysInTheSchedule() = runBlocking {
        lectures.save(lecture("l1", 600), setOf("a"))
        assertTrue(lectures.cancel("t1", "l1") is AppResult.Success)
        lectures.completeElapsed("t1", day + 1, 0)
        assertEquals(0, counter("a"))
        val l = stored("l1")
        assertEquals(LectureStatus.CANCELLED, l.status)
        assertEquals(1, lectures.observeBetween("t1", day, day).first().size) // not removed
    }

    @Test fun cancellingAnAlreadyCountedLessonGivesTheCountBack() = runBlocking {
        lectures.save(lecture("l1", 600), setOf("a"))
        lectures.completeElapsed("t1", day, 700)
        assertEquals(1, counter("a"))
        lectures.cancel("t1", "l1")
        assertEquals(0, counter("a"))
        assertFalse(stored("l1").counted)
        lectures.cancel("t1", "l1") // cancelling twice changes nothing
        assertEquals(0, counter("a"))
    }

    @Test fun restoringAPastLessonCountsItAgain() = runBlocking {
        lectures.save(lecture("l1", 600), setOf("a"))
        lectures.cancel("t1", "l1")
        lectures.restore("t1", "l1")
        lectures.completeElapsed("t1", day, 700)
        assertEquals(1, counter("a"))
    }

    @Test fun cancelDayCancelsEveryLessonOfThatDayOnly() = runBlocking {
        lectures.save(lecture("l1", 600), setOf("a"))
        lectures.save(lecture("l2", 700), setOf("b"))
        lectures.save(lecture("other", 600, date = day + 1), setOf("a"))
        assertEquals(AppResult.Success(2), lectures.cancelDay("t1", day))
        assertEquals(AppResult.Success(0), lectures.cancelDay("t1", day)) // nothing left to cancel
        assertTrue(stored("l1").cancelled && stored("l2").cancelled)
        assertFalse(stored("other").cancelled)
        lectures.completeElapsed("t1", day + 5, 0)
        assertEquals(1, counter("a")) // only "other" (not cancelled) was counted
        assertEquals(0, counter("b"))
    }

    @Test fun editingALessonKeepsItsCancelledStateAndCountedFlag() = runBlocking {
        lectures.save(lecture("l1", 600), setOf("a"))
        lectures.completeElapsed("t1", day, 700)
        lectures.save(stored("l1").copy(title = "new title", location = "أونلاين"), setOf("a"))
        assertTrue(stored("l1").counted)
        assertEquals("أونلاين", stored("l1").location)
        assertEquals(1, counter("a"))
    }
}
