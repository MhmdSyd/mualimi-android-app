package com.teacherapp.muallimi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teacherapp.muallimi.domain.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

private val HH = 72.dp   // height of one hour in the daily calendar

/** Saturday-first week start (the web app's weekStart) */
fun weekStart(d: LocalDate): LocalDate = d.minusDays(((jsDow(d) + 1) % 7).toLong())

/** الجدول: daily calendar (Google-Calendar-like) and weekly overview. */
@Composable
fun ScheduleScreen(st: MuState) {
    val wk = st.view == "week"
    val from = if (wk) weekStart(st.day) else st.day
    val to = from.plusDays(if (wk) 7 else 1)
    var evs by remember { mutableStateOf<List<EventOut>?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(from, to, tick) {
        try { evs = st.api { events(st.tid, from.atStartOfDay(), to.atStartOfDay()) } } catch (e: ApiError) { st.toast(e.message ?: "", "warn") }
    }
    val list = evs ?: emptyList()
    val da = if (wk) null else Fmt.dayAction(list)
    val label = if (wk) "${Fmt.dShort(from)} - ${Fmt.dShort(to.minusDays(1))}" else Fmt.dLong(from)
    val openEvent: (EventOut) -> Unit = { e -> st.go(if (e.kind == "busy") Scr.BUSY else Scr.LECTURE, "ev" to e) }

    Column(Modifier.fillMaxSize()) {
        MuHeader("الجدول") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("يومي", { st.view = "day" }, ghost = wk)
                Chip("أسبوعي", { st.view = "week" }, ghost = !wk)
            }
        }
        Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val step = if (wk) 7L else 1L
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Chip("السابق ›", { st.day = st.day.minusDays(step) })
                Text(label, fontWeight = FontWeight.Bold)
                Chip("‹ التالي", { st.day = st.day.plusDays(step) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                LinkBtn("اليوم", { st.day = LocalDate.now() })
                LinkBtn("+ حصة", { st.go(Scr.LECTURE, "ev" to null) })
                LinkBtn("+ وقت مشغول", { st.go(Scr.BUSY, "ev" to null) })
            }
            if (da != null) BtnSecondary(da.label, { scope.launch { if (st.runDayAction(isoDate(from), da)) tick++ } }, Modifier.fillMaxWidth(), danger = !da.undo, height = 40.dp)
            if (!wk) {
                if (evs != null && list.isEmpty()) Muted("لا توجد حصص في هذا اليوم", Modifier.fillMaxWidth(), align = androidx.compose.ui.text.style.TextAlign.Center)
                DayCalendar(list, from == LocalDate.now(), openEvent, st::openUrl, Modifier.weight(1f))
            } else WeekList(from, list) { d -> st.day = d; st.view = "day" }
        }
    }
}

/* ---------------- daily calendar ---------------- */
private class Placed(val e: EventOut, val a: Int, val b: Int) { var col = 0; var n = 1 }

private fun layoutEvents(evs: List<EventOut>): List<Placed> {
    val items = evs.map { e -> val st = parseDT(e.start); val a = st.hour * 60 + st.minute; Placed(e, a, minOf(1440, a + maxOf(15, e.duration))) }
        .sortedWith(compareBy<Placed> { it.a }.thenByDescending { it.b })
    var cluster = mutableListOf<Placed>(); var end = 0
    fun flush() { val n = (cluster.maxOfOrNull { it.col } ?: 0) + 1; cluster.forEach { it.n = n }; cluster = mutableListOf() }
    for (it in items) { // side-by-side columns for overlapping events
        if (cluster.isNotEmpty() && it.a >= end) { flush(); end = 0 }
        val used = cluster.filter { c -> c.b > it.a }.map { c -> c.col }
        var col = 0; while (used.contains(col)) col++
        it.col = col; cluster.add(it); end = maxOf(end, it.b)
    }
    if (cluster.isNotEmpty()) flush()
    return items
}

@Composable
private fun DayCalendar(evs: List<EventOut>, isToday: Boolean, onOpen: (EventOut) -> Unit, onLink: (String) -> Unit, modifier: Modifier) {
    val items = remember(evs) { layoutEvents(evs) }
    var nowMin by remember { mutableIntStateOf(Fmt.now().let { it.hour * 60 + it.minute }) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); nowMin = Fmt.now().let { it.hour * 60 + it.minute } } }
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val scrollMin = if (items.isNotEmpty()) items[0].a else if (isToday) maxOf(0, nowMin - 60) else 7 * 60
    LaunchedEffect(evs, isToday) { scroll.scrollTo(with(density) { maxOf(0f, scrollMin * HH.toPx() / 60f - 30.dp.toPx()).toInt() }) }

    Box(modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).verticalScroll(scroll)) {
        Box(Modifier.fillMaxWidth().height(HH * 24)) {
            // hour lines + labels
            for (h in 0 until 24) {
                Box(Modifier.fillMaxWidth().offset(y = HH * h).height(1.dp).background(Mu.Line))
                if (h > 0) Text(Fmt.tm(LocalDateTime.of(2000, 1, 1, h, 0)), fontSize = 11.sp, color = Mu.Mut,
                    modifier = Modifier.align(Alignment.TopStart).offset(y = HH * h - 9.dp).padding(start = 6.dp).background(Color.White).padding(horizontal = 2.dp))
            }
            // events area: left 6dp .. right 58dp (the hour labels sit at the right in RTL)
            BoxWithConstraints(Modifier.fillMaxSize().padding(start = 58.dp, end = 6.dp)) {
                val areaW = maxWidth
                items.forEach { p -> EventBlock(p, areaW, onOpen, onLink) }
            }
            if (isToday) {
                Box(Modifier.fillMaxWidth().padding(start = 50.dp).offset(y = HH * nowMin / 60).height(2.dp).background(Mu.NowLine))
                Box(Modifier.align(Alignment.TopStart).padding(start = 45.dp).offset(y = HH * nowMin / 60 - 4.dp).size(10.dp).background(Mu.NowLine, androidx.compose.foundation.shape.CircleShape))
            }
        }
    }
}

