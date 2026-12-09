package com.teacherapp.muallimi.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.teacherapp.muallimi.domain.*
import kotlinx.coroutines.launch
import java.time.LocalDate

/** طالب جديد / تعديل طالب */
@Composable
fun StudentFormScreen(st: MuState) {
    val editRef = st.params["edit"] as? StudentView
    var fresh by remember { mutableStateOf<StudentView?>(null) }
    var ready by remember { mutableStateOf(editRef == null) }
    LaunchedEffect(Unit) {   // coming back from a lecture opened here: the student was saved first, so read him again
        if (editRef != null) { try { fresh = st.api { studentById(st.tid, editRef.id) } } catch (e: ApiError) { fresh = editRef }; ready = true }
    }
    val edit = fresh ?: editRef
    Column(Modifier.fillMaxSize()) {
        MuHeader(if (editRef != null) "تعديل طالب" else "طالب جديد", back = { if (editRef != null) st.go(Scr.SDET, "cur" to editRef.id) else st.go(Scr.STUDENTS) })
        if (ready) StudentForm(st, edit)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun StudentForm(st: MuState, edit: StudentView?) {
    val scope = rememberCoroutineScope()
    val s = edit?.s
    val isOld = s != null && s.anchorKind.isEmpty() && s.calc != "lessons"     // saved before payment dates existed
    var name by remember { mutableStateOf(s?.name ?: "") }
    var age by remember { mutableStateOf(s?.age?.toString() ?: "") }
    var qual by remember { mutableStateOf(s?.qualification ?: "") }
    var address by remember { mutableStateOf(s?.address ?: "") }
    var phone by remember { mutableStateOf(s?.phone ?: "") }
    var fee by remember { mutableStateOf(if (s != null) Fmt.fee(s.fee) else "") }
    var calc by remember { mutableStateOf(s?.calc ?: "monthly") }
    var type by remember { mutableStateOf(s?.payType ?: "prepaid") }
    var kind by remember { mutableStateOf(s?.anchorKind?.ifEmpty { "first_lesson" } ?: "first_lesson") }
    var date by remember { mutableStateOf<LocalDate?>((s?.anchorDate?.ifEmpty { null } ?: if (isOld) (s!!.startDate.ifEmpty { s.createdAt }) else null)?.let { try { parseDate(it) } catch (e: Exception) { null } }) }
    var per by remember { mutableStateOf((s?.lessonsPer ?: 8).toString()) }
    var count by remember { mutableStateOf((s?.lessonCount ?: 0).toString()) }
    var notes by remember { mutableStateOf(s?.notes ?: "") }
    var err by remember { mutableStateOf("") }
    var lectures by remember { mutableStateOf<List<EventOut>?>(null) }
    var lecErr by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { if (s != null) try { lectures = st.api { studentLectures(st.tid, s.id) } } catch (e: ApiError) { lecErr = e.message ?: "" } }

    fun collect(): StudentInput? {
        val inp = StudentInput(name = name.trim(), age = age.toIntOrNull(), qualification = qual.trim(), address = address.trim(), phone = phone.trim(),
            fee = fee.toDoubleOrNull() ?: 0.0, calc = calc, payType = type, notes = notes.trim())
        if (calc == "monthly") {
            val d = date
            if (d == null) { err = "حدد تاريخ " + (if (kind == "last_payment") "آخر دفعة" else "أول حصة"); return null }
            return StudentInput(inp.name, inp.age, inp.qualification, inp.address, inp.phone, inp.payType, inp.fee, inp.notes, "monthly", kind, isoDate(d))
        }
        return StudentInput(inp.name, inp.age, inp.qualification, inp.address, inp.phone, inp.payType, inp.fee, inp.notes, "lessons", lessonsPer = per.toIntOrNull()?.takeIf { it != 0 } ?: 8, lessonCount = count.toIntOrNull() ?: 0)
    }

    fun openLecture(ev: EventOut?) {
        val body = collect() ?: return
        scope.launch {
            try { st.api { updateStudent(st.tid, s!!.id, body) } } catch (x: ApiError) { err = x.message ?: ""; return@launch }
            st.go(Scr.LECTURE, "ev" to ev, "fromStudent" to true, "preStudent" to s!!.id, "edit" to edit)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MuField("الاسم", name, { name = it }); MuField("السن", age, { age = it.filter(Char::isDigit) }, keyboard = KeyboardType.Number)
        MuField("المؤهل", qual, { qual = it }); MuField("العنوان", address, { address = it })
        MuField("رقم الموبايل", phone, { phone = it }, ltr = true, keyboard = KeyboardType.Phone)
        MuField("المبلغ (ج.م)", fee, { fee = it.filter { c -> c.isDigit() || c == '.' } }, keyboard = KeyboardType.Decimal)
        Label("طريقة الحساب"); Segmented(listOf("شهري", "عدد حصص"), if (calc == "monthly") 0 else 1, { calc = if (it == 0) "monthly" else "lessons" })
        Label("نوع الدفع"); Segmented(listOf("مقدم", "مؤخر"), if (type == "prepaid") 0 else 1, { type = if (it == 0) "prepaid" else "postpaid" })
        if (calc == "monthly") Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Label("يُحسب موعد الدفع من")
            Segmented(listOf("تاريخ أول حصة", "تاريخ آخر دفعة"), if (kind == "first_lesson") 0 else 1, { kind = if (it == 0) "first_lesson" else "last_payment" })
            DateField("التاريخ (مطلوب)", date, { date = it })
            Muted(if (kind == "last_payment") "الدفعة القادمة بعد شهر من تاريخ آخر دفعة، وتتكرر كل شهر." else "تبدأ دورة الدفع الأولى من تاريخ أول حصة، وتتكرر كل شهر.")
        } else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MuField("عدد الحصص في الدورة", per, { per = it.filter(Char::isDigit) }, keyboard = KeyboardType.Number)
            MuField("رقم الحصة الحالية / الأخيرة", count, { count = it.filter(Char::isDigit) }, keyboard = KeyboardType.Number)
            Muted("مثال: 3 من 8. يزيد العداد تلقائياً مع كل حصة تنتهي في الجدول.")
            Muted(if (type == "prepaid") "مقدم: العداد من 0 إلى 2 «مستحق الدفع»، وأكثر من 2 «متأخر». عند وصول العداد إلى عدد حصص الدورة يعود إلى 0 وتبدأ دورة جديدة. بعد تسجيل الدفعة تصبح الحالة «تم الدفع» فوراً."
            else "مؤخر: أقل من عدد الحصص المتفق عليه «غير مستحق الدفع»، عند الوصول إليه «مستحق الدفع»، وأكثر منه «متأخر». بعد تسجيل الدفعة تصبح الحالة «تم الدفع» فوراً.")
        }
        Label("الحصص المتكررة")
        if (s == null) MuCard(Modifier.fillMaxWidth()) { Muted("احفظ الطالب أولاً ثم عدّل الحصص من هنا.") }
        else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val ls = lectures
            if (lecErr.isNotEmpty()) MuCard(Modifier.fillMaxWidth()) { Muted(lecErr) }
            else if (ls == null) Muted("جاري التحميل…")
            else {
                if (ls.isEmpty()) MuCard(Modifier.fillMaxWidth()) { Muted("لا توجد حصص متكررة لهذا الطالب.") }
                ls.forEach { l ->
                    val days = if (l.e.repeatDays.isNotEmpty()) l.e.repeatDays else listOf(jsDow(parseDate(l.start.substring(0, 10))))
                    MuCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Muted(Sched.text(listOf(LectureBrief(l.id, days, l.start.substring(11, 16), l.students.size > 1))), Modifier.weight(1f), color = Mu.Pri)
                            Chip("تعديل", { openLecture(l) })
                        }
                        if (l.title.isNotEmpty()) Muted(l.title)
                    }
                }
                BtnSecondary("+ حصة جديدة لهذا الطالب", { openLecture(null) }, Modifier.fillMaxWidth(), height = 44.dp)
            }
        }
        MuField("ملاحظات (اختياري)", notes, { notes = it }, multiline = true)
        ErrText(err)
        BtnPrimary("حفظ الطالب", {
            val body = collect() ?: return@BtnPrimary
            scope.launch {
                try {
                    st.api { if (s != null) updateStudent(st.tid, s.id, body) else createStudent(st.tid, body) }
                    st.toast("تم حفظ الطالب", "ok")
                    if (s != null) st.go(Scr.SDET, "cur" to s.id) else st.go(Scr.STUDENTS)
                } catch (x: ApiError) { err = x.message ?: "" }
            }
        }, Modifier.fillMaxWidth())
    }
}
