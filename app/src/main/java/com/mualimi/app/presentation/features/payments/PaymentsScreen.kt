package com.mualimi.app.presentation.features.payments

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppHeader
import com.mualimi.app.core.ui.EmptyState
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.core.ui.StatusBadgeFor
import com.mualimi.app.core.ui.calcLabel
import com.mualimi.app.core.ui.label
import com.mualimi.app.core.ui.money
import com.mualimi.app.core.ui.style
import com.mualimi.app.domain.academy.PaymentStatus
import com.mualimi.app.domain.academy.rows
import com.mualimi.app.presentation.AcademyViewModel
import com.mualimi.app.presentation.theme.AppColors

@Composable
fun PaymentsScreen(onOpenStudent: (String) -> Unit, vm: AcademyViewModel = hiltViewModel()) {
    val data by vm.data.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        AppHeader("المدفوعات")
        val d = data
        if (d == null) { LoadingContent(); return@Column }
        val rows = d.rows(today)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat("إجمالي الطلاب", rows.size, Color.White, AppColors.Text, Modifier.weight(1f))
                Stat(PaymentStatus.Paid, rows, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat(PaymentStatus.Due, rows, Modifier.weight(1f))
                Stat(PaymentStatus.Late, rows, Modifier.weight(1f))
            }
            Stat(PaymentStatus.NotDue, rows, Modifier.fillMaxWidth())
            Text("يحتاجون متابعة", style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
            val attention = rows.filter { it.info.status == PaymentStatus.Late || it.info.status == PaymentStatus.Due }
                .sortedBy { if (it.info.status == PaymentStatus.Late) 0 else 1 }
            if (attention.isEmpty()) EmptyState("لا توجد مدفوعات تحتاج متابعة", "كل الطلاب مسددون أو لم يحن موعد دفعهم بعد")
            attention.forEach { r ->
                AppCard(Modifier.clickable { onOpenStudent(r.student.id) }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(r.student.name, style = MaterialTheme.typography.titleMedium)
                        StatusBadgeFor(r.info.status)
                    }
                    Text("${r.student.amount.money()} ج.م · ${r.student.calcLabel()}", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
                }
            }
        }
    }
}

@Composable
private fun Stat(status: PaymentStatus, rows: List<com.mualimi.app.domain.academy.StudentRow>, modifier: Modifier) {
    val st = status.style()
    Stat(status.label(), rows.count { it.info.status == status }, st.container, st.content, modifier)
}

@Composable
private fun Stat(label: String, value: Int, container: Color, content: Color, modifier: Modifier) {
    Column(modifier.background(container, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = content)
        Text(value.toString(), style = MaterialTheme.typography.headlineLarge, color = content)
    }
}
