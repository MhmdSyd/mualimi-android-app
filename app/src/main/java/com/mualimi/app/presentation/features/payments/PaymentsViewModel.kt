package com.mualimi.app.presentation.features.payments

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mualimi.app.R
import com.mualimi.app.core.result.AppError
import com.mualimi.app.core.result.AppResult
import com.mualimi.app.core.ui.MoneyFormat
import com.mualimi.app.core.ui.toMessageRes
import com.mualimi.app.domain.payment.Arrears
import com.mualimi.app.domain.payment.ClearPaymentUseCase
import com.mualimi.app.domain.payment.DateProvider
import com.mualimi.app.domain.payment.MarkPaymentPaidUseCase
import com.mualimi.app.domain.payment.MonthPaymentsOverview
import com.mualimi.app.domain.payment.ObserveArrearsUseCase
import com.mualimi.app.domain.payment.ObserveMonthPaymentsUseCase
import com.mualimi.app.domain.payment.PaymentMethod
import com.mualimi.app.domain.payment.PaymentState
import com.mualimi.app.domain.payment.RecordPaymentUseCase
import com.mualimi.app.domain.payment.StudentMonthPayment
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Which students the list shows. [ALL] shows everyone with a subscription in the month. */
enum class PaymentFilter(val state: PaymentState?) {
    ALL(null),
    OVERDUE(PaymentState.OVERDUE),
    DUE(PaymentState.DUE),
    PAID(PaymentState.PAID),
    NOT_DUE(PaymentState.NOT_DUE),
}

data class PaymentsUiState(
    val month: YearMonth,
    /** The teacher's current calendar month; moves on by itself when the date changes. */
    val currentMonth: YearMonth,
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val overview: MonthPaymentsOverview? = null,
    val arrears: Arrears = Arrears(),
    val filter: PaymentFilter = PaymentFilter.ALL,
    val isSaving: Boolean = false,
    @StringRes val actionError: Int? = null,
) {
    val visibleRows: List<StudentMonthPayment>
        get() {
            val rows = overview?.rows.orEmpty()
            val wanted = filter.state ?: return rows
            return rows.filter { it.state == wanted }
        }

    fun count(filter: PaymentFilter): Int {
        val rows = overview?.rows.orEmpty()
        val wanted = filter.state ?: return rows.size
        return rows.count { it.state == wanted }
    }
}

@HiltViewModel
class PaymentsViewModel @Inject constructor(
    private val observeMonth: ObserveMonthPaymentsUseCase,
    private val observeArrears: ObserveArrearsUseCase,
    private val recordUseCase: RecordPaymentUseCase,
    private val markPaidUseCase: MarkPaymentPaidUseCase,
    private val clearUseCase: ClearPaymentUseCase,
    dates: DateProvider,
) : ViewModel() {
    private val thisMonth = YearMonth.from(dates.today())
    private val _state = MutableStateFlow(PaymentsUiState(month = thisMonth, currentMonth = thisMonth))
    val state: StateFlow<PaymentsUiState> = _state.asStateFlow()

    private var teacherId: String? = null
    private var loading: Job? = null

    fun bind(id: String) {
        if (teacherId == id) return
        teacherId = id
        load()
    }

    fun retry() = load()

    fun showMonth(month: YearMonth) {
        if (month == _state.value.month) return
        _state.update { it.copy(month = month, actionError = null) }
        load()
    }

    fun previousMonth() = showMonth(_state.value.month.minusMonths(1))
    fun nextMonth() = showMonth(_state.value.month.plusMonths(1))
    fun goToCurrentMonth() = showMonth(_state.value.currentMonth)

    fun setFilter(filter: PaymentFilter) = _state.update { it.copy(filter = filter) }
    fun clearError() = _state.update { it.copy(actionError = null) }

    /** Records a payment (added to what was already recorded for the month). [onDone] runs on success only. */
    fun record(studentId: String, amountText: String, method: PaymentMethod, notes: String, onDone: () -> Unit) {
        val amount = MoneyFormat.parseMinor(amountText)
        if (amount == null || amount <= 0) {
            _state.update { it.copy(actionError = R.string.err_invalid_amount) }
            return
        }
        perform(onDone) { id, month -> recordUseCase(id, studentId, month, amount, method, notes) }
    }

    /** One-tap "تم الدفع". */
    fun markPaid(studentId: String, onDone: () -> Unit = {}) =
        perform(onDone) { id, month -> markPaidUseCase(id, studentId, month) }

    fun clearPayment(paymentId: String, onDone: () -> Unit = {}) =
        perform(onDone) { id, _ -> clearUseCase(id, paymentId) }

    private fun load() {
        val id = teacherId ?: return
        val month = _state.value.month
        loading?.cancel()
        _state.update { it.copy(isLoading = true, loadFailed = false, overview = null, arrears = Arrears()) }
        loading = viewModelScope.launch {
            combine(observeMonth(id, month), observeArrears(id, month)) { overview, arrears -> overview to arrears }
                .catch { _state.update { it.copy(isLoading = false, loadFailed = true) } }
                .collect { (overview, arrears) ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            loadFailed = false,
                            overview = overview,
                            arrears = arrears,
                            currentMonth = YearMonth.from(overview.today),
                        )
                    }
                }
        }
    }

    private fun perform(onDone: () -> Unit, block: suspend (teacherId: String, month: YearMonth) -> AppResult<Unit>) {
        val id = teacherId ?: return
        if (_state.value.isSaving) return
        val month = _state.value.month
        _state.update { it.copy(isSaving = true, actionError = null) }
        viewModelScope.launch {
            val result = try {
                block(id, month)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppResult.Failure(AppError.Unknown(e))
            }
            when (result) {
                is AppResult.Success -> {
                    _state.update { it.copy(isSaving = false) }
                    onDone()
                }
                is AppResult.Failure -> _state.update { it.copy(isSaving = false, actionError = result.error.toMessageRes()) }
            }
        }
    }
}
