package com.teacherapp.muallimi.domain

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.ceil
import kotlin.math.max

/*
 * The app's "server" (port of local-api.js and the old Python backend). All data lives on the phone.
 * Not thread-safe: call it from one thread (the UI layer uses a single-thread dispatcher).
 */
class Repo(var db: Db, private val persist: (Db) -> Unit = {}, private val clock: () -> LocalDateTime = { LocalDateTime.now() }) {

    companion object {
        const val BACKUP_HOUR = 2
        val DEFAULT_LOCATIONS = listOf("طنبشا", "أونلاين", "بركة السبع")
        const val DB_VER = 2
        private val MONTH_RE = Regex("^\\d{4}-(0[1-9]|1[0-2])$")
    }

    private fun save() = persist(db)
    private fun now() = clock()
    private fun today(): LocalDate = now().toLocalDate()

    /* ---------- startup ---------- */
    fun ensureStartup() {
        if (db.teachers.none { it.username == "teacher" }) createTeacher("teacher", "1234", "المعلم")
        db.teachers.forEach { t -> if (db.locations.none { it.teacherId == t.id }) seedLocations(t.id) }
        if (db.ver == 0) db.ver = DB_VER
        if (db.linksVer == 0) db.linksVer = 1
        save()
    }

    /* ---------- auth ---------- */
    private fun seedLocations(tid: Int) {
        DEFAULT_LOCATIONS.forEach { n -> if (db.locations.none { it.teacherId == tid && it.name == n }) db.locations.add(Location(db.nextId("locations"), tid, n)) }
    }

    fun createTeacher(username: String, password: String, name: String): Int {
        if (db.teachers.any { it.username == username }) throw IllegalStateException("UNIQUE")
        val salt = Crypto.randHex(16)
        val t = Teacher(db.nextId("teachers"), username, Crypto.hashPw(password, salt), salt, name.ifEmpty { username })
        db.teachers.add(t); db.settings.add(Settings(t.id, 15, "")); seedLocations(t.id); save()
        return t.id
    }

    fun teacher(token: Int): Teacher = db.teachers.find { it.id == token } ?: fail(401, "الجلسة منتهية، سجّل الدخول مرة أخرى")

    class Session(val token: Int, val name: String)

    fun signup(username: String, password: String, name: String): Session {
        val u = username.trim()
        if (u.length < 3 || password.length < 4) fail(400, "اسم المستخدم 3 أحرف على الأقل وكلمة المرور 4 أحرف على الأقل")
        val tid = try { createTeacher(u, password, name.trim()) } catch (e: IllegalStateException) { fail(400, "اسم المستخدم مستخدم من قبل") }
        return Session(tid, name.trim().ifEmpty { u })
    }

    fun login(username: String, password: String): Session {
        val t = db.teachers.find { it.username == username.trim() }
        if (t == null || Crypto.hashPw(password, t.salt) != t.passwordHash) fail(401, "اسم المستخدم أو كلمة المرور غير صحيحة")
        return Session(t.id, t.name)
    }

    fun updateAccount(tid: Int, username: String, currentPassword: String, newPassword: String) {
        val t = teacher(tid)
        if (t.googleSub.isNotEmpty()) fail(400, "حسابك مرتبط بـ Google ولا يمكن تغيير بياناته من هنا")
        if (Crypto.hashPw(currentPassword, t.salt) != t.passwordHash) fail(400, "كلمة المرور الحالية غير صحيحة")
        val u = username.trim().ifEmpty { t.username }
        if (u.length < 3) fail(400, "اسم المستخدم 3 أحرف على الأقل")
        if (newPassword.isNotEmpty() && newPassword.length < 4) fail(400, "كلمة المرور الجديدة 4 أحرف على الأقل")
        if (db.teachers.any { it.username == u && it.id != t.id }) fail(400, "اسم المستخدم مستخدم من قبل")
        t.username = u
        if (newPassword.isNotEmpty()) { t.salt = Crypto.randHex(16); t.passwordHash = Crypto.hashPw(newPassword, t.salt) }
        save()
    }

    fun updateProfile(tid: Int, name: String, subject: String, phone: String) {
        val t = teacher(tid)
        if (name.trim().isEmpty()) fail(400, "الاسم مطلوب")
        t.name = name.trim(); t.subject = subject.trim(); t.phone = phone.trim(); save()
    }

    /** Called after a native Google sign-in succeeded. Returns the session; `isNew` = first time on this phone. */
    class GoogleResult(val session: Session, val email: String, val isNew: Boolean, val driveOk: Boolean, val hasLocalData: Boolean)
    fun googleLogin(sub: String, email: String, displayName: String, driveOk: Boolean): GoogleResult {
        var t = db.teachers.find { it.googleSub == sub }
        val isNew = t == null
        if (t == null) {
            val name = displayName.ifEmpty { email }
            val tid = try { createTeacher(email, Crypto.randHex(16), name) } catch (e: IllegalStateException) { createTeacher("$email#google", Crypto.randHex(16), name) }
            t = db.teachers.first { it.id == tid }; t.googleSub = sub; t.email = email
        }
        t.driveOk = if (driveOk) 1 else 0; save()
        val empty = db.students.none { it.teacherId == t.id } && db.events.none { it.teacherId == t.id }
        return GoogleResult(Session(t.id, t.name), email, isNew, driveOk, !empty)
    }

    /* ---------- students ---------- */
    private fun byName(a: Student, b: Student) = a.name.compareTo(b.name)

    private fun daysOf(e: Event): List<Int> = if (e.repeatDays.isNotEmpty()) e.repeatDays else listOf(jsDow(parseDate(e.start.substring(0, 10))))

