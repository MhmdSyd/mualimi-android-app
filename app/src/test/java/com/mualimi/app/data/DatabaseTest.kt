package com.mualimi.app.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.data.backup.core.CorruptBackupException
import com.mualimi.app.data.backup.core.SyncState
import com.mualimi.app.data.backup.core.SyncStateStore
import com.mualimi.app.data.local.TeacherDatabases
import com.mualimi.app.data.local.TeacherEntity
import com.mualimi.app.data.repository.ChangeTracker
import com.mualimi.app.data.repository.DataWriter
import com.mualimi.app.data.repository.RoomBusySlotRepository
import com.mualimi.app.data.repository.RoomLectureRepository
import com.mualimi.app.data.repository.RoomMeetingLinkRepository
import com.mualimi.app.data.repository.RoomPaymentRepository
import com.mualimi.app.data.repository.RoomSettingsRepository
import com.mualimi.app.data.repository.RoomStudentRepository
import com.mualimi.app.domain.model.BusySlot
import com.mualimi.app.domain.model.Lecture
import com.mualimi.app.domain.model.MeetingLink
import com.mualimi.app.domain.model.Payment
import com.mualimi.app.domain.model.PaymentStatus
import com.mualimi.app.domain.model.PaymentType
import com.mualimi.app.domain.model.Student
import com.mualimi.app.domain.model.TeacherSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real Room on Robolectric's SQLite; no network involved. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DatabaseTest {
    private val databases = TeacherDatabases(ApplicationProvider.getApplicationContext<Application>())
    private var changes = 0
    private val writer = DataWriter(databases, object : ChangeTracker {
        override fun onDataChanged(teacherId: String) { changes++ }
    })
    private val students = RoomStudentRepository(databases, writer)
    private val payments = RoomPaymentRepository(databases, writer)
    private val lectures = RoomLectureRepository(databases, writer)
    private val slots = RoomBusySlotRepository(databases, writer)
    private val links = RoomMeetingLinkRepository(databases, writer)
    private val settings = RoomSettingsRepository(databases, writer)
    private val state = object : SyncStateStore {
        var value = SyncState()
        override fun read() = value
        override fun update(transform: (SyncState) -> SyncState) { value = transform(value) }
    }

    private fun teacher(id: String) = TeacherEntity(id, null, "T", "t@example.com", null, "Math", "", "", 1)
    private fun student(id: String, teacher: String = "t1", name: String = "S") =
        Student(id, teacher, name, 12, monthlyFeeMinor = 5000, paymentType = PaymentType.PREPAID)
    private fun payment(id: String, student: String = "s1", teacher: String = "t1") =
        Payment(id, student, teacher, 12, 2026, 5000, PaymentStatus.PAID)

    private fun AppResult<Unit>.ok() = assertTrue(toString(), this is AppResult.Success)
    private fun AppResult<Unit>.failed() = assertTrue(this is AppResult.Failure)

    @Before fun setUp() = runBlocking {
        listOf("t1", "t2").forEach { id -> databases.write(id) { it.teachers().upsert(teacher(id)) } }
    }

    @After fun tearDown() = runBlocking {
        databases.close("t1")
        databases.close("t2")
    }

    @Test fun studentCrud() = runBlocking {
        students.save(student("s1")).ok()
        students.save(student("s1", name = "Renamed")).ok()
        students.setActive("t1", "s1", false).ok()
        val saved = students.observe("t1", "s1").first()!!
        assertEquals("Renamed", saved.name)
        assertEquals(false, saved.active)
        students.delete("t1", "s1").ok()
        assertNull(students.observe("t1", "s1").first())
        assertEquals(4, changes)
    }

    @Test fun teachersAreIsolated() = runBlocking {
        students.save(student("s1")).ok()
        assertTrue(students.observeAll("t2").first().isEmpty())
        payments.save(payment("p1", student = "s1", teacher = "t2")).failed()
        students.delete("t2", "s1").failed()
    }

    @Test fun paymentsPersistAndProtectStudent() = runBlocking {
        students.save(student("s1")).ok()
        payments.save(payment("p1")).ok()
        payments.save(payment("p2")).failed() // same month
        students.delete("t1", "s1").failed()
        databases.close("t1") // reopen from disk
        assertEquals(PaymentStatus.PAID, payments.observeForMonth("t1", 2026, 12).first().single().status)
    }

    @Test fun observeAllReturnsEveryMonthForOneTeacherOnly() = runBlocking {
        students.save(student("s1")).ok()
        payments.save(payment("p1")).ok()
        payments.save(payment("p2").copy(month = 11)).ok()
        assertEquals(setOf("p1", "p2"), payments.observeAll("t1").first().map { it.id }.toSet())
        assertTrue(payments.observeAll("t2").first().isEmpty())
    }

    @Test fun lectureRelationships() = runBlocking {
        students.save(student("s1", name = "A")).ok()
        students.save(student("s2", name = "B")).ok()
        links.save(MeetingLink("m1", "t1", "Room", "https://meet.example/x")).ok()
        val lecture = Lecture("l1", "t1", "Algebra", 100, 600, 60, "m1")
        lectures.save(lecture, setOf("s1", "s2")).ok()
        assertEquals(listOf("A", "B"), lectures.observe("t1", "l1").first()!!.students.map { it.name })
        lectures.save(lecture, setOf("s2")).ok()
        lectures.save(lecture, setOf("missing")).failed()
        links.delete("t1", "m1").ok()
        val after = lectures.observeBetween("t1", 100, 100).first().single()
        assertNull(after.lecture.meetingLinkId)
        assertEquals(listOf("s2"), after.students.map { it.id })
    }

    @Test fun busySlotsAndSettings() = runBlocking {
        slots.save(BusySlot("b1", "t1", "Busy", 5, 60, 30)).ok()
        assertEquals(1, slots.observeBetween("t1", 5, 5).first().size)
        slots.delete("t1", "b1").ok()
        assertEquals(TeacherSettings("t1"), settings.observe("t1").first())
        val custom = TeacherSettings("t1", 10, false, true, mapOf("k" to "v"))
        settings.save(custom).ok()
        assertEquals(custom, settings.observe("t1").first())
    }

    @Test fun snapshotAndRestore() = runBlocking {
        val local = databases.localData("t1", state)
        assertEquals(false, local.hasUserData())
        students.save(student("s1")).ok()
        val snapshot = local.snapshot() // must include commits still in the WAL
        students.save(student("s2")).ok()
        local.replace(snapshot.bytes)
        assertEquals(listOf("s1"), students.observeAll("t1").first().map { it.id })
    }

    @Test fun badRestoreKeepsCurrentData() = runBlocking {
        students.save(student("s1")).ok()
        val local = databases.localData("t1", state)
        assertThrows(CorruptBackupException::class.java) { runBlocking { local.replace(ByteArray(100) { 7 }) } }
        val foreign = databases.localData("t2", state).snapshot()
        assertThrows(CorruptBackupException::class.java) { runBlocking { local.replace(foreign.bytes) } }
        assertEquals(1, students.observeAll("t1").first().size)
    }
}