@Composable
private fun EventBlock(p: Placed, areaW: Dp, onOpen: (EventOut) -> Unit, onLink: (String) -> Unit) {
    val e = p.e
    val h = HH * (p.b - p.a) / 60f
    val past = Fmt.isPast(e)
    val bg = when { e.cancelled -> Mu.CancelBg.copy(alpha = 1f); past -> Color(0xFFECEFEE); e.kind == "busy" -> Mu.GrayBg; else -> Mu.ChipBg }
    val bar = when { e.cancelled -> Color(0xFFC5CFCD); past -> Color(0xFFB8C4C2); e.kind == "busy" -> Color(0xFF8AA09D); else -> Mu.Pri }
    val ink = if (e.cancelled || past) Color(0xFF7A8C89) else Mu.Ink
    val sub = if (e.cancelled) Color(0xFF8A9B98) else if (past) Color(0xFF7A8C89) else Mu.Mut
    val w = areaW / p.n - 3.dp
    val st = parseDT(e.start); val en = st.plusMinutes(e.duration.toLong())
    // CSS: right = col/n*100%, width = 100%/n - 3px (RTL: columns grow from the right edge)
    Row(Modifier.absoluteOffset(x = areaW - areaW * p.col / p.n - w, y = HH * p.a / 60f).width(w)
        .height(maxOf(18.dp, h - 2.dp)).alpha(if (e.cancelled) .75f else 1f)
        .background(bg, RoundedCornerShape(8.dp)).clip(RoundedCornerShape(8.dp)).clickable { onOpen(e) }) {
        Box(Modifier.fillMaxHeight().width(4.dp).background(bar))
        Column(Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 1.dp)) {
            Text((if (e.cancelled) "ملغاة · " else "") + Fmt.evTitle(e) + (if (e.repeat == "weekly") " ↻" else ""), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textDecoration = if (e.cancelled) TextDecoration.LineThrough else null, lineHeight = 17.sp)
            if (h >= 34.dp) Text(Fmt.tm(st) + " - " + Fmt.tm(en) + (if (e.location.isNotEmpty()) " · " + e.location else ""), fontSize = 11.5.sp, color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
            if (h >= 52.dp && e.link.isNotEmpty() && !e.cancelled) Text("فتح رابط الاجتماع", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Mu.Pri, modifier = Modifier.clickable { onLink(e.link) })
        }
    }
}

/* ---------------- weekly overview ---------------- */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun WeekList(from: LocalDate, evs: List<EventOut>, onDay: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (i in 0 until 7) {
            val d = from.plusDays(i.toLong()); val k = isoDate(d)
            val list = evs.filter { it.start.startsWith(k) }
            val isToday = d == today; val isPastDay = d.isBefore(today)
            val act = list.count { !it.cancelled }; val cx = list.size - act
            MuCard(Modifier.fillMaxWidth(), bg = if (isToday) Mu.TodayBg else if (isPastDay) Mu.PastDayBg else Mu.Card, border = if (isToday) Mu.TodayBd else if (isPastDay) Mu.PastDayBd else Mu.Line, onClick = { onDay(d) }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(Fmt.dayName(d) + " " + Fmt.dShort(d), fontWeight = if (isPastDay) FontWeight.SemiBold else FontWeight.Bold, color = if (isPastDay) Mu.PastDayInk else Mu.Ink)
                    Muted("$act مواعيد" + if (cx > 0) " · $cx ملغاة" else "")
                }
                if (list.isEmpty()) Muted("يوم فارغ") else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    list.forEach { e ->
                        val (bg, fg) = when { e.cancelled -> Color(0xFFEDEFEF) to Color(0xFF9AA7A5); Fmt.isPast(e) -> Color(0xFFE6EAE9) to Color(0xFF8A9B98); e.kind == "busy" -> Mu.GrayBg to Mu.Mut; else -> Mu.ChipBg to Mu.PriD }
                        Text(Fmt.tm(e.start), color = fg, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, textDecoration = if (e.cancelled) TextDecoration.LineThrough else null,
                            modifier = Modifier.background(bg, RoundedCornerShape(99.dp)).padding(horizontal = 10.dp, vertical = 2.dp))
                    }
                }
            }
        }
    }
}
