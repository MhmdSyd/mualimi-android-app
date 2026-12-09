package com.teacherapp.muallimi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teacherapp.muallimi.domain.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

val DURS = listOf(15, 30, 45, 60)
/** [JS weekday, name], Saturday first */
val WEEK = listOf(6 to "السبت", 0 to "الأحد", 1 to "الاثنين", 2 to "الثلاثاء", 3 to "الأربعاء", 4 to "الخميس", 5 to "الجمعة")
val REMINDERS = listOf(0 to "بدون", 5 to "5 دقائق", 10 to "10 دقائق", 15 to "15 دقيقة", 30 to "30 دقيقة", 60 to "ساعة", 120 to "ساعتان")

/** Arabic-friendly search: أ/إ/آ, ى/ي, ة/ه and diacritics are ignored */
fun normAr(t: String): String = t.lowercase().replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "").replace(Regex("[أإآٱ]"), "ا").replace('ى', 'ي').replace('ة', 'ه').replace(Regex("\\s+"), " ").trim()

/** Saves a new / edited event, then goes back (shared by the lecture and busy forms). Returns an error text or null. */
suspend fun MuState.saveEventFlow(ev: EventOut?, d: EventInput): String? {
    try { api { if (ev != null) editEvent(st0(), ev.id, d, ev.occ) else createEvent(st0(), d) } } catch (x: ApiError) { return x.message }
    toast("تم الحفظ", "ok")
    if (params["fromStudent"] == true) go(Scr.SFORM) else { day = LocalDate.parse(d.start.substring(0, 10)); view = "day"; go(Scr.DAY) }
    return null
}
private fun MuState.st0() = tid

suspend fun MuState.deleteEventFlow(ev: EventOut) {
    var scope = "all"
    if (ev.repeat == "weekly") {
        scope = choice("حذف موعد متكرر", "ماذا تريد أن تحذف؟", listOf(Triple("هذا الموعد فقط", "one", false), Triple("كل المواعيد المتكررة", "all", true))) ?: return
    } else if (!confirm("حذف الموعد", "سيتم حذف هذا الموعد نهائياً.")) return
    api { deleteEvent(tid, ev.id, ev.occ, scope) }
    toast("تم الحذف"); if (params["fromStudent"] == true) go(Scr.SFORM) else go(Scr.DAY)
}

@Composable
fun LectureScreen(st: MuState) {
    val ev = st.params["ev"] as? EventOut
    var data by remember { mutableStateOf<LectureData?>(null) }
    LaunchedEffect(Unit) {
        data = st.api {
            LectureData(studentsWithStatus(st.tid).map { IdName(it.id, it.name) }, locations(st.tid).map { it.name }, links(st.tid).map { it.name to it.url }, settings(st.tid).defaultReminder)
        }
    }
    val back = { st.go(if (st.params["fromStudent"] == true) Scr.SFORM else Scr.DAY) }
    Column(Modifier.fillMaxSize()) {
        MuHeader(if (ev != null) "تعديل حصة" else "حصة جديدة", back = back)
        data?.let { LectureForm(st, ev, it) }
    }
}

