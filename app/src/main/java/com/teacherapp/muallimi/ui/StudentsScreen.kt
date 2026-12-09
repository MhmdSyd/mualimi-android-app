package com.teacherapp.muallimi.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teacherapp.muallimi.domain.*
import kotlinx.coroutines.launch

private val FILTERS = listOf("all" to "الكل", "paid" to "تم الدفع", "due" to "مستحق الدفع", "late" to "متأخر")

@Composable
fun StudentCard(s: StudentView, onClick: () -> Unit) {
    val (label, kind) = Fmt.STATUS[s.status]!!
    MuCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(s.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Badge(label, kind)
        }
        Muted("${Fmt.fee(s.s.fee)} ج.م · ${Fmt.CALC[s.s.calc] ?: Fmt.CALC["monthly"]} - ${Fmt.TYPE[s.s.payType]} (${Fmt.nextText(s)})")
        if (s.lectures.isNotEmpty()) Muted(Sched.text(s.lectures), color = Mu.Pri)
    }
}

/** الطلاب: search + status filter + cards */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun StudentsScreen(st: MuState) {
    var list by remember { mutableStateOf<List<StudentView>?>(null) }
    LaunchedEffect(Unit) { list = st.api { studentsWithStatus(st.tid) }; st.late = list!!.count { it.status == "late" } }
    Column(Modifier.fillMaxSize()) {
        MuHeader("الطلاب") { Chip("+ إضافة", { st.go(Scr.SFORM, "edit" to null) }) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MuField(null, st.q, { st.q = it }, placeholder = "ابحث باسم الطالب…")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FILTERS.forEach { (k, l) -> Chip(l, { st.filter = k }, on = st.filter == k) }
            }
            val all = list
            if (all != null) {
                if (all.isEmpty()) MuCard(Modifier.fillMaxWidth()) {
                    Text("لم تضف أي طالب بعد", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Muted("أضف طلابك لتبدأ بجدولة الحصص ومتابعة المدفوعات", Modifier.fillMaxWidth(), align = TextAlign.Center)
                    BtnPrimary("+ إضافة أول طالب", { st.go(Scr.SFORM, "edit" to null) }, Modifier.fillMaxWidth().padding(top = 8.dp))
                } else {
                    val shown = all.filter { (st.filter == "all" || it.status == st.filter) && it.name.contains(st.q.trim()) }
                    if (shown.isEmpty()) MuCard(Modifier.fillMaxWidth()) { Muted("لا توجد نتائج") }
                    shown.forEach { s -> StudentCard(s) { st.go(Scr.SDET, "cur" to s.id) } }
                }
            }
        }
    }
}

