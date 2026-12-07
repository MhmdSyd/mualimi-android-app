package com.mualimi.app.data.academy

import com.mualimi.app.domain.academy.AcademyData
import com.mualimi.app.domain.academy.AnchorKind
import com.mualimi.app.domain.academy.CalcMethod
import com.mualimi.app.domain.academy.DEFAULT_LOCATIONS
import com.mualimi.app.domain.academy.Lesson
import com.mualimi.app.domain.academy.Payment
import com.mualimi.app.domain.academy.PaymentType
import com.mualimi.app.domain.academy.Student
import java.time.LocalDate
import java.time.LocalDateTime
import org.json.JSONArray
import org.json.JSONObject

/**
 * Versioned, tolerant JSON codec for [AcademyData]. Reading never loses information: missing fields
 * fall back to defaults and legacy labels (e.g. "مسبق الدفع") are mapped to the new enums.
 */
object AcademyJson {
    const val VERSION = 1

    fun encode(d: AcademyData): String = JSONObject().apply {
        put("version", VERSION)
        put("students", JSONArray().apply { d.students.forEach { put(student(it)) } })
        put("lessons", JSONArray().apply { d.lessons.forEach { put(lesson(it)) } })
        put("payments", JSONArray().apply { d.payments.forEach { put(payment(it)) } })
        put("locations", JSONArray(d.locations))
        put("meetLinks", JSONArray(d.meetLinks))
    }.toString()

    /** Throws on malformed JSON. Blank input means "no data yet". */
    fun decode(text: String?): AcademyData {
        if (text.isNullOrBlank()) return AcademyData()
        val o = JSONObject(text)
        return AcademyData(
            students = o.optJSONArray("students").objects().map(::student),
            lessons = o.optJSONArray("lessons").objects().map(::lesson),
            payments = o.optJSONArray("payments").objects().map(::payment),
            locations = o.optJSONArray("locations")?.strings() ?: DEFAULT_LOCATIONS,
            meetLinks = o.optJSONArray("meetLinks")?.strings() ?: emptyList(),
        )
    }

    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }

    private fun student(s: Student) = JSONObject().apply {
        put("id", s.id); put("name", s.name); put("age", s.age ?: -1)
        put("qualification", s.qualification); put("address", s.address); put("phone", s.phone)
        put("amount", s.amount)
        put("calcMethod", s.calcMethod.name); put("paymentType", s.paymentType.name)
        put("anchorKind", s.anchorKind.name); put("anchorDate", s.anchorDate.toString())
        put("lessonsPerCycle", s.lessonsPerCycle); put("lessonCounter", s.lessonCounter); put("cyclePaid", s.cyclePaid)
    }

    private fun student(o: JSONObject) = Student(
        id = o.getString("id"),
        name = o.optString("name"),
        age = o.optInt("age", -1).takeIf { it >= 0 },
        qualification = o.optString("qualification"),
        address = o.optString("address"),
        phone = o.optString("phone"),
        amount = o.optDouble("amount", 0.0),
        calcMethod = if (o.optString("calcMethod") == "Lessons") CalcMethod.Lessons else CalcMethod.Monthly,
        paymentType = paymentType(o.optString("paymentType")),
        anchorKind = if (o.optString("anchorKind") == "FirstLesson") AnchorKind.FirstLesson else AnchorKind.LastPayment,
        anchorDate = o.optString("anchorDate").let { runCatching { LocalDate.parse(it) }.getOrDefault(LocalDate.now()) },
        lessonsPerCycle = o.optInt("lessonsPerCycle", Student.DEFAULT_LESSONS_PER_CYCLE),
        lessonCounter = o.optInt("lessonCounter", 0),
        cyclePaid = o.optBoolean("cyclePaid", false),
    )

    private fun paymentType(raw: String) = when (raw) {
        "Advance", "مقدم", "مسبق الدفع", "prepaid" -> PaymentType.Advance
        else -> PaymentType.Deferred
    }

    private fun lesson(l: Lesson) = JSONObject().apply {
        put("id", l.id); put("title", l.title); put("studentIds", JSONArray(l.studentIds))
        put("startAt", l.startAt.toString()); put("durationMin", l.durationMin)
        put("location", l.location); putOpt("meetLink", l.meetLink)
        put("isBusy", l.isBusy); put("completed", l.completed)
    }

    private fun lesson(o: JSONObject) = Lesson(
        id = o.getString("id"),
        title = o.optString("title"),
        studentIds = o.optJSONArray("studentIds")?.strings() ?: emptyList(),
        startAt = LocalDateTime.parse(o.getString("startAt")),
        durationMin = o.optInt("durationMin", 30),
        location = o.optString("location"),
        meetLink = o.optString("meetLink").takeIf { it.isNotBlank() },
        isBusy = o.optBoolean("isBusy", false),
        completed = o.optBoolean("completed", false),
    )

    private fun payment(p: Payment) = JSONObject().apply {
        put("id", p.id); put("studentId", p.studentId); put("date", p.date.toString()); put("amount", p.amount)
        putOpt("coversCycle", p.coversCycle?.toString()); putOpt("lessonsPaid", p.lessonsPaid)
    }

    private fun payment(o: JSONObject) = Payment(
        id = o.getString("id"),
        studentId = o.getString("studentId"),
        date = LocalDate.parse(o.getString("date")),
        amount = o.optDouble("amount", 0.0),
        coversCycle = o.optString("coversCycle").takeIf { it.isNotBlank() }?.let(LocalDate::parse),
        lessonsPaid = if (o.has("lessonsPaid")) o.optInt("lessonsPaid") else null,
    )
}
