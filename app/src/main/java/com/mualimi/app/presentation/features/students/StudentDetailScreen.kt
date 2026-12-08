package com.mualimi.app.presentation.features.students

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.core.ui.AppButton
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppOutlinedButton
import com.mualimi.app.core.ui.ArabicDates
import com.mualimi.app.core.ui.BackHeader
import com.mualimi.app.core.ui.ConfirmDialog
import com.mualimi.app.core.ui.ErrorBanner
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.core.ui.PaymentStateBadge
import com.mualimi.app.core.ui.labelRes
import com.mualimi.app.core.ui.moneyText
import com.mualimi.app.domain.model.CalcMethod
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.domain.payment.PaymentState
import com.mualimi.app.presentation.theme.AppColors
import java.time.LocalDate
import java.time.YearMonth

private enum class Pending { Pay, Delete }

@Composable
fun StudentDetailScreen(teacher: Teacher, studentId: String, onBack: () -> Unit, onEdit: () -> Unit, vm: StudentDetailViewModel = hiltViewModel()) {
    LaunchedEffect(teacher.uid, studentId) { vm.bind(teacher.uid, studentId) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<Pending?>(null) }
    LaunchedEffect(ui.deleted) { if (ui.deleted) onBack() }
    val s = ui.student

    Column(Modifier.fillMaxSize()) {
        BackHeader(s?.name.orEmpty(), onBack, action = "تعديل", onAction = onEdit)
        if (ui.loading) { LoadingContent(); return@Column }
        if (s == null) { Column(Modifier.padding(16.dp)) { ErrorBanner("لم يعد هذا الطالب موجوداً") }; return@Column }
        val status = ui.status

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (s.active) "الحالة" else "الحالة (متوقف)", color = AppColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                    status?.let { PaymentStateBadge(it.state) }
                }
                val calc = if (s.calcMethod == CalcMethod.MONTHLY) "شهري" else "عدد حصص"
                Text("${if (s.age > 0) "${s.age} سنة · " else ""}${moneyText(s.monthlyFeeMinor)} · $calc · ${stringResource(s.paymentType.labelRes())}", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                val more = listOf("المؤهل: ${s.qualification}", "العنوان: ${s.address}", "الموبايل: ${s.phone.orEmpty()}").filterNot { it.endsWith(": ") }
                if (more.isNotEmpty()) Text(more.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                if (s.calcMethod == CalcMethod.MONTHLY && status?.nextDue != null) {
                    Text("بداية فترة الدفع القادمة: ${ArabicDates.dayMonth(status.nextDue)}", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                }
            }
            if (s.calcMethod == CalcMethod.LESSONS) {
                AppCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("عداد الحصص", style = MaterialTheme.typography.titleMedium)
                        Text("${s.lessonCounter.coerceAtLeast(0)} / ${s.lessonsPerCycle}", style = MaterialTheme.typography.titleMedium)
                    }
                    LinearProgressIndicator(
                        progress = { (s.lessonCounter.coerceAtLeast(0).toFloat() / s.lessonsPerCycle).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), color = AppColors.Primary, trackColor = AppColors.Tint,
                    )
                    Text(
                        if (s.lessonCounter < 0) "رصيد حصص مدفوعة مقدماً: ${-s.lessonCounter}" else "يزيد تلقائياً بعد انتهاء وقت كل حصة غير ملغاة.",
                        style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted,
                    )
                }
            }
            Text("سجل المدفوعات", style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
            if (ui.payments.isEmpty()) AppCard { Text("لا توجد مدفوعات مسجلة بعد", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextMuted) }
            ui.payments.forEach { p ->
                AppCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        val whenPaid = p.paidOnEpochDay?.let { ArabicDates.dateWithYear(LocalDate.ofEpochDay(it)) }
                        val title = if (p.lessonsPaid != null) "${whenPaid.orEmpty()} · ${p.lessonsPaid} حصص"
                        else ArabicDates.monthYear(YearMonth.of(p.year, p.month))
                        Text("$title · ${moneyText(p.amountMinor)}", style = MaterialTheme.typography.bodyMedium)
                        PaymentStateBadge(PaymentState.PAID)
                    }
                }
            }
            if (ui.actionFailed) ErrorBanner("تعذّر تنفيذ العملية. حاول مرة أخرى.")
            if (ui.deleteBlocked) ErrorBanner("لا يمكن حذف طالب لديه مدفوعات مسجلة. يمكنك إيقافه بدلاً من ذلك.")
        }
        Column(Modifier.navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppButton("تسجيل دفعة", { pending = Pending.Pay }, enabled = s.active, loading = ui.busy)
            AppOutlinedButton(if (s.active) "إيقاف الطالب" else "إعادة تفعيل الطالب", { vm.setActive(!s.active) }, enabled = !ui.busy)
            AppOutlinedButton("حذف الطالب", { pending = Pending.Delete }, enabled = !ui.busy, color = AppColors.LateFg)
        }
        when (pending) {
            Pending.Pay -> ConfirmDialog(
                "تأكيد تسجيل الدفعة",
                if (s.calcMethod == CalcMethod.LESSONS)
                    "سيتم خصم ${s.lessonsPerCycle} حصص مدفوعة من عداد ${s.name} (${s.lessonCounter} ← ${s.lessonCounter - s.lessonsPerCycle}) وترحيل أي حصص زائدة، وبدء دورة جديدة تلقائياً."
                else "سيتم تسجيل دفعة ${s.name} بقيمة ${moneyText(s.monthlyFeeMinor)} للدورة الحالية وحساب الموعد التالي تلقائياً.",
                onConfirm = { pending = null; vm.confirmPayment() }, onDismiss = { pending = null },
            )
            Pending.Delete -> ConfirmDialog(
                "حذف الطالب", "سيتم حذف ${s.name} نهائياً إن لم تكن له مدفوعات. لا يمكن التراجع.",
                onConfirm = { pending = null; vm.delete() }, onDismiss = { pending = null; vm.dismissMessages() },
            )
            null -> Unit
        }
    }
}