    /** the student's repeating (weekly) lectures that have not ended: single-student and group ones */
    fun lecturesOf(tid: Int, sid: Int): List<Event> {
        val today = isoDate(today())
        val ids = db.eventStudents.filter { it.studentId == sid }.map { it.eventId }.toSet()
        return db.events.filter { it.teacherId == tid && it.kind == "lecture" && it.repeat == "weekly" && ids.contains(it.id) && (it.repeatUntil.isEmpty() || it.repeatUntil >= today) }
            .sortedBy { it.start }
    }

    fun studentsWithStatus(tid: Int, onlyId: Int? = null): List<StudentView> {
        val rows = db.students.filter { it.teacherId == tid && (onlyId == null || it.id == onlyId) }.sortedWith(::byName)
        val mine = db.students.filter { it.teacherId == tid }.map { it.id }.toSet()
        val pays = mutableMapOf<Int, MutableSet<String>>()
        val dates = mutableMapOf<Int, MutableMap<String, String>>() // real payments only (typed-in "last payment" is not a late payment)
        db.payments.forEach { p ->
            if (!mine.contains(p.studentId)) return@forEach
            pays.getOrPut(p.studentId) { mutableSetOf() }.add(p.month)
            if (p.source != "initial") { val m = dates.getOrPut(p.studentId) { mutableMapOf() }; val cur = m[p.month]; if (cur == null || p.paidDate < cur) m[p.month] = p.paidDate }
        }
        val today = today()
        return rows.map { r ->
            StudentView(r, Status.statusFor(r, pays[r.id] ?: emptySet(), today, dates[r.id]),
                lecturesOf(tid, r.id).map { e -> LectureBrief(e.id, daysOf(e), e.start.substring(11, 16), db.eventStudents.count { it.eventId == e.id } > 1) })
        }
    }

    fun studentById(tid: Int, sid: Int): StudentView = studentsWithStatus(tid, sid).firstOrNull() ?: fail(404, "الطالب غير موجود")

    private fun ownStudent(sid: Int, tid: Int) { if (db.students.none { it.id == sid && it.teacherId == tid }) fail(404, "الطالب غير موجود") }

    /** financial summary of one month (المدفوعات tab) - see README "Financial summary per month" */
    fun monthSummary(tid: Int, M: String, today: LocalDate = today()): MonthSummary {
        if (!MONTH_RE.matches(M)) fail(400, "شهر غير صحيح")
        val rows = db.students.filter { it.teacherId == tid }
        val ids = rows.map { it.id }.toSet()
        val pays = mutableMapOf<Int, MutableList<Payment>>()
        db.payments.forEach { p -> if (ids.contains(p.studentId)) pays.getOrPut(p.studentId) { mutableListOf() }.add(p) }
        var expected = 0.0; var collected = 0.0; var remaining = 0.0; var students = 0; var paidStudents = 0
        fun add(fee: Double, paid: Double) { expected += fee; collected += paid; remaining += max(0.0, fee - paid); students++; if (paid > 0) paidStudents++ }
        for (s in rows) {
            val mine = pays[s.id] ?: emptyList<Payment>()
            val fee = s.fee
            if (s.calc == "lessons") {
                for (p in mine) if (p.month.startsWith("L") && p.paidDate.take(7) == M) add(fee, p.amount)
                if (M == ym(today) && Status.lessonsStatus(s).status.let { it == "due" || it == "late" }) add(fee, 0.0)
                continue
            }
            val key: String
            if (s.anchorKind.isNotEmpty()) { val k = Status.dueCycle(s, M) ?: continue; key = Status.cycleKey(s, k) }
            else { // students from before dated cycles: calendar months, counted from the month they joined
                val start = try { parseDate(s.startDate.ifEmpty { s.createdAt }) } catch (e: Exception) { null }
                if (start != null && ym(start) > M) continue
                key = M
            }
            add(fee, mine.filter { it.month == key }.sumOf { it.amount })
        }
        return MonthSummary(M, expected, collected, remaining, students, paidStudents)
    }

    /** +1 to the counter of every "number of lessons" student for each lesson that has finished (cancelled ones do not count) */
    fun processLessons(tid: Int, at: LocalDateTime = now()) {
        val nowS = isoMin(at); var changed = false
        for (s in db.students) {
            if (s.teacherId != tid || s.calc != "lessons") continue
            if (s.countedUntil.isEmpty()) { s.countedUntil = nowS; changed = true; continue }
            if (s.countedUntil >= nowS) continue
            val evs = eventsBetween(tid, parseDT(s.countedUntil).minusDays(1), at)
            val n0 = if (s.lessonsPer != 0) s.lessonsPer else 8
            for (e in evs) {
                if (e.kind != "lecture" || db.eventStudents.none { it.eventId == e.id && it.studentId == s.id }) continue
                val end = isoMin(endOf(e.start, e.duration))
                if (end > s.countedUntil && end <= nowS) {
                    val key = occKey(e.id, e.start.substring(0, 10))
                    if (e.cancelled) { s.skippedKeys = keep(s.skippedKeys + key); continue }
                    s.countedKeys = keep(s.countedKeys + key)
                    s.lessonCount += 1
                    if (s.payType == "prepaid" && s.lessonCount >= n0) { s.lessonCount = 0; s.lessonsPaid = 0; s.countedKeys = mutableListOf() }  // new unpaid cycle
                    else if (s.lessonCount >= n0) s.lessonsPaid = 0                                                                                     // postpaid: next payment due again
                }
            }
            s.countedUntil = nowS; changed = true
        }
        if (changed) save()
    }

