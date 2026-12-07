package com.mualimi.app.presentation.features.students

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppChip
import com.mualimi.app.core.ui.AppHeader
import com.mualimi.app.core.ui.AppTextField
import com.mualimi.app.core.ui.EmptyState
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.core.ui.StatusBadgeFor
import com.mualimi.app.core.ui.calcLabel
import com.mualimi.app.core.ui.label
import com.mualimi.app.core.ui.money
import com.mualimi.app.core.ui.nextText
import com.mualimi.app.domain.academy.PaymentStatus
import com.mualimi.app.domain.academy.rows
import com.mualimi.app.presentation.AcademyViewModel
import com.mualimi.app.presentation.theme.AppColors

@Composable
fun StudentsScreen(onOpen: (String) -> Unit, onAdd: () -> Unit, vm: AcademyViewModel = hiltViewModel()) {
    val data by vm.data.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<PaymentStatus?>(null) }

    Column(Modifier.fillMaxSize()) {
        AppHeader("الطلاب") { AppChip("+ إضافة", selected = false, onClick = onAdd) }
        val d = data
        if (d == null) { LoadingContent(); return@Column }
        val rows = d.rows(today)
        if (rows.isEmpty()) {
            Column(Modifier.padding(16.dp)) {
                EmptyState("لم تضف أي طالب بعد", "أضف طلابك لتبدأ بجدولة الحصص ومتابعة المدفوعات", actionText = "+ إضافة أول طالب", onAction = onAdd)
            }
            return@Column
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AppTextField("بحث بالاسم", query, { query = it })
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppChip("الكل", filter == null, { filter = null })
                PaymentStatus.entries.forEach { st -> AppChip(st.label(), filter == st, { filter = st }) }
            }
        }
        val shown = rows.filter { (filter == null || it.info.status == filter) && it.student.name.contains(query.trim()) }
        if (shown.isEmpty()) {
            Text("لا توجد نتائج", Modifier.padding(16.dp), color = AppColors.TextMuted, style = MaterialTheme.typography.bodyMedium)
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(shown, key = { it.student.id }) { r ->
                    val s = r.student
                    AppCard(Modifier.clickable { onOpen(s.id) }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(s.name, style = MaterialTheme.typography.titleMedium)
                            StatusBadgeFor(r.info.status)
                        }
                        Text(
                            "${s.age?.let { "$it سنة · " }.orEmpty()}${s.amount.money()} ج.م · ${s.calcLabel()} · ${s.paymentType.label()} · القادم: ${s.nextText(r.info)}",
                            style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted,
                        )
                    }
                }
            }
        }
    }
}
