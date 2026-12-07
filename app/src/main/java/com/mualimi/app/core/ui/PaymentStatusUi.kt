package com.mualimi.app.core.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.mualimi.app.R
import com.mualimi.app.domain.model.PaymentType
import com.mualimi.app.domain.payment.PaymentMethod
import com.mualimi.app.domain.payment.PaymentState

/*
 * Single mapping from payment state to label + colors. Use it everywhere a payment status is shown
 * (payments list, student list, home dashboard) so statuses stay identical across the app.
 */

@StringRes
fun PaymentState.labelRes(): Int = when (this) {
    PaymentState.PAID -> R.string.status_paid
    PaymentState.DUE -> R.string.status_due
    PaymentState.OVERDUE -> R.string.status_overdue
    PaymentState.NOT_DUE -> R.string.status_not_due
}

fun PaymentState.style(): PaymentStatusStyle = when (this) {
    PaymentState.PAID -> PaymentStatusStyle.Paid // green
    PaymentState.DUE -> PaymentStatusStyle.Due // orange / yellow
    PaymentState.OVERDUE -> PaymentStatusStyle.Late // red
    PaymentState.NOT_DUE -> PaymentStatusStyle.Awaiting // neutral
}

@StringRes
fun PaymentType.labelRes(): Int = when (this) {
    PaymentType.PREPAID -> R.string.pay_type_prepaid
    PaymentType.POSTPAID -> R.string.pay_type_postpaid
}

@StringRes
fun PaymentMethod.labelRes(): Int = when (this) {
    PaymentMethod.CASH -> R.string.method_cash
    PaymentMethod.BANK_TRANSFER -> R.string.method_bank_transfer
    PaymentMethod.WALLET -> R.string.method_wallet
    PaymentMethod.OTHER -> R.string.method_other
}

@Composable
fun PaymentStateBadge(state: PaymentState, modifier: Modifier = Modifier) =
    PaymentStatusBadge(stringResource(state.labelRes()), state.style(), modifier)

@Composable
fun moneyText(minor: Long): String = stringResource(R.string.money_format, MoneyFormat.format(minor))