    private fun checkStudent(d: StudentInput) {
        if (d.name.trim().isEmpty()) fail(400, "اسم الطالب مطلوب")
        if (d.payType !in listOf("prepaid", "postpaid")) fail(400, "نوع الدفع غير صحيح")
        if (d.calc !in listOf("monthly", "lessons")) fail(400, "طريقة الحساب غير صحيحة")
        if (d.calc == "monthly") {
            if (d.anchorKind !in listOf("first_lesson", "last_payment") || d.anchorDate.isEmpty()) fail(400, "حدد تاريخ آخر دفعة أو تاريخ أول حصة")
            try { parseDate(d.anchorDate) } catch (e: Exception) { fail(400, "التاريخ غير صحيح") }
        } else {
            if (d.lessonsPer < 1) fail(400, "عدد الحصص في الدورة غير صحيح")
            if (d.lessonCount < 0) fail(400, "رقم الحصة الحالية غير صحيح")
        }
    }

    private fun applyFields(s: Student, d: StudentInput) {
        val calc = if (d.calc == "lessons") "lessons" else "monthly"
        s.name = d.name.trim(); s.age = d.age; s.qualification = d.qualification; s.address = d.address; s.phone = d.phone
        s.payType = d.payType; s.fee = d.fee; s.notes = d.notes; s.calc = calc
        s.anchorKind = if (calc == "monthly") d.anchorKind else ""; s.anchorDate = if (calc == "monthly") d.anchorDate else ""
        s.lessonsPer = if (d.lessonsPer >= 1) d.lessonsPer else 8
        s.lessonCount = if (calc == "lessons") max(0, d.lessonCount) else 0
    }

    /** derives the payment cycles from the date the teacher entered; "last payment" is stored as a real (initial) payment */
    private fun setupStudent(s: Student) {
        db.payments.removeAll { it.studentId == s.id && it.source == "initial" }
        if (s.calc == "lessons") {
            if (s.countedUntil.isEmpty()) s.countedUntil = isoMin(now())
            if (s.payType == "prepaid" && s.lessonCount >= s.lessonsPer) { s.lessonCount = 0; s.countedKeys = mutableListOf(); s.lessonsPaid = 0 }  // a full period typed in = new cycle
            else s.lessonsPaid = if (s.lessonCount >= s.lessonsPer) 0 else s.lessonsPaid
            return
        }
        val a = parseDate(s.anchorDate); var initial: String? = null
        if (s.anchorKind == "first_lesson") { s.cycleYm = ym(a); s.cycleDay = a.dayOfMonth; s.startDate = s.anchorDate }
        else if (s.payType == "prepaid") { s.cycleYm = ym(a); s.cycleDay = a.dayOfMonth; initial = ym(a) }
        else { val pm = a.withDayOfMonth(1).minusMonths(1); s.cycleYm = ym(pm); s.cycleDay = a.dayOfMonth; initial = ym(pm) }
        if (initial != null && db.payments.none { it.studentId == s.id && it.month == initial })
            db.payments.add(Payment(db.nextId("payments"), s.id, initial, s.fee, s.anchorDate, 0, "initial"))
    }

    fun createStudent(tid: Int, d: StudentInput) {
        teacher(tid); checkStudent(d)
        val st = Student(db.nextId("students"), tid, d.name.trim(), createdAt = isoDate(today()))
        applyFields(st, d); db.students.add(st); setupStudent(st); save()
    }

    fun updateStudent(tid: Int, sid: Int, d: StudentInput) {
        ownStudent(sid, tid); checkStudent(d)
        val st = db.students.first { it.id == sid }; val wasLessons = st.calc == "lessons"; val prevName = st.name
        applyFields(st, d)
        if (st.calc == "lessons" && !wasLessons) st.countedUntil = isoMin(now())
        if (st.name != prevName) { // single-student lectures titled with his old name follow the new name (empty title = the student's name)
            val mine = db.eventStudents.filter { it.studentId == sid }.map { it.eventId }.toSet()
            db.events.forEach { e -> if (mine.contains(e.id) && e.title == prevName && db.eventStudents.count { it.eventId == e.id } == 1) e.title = "" }
        }
        setupStudent(st); save()
    }

    private fun delStudent(sid: Int) {
        db.payments.removeAll { it.studentId == sid }
        db.eventStudents.removeAll { it.studentId == sid }
        db.students.removeAll { it.id == sid }
    }

    fun deleteStudent(tid: Int, sid: Int) { ownStudent(sid, tid); delStudent(sid); save() }

    /** pays the current due cycle (or the lessons period). amount = null -> the student's fee. */
    fun payStudent(tid: Int, sid: Int, amount: Double? = null): String {
        ownStudent(sid, tid)
        val s = studentsWithStatus(tid, sid)[0]
        if (s.status == "paid") fail(400, "تم الدفع بالفعل")
        val amt = amount ?: s.s.fee
        if (s.s.calc == "lessons") { // status becomes "paid" immediately, whatever the counter says
            val st = db.students.first { it.id == sid }; val id = db.nextId("payments")
            db.payments.add(Payment(id, sid, "L$id", amt, isoDate(today()), st.lessonsPer, ""))
            // postpaid: the payment covers one cycle -> take it off the counter. prepaid: the counter stays (position in the cycle).
            if (st.payType != "prepaid") st.lessonCount = max(0, st.lessonCount - st.lessonsPer)
            st.lessonsPaid = 1
        } else if (db.payments.none { it.studentId == sid && it.month == s.info.payMonth })
            db.payments.add(Payment(db.nextId("payments"), sid, s.info.payMonth, amt, isoDate(today()), 0, ""))
        save(); return s.info.payMonth
    }