/** تفاصيل الطالب */
@Composable
fun StudentDetailScreen(st: MuState) {
    val sid = st.params["cur"] as? Int
    var s by remember { mutableStateOf<StudentView?>(null) }
    var pays by remember { mutableStateOf<List<PaymentRow>>(emptyList()) }
    var tick by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(tick) {
        if (sid == null) { st.go(Scr.STUDENTS); return@LaunchedEffect }
        try { val (a, b) = st.api { studentById(st.tid, sid) to studentPayments(st.tid, sid) }; s = a; pays = b } catch (e: ApiError) { st.go(Scr.STUDENTS) }
    }
    val v = s
    Column(Modifier.fillMaxSize()) {
        MuHeader(v?.name ?: "", back = { st.go(Scr.STUDENTS) }) {
            Text("تعديل", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { v?.let { st.go(Scr.SFORM, "edit" to it) } })
        }
        if (v == null) return@Column
        val x = v.s; val lessons = x.calc == "lessons"; val dated = !lessons && v.info.cycleStart.isNotEmpty()
        val period = if (lessons) "${Fmt.fee(x.fee)} ج.م لكل ${x.lessonsPer} حصص" else if (dated) "${Fmt.fee(x.fee)} ج.م شهرياً"
            else if (x.payType == "prepaid") "${Fmt.fee(x.fee)} ج.م شهرياً · الفترة 1–5 من الشهر" else "${Fmt.fee(x.fee)} ج.م شهرياً · الفترة آخر 5 أيام من الشهر"
        val cur = if (lessons) "الحصة ${x.lessonCount} من ${x.lessonsPer}" else if (dated) "دورة " + Fmt.dShort(v.info.cycleStart) else Fmt.monthYear(v.info.payMonth)
        val info = listOf(x.qualification, x.address).filter { it.isNotEmpty() }.joinToString(" · ")
        val (label, kind) = Fmt.STATUS[v.status]!!
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MuCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Muted("الحالة"); Badge(label, kind) }
                Muted("${x.age ?: "-"} سنة · $period · ${Fmt.CALC[x.calc] ?: Fmt.CALC["monthly"]} · ${Fmt.TYPE[x.payType]}")
                if (v.lectures.isNotEmpty()) Muted(Sched.text(v.lectures), color = Mu.Pri)
                if (lessons) Text("الحصة ${x.lessonCount} من ${x.lessonsPer}", fontWeight = FontWeight.Bold)
                else if (dated) Muted((if (v.status == "late") "متأخر عن" else if (v.status == "due") "آخر موعد" else "الدفعة القادمة") + ": " + Fmt.dShort(if (v.status == "late") v.info.cycleStart else v.info.dueDate))
            }
            if (info.isNotEmpty() || x.phone.isNotEmpty()) MuCard(Modifier.fillMaxWidth()) {
                Muted("بيانات الطالب"); if (info.isNotEmpty()) Text(info, fontWeight = FontWeight.Bold)
                if (x.phone.isNotEmpty()) PhoneLink(x.phone) { st.openUrl("tel:" + x.phone) }
            }
            if (x.parentName.isNotEmpty() || x.parentPhone.isNotEmpty()) MuCard(Modifier.fillMaxWidth()) {
                Muted("ولي الأمر"); Text(x.parentName.ifEmpty { "-" }, fontWeight = FontWeight.Bold)
                if (x.parentPhone.isNotEmpty()) PhoneLink(x.parentPhone) { st.openUrl("tel:" + x.parentPhone) }
            }
            if (x.notes.isNotEmpty()) MuCard(Modifier.fillMaxWidth()) { Muted("ملاحظات"); Text(x.notes) }
            Label("سجل المدفوعات")
            if (v.status != "paid") MuCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(cur); Badge(label, kind) }
            }
            pays.forEach { p ->
                val what = if (p.lessons > 0) "دفعة ${p.lessons} حصص" else if (dated || Regex("^\\d{4}-\\d{2}$").matches(p.month)) Fmt.monthYear(p.month) else ""
                MuCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("$what · ${Fmt.dShort(p.paidDate)}"); Badge("تم الدفع", "g")
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (v.status != "paid") BtnPrimary("تسجيل دفعة", {
                scope.launch {
                    val body = if (lessons) (if (x.payType == "prepaid") "سيتم تسجيل دفعة ${x.name} بقيمة ${Fmt.fee(x.fee)} ج.م وتغيير الحالة إلى تم الدفع حتى نهاية الدورة الحالية."
                        else "سيتم تسجيل دفعة ${x.name} بقيمة ${Fmt.fee(x.fee)} ج.م وخصم ${x.lessonsPer} حصص من العداد (الحصة ${x.lessonCount}) وبدء دورة جديدة.")
                        else "سيتم تسجيل دفعة ${x.name} بقيمة ${Fmt.fee(x.fee)} ج.م وتغيير الحالة إلى تم الدفع."
                    if (!st.confirm("تأكيد تسجيل الدفعة", body)) return@launch
                    try { st.api { payStudent(st.tid, x.id, x.fee) }; st.toast("تم تسجيل الدفعة", "ok"); st.refreshLate(); tick++ } catch (e: ApiError) { st.toast(e.message ?: "", "warn") }
                }
            }, Modifier.fillMaxWidth())
            BtnSecondary("حذف الطالب", {
                scope.launch {
                    if (!st.confirm("حذف الطالب", "سيتم حذف ${x.name} وسجل مدفوعاته نهائياً ولا يمكن التراجع.")) return@launch
                    try { st.api { deleteStudent(st.tid, x.id) }; st.toast("تم حذف الطالب"); st.go(Scr.STUDENTS) } catch (e: ApiError) { st.toast(e.message ?: "", "warn") }
                }
            }, Modifier.fillMaxWidth(), danger = true)
        }
    }
}

@Composable
private fun PhoneLink(phone: String, onClick: () -> Unit) {
    Text(phone, color = Mu.Pri, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Right,
        style = androidx.compose.ui.text.TextStyle(textDirection = androidx.compose.ui.text.style.TextDirection.Ltr, textAlign = TextAlign.Right),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp))
}
