package com.teacherapp.muallimi.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teacherapp.muallimi.domain.EventOut
import com.teacherapp.muallimi.domain.isoDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** الرئيسية: today's numbers, the next lecture, today's schedule. Keeps itself current (re-read every 30 s). */
@Composable
fun HomeScreen(st: MuState) {
    var evs by remember { mutableStateOf<List<EventOut>?>(null) }
    var err by remember { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }       // bump = reload
    val scope = rememberCoroutineScope()
    val today = remember(tick) { LocalDate.now() }

    LaunchedEffect(tick) {
        try {
            val d = LocalDate.now()
            val (e, late) = st.api { events(st.tid, d.atStartOfDay(), d.plusDays(1).atStartOfDay()) to studentsWithStatus(st.tid).count { it.status == "late" } }
            evs = e; st.late = late; err = ""
        } catch (x: Exception) { err = x.message ?: "" }
    }
    LaunchedEffect(Unit) { while (true) { delay(30_000); tick++ } }   // a lecture ended / the day changed -> redraw

    Column(Modifier.fillMaxSize()) {
        MuHeader("مرحباً" + (st.me?.name?.takeIf { it.isNotEmpty() }?.let { " $it" } ?: "")) { Text(Fmt.dLong(today), color = Color(0xFFCDEBE7), fontSize = 13.sp) }
        val list = evs
        if (list == null) { if (err.isNotEmpty()) Column(Modifier.padding(16.dp)) { MuCard(Modifier.fillMaxWidth()) { Text(err) } }; return@Column }
        val lectures = list.filter { it.kind == "lecture" }
        val active = lectures.filter { !it.cancelled }
        val now = Fmt.now()
        val next = active.firstOrNull { !Fmt.evEnd(it).isBefore(now) }
        val remaining = Fmt.remainingOf(list)
        val da = Fmt.dayAction(list)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MuCard(Modifier.weight(1f)) {
                    Muted("حصص اليوم"); Text(active.size.toString(), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    if (lectures.size > active.size) Muted("ملغاة: ${lectures.size - active.size}")
                }
                MuCard(Modifier.weight(1f)) { Muted("الحصص المتبقية اليوم"); Text(remaining.toString(), fontSize = 26.sp, fontWeight = FontWeight.Bold) }
            }
            Label("الحصة القادمة")
            if (next != null) MuCard(Modifier.fillMaxWidth(), accent = Mu.Pri) {
                Text(Fmt.evTitle(next), fontWeight = FontWeight.Bold)
                Muted("${Fmt.tm(next.start)} · ${next.duration} دقيقة · ${Fmt.evWho(next)}" + (if (next.location.isNotEmpty()) " · " + next.location else ""))
                if (next.link.isNotEmpty()) BtnPrimary("فتح رابط الاجتماع", { st.openUrl(next.link) }, Modifier.fillMaxWidth().padding(top = 6.dp), height = 40.dp)
            } else MuCard(Modifier.fillMaxWidth()) { Muted("لا توجد حصص قادمة اليوم") }
            if (lectures.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Label("جدول اليوم")
                    if (da != null) LinkBtn(da.label, { scope.launch { if (st.runDayAction(isoDate(today), da)) tick++ } })
                }
                lectures.forEach { e ->
                    LectureRow(e, onCancel = { scope.launch { if (st.cancelLecture(e, true)) tick++ } }, onRestore = { scope.launch { if (st.cancelLecture(e, false)) tick++ } })
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BtnSecondary("+ حصة", { st.go(Scr.LECTURE, "ev" to null) }, Modifier.weight(1f))
                BtnSecondary("+ وقت مشغول", { st.go(Scr.BUSY, "ev" to null) }, Modifier.weight(1f))
            }
        }
    }
}