    fun studentPayments(tid: Int, sid: Int): List<PaymentRow> {
        ownStudent(sid, tid)
        return db.payments.filter { it.studentId == sid }.sortedWith(compareByDescending<Payment> { it.paidDate }.thenByDescending { it.id })
            .map { PaymentRow(it.month, it.amount, it.paidDate, it.lessons) }
    }

    /* ---------- events ---------- */
    fun occKey(eid: Int, day: String) = "$eid|$day"
    private fun keep(a: List<String>): MutableList<String> = (if (a.size > 300) a.takeLast(300) else a).toMutableList()

    private fun expand(rows: List<Event>, frm: LocalDateTime, to: LocalDateTime): List<Pair<Event, Pair<String, Boolean>>> {
        val out = mutableListOf<Pair<Event, Pair<String, Boolean>>>()
        val cx = db.eventCancels.map { occKey(it.eventId, it.day) }.toSet()
        for (r in rows) {
            val s = parseDT(r.start)
            if (r.repeat != "weekly") { if (!frm.isAfter(s) && s.isBefore(to)) out.add(r to (r.start to cx.contains(occKey(r.id, r.start.substring(0, 10))))); continue }
            val skip = db.eventExceptions.filter { it.eventId == r.id }.map { it.day }.toSet()
            val until = if (r.repeatUntil.isNotEmpty()) parseDate(r.repeatUntil) else null
            if (r.repeatDays.isNotEmpty()) { // weekly on chosen weekdays, same time
                val days = r.repeatDays.toSet()
                var dd = if (frm.toLocalDate() > s.toLocalDate()) frm.toLocalDate() else s.toLocalDate()
                while (true) {
                    if (until != null && dd > until) break
                    val occ = dd.atTime(s.hour, s.minute)
                    if (!occ.isBefore(to)) break
                    if (days.contains(jsDow(dd)) && !occ.isBefore(frm) && !skip.contains(isoDate(dd))) out.add(r to (isoMin(occ) to cx.contains(occKey(r.id, isoDate(dd)))))
                    dd = dd.plusDays(1)
                }
                continue
            }
            var k = if (frm.toLocalDate() <= s.toLocalDate()) 0L else ceil(dayDiff(frm.toLocalDate(), s.toLocalDate()) / 7.0).toLong()
            while (true) {
                val occ = s.plusDays(7 * k)
                if (!occ.isBefore(to) || (until != null && occ.toLocalDate() > until)) break
                if (!occ.isBefore(frm) && !skip.contains(isoDate(occ.toLocalDate()))) out.add(r to (isoMin(occ) to cx.contains(occKey(r.id, isoDate(occ.toLocalDate())))))
                k++
            }
        }
        return out
    }

    /** occurrences between two moments. Each item = the event with its own start (occurrence) and cancelled flag. */
    class Occ(val e: Event, val start: String, val cancelled: Boolean) {
        val id get() = e.id
        val kind get() = e.kind
        val duration get() = e.duration
    }

    fun eventsBetween(tid: Int, frm: LocalDateTime, to: LocalDateTime): List<Occ> {
        val f = isoMin(frm); val t = isoMin(to); val fd = isoDate(frm.toLocalDate())
        val rows = db.events.filter { e -> e.teacherId == tid && (
            (e.repeat != "weekly" && e.start >= f && e.start < t) ||
            (e.repeat == "weekly" && e.start < t && (e.repeatUntil.isEmpty() || e.repeatUntil >= fd))) }
        return expand(rows, frm, to).map { Occ(it.first, it.second.first, it.second.second) }.sortedBy { it.start }
    }

    private fun outOf(o: Occ) = EventOut(o.e, o.start, o.cancelled,
        db.eventStudents.filter { it.eventId == o.e.id }.mapNotNull { x -> db.students.find { it.id == x.studentId } }.map { IdName(it.id, it.name) })

    fun events(tid: Int, frm: LocalDateTime, to: LocalDateTime): List<EventOut> = eventsBetween(tid, frm, to).map(::outOf)

    fun studentLectures(tid: Int, sid: Int): List<EventOut> {
        ownStudent(sid, tid)
        return lecturesOf(tid, sid).map { outOf(Occ(it, it.start, false)) }
    }

    fun eventById(tid: Int, eid: Int, occ: String? = null): EventOut {
        val e = ownEvent(eid, tid)
        val start = if (occ != null && occ.isNotEmpty()) occ + e.start.substring(10) else e.start
        val cancelled = db.eventCancels.any { it.eventId == eid && it.day == start.substring(0, 10) }
        return outOf(Occ(e, start, cancelled))
    }

