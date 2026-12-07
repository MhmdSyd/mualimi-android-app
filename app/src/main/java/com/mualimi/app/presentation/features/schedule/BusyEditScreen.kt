package com.mualimi.app.presentation.features.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.core.ui.AppButton
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppOutlinedButton
import com.mualimi.app.core.ui.AppTextField
import com.mualimi.app.core.ui.BackHeader
import com.mualimi.app.core.ui.ConfirmDialog
import com.mualimi.app.core.ui.DateField
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.core.ui.TimeField
import com.mualimi.app.domain.academy.Lesson
import com.mualimi.app.presentation.AcademyViewModel
import com.mualimi.app.presentation.theme.AppColors
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

/** وقت مشغول: a personal slot without students. */
@Composable
fun BusyEditScreen(busyId: String?, initialDate: LocalDate, onBack: () -> Unit, vm: AcademyViewModel = hiltViewModel()) {
    val data by vm.data.collectAsStateWithLifecycle()
    var loaded by remember(busyId) { mutableStateOf(busyId == null) }
    var reason by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(initialDate) }
    var from by remember { mutableStateOf(LocalTime.of(19, 30)) }
    var to by remember { mutableStateOf(LocalTime.of(20, 30)) }
    var confirmDelete by remember { mutableStateOf(false) }

    val existing = data?.lessons?.firstOrNull { it.id == busyId && it.isBusy }
    LaunchedEffect(existing, loaded) {
        if (!loaded && existing != null) {
            reason = existing.title; date = existing.startAt.toLocalDate(); from = existing.startAt.toLocalTime()
            to = existing.endAt.toLocalTime(); loaded = true
        }
    }
    val minutes = Duration.between(from, to).toMinutes().toInt()

    Column(Modifier.fillMaxSize()) {
        BackHeader(if (busyId == null) "وقت مشغول" else "تعديل الوقت المشغول", onBack)
        if (!loaded) { LoadingContent(); return@Column }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppTextField("السبب", reason, { reason = it })
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DateField("التاريخ", date, { date = it }, Modifier.weight(1.4f))
                TimeField("من", from, { from = it }, Modifier.weight(1f))
                TimeField("إلى", to, { to = it }, Modifier.weight(1f))
            }
            if (minutes <= 0) Text("وقت النهاية يجب أن يكون بعد البداية", color = AppColors.LateFg, style = MaterialTheme.typography.bodySmall)
            AppCard { Text("لن يظهر أي طالب في هذا الوقت، وسيُحجز في الجدول.", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted) }
        }
        Column(Modifier.navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton("حفظ", {
                if (minutes > 0) {
                    vm.saveLesson(Lesson(busyId ?: UUID.randomUUID().toString(), reason.trim(), emptyList(), LocalDateTime.of(date, from), minutes, "", null, isBusy = true))
                    onBack()
                }
            }, enabled = minutes > 0)
            if (busyId != null) AppOutlinedButton("حذف", { confirmDelete = true }, color = AppColors.LateFg)
        }
        if (confirmDelete) ConfirmDialog("حذف الوقت المشغول", "سيتم حذفه من الجدول.", { vm.deleteLesson(busyId!!); onBack() }, { confirmDelete = false })
    }
}
