package com.mualimi.app.presentation.features.students

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.R
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppChip
import com.mualimi.app.core.ui.AppHeader
import com.mualimi.app.core.ui.AppOutlinedButton
import com.mualimi.app.core.ui.AppTextField
import com.mualimi.app.core.ui.ArabicDates
import com.mualimi.app.core.ui.EmptyState
import com.mualimi.app.core.ui.ErrorBanner
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.core.ui.PaymentStateBadge
import com.mualimi.app.core.ui.labelRes
import com.mualimi.app.core.ui.moneyText
import com.mualimi.app.domain.model.CalcMethod
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.domain.payment.PaymentState
import com.mualimi.app.presentation.theme.AppColors

/** الطلاب: search, filter by payment status, one card per student. */
@Composable
fun StudentsScreen(teacher: Teacher, onOpen: (String) -> Unit, onAdd: () -> Unit, vm: StudentsViewModel = hiltViewModel()) {
    LaunchedEffect(teacher.uid) { vm.bind(teacher.uid) }
    val ui by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        AppHeader(stringResource(R.string.nav_students)) { AppChip("+ إضافة", selected = false, onClick = onAdd) }
        when {
            ui.isLoading -> LoadingContent()
            ui.loadFailed -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ErrorBanner("تعذّر تحميل الطلاب")
                AppOutlinedButton("إعادة المحاولة", vm::retry)
            }
            ui.items.isEmpty() -> Column(Modifier.padding(16.dp)) {
                EmptyState("لم تضف أي طالب بعد", "أضف طلابك لتبدأ بجدولة الحصص ومتابعة المدفوعات", actionText = "+ إضافة أول طالب", onAction = onAdd)
            }
            else -> {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppTextField("بحث بالاسم", ui.query, vm::setQuery)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppChip("الكل", ui.filter == null, { vm.setFilter(null) })
                        PaymentState.entries.forEach { st -> AppChip(stringResource(st.labelRes()), ui.filter == st, { vm.setFilter(st) }) }
                    }
                }
                val shown = ui.visible
                if (shown.isEmpty()) {
                    Text("لا توجد نتائج", Modifier.padding(16.dp), color = AppColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(shown, key = { it.student.id }) { item -> StudentCard(item, onOpen) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentCard(item: StudentItem, onOpen: (String) -> Unit) {
    val s = item.student
    AppCard(Modifier.clickable { onOpen(s.id) }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(s.name + if (s.active) "" else " (متوقف)", style = MaterialTheme.typography.titleMedium)
            PaymentStateBadge(item.status.state)
        }
        val calc = if (s.calcMethod == CalcMethod.MONTHLY) "شهري"
        else "عدد حصص ${s.lessonCounter.coerceAtLeast(0)}/${s.lessonsPerCycle}"
        val next = if (s.calcMethod == CalcMethod.MONTHLY) item.status.nextDue?.let { ArabicDates.dayMonth(it) }.orEmpty()
        else if (item.status.lessonsRemaining == 0) "الآن" else "بعد ${item.status.lessonsRemaining} حصص"
        Text(
            "${if (s.age > 0) "${s.age} سنة · " else ""}${moneyText(s.monthlyFeeMinor)} · $calc · ${stringResource(s.paymentType.labelRes())} · القادم: $next",
            style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted,
        )
    }
}