    private fun saveEvent(eid: Int?, d: EventInput, tid: Int): Int {
        var start = d.start
        if (d.kind !in listOf("lecture", "busy") || d.repeat !in listOf("none", "weekly")) fail(400, "بيانات الموعد غير صحيحة")
        try { parseDT(start); if (d.repeatUntil.isNotEmpty()) parseDate(d.repeatUntil) } catch (e: Exception) { fail(400, "الموعد غير صحيح") }
        if (d.duration < 5) fail(400, "المدة غير صحيحة")
        val repeatUntil = if (d.repeat == "none") "" else d.repeatUntil
        // weekly on chosen weekdays: 0 = Sunday .. 6 = Saturday. No days = every 7 days from the start date.
        var days = listOf<Int>()
        if (d.repeat == "weekly" && !d.repeatDays.isNullOrEmpty()) {
            if (!d.repeatDays.all { it in 0..6 }) fail(400, "بيانات الموعد غير صحيحة")
            days = d.repeatDays.toSet().sorted()
            val s0 = parseDT(start); var k = 0L
            while (!days.contains(jsDow(s0.toLocalDate().plusDays(k)))) k++
            if (k > 0) start = isoMin(s0.plusDays(k))    // the first lecture must be a real occurrence
        }
        var ids = db.students.filter { it.teacherId == tid && d.studentIds.contains(it.id) }.map { it.id }
        var link = d.link
        if (d.kind == "busy") { ids = emptyList(); link = "" }
        val location = if (d.kind == "busy") "" else d.location
        val id: Int
        if (eid == null) {
            id = db.nextId("events")
            db.events.add(Event(id, tid, d.kind, d.title, location, start, d.duration, link, d.reminder, d.repeat, repeatUntil, days.toMutableList()))
        } else {
            id = eid
            val row = db.events.first { it.id == eid }
            val oldDay = row.start.substring(0, 10); val oldRep = row.repeat; val oldDays = row.repeatDays.toList()
            row.kind = d.kind; row.title = d.title; row.location = location; row.start = start; row.duration = d.duration; row.link = link
            row.reminder = d.reminder; row.repeat = d.repeat; row.repeatUntil = repeatUntil; row.repeatDays = days.toMutableList()
            if (row.start.substring(0, 10) != oldDay || row.repeat != oldRep || row.repeatDays != oldDays) db.eventCancels.removeAll { it.eventId == eid }
            db.eventStudents.removeAll { it.eventId == eid }
            db.eventExceptions.removeAll { it.eventId == eid }
        }
        ids.forEach { db.eventStudents.add(EventStudent(id, it)) }
        return id
    }

    private fun ownEvent(eid: Int, tid: Int): Event = db.events.find { it.id == eid && it.teacherId == tid } ?: fail(404, "الموعد غير موجود")

    fun createEvent(tid: Int, d: EventInput) { saveEvent(null, d, tid); save() }

    fun editEvent(tid: Int, eid: Int, d: EventInput, occ: String) {
        val row = ownEvent(eid, tid)
        if (occ.isNotEmpty() && row.repeat == "weekly" && occ > row.start.substring(0, 10)) {
            // edit "this and following": close the old series the day before, start a new one
            row.repeatUntil = isoDate(parseDate(occ).plusDays(if (row.repeatDays.isNotEmpty()) -1 else -7))
            val nid = saveEvent(null, d, tid)
            val moved = db.eventCancels.filter { it.eventId == eid && it.day >= occ }
            db.eventCancels.removeAll(moved.toSet())
            if (d.start.substring(0, 10) == occ) moved.forEach { db.eventCancels.add(EventDay(nid, it.day)) }
        } else saveEvent(eid, d, tid)
        save()
    }

    /** scope: "one" (this occurrence only, weekly events) or "all" */
    fun deleteEvent(tid: Int, eid: Int, occ: String, scope: String) {
        val row = ownEvent(eid, tid)
        if (scope == "one" && occ.isNotEmpty() && row.repeat == "weekly") {
            if (db.eventExceptions.none { it.eventId == eid && it.day == occ }) db.eventExceptions.add(EventDay(eid, occ))
            db.eventCancels.removeAll { it.eventId == eid && it.day == occ }
        } else {
            db.eventStudents.removeAll { it.eventId == eid }; db.eventExceptions.removeAll { it.eventId == eid }
            db.eventCancels.removeAll { it.eventId == eid }; db.events.removeAll { it.id == eid }
        }
        save()
    }

    /* ---------- cancel / restore one lecture (one occurrence only) ---------- */
    private fun cancelEffect(e: Event, day: String, on: Boolean) {
        val key = occKey(e.id, day)
        for (x in db.eventStudents) {
            if (x.eventId != e.id) continue
            val s = db.students.find { it.id == x.studentId } ?: continue
            val from = if (on) s.countedKeys else s.skippedKeys
            if (s.calc != "lessons" || !from.contains(key)) continue
            if (on) { s.countedKeys = s.countedKeys.filter { it != key }.toMutableList(); s.skippedKeys = keep(s.skippedKeys + key) }
            else { s.skippedKeys = s.skippedKeys.filter { it != key }.toMutableList(); s.countedKeys = keep(s.countedKeys + key) }
            s.lessonCount = max(0, s.lessonCount + if (on) -1 else 1)
        }
    }

    private fun setCancel(tid: Int, eid: Int, dayIn: String, on: Boolean): Boolean {
        val e = ownEvent(eid, tid)
        if (e.kind != "lecture") fail(400, "يمكن إلغاء الحصص فقط")
        val first = e.start.substring(0, 10); val day = dayIn.ifEmpty { first }
        val k: Long; val dayD: LocalDate
        try { dayD = parseDate(day); k = dayDiff(dayD, parseDT(e.start).toLocalDate()) } catch (x: Exception) { fail(400, "التاريخ غير صحيح") }
        val valid = if (e.repeat == "weekly")
            k >= 0 && (if (e.repeatDays.isNotEmpty()) e.repeatDays.contains(jsDow(dayD)) else k % 7 == 0L) &&
                (e.repeatUntil.isEmpty() || day <= e.repeatUntil) && db.eventExceptions.none { it.eventId == eid && it.day == day }
        else day == first
        if (!valid) fail(404, "الموعد غير موجود")
        val has = db.eventCancels.any { it.eventId == eid && it.day == day }
        if (on == has) return false
        if (on) db.eventCancels.add(EventDay(eid, day)) else db.eventCancels.removeAll { it.eventId == eid && it.day == day }
        cancelEffect(e, day, on)
        return true
    }

    fun cancelOne(tid: Int, eid: Int, occ: String, on: Boolean) { setCancel(tid, eid, occ, on); save() }

