package com.mualimi.app.presentation.features.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.R
import com.mualimi.app.core.ui.AppButton
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppHeader
import com.mualimi.app.core.ui.AppOutlinedButton
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.core.util.ArabicDates
import com.mualimi.app.domain.academy.PaymentStatus
import com.mualimi.app.domain.academy.rows
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.presentation.AcademyViewModel
import com.mualimi.app.presentation.theme.AppColors
import java.time.LocalDateTime

@Composable
fun HomeScreen(teacher: Teacher, onAddLesson: () -> Unit, onAddBusy: () -> Unit, vm: AcademyViewModel = hiltViewModel()) {
    val data by vm.data.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxSize()) {
        AppHeader(stringResource(R.string.home_greeting, teacher.name)) {
            Text(ArabicDates.fullDate(today), color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
        }
        val d = data
        if (d == null) { LoadingContent(); return@Column }
        val todayLessons = d.lessons.filter { !it.isBusy && it.startAt.toLocalDate() == today }
        val needPay = d.rows(today).count { it.info.status == PaymentStatus.Due || it.info.status == PaymentStatus.Late }
        val now = LocalDateTime.now()
        val next = d.lessons.filter { !it.isBusy && it.endAt.isAfter(now) }.minByOrNull { it.startAt }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppCard(Modifier.weight(1f)) { Text("حصص اليوم", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted); Text("${todayLessons.size}", style = MaterialTheme.typography.headlineLarge) }
                AppCard(Modifier.weight(1f)) { Text("طلاب بحاجة للدفع", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted); Text("$needPay", style = MaterialTheme.typography.headlineLarge, color = if (needPay > 0) AppColors.LateFg else AppColors.Text) }
            }
            Text("الحصة القادمة", style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
            if (next == null) {
                AppCard { Text("لا توجد حصص قادمة", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextMuted) }
            } else {
                val names = next.studentIds.mapNotNull { id -> d.students.firstOrNull { it.id == id }?.name }.joinToString("، ")
                AppCard {
                    Text(next.title.ifBlank { names }, style = MaterialTheme.typography.titleMedium)
                    Text("${ArabicDates.fullDate(next.startAt.toLocalDate())} · ${ArabicDates.timeRange(next.startAt, next.durationMin)}", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                    Text("$names${if (next.location.isNotBlank()) " · ${next.location}" else ""}", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                    next.meetLink?.let { link ->
                        AppButton("فتح رابط الاجتماع", { uri.openUri(if (link.startsWith("http")) link else "https://$link") }, Modifier.padding(top = 6.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppOutlinedButton("+ حصة", onAddLesson, Modifier.weight(1f))
                AppOutlinedButton("+ وقت مشغول", onAddBusy, Modifier.weight(1f))
            }
        }
    }
}
