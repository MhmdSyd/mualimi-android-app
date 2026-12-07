package com.mualimi.app.presentation.features.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.core.ui.AppButton
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppChip
import com.mualimi.app.core.ui.AppHeader
import com.mualimi.app.core.ui.AppOutlinedButton
import com.mualimi.app.core.ui.EmptyState
import com.mualimi.app.core.ui.HeaderChip
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.core.util.ArabicDates
import com.mualimi.app.domain.academy.AcademyData
import com.mualimi.app.domain.academy.Lesson
import com.mualimi.app.presentation.AcademyViewModel
import com.mualimi.app.presentation.theme.AppColors
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

private val HourHeight: Dp = 56.dp
private val LabelWidth: Dp = 52.dp

@Composable
fun ScheduleScreen(
    onAddLesson: (LocalDate) -> Unit,
    onAddBusy: (LocalDate) -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenBusy: (String) -> Unit,
    vm: AcademyViewModel = hiltViewModel(),
) {
    val data by vm.data.collectAsStateWithLifecycle()
    var epochDay by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var mode by rememberSaveable { mutableStateOf(0) } // 0 = daily, 1 = weekly
    val date = LocalDate.ofEpochDay(epochDay)

    Column(Modifier.fillMaxSize()) {
        AppHeader("الجدول") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HeaderChip("يومي", mode == 0) { mode = 0 }
                HeaderChip("أسبوعي", mode == 1) { mode = 1 }
            }
        }
        val d = data
        if (d == null) { LoadingContent(); return@Column }

        val step = if (mode == 0) 1L else 7L
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                AppChip("السابق ›", false, { epochDay -= step })
                Text(
                    if (mode == 0) ArabicDates.fullDate(date) else "${ArabicDates.shortDate(ArabicDates.weekStart(date))} – ${ArabicDates.shortDate(ArabicDates.weekStart(date).plusDays(6))}",
                    Modifier.clickable { epochDay = LocalDate.now().toEpochDay() },
                    style = MaterialTheme.typography.titleMedium,
                )
                AppChip("‹ التالي", false, { epochDay += step })
            }
            if (mode == 0) {
                val lessons = d.lessons.filter { it.startAt.toLocalDate() == date }
                if (lessons.isEmpty()) {
                    EmptyState("لا توجد حصص في هذا اليوم", "ابدأ بجدولة حصة جديدة لطلابك")
                } else {
                    DayTimeline(lessons, d, onClick = { if (it.isBusy) onOpenBusy(it.id) else onOpenLesson(it.id) })
                }
            } else {
                val start = ArabicDates.weekStart(date)
                (0L..6L).map { start.plusDays(it) }.forEach { day ->
                    val ls = d.lessons.filter { it.startAt.toLocalDate() == day }.sortedBy { it.startAt }
                    AppCard(Modifier.clickable { epochDay = day.toEpochDay(); mode = 0 }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ArabicDates.fullDate(day), style = MaterialTheme.typography.titleMedium)
                            Text("${ls.count { !it.isBusy }} حصص", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                        }
                        Text(
                            if (ls.isEmpty()) "يوم فارغ" else ls.joinToString(" · ") { ArabicDates.time(it.startAt.toLocalTime()) },
                            style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted,
                        )
                    }
                }
            }
        }
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppButton("+ حصة", { onAddLesson(date) }, Modifier.weight(1f))
            AppOutlinedButton("+ وقت مشغول", { onAddBusy(date) }, Modifier.weight(1f))
        }
    }
}

/** Google-Calendar-style day grid: each lesson is a block as tall as its duration. */
@Composable
fun DayTimeline(lessons: List<Lesson>, data: AcademyData, onClick: (Lesson) -> Unit) {
    val startHour = min(8, lessons.minOf { it.startAt.hour })
    val endMinutes = lessons.maxOf { min(it.startAt.hour * 60 + it.startAt.minute + it.durationMin, 24 * 60) }
    val endHour = max(22, ceil(endMinutes / 60.0).toInt()).coerceAtMost(24)
    val total = HourHeight * (endHour - startHour)
    val shape = RoundedCornerShape(14.dp)

    Box(Modifier.fillMaxWidth().height(total + 1.dp).clip(shape).background(androidx.compose.ui.graphics.Color.White)) {
        for (h in startHour..endHour) {
            Box(Modifier.fillMaxWidth().offset(y = HourHeight * (h - startHour))) {
                HorizontalDivider(color = AppColors.Border)
                if (h < endHour) Text(
                    "${if (h % 12 == 0) 12 else h % 12} ${if (h < 12) "ص" else "م"}",
                    Modifier.padding(start = 8.dp, top = 2.dp).align(Alignment.TopStart),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp)),
                    color = AppColors.TextMuted,
                )
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize().padding(start = LabelWidth, end = 8.dp)) {
            layoutColumns(lessons).forEach { (l, col, cols) ->
                val startMin = l.startAt.hour * 60 + l.startAt.minute - startHour * 60
                val colWidth = maxWidth / cols
                val tint = if (l.isBusy) AppColors.Tint else androidx.compose.ui.graphics.Color(0xFFD5EEEB)
                val accent = if (l.isBusy) AppColors.Disabled else AppColors.Primary
                val names = l.studentIds.mapNotNull { id -> data.students.firstOrNull { it.id == id }?.name }.joinToString("، ")
                Column(
                    Modifier.offset(x = colWidth * col, y = HourHeight * (startMin / 60f))
                        .width(colWidth - 2.dp).height(max(HourHeight.value * l.durationMin / 60f, 20f).dp)
                        .clip(RoundedCornerShape(8.dp)).background(tint)
                        .clickable { onClick(l) }.padding(horizontal = 8.dp, vertical = 1.dp),
                ) {
                    Text(
                        if (l.isBusy) "وقت مشغول${if (l.title.isNotBlank()) ": ${l.title}" else ""}" else l.title.ifBlank { names },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = androidx.compose.ui.unit.TextUnit(12f, androidx.compose.ui.unit.TextUnitType.Sp)),
                        color = accent, maxLines = 1,
                    )
                    if (l.durationMin >= 30) Text(
                        "${ArabicDates.timeRange(l.startAt, l.durationMin)}${if (l.location.isNotBlank()) " · ${l.location}" else ""}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp)),
                        color = AppColors.TextMuted, maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Places overlapping lessons side by side: returns (lesson, column, columnsInCluster). */
internal fun layoutColumns(ls: List<Lesson>): List<Triple<Lesson, Int, Int>> {
    val result = mutableListOf<Triple<Lesson, Int, Int>>()
    var cluster = mutableListOf<Lesson>()
    var clusterEnd: LocalDateTime = LocalDateTime.MIN
    fun flush() {
        if (cluster.isEmpty()) return
        val columnEnds = mutableListOf<LocalDateTime>()
        val assigned = cluster.map { l ->
            var c = columnEnds.indexOfFirst { !it.isAfter(l.startAt) }
            if (c == -1) { columnEnds.add(l.endAt); c = columnEnds.lastIndex } else columnEnds[c] = l.endAt
            l to c
        }
        assigned.forEach { (l, c) -> result.add(Triple(l, c, columnEnds.size)) }
        cluster = mutableListOf()
    }
    for (l in ls.sortedBy { it.startAt }) {
        if (cluster.isNotEmpty() && !l.startAt.isBefore(clusterEnd)) flush()
        clusterEnd = if (cluster.isEmpty()) l.endAt else maxOf(clusterEnd, l.endAt)
        cluster.add(l)
    }
    flush()
    return result
}
