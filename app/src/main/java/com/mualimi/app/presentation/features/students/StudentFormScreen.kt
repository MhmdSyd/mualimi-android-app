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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.core.ui.AppButton
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.BackHeader
import com.mualimi.app.core.ui.AppTextField
import com.mualimi.app.core.ui.DateField
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.core.ui.ToggleRow
import com.mualimi.app.core.util.ArabicDates
import com.mualimi.app.domain.academy.AnchorKind
import com.mualimi.app.domain.academy.CalcMethod
import com.mualimi.app.domain.academy.PaymentCalculator
import com.mualimi.app.domain.academy.PaymentType
import com.mualimi.app.domain.academy.Student
import com.mualimi.app.presentation.AcademyViewModel
import com.mualimi.app.presentation.theme.AppColors
import java.time.LocalDate
import java.util.UUID

@Composable
fun StudentFormScreen(studentId: String?, onBack: () -> Unit, vm: AcademyViewModel = hiltViewModel()) {
    val data by vm.data.collectAsStateWithLifecycle()
    var loaded by remember(studentId) { mutableStateOf(studentId == null) }
    var name by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("") }
    var qualification by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var calc by remember { mutableStateOf(CalcMethod.Monthly) }
    var ptype by remember { mutableStateOf(PaymentType.Advance) }
    var anchorKind by remember { mutableStateOf(AnchorKind.LastPayment) }
    var anchorDate by remember { mutableStateOf(LocalDate.now()) }
    var perCycle by remember { mutableStateOf(Student.DEFAULT_LESSONS_PER_CYCLE.toString()) }
    var counter by remember { mutableStateOf("0") }
    var submitted by remember { mutableStateOf(false) }

    val existing = data?.students?.firstOrNull { it.id == studentId }
    LaunchedEffect(existing, loaded) {
        if (!loaded && existing != null) {
            name = existing.name; age = existing.age?.toString().orEmpty(); qualification = existing.qualification
            address = existing.address; phone = existing.phone; amount = existing.amount.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() }
            calc = existing.calcMethod; ptype = existing.paymentType; anchorKind = existing.anchorKind; anchorDate = existing.anchorDate
            perCycle = existing.lessonsPerCycle.toString(); counter = existing.lessonCounter.toString()
            loaded = true
        }
    }

    val amountValue = amount.toDoubleOrNull()
    val perValue = perCycle.toIntOrNull()
    val counterValue = counter.toIntOrNull()
    val nameError = if (submitted && name.isBlank()) "الاسم مطلوب" else null
    val amountError = if (submitted && (amountValue == null || amountValue <= 0)) "أدخل مبلغاً صحيحاً" else null
    val perError = if (submitted && calc == CalcMethod.Lessons && (perValue == null || perValue < 1)) "أدخل عدداً صحيحاً" else null

    Column(Modifier.fillMaxSize().imePadding()) {
        BackHeader(if (studentId == null) "طالب جديد" else "تعديل الطالب", onBack)
        if (!loaded) { LoadingContent(); return@Column }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppTextField("الاسم", name, { name = it }, errorText = nameError)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppTextField("السن", age, { age = it }, Modifier.weight(1f), keyboardType = KeyboardType.Number, numberOnly = true)
                AppTextField("المؤهل", qualification, { qualification = it }, Modifier.weight(2f))
            }
            AppTextField("العنوان", address, { address = it })
            AppTextField("رقم الموبايل", phone, { phone = it }, keyboardType = KeyboardType.Phone, ltr = true)
            AppTextField("المبلغ (ج.م)", amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, keyboardType = KeyboardType.Decimal, errorText = amountError)

            Text("طريقة الحساب", style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
            ToggleRow(listOf("شهري", "عدد حصص"), calc.ordinal, { calc = CalcMethod.entries[it] })

            if (calc == CalcMethod.Monthly) {
                AppCard {
                    Text("نقطة بداية الحساب", style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
                    ToggleRow(listOf("تاريخ آخر دفعة", "تاريخ أول حصة"), anchorKind.ordinal, { anchorKind = AnchorKind.entries[it] })
                    DateField(if (anchorKind == AnchorKind.LastPayment) "تاريخ آخر دفعة" else "تاريخ أول حصة", anchorDate, { anchorDate = it }, Modifier.padding(top = 8.dp))
                    val preview = Student("", "", null, "", "", "", 0.0, CalcMethod.Monthly, ptype, anchorKind, anchorDate)
                    val cycle = PaymentCalculator.firstCycleStart(preview)
                    val (from, to) = PaymentCalculator.window(ptype, cycle)
                    Text(
                        "موعد الدفع القادم: من ${ArabicDates.shortDate(from)} إلى ${ArabicDates.shortDate(to)} · يتكرر شهرياً",
                        style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted,
                    )
                }
            } else {
                AppCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppTextField("عدد الحصص في الدورة", perCycle, { perCycle = it }, Modifier.weight(1f), keyboardType = KeyboardType.Number, numberOnly = true, errorText = perError)
                        AppTextField("رقم الحصة الحالية", counter, { counter = it }, Modifier.weight(1f), keyboardType = KeyboardType.Number, numberOnly = true)
                    }
                    Text(
                        "الحالي: ${counterValue ?: 0} من ${perValue ?: 0}. يزيد العداد تلقائياً عند اكتمال كل حصة، وعند الوصول للعدد تصبح الحالة «مستحق الدفع».",
                        style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted,
                    )
                }
            }

            Text("نوع الدفع", style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
            ToggleRow(listOf("مقدم", "مؤخر"), ptype.ordinal, { ptype = PaymentType.entries[it] })
            if (calc == CalcMethod.Monthly) {
                Text(
                    if (ptype == PaymentType.Advance) "مقدم: تُستحق الدفعة من اليوم 1 إلى 5 من كل دورة (محسوبة من التاريخ أعلاه)، ثم يصبح متأخراً."
                    else "مؤخر: تُستحق الدفعة من اليوم 25 حتى نهاية الدورة (محسوبة من التاريخ أعلاه)، ثم يصبح متأخراً.",
                    style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted,
                )
            }
        }
        AppButton("حفظ الطالب", {
            submitted = true
            val valid = name.isNotBlank() && amountValue != null && amountValue > 0 && (calc == CalcMethod.Monthly || (perValue != null && perValue >= 1))
            if (valid) {
                vm.saveStudent(
                    Student(
                        id = studentId ?: UUID.randomUUID().toString(),
                        name = name.trim(), age = age.toIntOrNull(), qualification = qualification.trim(),
                        address = address.trim(), phone = phone.trim(), amount = amountValue!!,
                        calcMethod = calc, paymentType = ptype, anchorKind = anchorKind, anchorDate = anchorDate,
                        lessonsPerCycle = perValue ?: Student.DEFAULT_LESSONS_PER_CYCLE,
                        lessonCounter = counterValue ?: 0,
                        cyclePaid = existing?.cyclePaid ?: false,
                    ),
                )
                onBack()
            }
        }, Modifier.navigationBarsPadding().padding(16.dp))
    }
}
