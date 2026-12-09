package com.teacherapp.muallimi

import com.teacherapp.muallimi.domain.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/*
 * Differential tests: vectors.json is produced by running the ORIGINAL JavaScript logic (local-api.js)
 * (see parity/gen.js); the Kotlin port must give exactly the same answers.
 */
object ParityChecks {
    private fun d(s: String) = LocalDate.parse(s)
    private fun dt(s: String) = LocalDateTime.parse(s)

    fun monthly(v: JSONObject): Int {
        val a = v.getJSONArray("monthly"); var bad = 0
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i); val r = o.getJSONObject("r")
            val s = Student(1, 1, "x", payType = o.getString("pay"), cycleYm = o.getString("cym"), cycleDay = o.getInt("cd"))
            val paid = (0 until o.getJSONArray("paid").length()).map { o.getJSONArray("paid").getString(it) }.toSet()
            val po = o.getJSONObject("paidOn"); val paidOn = po.keys().asSequence().associateWith { po.getString(it) }
            val got = Status.monthlyStatus(s, paid, d(o.getString("today")), paidOn)
            val exp = listOf(r.getString("status"), r.getString("pay_month"), r.getString("due_date"), r.getString("cycle_start"))
            val act = listOf(got.status, got.payMonth, got.dueDate, got.cycleStart)
            if (exp != act) { bad++; if (bad <= 5) println("  MISMATCH monthly #$i ${o.getString("pay")} ${o.getString("cym")}/${o.getInt("cd")} ${o.getString("today")} paid=$paid paidOn=$paidOn expected=$exp got=$act") }
        }
        println("  monthlyStatus: ${a.length() - bad}/${a.length()} identical to the JS version")
        return bad
    }

    fun summary(v: JSONObject): Int {
        val a = v.getJSONArray("summary"); var bad = 0
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i); val db = Db()
            val sa = o.getJSONArray("students"); for (j in 0 until sa.length()) db.students.add(DbJson.studentFrom(sa.getJSONObject(j)))
            val pa = o.getJSONArray("payments")
            for (j in 0 until pa.length()) { val p = pa.getJSONObject(j); db.payments.add(Payment(p.getInt("id"), p.getInt("student_id"), p.getString("month"), p.getDouble("amount"), p.getString("paid_date"), 0, p.optString("source"))) }
            val r = o.getJSONObject("r")
            val got = Repo(db).monthSummary(99, o.getString("M"), d(o.getString("today")))
            val ok = Math.abs(got.expected - r.getDouble("expected")) < 1e-9 && Math.abs(got.collected - r.getDouble("collected")) < 1e-9 &&
                Math.abs(got.remaining - r.getDouble("remaining")) < 1e-9 && got.students == r.getInt("students") && got.paidStudents == r.getInt("paid_students")
            if (!ok) { bad++; if (bad <= 5) println("  MISMATCH summary #$i M=${o.getString("M")} expected=$r got=${got.expected}/${got.collected}/${got.remaining}/${got.students}/${got.paidStudents}") }
        }
        println("  monthSummary:  ${a.length() - bad}/${a.length()} identical to the JS version")
        return bad
    }

    fun events(v: JSONObject): Int {
        val o = v.getJSONObject("events"); val db = Db()
        val ea = o.getJSONArray("events")
        for (i in 0 until ea.length()) { val e = ea.getJSONObject(i)
            val days = mutableListOf<Int>(); e.getJSONArray("repeat_days").let { x -> for (j in 0 until x.length()) days.add(x.getInt(j)) }
            db.events.add(Event(e.getInt("id"), 99, e.getString("kind"), e.getString("title"), "", e.getString("start"), e.getInt("duration"), "", 15, e.getString("repeat"), e.getString("repeat_until"), days)) }
        o.getJSONArray("exceptions").let { x -> for (j in 0 until x.length()) db.eventExceptions.add(EventDay(x.getJSONObject(j).getInt("event_id"), x.getJSONObject(j).getString("day"))) }
        o.getJSONArray("cancels").let { x -> for (j in 0 until x.length()) db.eventCancels.add(EventDay(x.getJSONObject(j).getInt("event_id"), x.getJSONObject(j).getString("day"))) }
        val repo = Repo(db); var bad = 0; var total = 0
        val ra = o.getJSONArray("ranges")
        for (i in 0 until ra.length()) {
            val r = ra.getJSONObject(i); val exp = r.getJSONArray("res")
            val expL = (0 until exp.length()).map { exp.getJSONArray(it).let { x -> Triple(x.getInt(0), x.getString(1), x.getBoolean(2)) } }
            val got = repo.eventsBetween(99, dt(r.getString("from")), dt(r.getString("to"))).map { Triple(it.id, it.start, it.cancelled) }
            total += expL.size
            // the JS sort is by start only (stable) - compare as multisets per start to avoid tie-order noise
            if (expL.sortedWith(compareBy({ it.second }, { it.first })) != got.sortedWith(compareBy({ it.second }, { it.first }))) {
                bad++; println("  MISMATCH events range #$i: expected ${expL.size} got ${got.size}")
                val ex = expL.toSet(); val gt = got.toSet(); println("    only JS: ${(ex - gt).take(5)}  only Kotlin: ${(gt - ex).take(5)}")
            }
        }
        println("  eventsBetween: ${ra.length() - bad}/${ra.length()} ranges identical ($total occurrences) to the JS version")
        return bad
    }

    fun crypto(dir: File): Int {
        var bad = 0
        // 1) an envelope encrypted by the JS app must decrypt here
        val env = JSONObject(File(dir, "env.json").readText())
        val dec = Crypto.decryptEnvelope(env, "pässword-123")
        if (JSONObject(dec.text).getString("hello") != "مرحبا") { bad++; println("  MISMATCH: JS envelope decrypts to ${dec.text}") }
        try { Crypto.decryptEnvelope(env, "wrong-password"); bad++; println("  MISMATCH: wrong password accepted") } catch (e: ApiError) { if (e.code != "BAD_PASSWORD") bad++ }
        // 2) our own envelope round-trips
        val rec = Crypto.newKey("another pass 9"); val back = Crypto.decryptEnvelope(JSONObject(Crypto.encryptWith(rec, "{\"a\":1}")), "another pass 9")
        if (back.text != "{\"a\":1}") { bad++; println("  MISMATCH: own envelope round trip") }
        // 3) the password hash of the built-in account made by the JS app equals ours
        val t = JSONObject(File(dir, "teacher.json").readText())
        if (Crypto.hashPw("1234", t.getString("salt")) != t.getString("hash")) { bad++; println("  MISMATCH: password hash") }
        println("  crypto: ${if (bad == 0) "OK (JS-made backup decrypts, hashes identical)" else "FAILED"}")
        return bad
    }
}