    /** one tap: cancel every lecture of a day that has not finished yet (undo = restore all cancelled ones of that day) */
    fun cancelDay(tid: Int, dayStr: String, undo: Boolean): Int {
        val a = try { parseDate(dayStr) } catch (e: Exception) { fail(400, "تاريخ غير صحيح") }
        val nowS = isoMin(now()); var n = 0
        for (o in eventsBetween(tid, a.atStartOfDay(), a.plusDays(1).atStartOfDay())) {
            if (o.kind != "lecture") continue
            if (!undo && isoMin(endOf(o.start, o.duration)) <= nowS) continue   // already finished
            if (setCancel(tid, o.id, o.start.substring(0, 10), !undo)) n++
        }
        save(); return n
    }

    /* ---------- fixed meeting links ---------- */
    private fun cleanUrl(u: String): String { val x = u.trim(); return if (x.isNotEmpty() && !Regex("^[a-z][a-z0-9+.-]*:", RegexOption.IGNORE_CASE).containsMatchIn(x)) "https://$x" else x }
    private val URL_RE = Regex("^https?://\\S+$", RegexOption.IGNORE_CASE)

    private fun checkLink(name0: String, url0: String, tid: Int, exceptId: Int?): Pair<String, String> {
        val name = name0.trim(); val url = cleanUrl(url0)
        if (name.isEmpty()) fail(400, "اسم الرابط مطلوب")
        if (name.length > 60) fail(400, "اسم الرابط 60 حرفاً كحد أقصى")
        if (!URL_RE.matches(url) || url.length > 500) fail(400, "الرابط غير صحيح، يجب أن يبدأ بـ https://")
        if (db.links.any { it.teacherId == tid && it.name == name && it.id != exceptId }) fail(400, "يوجد رابط بنفس الاسم")
        return name to url
    }

    fun links(tid: Int): List<SavedLink> = db.links.filter { it.teacherId == tid }.sortedBy { it.id }
    fun addLink(tid: Int, name: String, url: String) { val (n, u) = checkLink(name, url, tid, null); db.links.add(SavedLink(db.nextId("links"), tid, n, u)); save() }
    fun updateLink(tid: Int, id: Int, name: String, url: String) {
        val l = db.links.find { it.id == id && it.teacherId == tid } ?: fail(404, "الرابط غير موجود")
        val (n, u) = checkLink(name, url, tid, l.id); l.name = n; l.url = u; save()
    }
    fun deleteLink(tid: Int, id: Int) { db.links.removeAll { it.id == id && it.teacherId == tid }; save() }

    /* ---------- settings / locations / notifications ---------- */
    fun settings(tid: Int): Settings = db.settings.find { it.teacherId == tid } ?: Settings(tid, 15, "")
    fun setDefaultReminder(tid: Int, minutes: Int) {
        val r = db.settings.find { it.teacherId == tid }
        if (r != null) r.defaultReminder = minutes else db.settings.add(Settings(tid, minutes, "")); save()
    }

    fun locations(tid: Int): List<Location> = db.locations.filter { it.teacherId == tid }.sortedBy { it.id }
    fun addLocation(tid: Int, name: String) {
        val n = name.trim(); if (n.isEmpty()) fail(400, "الاسم مطلوب")
        if (db.locations.any { it.teacherId == tid && it.name == n }) fail(400, "الخيار موجود بالفعل")
        db.locations.add(Location(db.nextId("locations"), tid, n)); save()
    }
    fun renameLocation(tid: Int, id: Int, name: String) {
        val l = db.locations.find { it.id == id && it.teacherId == tid } ?: fail(404, "الخيار غير موجود")
        val n = name.trim(); if (n.isEmpty()) fail(400, "الاسم مطلوب")
        if (db.locations.any { it.teacherId == tid && it.name == n && it.id != l.id }) fail(400, "الخيار موجود بالفعل")
        db.events.forEach { e -> if (e.teacherId == tid && e.location == l.name) e.location = n }
        l.name = n; save()
    }
    fun deleteLocation(tid: Int, id: Int) { db.locations.removeAll { it.id == id && it.teacherId == tid }; save() }

    /** upcoming = lectures whose reminder window is open (up to 2 hours ahead) plus the ones that started in the last 2 minutes ("Now") */
    fun notifications(tid: Int): Notifications {
        val studs = studentsWithStatus(tid); val n = now(); val upcoming = mutableListOf<Pair<EventOut, Int>>()
        val evs = events(tid, n.minusMinutes(2), n.plusHours(3)).filter { it.e.reminder > 0 && !it.cancelled }
        for (e in evs) {
            val mins = ceil((java.time.Duration.between(n, parseDT(e.start)).toMillis()) / 60000.0).toInt()
            if (mins <= e.e.reminder) upcoming.add(e to mins)
        }
        return Notifications(studs.filter { it.status == "late" }, studs.filter { it.status == "due" }, upcoming)
    }

    /* ---------- backup data (encrypted by the caller with Crypto) ---------- */
    fun keyRec(tid: Int): KeyRec? = db.keys[tid]
    fun setBackupPassword(tid: Int, pw: String) {
        if (pw.length < 8) fail(400, "كلمة السر 8 أحرف على الأقل")
        db.keys[tid] = Crypto.newKey(pw); save()
    }

