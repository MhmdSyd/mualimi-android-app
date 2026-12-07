package com.mualimi.app.presentation.features.students

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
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
import com.mualimi.app.core.ui.BackHeader
import com.mualimi.app.core.ui.ConfirmDialog
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.core.ui.StatusBadgeFor
import com.mualimi.app.core.ui.calcLabel
import com.mualimi.app.core.ui.label
import com.mualimi.app.core.ui.money
import com.mualimi.app.core.util.ArabicDates
import com.mualimi.app.domain.academy.CalcMethod
import com.mualimi.app.domain.academy.PaymentStatus
import com.mualimi.app.domain.academy.rows
import com.mualimi.app.presentation.AcademyViewModel
import com.mualimi.app.presentation.theme.AppColors

private enum class Pending { Pay, Delete }

@Composable
fun StudentDetailScreen(studentId: String, onBack: () -> Unit, onEdit: () -> Unit, vm: AcademyViewModel = hiltViewModel()) {
    val data by vm.data.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<Pending?>(null) }
    val d = data
    val row = d?.rows(today)?.firstOrNull { it.student.id == studentId }
    // The student was deleted (or never existed): leave the screen.
    LaunchedEffect(d != null, row == null) { if (d != null && row == null) onBack() }

    Column(Modifier.fillMaxSize()) {
        BackHeader(row?.student?.name.orEmpty(), onBack, action = "تعديل", onAction = onEdit)
        if (d == null || row == null) { LoadingContent(); return@Column }
        val s = row.student
        val info = row.info
        val payments = d.payments.filter { it.studentId == s.id }.sortedByDescending { it.date }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("الحالة", color = AppColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                    StatusBadgeFor(info.status)
                }
                Text("${s.age?.let { "$it سنة · " }.orEmpty()}${s.amount.money()} ج.م · ${s.calcLabel()} · ${s.paymentType.label()}", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                val more = listOf("المؤهل: ${s.qualification}", "العنوان: ${s.address}", "الموبايل: ${s.phone}").filterNot { it.endsWith(": ") }
                if (more.isNotEmpty()) Text(more.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                if (s.calcMethod == CalcMethod.Monthly && info.dueFrom != null && info.dueUntil != null) {
                    Text("فترة الدفع: من ${ArabicDates.shortDate(info.dueFrom!!)} إلى ${ArabicDates.shortDate(info.dueUntil!!)}", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                }
            }
            if (s.calcMethod == CalcMethod.Lessons) {
                AppCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("عداد الحصص", style = MaterialTheme.typography.titleMedium)
                        Text("${s.lessonCounter.coerceAtLeast(0)} / ${s.lessonsPerCycle}", style = MaterialTheme.typography.titleMedium)
                    }
                    LinearProgressIndicator(
                        progress = { (s.lessonCounter.coerceAtLeast(0).toFloat() / s.lessonsPerCycle).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        color = AppColors.Primary, trackColor = AppColors.Tint,
                    )
                    Text(
                        if (s.lessonCounter < 0) "رصيد حصص مدفوعة مقدماً: ${-s.lessonCounter}" else "يزيد تلقائياً عند اكتمال كل حصة في الجدول.",
                        style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted,
                    )
                }
            }
            Text("سجل المدفوعات", style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
            if (payments.isEmpty()) {
                AppCard { Text("لا توجد مدفوعات مسجلة بعد", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextMuted) }
            }
            payments.forEach { p ->
                AppCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${ArabicDates.dateWithYear(p.date)} · ${p.amount.money()} ج.م" + (p.lessonsPaid?.let { " · $it حصص" } ?: ""), style = MaterialTheme.typography.bodyMedium)
                        StatusBadgeFor(PaymentStatus.Paid)
                    }
                }
            }
        }
        Column(Modifier.navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton("تسجيل دفعة", { pending = Pending.Pay })
            AppOutlinedButton("حذف الطالب", { pending = Pending.Delete }, color = AppColors.LateFg)
        }

        when (pending) {
            Pending.Pay -> ConfirmDialog(
                "تأكيد تسجيل الدفعة",
                if (s.calcMethod == CalcMethod.Lessons)
                    "سيتم خصم ${s.lessonsPerCycle} حصص مدفوعة من عداد ${s.name} (${s.lessonCounter} ← ${s.lessonCounter - s.lessonsPerCycle}) وترحيل أي حصص زائدة، وبدء دورة جديدة تلقائياً."
                else "سيتم تسجيل دفعة ${s.name} بقيمة ${s.amount.money()} ج.م وحساب موعد الدفع القادم تلقائياً.",
                onConfirm = { vm.recordPayment(s.id); pending = null }, onDismiss = { pending = null },
            )
            Pending.Delete -> ConfirmDialog(
                "حذف الطالب", "سيتم حذف ${s.name} وسجل مدفوعاته نهائياً. لا يمكن التراجع.",
                onConfirm = { vm.deleteStudent(s.id); pending = null }, onDismiss = { pending = null },
            )
            null -> Unit
        }
    }
}
