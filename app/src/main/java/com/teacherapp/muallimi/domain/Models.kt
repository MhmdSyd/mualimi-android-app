package com.teacherapp.muallimi.domain

/*
 * Data model. Field names (and the JSON written by DbJson) are identical to the Capacitor/JS version
 * (local-api.js), so the encrypted Google Drive backup of the old app can be restored in this app and vice-versa.
 */

class ApiError(val status: Int, message: String, val code: String = "") : Exception(message)

fun fail(status: Int, msg: String, code: String = ""): Nothing = throw ApiError(status, msg, code)

class Teacher(
    var id: Int, var username: String, var passwordHash: String, var salt: String, var name: String,
    var subject: String = "", var phone: String = "", var email: String = "", var googleSub: String = "",
    var driveOk: Int = 0, var autoBackup: Int = 0, var lastBackup: String = "", var backupError: String = ""
)

class Student(
    var id: Int, var teacherId: Int, var name: String,
    var age: Int? = null, var qualification: String = "", var address: String = "", var phone: String = "",
    var payType: String = "prepaid",            // prepaid | postpaid
    var fee: Double = 0.0, var notes: String = "",
    var calc: String = "monthly",               // monthly | lessons
    var anchorKind: String = "",                // first_lesson | last_payment
    var anchorDate: String = "",
    var cycleYm: String = "", var cycleDay: Int = 0,
    var lessonsPer: Int = 8, var lessonCount: Int = 0, var lessonsPaid: Int = 0,
    var countedUntil: String = "", var countedKeys: MutableList<String> = mutableListOf(),
    var skippedKeys: MutableList<String> = mutableListOf(),
    var parentName: String = "", var parentPhone: String = "", var startDate: String = "", var createdAt: String = ""
)

class Payment(
    var id: Int, var studentId: Int, var month: String, var amount: Double, var paidDate: String,
    var lessons: Int = 0, var source: String = ""
)

class Event(
    var id: Int, var teacherId: Int, var kind: String,           // lecture | busy
    var title: String, var location: String,
    var start: String,                                           // yyyy-MM-ddTHH:mm
    var duration: Int, var link: String, var reminder: Int,
    var repeat: String,                                          // none | weekly
    var repeatUntil: String, var repeatDays: MutableList<Int>    // JS weekdays: 0 = Sunday .. 6 = Saturday
)

class EventStudent(val eventId: Int, val studentId: Int)
class EventDay(val eventId: Int, val day: String)
class Location(val id: Int, val teacherId: Int, var name: String)
class SavedLink(val id: Int, val teacherId: Int, var name: String, var url: String)
class Settings(val teacherId: Int, var defaultReminder: Int = 15, var permanentLink: String = "")
class KeyRec(val salt: String, val iter: Int, val key: String)

class Db {
    val teachers = mutableListOf<Teacher>()
    val students = mutableListOf<Student>()
    val payments = mutableListOf<Payment>()
    val events = mutableListOf<Event>()
    val eventStudents = mutableListOf<EventStudent>()
    val eventExceptions = mutableListOf<EventDay>()
    val eventCancels = mutableListOf<EventDay>()
    val locations = mutableListOf<Location>()
    val settings = mutableListOf<Settings>()
    val links = mutableListOf<SavedLink>()
    val seq = mutableMapOf<String, Int>()
    // meta
    var ver = 0
    var linksVer = 0
    var autoTid = 0
    var tried = ""
    val keys = mutableMapOf<Int, KeyRec>()

    fun nextId(t: String): Int { val n = (seq[t] ?: 0) + 1; seq[t] = n; return n }
    fun isEmpty() = teachers.isEmpty() && students.isEmpty() && payments.isEmpty() && events.isEmpty() &&
        locations.isEmpty() && settings.isEmpty() && links.isEmpty()
}

/* ---------- views returned to the UI ---------- */
class StatusInfo(val status: String, val payMonth: String, val dueDate: String = "", val cycleStart: String = "")
class LectureBrief(val id: Int, val days: List<Int>, val time: String, val group: Boolean)
class StudentView(val s: Student, val info: StatusInfo, val lectures: List<LectureBrief>) {
    val id get() = s.id
    val name get() = s.name
    val status get() = info.status
}
class IdName(val id: Int, val name: String)
class EventOut(
    val e: Event, val start: String, val cancelled: Boolean, val students: List<IdName>
) {
    val id get() = e.id
    val kind get() = e.kind
    val duration get() = e.duration
    val title get() = e.title
    val location get() = e.location
    val link get() = e.link
    val repeat get() = e.repeat
    val reminder get() = e.reminder
    val occ get() = start.substring(0, 10)
}
class MonthSummary(val month: String, val expected: Double, val collected: Double, val remaining: Double, val students: Int, val paidStudents: Int)
class PaymentRow(val month: String, val amount: Double, val paidDate: String, val lessons: Int)
class Notifications(val late: List<StudentView>, val due: List<StudentView>, val upcoming: List<Pair<EventOut, Int>>)
class StudentInput(
    val name: String = "", val age: Int? = null, val qualification: String = "", val address: String = "", val phone: String = "",
    val payType: String = "prepaid", val fee: Double = 0.0, val notes: String = "", val calc: String = "monthly",
    val anchorKind: String = "", val anchorDate: String = "", val lessonsPer: Int = 8, val lessonCount: Int = 0
)
class EventInput(
    val kind: String = "lecture", val title: String = "", val location: String = "", val start: String,
    val duration: Int = 30, val link: String = "", val reminder: Int = 15, val studentIds: List<Int> = emptyList(),
    val repeat: String = "none", val repeatUntil: String = "", val repeatDays: List<Int>? = null
)
