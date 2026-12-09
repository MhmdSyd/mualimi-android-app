package com.teacherapp.muallimi

import com.teacherapp.muallimi.domain.*
import java.time.LocalDateTime

/* Behaviour checks of the rules written in the README (lesson counter, cancelling, backup round trip ...). */
object ScenarioChecks {
    private var failures = 0
    private fun check(name: String, ok: Boolean, extra: String = "") { if (!ok) { failures++; println("  FAIL: $name $extra") } }
    private fun eq(name: String, exp: Any?, got: Any?) = check(name, exp == got, "expected=$exp got=$got")

    private class Clock(var t: LocalDateTime) { fun at(s: String) { t = LocalDateTime.parse(s) } }
    private fun repo(start: String): Pair<Repo, Clock> { val c = Clock(LocalDateTime.parse(start)); val r = Repo(Db(), {}, { c.t }); r.ensureStartup(); return r to c }

    fun run(): Int {
        failures = 0
        // --- lessons counter, prepaid: +1 after each finished lecture, cancelled ones do not count, resets at the period total
        run {
            val (r, c) = repo("2027-01-30T12:00")            // a Saturday
            val tid = r.db.teachers.first { it.username == "teacher" }.id
            r.createStudent(tid, StudentInput(name = "علي", payType = "prepaid", fee = 200.0, calc = "lessons", lessonsPer = 3, lessonCount = 0))
            val sid = r.db.students.first().id
            r.createEvent(tid, EventInput(start = "2027-01-31T10:00", duration = 60, studentIds = listOf(sid), repeat = "weekly", repeatDays = listOf(0, 2, 4)))  // Sun, Tue, Thu
            r.cancelOne(tid, r.db.events.first().id, "2027-02-02", true)                                  // Tuesday cancelled
            c.at("2027-01-31T11:05"); r.processLessons(tid)
            eq("count after 1st lecture", 1, r.db.students.first().lessonCount)
            c.at("2027-02-02T12:00"); r.processLessons(tid)
            eq("cancelled Tuesday does not count", 1, r.db.students.first().lessonCount)
            c.at("2027-02-04T11:05"); r.processLessons(tid)
            eq("Thursday counts", 2, r.db.students.first().lessonCount)
            eq("prepaid with count 2 is due", "due", r.studentById(tid, sid).status)
            // restoring the cancelled Tuesday gives the +1 back -> reaches the total 3 only after the next lecture
            r.cancelOne(tid, r.db.events.first().id, "2027-02-02", false)
            eq("restoring a skipped lecture adds it back", 3, r.db.students.first().lessonCount)
            c.at("2027-02-07T11:05"); r.processLessons(tid)
            eq("prepaid counter resets when the period total is reached (and keeps carrying)", true, r.db.students.first().lessonCount in 0..1)
        }
        // --- monthly prepaid: pay -> paid, appears in the month summary
        run {
            val (r, _) = repo("2027-03-12T09:00")
            val tid = r.db.teachers.first { it.username == "teacher" }.id
            r.createStudent(tid, StudentInput(name = "سارة", payType = "prepaid", fee = 300.0, calc = "monthly", anchorKind = "first_lesson", anchorDate = "2027-03-10"))
            val sid = r.db.students.first().id
            eq("day 3 of the cycle is due", "due", r.studentById(tid, sid).status)
            r.payStudent(tid, sid)
            eq("paid immediately", "paid", r.studentById(tid, sid).status)
            val m = r.monthSummary(tid, "2027-03")
            eq("expected", 300.0, m.expected); eq("collected", 300.0, m.collected); eq("remaining", 0.0, m.remaining)
            try { r.payStudent(tid, sid); check("double payment is refused", false) } catch (e: ApiError) { eq("double payment message", "تم الدفع بالفعل", e.message) }
        }
        // --- weekly repeat on chosen days: the first lecture moves to the first chosen weekday
        run {
            val (r, _) = repo("2027-01-30T12:00")
            val tid = r.db.teachers.first { it.username == "teacher" }.id
            r.createEvent(tid, EventInput(start = "2027-02-01T08:00", duration = 30, repeat = "weekly", repeatDays = listOf(2, 4)))   // Monday date, Tue+Thu chosen
            eq("first lecture is the Tuesday", "2027-02-02T08:00", r.db.events.first().start)
        }
        // --- cancel the whole day, undo, lesson never removed
        run {
            val (r, c) = repo("2027-02-02T07:00")
            val tid = r.db.teachers.first { it.username == "teacher" }.id
            r.createEvent(tid, EventInput(start = "2027-02-02T08:00", duration = 30)); r.createEvent(tid, EventInput(start = "2027-02-02T09:00", duration = 30))
            eq("cancel day changes 2", 2, r.cancelDay(tid, "2027-02-02", false))
            val evs = r.events(tid, LocalDateTime.parse("2027-02-02T00:00"), LocalDateTime.parse("2027-02-03T00:00"))
            eq("still 2 lectures in the calendar", 2, evs.size); check("all cancelled", evs.all { it.cancelled })
            eq("undo restores 2", 2, r.cancelDay(tid, "2027-02-02", true))
            c.at("2027-02-02T08:45")
            eq("only the unfinished lecture is cancelled by the day button", 1, r.cancelDay(tid, "2027-02-02", false))
        }
        // --- backup: export -> encrypt -> decrypt -> import into a fresh repo gives the same data
        run {
            val (r, _) = repo("2027-03-12T09:00")
            val tid = r.db.teachers.first { it.username == "teacher" }.id
            r.createStudent(tid, StudentInput(name = "أحمد", payType = "postpaid", fee = 150.0, calc = "monthly", anchorKind = "last_payment", anchorDate = "2027-02-20"))
            val sid = r.db.students.first().id
            r.createEvent(tid, EventInput(start = "2027-03-13T16:00", duration = 45, studentIds = listOf(sid), repeat = "weekly", repeatDays = listOf(6, 2), location = "طنبشا"))
            r.addLink(tid, "قاعة", "meet.google.com/abc-defg-hij")
            r.setBackupPassword(tid, "correct horse")
            val env = Crypto.encryptWith(r.keyRec(tid)!!, r.exportData(tid).toString())
            val (r2, _) = repo("2027-03-12T09:00"); val tid2 = r2.db.teachers.first { it.username == "teacher" }.id
            r2.restoreBackupText(tid2, env, "correct horse")
            eq("student restored", "أحمد", r2.db.students.single().name)
            eq("event restored with days", listOf(2, 6), r2.db.events.single().repeatDays.sorted())
            eq("location restored", "طنبشا", r2.db.events.single().location)
            eq("link cleaned to https", "https://meet.google.com/abc-defg-hij", r2.links(tid2).single().url)
            eq("payments restored", r.db.payments.size, r2.db.payments.size)
            try { r2.restoreBackupText(tid2, env, "bad password"); check("bad password refused", false) } catch (e: ApiError) { eq("bad password code", "BAD_PASSWORD", e.code) }
            // the database JSON survives a save/load cycle
            val again = DbJson.fromJson(DbJson.toJson(r2.db)); eq("db json round trip", r2.db.students.size, again.students.size)
        }
        // --- Google backup bookkeeping: auto backup needs the password, snapshot is encrypted, one attempt per day after 2:00
        run {
            val (r, c) = repo("2027-03-12T01:00")
            val g = r.googleLogin("sub-1", "t@example.com", "Teacher", true); val tid = g.session.token
            try { r.setAutoBackup(tid, true); check("auto backup without password refused", false) } catch (e: ApiError) { eq("NO_KEY code", "NO_KEY", e.code) }
            eq("no snapshot without auto backup", null, r.snapshotText())
            r.setBackupPassword(tid, "correct horse"); r.setAutoBackup(tid, true)
            check("snapshot is encrypted", r.snapshotText()?.contains("\"enc\":\"AES-256-GCM\"") == true)
            eq("not due before 2:00", null, r.autoBackupDue()?.id)
            c.at("2027-03-12T02:30"); eq("due after 2:00", tid, r.autoBackupDue()?.id)
            eq("only one attempt per day", null, r.autoBackupDue()?.id)
            r.markBackup(tid, "2027-03-12T02:31"); c.at("2027-03-13T02:30"); eq("due again next day", tid, r.autoBackupDue()?.id)
            r.mergeWorkerStatus("2027-03-13T02:40", ""); eq("worker status merged", "2027-03-13T02:40", r.backupStatus(tid).last)
            val p = r.backupPayload(tid); check("payload encrypted", p.contains("AES-256-GCM"))
        }
        println(if (failures == 0) "  scenarios: all OK" else "  scenarios: $failures FAILED")
        return failures
    }
}