class LectureData(val students: List<IdName>, val locations: List<String>, val links: List<Pair<String, String>>, val defaultReminder: Int)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun LectureForm(st: MuState, e: EventOut?, d: LectureData) {
    val scope = rememberCoroutineScope()
    val preStudent = st.params["preStudent"] as? Int
    val names = remember { d.students.associate { it.id to it.name } }
    fun autoName(ids: Collection<Int>) = if (ids.size == 1) names[ids.first()] ?: "" else ""
    var sel by remember { mutableStateOf(e?.students?.map { it.id }?.toSet() ?: preStudent?.let { setOf(it) } ?: emptySet()) }
    var title by remember { mutableStateOf(if (e != null) e.title.ifEmpty { autoName(sel) } else "") }
    var touched by remember { mutableStateOf(e != null && e.title.isNotEmpty()) }
    var locs by remember { mutableStateOf(d.locations.let { l -> if (e != null && e.location.isNotEmpty() && e.location !in l) l + e.location else l }) }
    var location by remember { mutableStateOf(e?.location ?: "") }
    var date by remember { mutableStateOf<LocalDate?>(if (e != null) LocalDate.parse(e.start.substring(0, 10)) else st.day) }
    var time by remember { mutableStateOf(if (e != null) LocalTime.parse(e.start.substring(11, 16)) else LocalTime.of(minOf(23, LocalDateTime.now().hour + 1), 0)) }
    val dur0 = e?.duration ?: 30
    var durSel by remember { mutableIntStateOf(if (dur0 in DURS) dur0 else -1) }
    var durCustom by remember { mutableStateOf(if (dur0 in DURS) "" else dur0.toString()) }
    var rep by remember { mutableStateOf(e?.repeat ?: "weekly") }
    val day0 = date ?: LocalDate.now()
    var days by remember { mutableStateOf(if (e != null && e.repeat == "weekly" && e.e.repeatDays.isNotEmpty()) e.e.repeatDays.toSet() else setOf(jsDow(if (e != null) LocalDate.parse(e.start.substring(0, 10)) else st.day))) }
    var daysTouched by remember { mutableStateOf(e != null && e.repeat == "weekly" && e.e.repeatDays.size > 1) }
    var until by remember { mutableStateOf<LocalDate?>(e?.e?.repeatUntil?.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }) }
    val savedHit = e?.link?.takeIf { it.isNotEmpty() }?.let { u -> d.links.firstOrNull { it.second == u } }
    var link by remember { mutableStateOf(e?.link ?: "") }
    var linkMode by remember { mutableStateOf(if (savedHit != null) "s" else "") }
    var reminder by remember { mutableIntStateOf(e?.reminder ?: d.defaultReminder) }
    var err by remember { mutableStateOf("") }
    var msOpen by remember { mutableStateOf(false) }; var msQ by remember { mutableStateOf("") }
    var busyNew by remember { mutableStateOf(false) }

    fun toggle(id: Int, on: Boolean) { sel = if (on) sel + id else sel - id; if (!touched) title = autoName(sel) }
    val back = { st.go(if (st.params["fromStudent"] == true) Scr.SFORM else Scr.DAY, "view" to "day") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (e != null && e.cancelled) MuCard(Modifier.fillMaxWidth(), bg = Mu.CancelBg) { Muted("هذه الحصة ملغاة؛ تظهر في الجدول بشكل معطّل ولا تُحتسب ضمن عدد حصص الطالب.") }
        Label("الطلاب (فردي أو مجموعة)")
        if (d.students.isEmpty()) Muted("أضف طلاباً أولاً من صفحة الطلاب") else {
            val arr = d.students.filter { it.id in sel }
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).background(Color.White, RoundedCornerShape(10.dp)).border(1.5.dp, Mu.Bd, RoundedCornerShape(10.dp))
                .clickable { msOpen = !msOpen; msQ = "" }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (arr.isEmpty()) "اختر الطلاب" else if (arr.size <= 2) arr.joinToString("، ") { it.name } else "${arr[0].name}، ${arr[1].name} +${arr.size - 2}",
                    color = if (arr.isEmpty()) Mu.Mut else Mu.Ink, fontSize = 16.sp, modifier = Modifier.weight(1f)); Text("▾", color = Mu.Mut)
            }
            if (msOpen) Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(14.dp)).border(1.dp, Mu.Line, RoundedCornerShape(14.dp)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MuField(null, msQ, { msQ = it }, placeholder = "ابحث باسم الطالب")
                val toks = normAr(msQ).split(" ").filter { it.isNotEmpty() }
                val shown = d.students.filter { s -> val n = normAr(s.name); toks.all { n.contains(it) } }
                Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                    shown.forEach { s ->
                        Row(Modifier.fillMaxWidth().clickable { toggle(s.id, s.id !in sel) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(s.id in sel, { toggle(s.id, it) }, colors = CheckboxDefaults.colors(checkedColor = Mu.Pri)); Text(s.name, fontSize = 16.sp)
                        }
                    }
                    if (shown.isEmpty()) Muted("لا يوجد طالب بهذا الاسم")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    LinkBtn("مسح الاختيار", { sel.toList().forEach { toggle(it, false) } })
                    BtnPrimary("تم", { msOpen = false }, Modifier.width(110.dp), height = 40.dp)
                }
            }
            if (arr.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                arr.forEach { s -> Chip(s.name + " ✕", { toggle(s.id, false) }, selected = true) }
            }
        }
        MuField("عنوان الحصة", title, { title = it; touched = true }, placeholder = "اسم الطالب أو عنوان الحصة")
        Label("مكان الحصة")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            MuSelect(null, location, listOf("بدون مكان" to "") + locs.map { it to it }, { location = it }, Modifier.weight(1f))
            BtnSecondary("+", {
                scope.launch {
                    val n = st.prompt("اسم المكان الجديد")?.trim() ?: return@launch
                    if (n.isEmpty()) return@launch
                    try { st.api { addLocation(st.tid, n) }; if (n !in locs) locs = locs + n; location = n } catch (x: ApiError) { st.toast(x.message ?: "", "warn") }
                }
            }, height = 44.dp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateField("التاريخ", date, { date = it; if (it != null && !daysTouched) days = setOf(jsDow(it)) }, Modifier.weight(1f))
            TimeField("البداية", time, { time = it }, Modifier.weight(1f))
        }
        Label("المدة")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            MuSelect(null, durSel, DURS.map { "$it دقيقة" to it } + ("قيمة أخرى…" to -1), { durSel = it }, Modifier.weight(1f))
            if (durSel == -1) MuField(null, durCustom, { durCustom = it.filter { c -> c.isDigit() } }, Modifier.weight(1f), placeholder = "بالدقائق", keyboard = KeyboardType.Number)
        }
        Label("التكرار")
        Segmented(listOf("متكرر أسبوعياً", "مرة واحدة"), if (rep == "weekly") 0 else 1, { rep = if (it == 0) "weekly" else "none" })
        if (rep == "weekly") Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Label("أيام التكرار")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WEEK.forEach { (n, nm) -> Chip(nm, { daysTouched = true; days = if (n in days) (if (days.size > 1) days - n else days) else days + n }, selected = n in days) }
            }
            val dn = WEEK.filter { it.first in days }.map { it.second }
            val hint = if (dn.isEmpty()) "اختر يوماً واحداً على الأقل" else {
                var first = day0; while (jsDow(first) !in days) first = first.plusDays(1)
                "يتكرر كل ${dn.joinToString(" و")} في نفس الوقت" + if (first != day0) " · أول حصة: ${Fmt.dLong(first)}" else ""
            }
            Muted(hint)
            DateField("ينتهي في (اختياري)", until, { until = it }, clearable = true)
            if (e != null && e.repeat == "weekly") Muted("التعديل يُطبَّق على هذا الموعد وما بعده.")
        }
        Label("رابط الاجتماع")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val savedOn = linkMode == "s"; val newOn = linkMode == "n"
            val bs = Modifier.weight(1f)
            if (savedOn) BtnPrimary("رابط محفوظ", {}, bs, height = 44.dp) else BtnSecondary("رابط محفوظ", {
                if (d.links.isEmpty()) st.toast("لم تحفظ أي رابط بعد. أضفه من الإعدادات.", "warn") else linkMode = "s" }, bs, height = 44.dp)
            val lbl = if (busyNew) "جارٍ الإنشاء…" else "إنشاء رابط جديد"
            val act = {
                scope.launch {
                    busyNew = true
                    try { val u = st.createMeetLink(); link = u; linkMode = "n"; st.toast("تم إنشاء رابط جديد", "ok") } catch (x: ApiError) { st.toast(x.message ?: "", "warn") }
                    busyNew = false
                }; Unit
            }
            if (newOn) BtnPrimary(lbl, act, bs, enabled = !busyNew, height = 44.dp, fontSize = 14) else BtnSecondary(lbl, act, bs, enabled = !busyNew, height = 44.dp, fontSize = 14)
        }
        if (linkMode == "s") MuSelect("اختر من روابطك المحفوظة", d.links.firstOrNull { it.second == link }?.second ?: "", listOf("اختر رابطاً…" to "") + d.links.map { it.first to it.second }, { if (it.isNotEmpty()) link = it })
        MuField(null, link, { link = it; linkMode = "" }, ltr = true, placeholder = "الصق رابطاً أو اختر من الأعلى", keyboard = KeyboardType.Uri)
        MuSelect("التنبيه قبل الموعد", reminder, REMINDERS.map { (v, t) -> t to v }, { reminder = it })
        ErrText(err)
        BtnPrimary("حفظ الحصة", {
            val dt = date; if (dt == null) { err = "اختر التاريخ والوقت"; return@BtnPrimary }
            val dv = if (durSel == -1) durCustom.toIntOrNull() ?: 0 else durSel
            if (dv < 5) { err = "مدة الحصة 5 دقائق على الأقل"; return@BtnPrimary }
            val ids = d.students.filter { it.id in sel }.map { it.id }
            scope.launch {
                err = st.saveEventFlow(e, EventInput(kind = "lecture", title = if (sel.size == 1 && title.trim() == autoName(sel)) "" else title.trim(), location = location,
                    start = "${isoDate(dt)}T${"%02d:%02d".format(time.hour, time.minute)}", duration = dv, link = link.trim(), reminder = reminder, studentIds = ids,
                    repeat = rep, repeatUntil = if (rep == "weekly") until?.let { isoDate(it) } ?: "" else "", repeatDays = if (rep == "weekly") days.toList() else emptyList())) ?: ""
            }
        }, Modifier.fillMaxWidth())
        if (e != null) {
            val goBack = { st.day = LocalDate.parse(e.start.substring(0, 10)); st.view = "day"; st.go(Scr.DAY) }
            if (e.cancelled) BtnSecondary("إعادة تفعيل الحصة", { scope.launch { if (st.cancelLecture(e, false)) goBack() } }, Modifier.fillMaxWidth())
            else BtnSecondary(if (e.repeat == "weekly") "إلغاء حصة هذا اليوم فقط" else "إلغاء الحصة", { scope.launch { if (st.cancelLecture(e, true)) goBack() } }, Modifier.fillMaxWidth(), danger = true)
            BtnSecondary("حذف الموعد", { scope.launch { st.deleteEventFlow(e) } }, Modifier.fillMaxWidth(), danger = true)
        }
    }
}

