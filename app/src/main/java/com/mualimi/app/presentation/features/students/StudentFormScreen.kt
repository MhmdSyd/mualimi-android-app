package com.mualimi.app.presentation.features.students

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.core.ui.AppButton
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppTextField
import com.mualimi.app.core.ui.ArabicDates
import com.mualimi.app.core.ui.BackHeader
import com.mualimi.app.core.ui.DateField
import com.mualimi.app.core.ui.ErrorBanner
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.core.ui.ToggleRow
import com.mualimi.app.core.ui.digitsOnly
import com.mualimi.app.domain.model.AnchorKind
import com.mualimi.app.domain.model.CalcMethod
import com.mualimi.app.domain.model.PaymentType
import com.mualimi.app.domain.model.Student
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.domain.payment.PaymentCalculator
import com.mualimi.app.presentation.theme.AppColors

/** إضافة / تعديل طالب: الاسم، السن، المؤهل، العنوان، رقم الموبايل، المبلغ + طريقة الحساب + نوع الدفع. */
@Composable
fun StudentFormScreen(teacher: Teacher, studentId: String?, onBack: () -> Unit, vm: StudentFormViewModel = hiltViewModel()) {
    LaunchedEffect(teacher.uid, studentId) { vm.bind(teacher.uid, studentId) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val f = ui.form
    Column(Modifier.fillMaxSize().imePadding()) {
        BackHeader(if (studentId == null) "طالب جديد" else "تعديل الطالب", onBack)
        if (ui.loading) { LoadingContent(); return@Column }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppTextField("الاسم", f.name, { v -> vm.update { it.copy(name = v) } }, errorText = if (ui.nameError) "الاسم مطلوب" else null)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppTextField("السن", f.age, { v -> vm.update { it.copy(age = v.digitsOnly()) } }, Modifier.weight(1f), keyboardType = KeyboardType.Number, errorText = if (ui.ageError) "سن غير صالح" else null)
                AppTextField("المؤهل", f.qualification, { v -> vm.update { it.copy(qualification = v) } }, Modifier.weight(2f))
            }
            AppTextField("العنوان", f.address, { v -> vm.update { it.copy(address = v) } })
            AppTextField("رقم الموبايل", f.phone, { v -> vm.update { it.copy(phone = v) } }, keyboardType = KeyboardType.Phone, ltr = true)
            AppTextField("المبلغ (ج.م)", f.amount, { v -> vm.update { it.copy(amount = v) } }, keyboardType = KeyboardType.Decimal, errorText = if (ui.amountError) "أدخل مبلغاً صحيحاً" else null)

            Text("طريقة الحساب", style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
            ToggleRow(listOf("شهري", "عدد حصص"), f.calcMethod.ordinal, { i -> vm.update { it.copy(calcMethod = CalcMethod.entries[i]) } })

            if (f.calcMethod == CalcMethod.MONTHLY) {
                AppCard {
                    Text("نقطة بداية الحساب", style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
                    val kinds = listOf(AnchorKind.LAST_PAYMENT, AnchorKind.FIRST_LESSON)
                    ToggleRow(listOf("تاريخ آخر دفعة", "تاريخ أول حصة"), kinds.indexOf(f.anchorKind).coerceAtLeast(0), { i -> vm.update { it.copy(anchorKind = kinds[i]) } })
                    DateField(if (f.anchorKind == AnchorKind.FIRST_LESSON) "تاريخ أول حصة" else "تاريخ آخر دفعة", f.anchorDate, { d -> vm.update { it.copy(anchorDate = d) } }, Modifier.padding(top = 8.dp))
                    val preview = Student("", "", "", 0, monthlyFeeMinor = 1, paymentType = f.paymentType, anchorKind = f.anchorKind, anchorEpochDay = f.anchorDate.toEpochDay())
                    val calc = PaymentCalculator()
                    val cycle = calc.firstCycleStart(preview)
                    if (cycle != null) {
                        val w = calc.dueWindow(preview, java.time.YearMonth.from(cycle))
                        Text("موعد الدفع القادم: من ${ArabicDates.dayMonth(w.start)} إلى ${ArabicDates.dayMonth(w.end)} · يتكرر شهرياً", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                    }
                }
            } else {
                AppCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppTextField("عدد الحصص في الدورة", f.perCycle, { v -> vm.update { it.copy(perCycle = v.digitsOnly()) } }, Modifier.weight(1f), keyboardType = KeyboardType.Number, errorText = if (ui.perCycleError) "أدخل رقماً" else null)
                        AppTextField("رقم الحصة الحالية", f.counter, { v -> vm.update { it.copy(counter = v.digitsOnly()) } }, Modifier.weight(1f), keyboardType = KeyboardType.Number)
                    }
                    Text(
                        "الحالي: ${f.counter.ifBlank { "0" }} من ${f.perCycle.ifBlank { "0" }}. يزيد العداد تلقائياً بعد انتهاء وقت كل حصة غير ملغاة، وعند الوصول للعدد تصبح الحالة «مستحق الدفع».",
                        style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted,
                    )
                }
            }

            Text("نوع الدفع", style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
            ToggleRow(listOf("مقدم", "مؤخر"), f.paymentType.ordinal, { i -> vm.update { it.copy(paymentType = PaymentType.entries[i]) } })
            if (f.calcMethod == CalcMethod.MONTHLY) {
                Text(
                    if (f.paymentType == PaymentType.PREPAID) "مقدم: تُستحق الدفعة من اليوم 1 إلى 5 من كل دورة (محسوبة من التاريخ أعلاه)، ثم يصبح متأخراً."
                    else "مؤخر: تُستحق الدفعة من اليوم 25 حتى نهاية الدورة (محسوبة من التاريخ أعلاه)، ثم يصبح متأخراً.",
                    style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted,
                )
            }
            if (ui.saveFailed) ErrorBanner("تعذّر حفظ الطالب. حاول مرة أخرى.")
        }
        AppButton("حفظ الطالب", { vm.save(onBack) }, Modifier.navigationBarsPadding().padding(16.dp), loading = ui.saving)
    }
}
