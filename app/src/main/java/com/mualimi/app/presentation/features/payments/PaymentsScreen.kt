package com.mualimi.app.presentation.features.payments

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mualimi.app.R
import com.mualimi.app.core.ui.AppButton
import com.mualimi.app.core.ui.AppCard
import com.mualimi.app.core.ui.AppHeader
import com.mualimi.app.core.ui.AppOutlinedButton
import com.mualimi.app.core.ui.AppTextField
import com.mualimi.app.core.ui.ArabicDates
import com.mualimi.app.core.ui.ConfirmDialog
import com.mualimi.app.core.ui.EmptyState
import com.mualimi.app.core.ui.ErrorBanner
import com.mualimi.app.core.ui.LoadingContent
import com.mualimi.app.core.ui.MoneyFormat
import com.mualimi.app.core.ui.PaymentStateBadge
import com.mualimi.app.core.ui.PaymentStatusBadge
import com.mualimi.app.core.ui.labelRes
import com.mualimi.app.core.ui.moneyText
import com.mualimi.app.core.ui.style
import com.mualimi.app.domain.model.Teacher
import com.mualimi.app.domain.payment.PaymentMethod
import com.mualimi.app.domain.payment.PaymentState
import com.mualimi.app.domain.payment.StudentMonthPayment
import com.mualimi.app.presentation.theme.AppColors
import java.time.LocalDate

/** Payments tab: every student with this month's payment status, one-tap "paid", and payment recording. */
@Composable
fun PaymentsScreen(teacher: Teacher, viewModel: PaymentsViewModel = hiltViewModel()) {
    LaunchedEffect(teacher.uid) { viewModel.bind(teacher.uid) }
    val ui by viewModel.state.collectAsStateWithLifecycle()
    PaymentsContent(
        ui = ui,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onCurrentMonth = viewModel::goToCurrentMonth,
        onFilter = viewModel::setFilter,
        onRetry = viewModel::retry,
        onClearError = viewModel::clearError,
        onRecord = viewModel::record,
        onMarkPaid = { id, done -> viewModel.markPaid(id, done) },
        onClearPayment = { id, done -> viewModel.clearPayment(id, done) },
    )
}

@Composable
fun PaymentsContent(
    ui: PaymentsUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onCurrentMonth: () -> Unit,
    onFilter: (PaymentFilter) -> Unit,
    onRetry: () -> Unit,
    onClearError: () -> Unit,
    onRecord: (studentId: String, amount: String, method: PaymentMethod, notes: String, onDone: () -> Unit) -> Unit,
    onMarkPaid: (studentId: String, onDone: () -> Unit) -> Unit,
    onClearPayment: (paymentId: String, onDone: () -> Unit) -> Unit,
) {
    var recordingId by rememberSaveable { mutableStateOf<String?>(null) }
    var markPaidId by rememberSaveable { mutableStateOf<String?>(null) }
    var clearingId by rememberSaveable { mutableStateOf<String?>(null) }
    val rows = ui.overview?.rows.orEmpty()
    fun rowOf(id: String?) = id?.let { wanted -> rows.firstOrNull { it.student.id == wanted } }
    val monthLabel = ArabicDates.monthYear(ui.month)

    Column(Modifier.fillMaxSize()) {
        AppHeader(stringResource(R.string.nav_payments))
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                MonthSwitcher(ui, onPreviousMonth, onNextMonth, onCurrentMonth)
                when {
                    ui.loadFailed -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ErrorBanner(stringResource(R.string.payments_load_failed))
                        AppOutlinedButton(stringResource(R.string.retry), onRetry, Modifier.testTag("payments_retry"))
                    }
                    ui.isLoading || ui.overview == null -> LoadingContent()
                    else -> PaymentList(
                        ui = ui,
                        showError = recordingId == null,
                        onFilter = onFilter,
                        onRecord = { recordingId = it.student.id; onClearError() },
                        onMarkPaid = { markPaidId = it.student.id; onClearError() },
                        onClearPayment = { clearingId = it.student.id; onClearError() },
                    )
                }
            }
        }
    }

    rowOf(recordingId)?.let { row ->
        RecordPaymentDialog(
            row = row,
            isSaving = ui.isSaving,
            errorRes = ui.actionError,
            onDismiss = { recordingId = null; onClearError() },
            onSave = { amount, method, notes -> onRecord(row.student.id, amount, method, notes) { recordingId = null } },
        )
    }
    rowOf(markPaidId)?.let { row ->
        ConfirmDialog(
            title = stringResource(R.string.payments_mark_paid_title),
            body = stringResource(
                R.string.payments_mark_paid_body,
                row.student.name, monthLabel, moneyText(maxOf(row.paidMinor, row.expectedMinor)),
            ),
            onConfirm = { onMarkPaid(row.student.id) { markPaidId = null } },
            onDismiss = { markPaidId = null },
        )
    }
    rowOf(clearingId)?.let { row ->
        ConfirmDialog(
            title = stringResource(R.string.payments_clear_title),
            body = stringResource(R.string.payments_clear_body, row.student.name, monthLabel),
            onConfirm = { row.payment?.let { p -> onClearPayment(p.id) { clearingId = null } } ?: run { clearingId = null } },
            onDismiss = { clearingId = null },
        )
    }
    // Close dialogs whose student disappeared (e.g. deactivated elsewhere) instead of showing stale data.
    LaunchedEffect(rows) {
        if (recordingId != null && rowOf(recordingId) == null) recordingId = null
        if (markPaidId != null && rowOf(markPaidId) == null) markPaidId = null
        if (clearingId != null && rowOf(clearingId) == null) clearingId = null
    }
}