fun main(args: Array<String>) {
    val dir = File(args.getOrElse(0) { "." })
    val v = JSONObject(File(dir, "vectors.json").readText())
    val bad = ParityChecks.monthly(v) + ParityChecks.summary(v) + ParityChecks.events(v) + ParityChecks.crypto(dir) + SchedChecks.run(dir) + ReminderChecks.run(dir) + ScenarioChecks.run()
    println(if (bad == 0) "ALL PARITY CHECKS PASSED" else "FAILURES: $bad")
    if (bad != 0) System.exit(1)
}

object SchedChecks {
    fun run(dir: File): Int {
        val a = JSONArray(File(dir, "sched.json").readText()); var bad = 0
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i); val ins = o.getJSONArray("in")
            val l = (0 until ins.length()).map { ins.getJSONObject(it) }.map { x -> LectureBrief(0, (0 until x.getJSONArray("days").length()).map { x.getJSONArray("days").getInt(it) }, x.getString("time"), x.getBoolean("group")) }
            if (Sched.text(l) != o.getString("out")) { bad++; println("  MISMATCH sched #$i: expected '${o.getString("out")}' got '${Sched.text(l)}'") }
        }
        println("  schedule text: ${a.length() - bad}/${a.length()} identical to the JS version"); return bad
    }
}

object ReminderChecks {
    fun run(dir: File): Int {
        val o = JSONObject(File(dir, "rem.json").readText()); var bad = 0
        val m = o.getJSONArray("m")
        for (i in 0 until m.length()) { val x = m.getJSONArray(i); val got = ReminderLogic.meetingIn(x.getInt(0)); if (got != x.getString(1)) { bad++; if (bad <= 5) println("  MISMATCH meetingIn(${x.getInt(0)}): expected '${x.getString(1)}' got '$got'") } }
        val s = o.getJSONArray("s")
        for (i in 0 until s.length()) { val x = s.getJSONArray(i); val got = ReminderLogic.stepOf(x.getInt(0), x.getInt(1)); if (got != (if (x.isNull(2)) Int.MAX_VALUE else x.getInt(2))) { bad++; if (bad <= 5) println("  MISMATCH stepOf(${x.getInt(0)},${x.getInt(1)}): expected ${x.getInt(2)} got $got") } }
        // nextFire: the earliest future step (lead 30 -> 30, 15, 10, 5, 1, 0 minutes before the start)
        val start = 1_000_000_000L; val min = 60000L
        if (ReminderLogic.nextFire(start, 30, start - 40 * min) != start - 30 * min) { bad++; println("  MISMATCH nextFire 30") }
        if (ReminderLogic.nextFire(start, 30, start - 29 * min) != start - 15 * min) { bad++; println("  MISMATCH nextFire 15") }
        if (ReminderLogic.nextFire(start, 30, start - 2 * min) != start - 1 * min) { bad++; println("  MISMATCH nextFire 1") }
        if (ReminderLogic.nextFire(start, 30, start - 30_000L) != start) { bad++; println("  MISMATCH nextFire start") }
        if (ReminderLogic.nextFire(start, 30, start) != -1L) { bad++; println("  MISMATCH nextFire none") }
        println("  reminder wording/steps: ${m.length() + s.length() - bad}/${m.length() + s.length()} identical to the JS version, nextFire OK"); return bad
    }
}