    fun exportData(tid: Int): JSONObject {
        val t = teacher(tid)
        val mine = db.students.filter { it.teacherId == tid }
        val o = JSONObject()
        o.put("version", 2).put("exported_at", isoMin(now()) + ":00")
        o.put("profile", JSONObject().put("name", t.name).put("subject", t.subject).put("phone", t.phone))
        o.put("settings", JSONArray().also { a -> db.settings.filter { it.teacherId == tid }.forEach { a.put(JSONObject().put("default_reminder", it.defaultReminder).put("permanent_link", it.permanentLink)) } })
        o.put("locations", JSONArray().also { a -> locations(tid).forEach { a.put(it.name) } })
        o.put("links", JSONArray().also { a -> links(tid).forEach { a.put(JSONObject().put("name", it.name).put("url", it.url)) } })
        o.put("students", JSONArray().also { a -> mine.forEach { a.put(DbJson.studentJson(it)) } })
        val ids = mine.map { it.id }.toSet()
        o.put("payments", JSONArray().also { a -> db.payments.filter { ids.contains(it.studentId) }.forEach {
            a.put(JSONObject().put("student_id", it.studentId).put("month", it.month).put("amount", it.amount).put("paid_date", it.paidDate).put("lessons", it.lessons).put("source", it.source)) } })
        o.put("events", JSONArray().also { a -> db.events.filter { it.teacherId == tid }.forEach { e ->
            a.put(DbJson.eventJson(e)
                .put("student_ids", JSONArray(db.eventStudents.filter { it.eventId == e.id }.map { it.studentId }))
                .put("cancelled_days", JSONArray(db.eventCancels.filter { it.eventId == e.id }.map { it.day }))
                .put("exceptions", JSONArray(db.eventExceptions.filter { it.eventId == e.id }.map { it.day }))) } })
        return o
    }

    fun importData(tid: Int, d: JSONObject) {
        val snapshot = DbJson.toJson(db)
        try {
            db.students.filter { it.teacherId == tid }.map { it.id }.forEach(::delStudent)
            db.events.filter { it.teacherId == tid }.map { it.id }.forEach { deleteEventRaw(it) }
            db.locations.removeAll { it.teacherId == tid }
            val smap = mutableMapOf<Int, Int>()
            val sa = d.getJSONArray("students")
            for (i in 0 until sa.length()) {
                val o = sa.getJSONObject(i)
                val old = DbJson.studentFrom(o)
                if (old.name.isEmpty()) throw IllegalStateException("bad")
                val id = db.nextId("students"); smap[o.optInt("id")] = id
                old.id = id; old.teacherId = tid; old.countedKeys = mutableListOf(); old.skippedKeys = mutableListOf()
                if (old.createdAt.isEmpty()) old.createdAt = isoDate(today())
                db.students.add(old)
            }
            val pa = d.getJSONArray("payments")
            for (i in 0 until pa.length()) {
                val p = pa.getJSONObject(i); val sid = smap[p.optInt("student_id")] ?: continue
                val month = p.optString("month")
                if (db.payments.none { it.studentId == sid && it.month == month })
                    db.payments.add(Payment(db.nextId("payments"), sid, month, p.optDouble("amount", 0.0), p.optString("paid_date"), p.optInt("lessons"), p.optString("source")))
            }
            val ea = d.getJSONArray("events")
            for (i in 0 until ea.length()) {
                val e = ea.getJSONObject(i)
                if (!e.has("kind") || !e.has("start")) throw IllegalStateException("bad")
                val id = db.nextId("events"); val oldFmt = !e.has("location")   // made before v2: the title held the place
                val kind = e.getString("kind"); val title = e.optString("title")
                val loc = if (oldFmt) (if (kind == "lecture") (if (title == "اونلاين") "أونلاين" else title) else "") else e.optString("location")
                val days = mutableListOf<Int>(); e.optJSONArray("repeat_days")?.let { a -> for (j in 0 until a.length()) { val n = a.optInt(j, -1); if (n in 0..6) days.add(n) } }
                db.events.add(Event(id, tid, kind, if (oldFmt && kind == "lecture") "" else title, loc, e.getString("start"), if (e.has("duration")) e.optInt("duration") else 60,
                    e.optString("link"), if (e.has("reminder")) e.optInt("reminder") else 15, e.optString("repeat", "none").ifEmpty { "none" }, e.optString("repeat_until"), days))
                e.optJSONArray("student_ids")?.let { a -> for (j in 0 until a.length()) { val ns = smap[a.optInt(j)]; if (ns != null && db.eventStudents.none { it.eventId == id && it.studentId == ns }) db.eventStudents.add(EventStudent(id, ns)) } }
                e.optJSONArray("exceptions")?.let { a -> for (j in 0 until a.length()) { val day = a.optString(j); if (db.eventExceptions.none { it.eventId == id && it.day == day }) db.eventExceptions.add(EventDay(id, day)) } }
                e.optJSONArray("cancelled_days")?.let { a -> for (j in 0 until a.length()) { val day = a.optString(j); if (db.eventCancels.none { it.eventId == id && it.day == day }) db.eventCancels.add(EventDay(id, day)) } }
            }
            d.optJSONArray("locations")?.let { a -> for (j in 0 until a.length()) { val n = a.optString(j); if (db.locations.none { it.teacherId == tid && it.name == n }) db.locations.add(Location(db.nextId("locations"), tid, n)) } }
            val st = d.optJSONArray("settings")?.optJSONObject(0)
            if (st != null) setDefaultReminderRaw(tid, st.optInt("default_reminder", 15))
            db.links.removeAll { it.teacherId == tid }
            fun addLinkRaw(name: String, url: String) {
                val n = name.trim().take(60); val u = cleanUrl(url)
                if (n.isNotEmpty() && URL_RE.matches(u) && db.links.none { it.teacherId == tid && it.name == n }) db.links.add(SavedLink(db.nextId("links"), tid, n, u))
            }
            val la = d.optJSONArray("links")
            if (la != null) { for (j in 0 until la.length()) { val l = la.optJSONObject(j); if (l != null) addLinkRaw(l.optString("name"), l.optString("url")) } }
            else if (st != null && st.optString("permanent_link").isNotEmpty()) addLinkRaw("الرابط الثابت", st.optString("permanent_link"))
            db.settings.find { it.teacherId == tid }?.permanentLink = ""
            d.optJSONObject("profile")?.let { pr -> val t = teacher(tid); if (pr.optString("name").isNotEmpty()) { t.name = pr.optString("name"); t.subject = pr.optString("subject"); t.phone = pr.optString("phone") } }
        } catch (e: Exception) { db = DbJson.fromJson(snapshot); throw e }
    }