@Composable
private fun MonthSwitcher(ui: PaymentsUiState, onPrevious: () -> Unit, onNext: () -> Unit, onCurrent: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            // RTL: the first child sits on the right, so "previous" is on the right and its arrow points right.
            IconButton(onPrevious, Modifier.testTag("payments_prev_month")) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.payments_prev_month), tint = AppColors.Primary)
            }
            Text(
                ArabicDates.monthYear(ui.month),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("payments_month_title"),
            )
            IconButton(onNext, Modifier.testTag("payments_next_month")) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.payments_next_month), tint = AppColors.Primary)
            }
        }
        if (ui.month != ui.currentMonth) {
            TextButton(onCurrent, Modifier.testTag("payments_current_month")) {
                Text(stringResource(R.string.payments_current_month), color = AppColors.Primary, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun PaymentList(
    ui: PaymentsUiState,
    showError: Boolean,
    onFilter: (PaymentFilter) -> Unit,
    onRecord: (StudentMonthPayment) -> Unit,
    onMarkPaid: (StudentMonthPayment) -> Unit,
    onClearPayment: (StudentMonthPayment) -> Unit,
) {
    val overview = ui.overview ?: return
    val visible = ui.visibleRows
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("payments_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showError && ui.actionError != null) item { ErrorBanner(stringResource(ui.actionError)) }
        if (overview.rows.isEmpty()) {
            item {
                EmptyState(
                    title = stringResource(R.string.payments_empty_title),
                    body = stringResource(R.string.payments_empty_body),
                )
            }
            return@LazyColumn
        }
        item { SummaryCard(ui) }
        if (ui.arrears.students > 0) {
            item {
                Text(
                    stringResource(R.string.payments_arrears, ui.arrears.students, ui.arrears.months, moneyText(ui.arrears.totalMinor)),
                    modifier = Modifier.fillMaxWidth()
                        .background(AppColors.LateBg, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                        .testTag("payments_arrears"),
                    color = AppColors.LateFg,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        item { FilterRow(ui, onFilter) }
        if (visible.isEmpty()) {
            item {
                EmptyState(
                    title = stringResource(R.string.payments_filter_empty_title),
                    body = stringResource(R.string.payments_filter_empty_body),
                )
            }
        }
        items(visible, key = { it.student.id }) { row ->
            StudentPaymentCard(row, ui.isSaving, onRecord, onMarkPaid, onClearPayment)
        }
    }
}

@Composable
private fun SummaryCard(ui: PaymentsUiState) {
    val summary = ui.overview?.summary ?: return
    AppCard(Modifier.testTag("payments_summary")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat(stringResource(R.string.payments_summary_expected), moneyText(summary.expectedMinor), Modifier.weight(1f))
            Stat(stringResource(R.string.payments_summary_collected), moneyText(summary.collectedMinor), Modifier.weight(1f))
            Stat(stringResource(R.string.payments_summary_outstanding), moneyText(summary.outstandingMinor), Modifier.weight(1f))
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CountBadge(PaymentState.OVERDUE, summary.overdueCount)
            CountBadge(PaymentState.DUE, summary.dueCount)
            CountBadge(PaymentState.PAID, summary.paidCount)
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = AppColors.TextMuted)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun CountBadge(state: PaymentState, count: Int) {
    PaymentStatusBadge(stringResource(R.string.payments_count_badge, stringResource(state.labelRes()), count), state.style())
}

@Composable
private fun FilterRow(ui: PaymentsUiState, onFilter: (PaymentFilter) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PaymentFilter.entries.forEach { filter ->
            val name = filter.state?.let { stringResource(it.labelRes()) } ?: stringResource(R.string.payments_filter_all)
            FilterChip(
                selected = ui.filter == filter,
                onClick = { onFilter(filter) },
                label = { Text(stringResource(R.string.payments_filter_count, name, ui.count(filter)), style = MaterialTheme.typography.labelMedium) },
                modifier = Modifier.testTag("payments_filter_${filter.name}"),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color.White,
                    labelColor = AppColors.Text,
                    selectedContainerColor = AppColors.Primary,
                    selectedLabelColor = Color.White,
                ),
            )
        }
    }
}

@Composable
private fun StudentPaymentCard(
    row: StudentMonthPayment,
    isSaving: Boolean,
    onRecord: (StudentMonthPayment) -> Unit,
    onMarkPaid: (StudentMonthPayment) -> Unit,
    onClearPayment: (StudentMonthPayment) -> Unit,
) {
    AppCard(Modifier.testTag("payment_row_${row.student.id}")) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(row.student.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(end = 8.dp))
            PaymentStateBadge(row.state, Modifier.testTag("payment_status_${row.student.id}"))
        }
        Text(
            stringResource(R.string.payments_fee_line, stringResource(row.student.paymentType.labelRes()), moneyText(row.expectedMinor)),
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.TextMuted,
        )
        Text(detailLine(row), style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)

        if (row.state == PaymentState.PAID) {
            if (row.payment != null) {
                TextButton(onClick = { onClearPayment(row) }, enabled = !isSaving, modifier = Modifier.testTag("payment_clear_${row.student.id}")) {
                    Text(stringResource(R.string.payments_clear), color = AppColors.LateFg, style = MaterialTheme.typography.labelMedium)
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppOutlinedButton(
                    stringResource(R.string.payments_record_action),
                    { onRecord(row) },
                    Modifier.weight(1f).testTag("payment_record_${row.student.id}"),
                    enabled = !isSaving,
                )
                AppButton(
                    stringResource(R.string.payments_mark_paid),
                    { onMarkPaid(row) },
                    Modifier.weight(1f).testTag("payment_markpaid_${row.student.id}"),
                    enabled = !isSaving,
                )
            }
        }
    }
}

/** The one line that explains the status: what was paid, or when the payment is due / since when it is late. */
@Composable
private fun detailLine(row: StudentMonthPayment): String {
    val window = row.dueWindow
    return when {
        row.state == PaymentState.PAID -> {
            val paidOn = row.payment?.paidOnEpochDay?.let { LocalDate.ofEpochDay(it) }
            val method = PaymentMethod.fromKey(row.payment?.method)?.let { stringResource(it.labelRes()) } ?: row.payment?.method
            val amount = moneyText(maxOf(row.paidMinor, row.expectedMinor))
            if (paidOn != null && method != null) {
                stringResource(R.string.payments_paid_line, amount, ArabicDates.dayMonth(paidOn), method)
            } else {
                stringResource(R.string.payments_paid_amount_only, amount)
            }
        }
        row.isPartiallyPaid -> stringResource(
            R.string.payments_paid_partial,
            moneyText(row.paidMinor), moneyText(row.expectedMinor), moneyText(row.remainingMinor),
        )
        row.state == PaymentState.OVERDUE ->
            stringResource(R.string.payments_overdue_since, ArabicDates.dayMonth(window.end.plusDays(1)))
        else -> stringResource(
            R.string.payments_due_window,
            window.start.dayOfMonth, window.end.dayOfMonth, ArabicDates.monthName(window.end.month),
        )
    }
}

@Composable
private fun RecordPaymentDialog(
    row: StudentMonthPayment,
    isSaving: Boolean,
    errorRes: Int?,
    onDismiss: () -> Unit,
    onSave: (amount: String, method: PaymentMethod, notes: String) -> Unit,
) {
    var amount by rememberSaveable(row.student.id) { mutableStateOf(MoneyFormat.editable(row.remainingMinor)) }
    var methodKey by rememberSaveable(row.student.id) { mutableStateOf(PaymentMethod.CASH.key) }
    var notes by rememberSaveable(row.student.id) { mutableStateOf("") }
    val method = PaymentMethod.fromKey(methodKey) ?: PaymentMethod.CASH

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        containerColor = Color.White,
        title = { Text(stringResource(R.string.payments_record_title, row.student.name), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(Modifier.testTag("record_dialog"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (errorRes != null) ErrorBanner(stringResource(errorRes))
                AppTextField(
                    label = stringResource(R.string.payments_field_amount),
                    value = amount,
                    onValueChange = { amount = it },
                    keyboardType = KeyboardType.Decimal,
                    ltr = true,
                    modifier = Modifier.testTag("record_amount"),
                )
                Text(stringResource(R.string.payments_field_method), style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMethod.entries.forEach { option ->
                        FilterChip(
                            selected = option == method,
                            onClick = { methodKey = option.key },
                            label = { Text(stringResource(option.labelRes()), style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White,
                                labelColor = AppColors.Text,
                                selectedContainerColor = AppColors.Primary,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }
                AppTextField(
                    label = stringResource(R.string.payments_field_notes),
                    value = notes,
                    onValueChange = { notes = it },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(amount, method, notes) }, enabled = !isSaving, modifier = Modifier.testTag("record_save")) {
                Text(stringResource(R.string.payments_save), color = AppColors.Primary, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(stringResource(R.string.cancel), color = AppColors.TextMuted, style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}
