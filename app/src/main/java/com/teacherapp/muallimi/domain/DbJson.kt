package com.teacherapp.muallimi.domain

import org.json.JSONArray
import org.json.JSONObject

/* JSON (de)serialisation of the database. Same keys as the JS version's localStorage document. */
object DbJson {
    private fun JSONObject.str(k: String, d: String = ""): String = if (isNull(k)) d else optString(k, d)
    private fun JSONObject.int(k: String, d: Int = 0): Int = if (isNull(k)) d else optDouble(k, d.toDouble()).toInt()
    private fun JSONObject.dbl(k: String, d: Double = 0.0): Double = if (isNull(k)) d else optDouble(k, d)
    private fun strList(a: JSONArray?): MutableList<String> = MutableList(a?.length() ?: 0) { a!!.optString(it) }
    private fun intList(a: JSONArray?): MutableList<Int> = MutableList(a?.length() ?: 0) { a!!.optInt(it) }
    private fun arr(l: List<*>) = JSONArray().also { a -> l.forEach { a.put(it) } }

    /* ----- single rows (also used by the backup export / import) ----- */
    fun studentJson(s: Student) = JSONObject()
        .put("id", s.id).put("teacher_id", s.teacherId).put("name", s.name)
        .put("age", s.age ?: JSONObject.NULL).put("qualification", s.qualification).put("address", s.address).put("phone", s.phone)
        .put("pay_type", s.payType).put("fee", s.fee).put("notes", s.notes).put("calc", s.calc)
        .put("anchor_kind", s.anchorKind).put("anchor_date", s.anchorDate).put("cycle_ym", s.cycleYm).put("cycle_day", s.cycleDay)
        .put("lessons_per", s.lessonsPer).put("lesson_count", s.lessonCount).put("lessons_paid", s.lessonsPaid)
        .put("counted_until", s.countedUntil).put("counted_keys", arr(s.countedKeys)).put("skipped_keys", arr(s.skippedKeys))
        .put("parent_name", s.parentName).put("parent_phone", s.parentPhone).put("start_date", s.startDate).put("created_at", s.createdAt)

    fun studentFrom(o: JSONObject) = Student(
        id = o.int("id"), teacherId = o.int("teacher_id"), name = o.str("name"),
        age = if (o.isNull("age")) null else o.int("age"),
        qualification = o.str("qualification"), address = o.str("address"),
        phone = o.str("phone").ifEmpty { o.str("parent_phone") },
        payType = o.str("pay_type", "prepaid").ifEmpty { "prepaid" }, fee = o.dbl("fee"), notes = o.str("notes"),
        calc = o.str("calc", "monthly").ifEmpty { "monthly" },
        anchorKind = o.str("anchor_kind"), anchorDate = o.str("anchor_date"), cycleYm = o.str("cycle_ym"), cycleDay = o.int("cycle_day"),
        lessonsPer = o.int("lessons_per", 8), lessonCount = o.int("lesson_count"), lessonsPaid = o.int("lessons_paid"),
        countedUntil = o.str("counted_until"), countedKeys = strList(o.optJSONArray("counted_keys")), skippedKeys = strList(o.optJSONArray("skipped_keys")),
        parentName = o.str("parent_name"), parentPhone = o.str("parent_phone"), startDate = o.str("start_date"), createdAt = o.str("created_at")
    )

    fun eventJson(e: Event) = JSONObject()
        .put("id", e.id).put("teacher_id", e.teacherId).put("kind", e.kind).put("title", e.title).put("location", e.location)
        .put("start", e.start).put("duration", e.duration).put("link", e.link).put("reminder", e.reminder)
        .put("repeat", e.repeat).put("repeat_until", e.repeatUntil).put("repeat_days", arr(e.repeatDays))

    fun paymentJson(p: Payment) = JSONObject()
        .put("id", p.id).put("student_id", p.studentId).put("month", p.month).put("amount", p.amount)
        .put("paid_date", p.paidDate).put("lessons", p.lessons).put("source", p.source)