    private fun deleteEventRaw(eid: Int) {
        db.eventStudents.removeAll { it.eventId == eid }; db.eventExceptions.removeAll { it.eventId == eid }
        db.eventCancels.removeAll { it.eventId == eid }; db.events.removeAll { it.id == eid }
    }
    private fun setDefaultReminderRaw(tid: Int, m: Int) { val r = db.settings.find { it.teacherId == tid }; if (r != null) r.defaultReminder = m else db.settings.add(Settings(tid, m, "")) }

    /* ---------- Google Drive backup bookkeeping (the network part lives in data/BackupService) ---------- */
    class BackupInfo(val canBackup: Boolean, val hasKey: Boolean, val auto: Boolean, val last: String, val error: String, val hour: Int)

    fun backupStatus(tid: Int): BackupInfo { val t = teacher(tid); return BackupInfo(t.googleSub.isNotEmpty() && t.driveOk != 0, keyRec(tid) != null, t.autoBackup != 0, t.lastBackup, t.backupError, BACKUP_HOUR) }

    /** the ENCRYPTED backup file text; plain data never leaves the phone */
    fun backupPayload(tid: Int): String {
        val t = teacher(tid)
        if (t.googleSub.isEmpty() || t.driveOk == 0) fail(400, "لا يوجد تصريح Google. سجّل الخروج ثم ادخل بحساب Google مرة أخرى.")
        val rec = keyRec(tid) ?: fail(400, "عيّن كلمة سر للنسخة الاحتياطية أولاً (تُستخدم لتشفير الملف قبل رفعه)", "NO_KEY")
        return Crypto.encryptWith(rec, exportData(tid).toString())
    }

    fun markBackup(tid: Int, time: String) { val t = teacher(tid); t.lastBackup = time; t.backupError = ""; save() }
    fun markBackupError(tid: Int, msg: String) { teacher(tid).backupError = msg.take(200); save() }

    fun setAutoBackup(tid: Int, on: Boolean) {
        val t = teacher(tid)
        t.autoBackup = if (on) 1 else 0
        if (on && keyRec(tid) == null) { t.autoBackup = 0; fail(400, "عيّن كلمة سر للنسخة الاحتياطية أولاً", "NO_KEY") }
        if (on) db.autoTid = tid else if (db.autoTid == tid) db.autoTid = 0
        save()
    }

    /** encrypted snapshot for the nightly worker (null = nothing may be uploaded: no auto backup or no password) */
    fun snapshotText(): String? {
        val tid = db.autoTid; val rec = db.keys[tid] ?: return null
        val t = db.teachers.find { it.id == tid && it.autoBackup != 0 } ?: return null
        return Crypto.encryptWith(rec, exportData(t.id).toString())
    }

    /** merges what the background worker wrote (last upload time / error) into the teacher record */
    fun mergeWorkerStatus(last: String, error: String) {
        val tid = db.autoTid; if (tid == 0) return
        val t = db.teachers.find { it.id == tid } ?: return
        if (last.isNotEmpty() && last > t.lastBackup) { t.lastBackup = last; t.backupError = ""; save() }
        if (error.isNotEmpty() && error != t.backupError && (last.isEmpty() || last <= t.lastBackup)) { t.backupError = error; save() }
    }

    /** in-app catch-up (the nightly job may not have run: phone off, battery saver ...): one attempt per day after BACKUP_HOUR */
    fun autoBackupDue(): Teacher? {
        val tid = db.autoTid; val t = if (tid != 0) db.teachers.find { it.id == tid } else null
        if (t == null || t.autoBackup == 0 || t.driveOk == 0 || keyRec(t.id) == null) return null
        val n = now()
        if (n.hour < BACKUP_HOUR || t.lastBackup.take(10) == isoDate(n.toLocalDate()) || db.tried == isoDate(n.toLocalDate())) return null
        db.tried = isoDate(n.toLocalDate()); save(); return t
    }

    fun nowStamp(): String = isoMin(now())

    /** Restores a decrypted/plain backup JSON text. `rec` = key to keep encrypting future backups with (null for plain backups). */
    fun restoreBackupText(tid: Int, envelopeText: String, password: String?): Boolean {
        val env = try { JSONObject(envelopeText) } catch (e: Exception) { fail(400, "ملف النسخة الاحتياطية غير صالح") }
        var data = env; var rec: KeyRec? = null
        if (env.has("enc")) {
            if (password.isNullOrEmpty()) fail(400, "أدخل كلمة سر النسخة الاحتياطية", "NEED_PASSWORD")
            val d = Crypto.decryptEnvelope(env, password); rec = d.rec
            data = try { JSONObject(d.text) } catch (e: Exception) { fail(400, "ملف النسخة الاحتياطية غير صالح") }
        }
        try {
            if (data.optInt("version") !in listOf(1, 2)) throw IllegalStateException("v")
            importData(tid, data)
        } catch (e: ApiError) { throw e } catch (e: Exception) { fail(400, "ملف النسخة الاحتياطية غير صالح") }
        if (rec != null) db.keys[tid] = rec
        save(); return true
    }
}
