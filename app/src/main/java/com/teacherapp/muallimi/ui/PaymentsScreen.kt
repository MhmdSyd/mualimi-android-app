package com.teacherapp.muallimi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import java.time.LocalDate

/** المدفوعات: counters by status, month switcher, financial summary of the month, students that need follow-up. */
@Composable
fun PaymentsScreen(st: MuState) {
    val curM = ym(LocalDate.now())
    val month = st.payMonth.ifEmpty { curM }
    var students by remember { mutableStateOf<List<StudentView>?>(null) }
    var sm by remember { mutableStateOf<MonthSummary?>(null) }
    LaunchedEffect(month) {
        try {
            val (a, b) = st.api { studentsWithStatus(st.tid) to monthSummary(st.tid, month) }
            students = a; sm = b; st.late = a.count { it.status == "late" }
        } catch (e: ApiError) { st.toast(e.message ?: "", "warn") }
    }
    Column(Modifier.fillMaxSize()) {
        MuHeader("المدفوعات")
        val list = students; val m = sm
        if (list == null || m == null) return@Column
        fun count(k: String) = list.count { it.status == k }
        val need = list.filter { it.status == "late" || it.status == "due" }.sortedBy { if (it.status == "late") 0 else 1 }
        // red = unpaid amount of a month that is already over
        val remKind = if (m.remaining > 0) (if (month < curM) "rd" else "o") else "g"
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CountCard("إجمالي الطلاب", list.size, null, Modifier.weight(1f)); CountCard("تم الدفع", count("paid"), "g", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CountCard("مستحق الدفع", count("due"), "o", Modifier.weight(1f)); CountCard("متأخر", count("late"), "rd", Modifier.weight(1f))
            }
            // month switcher (.mb)
            Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(14.dp)).border(1.dp, Mu.Line, RoundedCornerShape(14.dp)).padding(2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                MonthArrow("‹") { st.payMonth = Fmt.shiftMonth(month, -1) }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(Fmt.monthYear(month), fontWeight = FontWeight.Bold)
                    if (month == curM) Muted("الشهر الحالي") else LinkBtn("العودة للشهر الحالي", { st.payMonth = curM }, size = 13)
                }
                MonthArrow("›") { st.payMonth = Fmt.shiftMonth(month, 1) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FinCard("المبلغ المتوقع", Fmt.money(m.expected), "ج.م · ${m.students} طالب", null, Modifier.weight(1f))
                FinCard("المبلغ المُحصل", Fmt.money(m.collected), "ج.م", "g", Modifier.weight(1f))
                FinCard("المبلغ المتبقي", Fmt.money(m.remaining), "ج.م", remKind, Modifier.weight(1f))
            }
            Muted("تُحسب كل دفعة في الشهر الذي يحين فيه موعد استحقاقها حسب دورة كل طالب · طلاب «عدد الحصص» حسب شهر الدفع", Modifier.fillMaxWidth(), align = TextAlign.Center, size = 12)
            Label("يحتاجون متابعة")
            if (need.isEmpty()) MuCard(Modifier.fillMaxWidth()) { Muted("لا توجد مدفوعات مستحقة 👍") }
            need.forEach { s ->
                val (label, kind) = Fmt.STATUS[s.status]!!
                MuCard(Modifier.fillMaxWidth(), onClick = { st.go(Scr.SDET, "cur" to s.id) }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Text(s.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Badge(label, kind) }
                    Muted("${Fmt.fee(s.s.fee)} ج.م · ${Fmt.TYPE[s.s.payType]} · ${Fmt.nextText(s)}")
                }
            }
        }
    }
}

private fun tone(kind: String?): Pair<Color, Color> = when (kind) { "g" -> Mu.GreenBg to Mu.GreenFg; "o" -> Mu.OrangeBg to Mu.OrangeFg; "rd" -> Mu.RedBg to Mu.RedFg; else -> Mu.Card to Mu.Ink }

@Composable
private fun CountCard(label: String, n: Int, kind: String?, modifier: Modifier) {
    val (bg, fg) = tone(kind)
    MuCard(modifier, bg = bg) { Muted(label); Text(n.toString(), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = fg) }
}

@Composable
private fun FinCard(label: String, value: String, unit: String, kind: String?, modifier: Modifier) {
    val (bg, fg) = tone(kind)
    Column(modifier.background(bg, RoundedCornerShape(14.dp)).border(1.dp, Mu.Line, RoundedCornerShape(14.dp)).padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Muted(label, size = 12, align = TextAlign.Center); Text(value, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = fg, textAlign = TextAlign.Center, lineHeight = 23.sp); Muted(unit, size = 12, align = TextAlign.Center)
    }
}

@Composable
private fun MonthArrow(t: String, onClick: () -> Unit) {
    Box(Modifier.widthIn(min = 56.dp).heightIn(min = 48.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Text(t, color = Mu.Pri, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
}