    /* ----- whole database ----- */
    fun toJson(db: Db): String {
        val o = JSONObject()
        o.put("seq", JSONObject(db.seq as Map<*, *>))
        val meta = JSONObject().put("ver", db.ver).put("links_ver", db.linksVer).put("tried", db.tried)
        if (db.autoTid != 0) meta.put("auto_tid", db.autoTid)
        val keys = JSONObject(); db.keys.forEach { (t, k) -> keys.put(t.toString(), JSONObject().put("salt", k.salt).put("iter", k.iter).put("key", k.key)) }
        meta.put("keys", keys); o.put("meta", meta)
        o.put("teachers", JSONArray().also { a -> db.teachers.forEach { t -> a.put(JSONObject()
            .put("id", t.id).put("username", t.username).put("password_hash", t.passwordHash).put("salt", t.salt).put("name", t.name)
            .put("subject", t.subject).put("phone", t.phone).put("email", t.email).put("google_sub", t.googleSub)
            .put("drive_ok", t.driveOk).put("auto_backup", t.autoBackup).put("last_backup", t.lastBackup).put("backup_error", t.backupError)) } })
        o.put("students", JSONArray().also { a -> db.students.forEach { a.put(studentJson(it)) } })
        o.put("payments", JSONArray().also { a -> db.payments.forEach { a.put(paymentJson(it)) } })
        o.put("events", JSONArray().also { a -> db.events.forEach { a.put(eventJson(it)) } })
        o.put("event_students", JSONArray().also { a -> db.eventStudents.forEach { a.put(JSONObject().put("event_id", it.eventId).put("student_id", it.studentId)) } })
        o.put("event_exceptions", JSONArray().also { a -> db.eventExceptions.forEach { a.put(JSONObject().put("event_id", it.eventId).put("day", it.day)) } })
        o.put("event_cancels", JSONArray().also { a -> db.eventCancels.forEach { a.put(JSONObject().put("event_id", it.eventId).put("day", it.day)) } })
        o.put("locations", JSONArray().also { a -> db.locations.forEach { a.put(JSONObject().put("id", it.id).put("teacher_id", it.teacherId).put("name", it.name)) } })
        o.put("settings", JSONArray().also { a -> db.settings.forEach { a.put(JSONObject().put("teacher_id", it.teacherId).put("default_reminder", it.defaultReminder).put("permanent_link", it.permanentLink)) } })
        o.put("links", JSONArray().also { a -> db.links.forEach { a.put(JSONObject().put("id", it.id).put("teacher_id", it.teacherId).put("name", it.name).put("url", it.url)) } })
        return o.toString()
    }

    fun fromJson(text: String): Db {
        val db = Db(); val o = JSONObject(text)
        o.optJSONObject("seq")?.let { s -> s.keys().forEach { k -> db.seq[k] = s.optInt(k) } }
        o.optJSONObject("meta")?.let { m ->
            db.ver = m.optInt("ver"); db.linksVer = m.optInt("links_ver"); db.tried = m.optString("tried"); db.autoTid = m.optInt("auto_tid")
            m.optJSONObject("keys")?.let { k -> k.keys().forEach { t -> val r = k.getJSONObject(t); db.keys[t.toInt()] = KeyRec(r.getString("salt"), r.getInt("iter"), r.getString("key")) } }
        }
        fun each(name: String, f: (JSONObject) -> Unit) { val a = o.optJSONArray(name) ?: return; for (i in 0 until a.length()) f(a.getJSONObject(i)) }
        each("teachers") { t -> db.teachers.add(Teacher(t.int("id"), t.str("username"), t.str("password_hash"), t.str("salt"), t.str("name"),
            t.str("subject"), t.str("phone"), t.str("email"), t.str("google_sub"), t.int("drive_ok"), t.int("auto_backup"), t.str("last_backup"), t.str("backup_error"))) }
        each("students") { db.students.add(studentFrom(it)) }
        each("payments") { p -> db.payments.add(Payment(p.int("id"), p.int("student_id"), p.str("month"), p.dbl("amount"), p.str("paid_date"), p.int("lessons"), p.str("source"))) }
        each("events") { e -> db.events.add(Event(e.int("id"), e.int("teacher_id"), e.str("kind", "lecture"), e.str("title"), e.str("location"), e.str("start"),
            e.int("duration", 30), e.str("link"), e.int("reminder", 15), e.str("repeat", "none"), e.str("repeat_until"), intList(e.optJSONArray("repeat_days")))) }
        each("event_students") { db.eventStudents.add(EventStudent(it.int("event_id"), it.int("student_id"))) }
        each("event_exceptions") { db.eventExceptions.add(EventDay(it.int("event_id"), it.str("day"))) }
        each("event_cancels") { db.eventCancels.add(EventDay(it.int("event_id"), it.str("day"))) }
        each("locations") { db.locations.add(Location(it.int("id"), it.int("teacher_id"), it.str("name"))) }
        each("settings") { db.settings.add(Settings(it.int("teacher_id"), it.int("default_reminder", 15), it.str("permanent_link"))) }
        each("links") { db.links.add(SavedLink(it.int("id"), it.int("teacher_id"), it.str("name"), it.str("url"))) }
        return db
    }
}