@Composable
fun BusyScreen(st: MuState) {
    val e = st.params["ev"] as? EventOut
    var defRem by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) { defRem = st.api { settings(st.tid).defaultReminder } }
    Column(Modifier.fillMaxSize()) {
        MuHeader(if (e != null) "تعديل وقت مشغول" else "وقت مشغول", back = { st.go(Scr.DAY) })
        defRem?.let { BusyForm(st, e, it) }
    }
}

@Composable
private fun BusyForm(st: MuState, e: EventOut?, defRem: Int) {
    val scope = rememberCoroutineScope()
    val now = LocalDateTime.now()
    val start0 = if (e != null) parseDT(e.start) else LocalDateTime.of(now.toLocalDate(), LocalTime.of(minOf(22, now.hour + 1), 0))
    val end0 = start0.plusMinutes((e?.duration ?: 60).toLong())
    var reason by remember { mutableStateOf(e?.title ?: "") }
    var date by remember { mutableStateOf<LocalDate?>(if (e != null) start0.toLocalDate() else st.day) }
    var from by remember { mutableStateOf(start0.toLocalTime().withSecond(0)) }
    var to by remember { mutableStateOf(end0.toLocalTime().withSecond(0)) }
    var reminder by remember { mutableIntStateOf(e?.reminder ?: defRem) }
    var err by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MuField("السبب", reason, { reason = it }, placeholder = "مثال: موعد طبيب")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateField("التاريخ", date, { date = it }, Modifier.weight(1.3f)); TimeField("من", from, { from = it }, Modifier.weight(1f)); TimeField("إلى", to, { to = it }, Modifier.weight(1f))
        }
        MuSelect("التنبيه قبل الموعد", reminder, REMINDERS.map { (v, t) -> t to v }, { reminder = it })
        MuCard(Modifier.fillMaxWidth()) { Muted("لن يظهر أي طالب في هذا الوقت، وسيُحجز في الجدول.") }
        ErrText(err)
        BtnPrimary("حفظ", {
            val dt = date; if (dt == null) { err = "اختر التاريخ والوقت"; return@BtnPrimary }
            val mins = (to.hour * 60 + to.minute) - (from.hour * 60 + from.minute)
            if (mins <= 0) { err = "وقت النهاية يجب أن يكون بعد البداية"; return@BtnPrimary }
            scope.launch { err = st.saveEventFlow(e, EventInput(kind = "busy", title = reason.trim(), start = "${isoDate(dt)}T${"%02d:%02d".format(from.hour, from.minute)}", duration = mins, link = "", reminder = reminder, studentIds = emptyList())) ?: "" }
        }, Modifier.fillMaxWidth())
        if (e != null) BtnSecondary("حذف الموعد", { scope.launch { st.deleteEventFlow(e) } }, Modifier.fillMaxWidth(), danger = true)
    }
}
