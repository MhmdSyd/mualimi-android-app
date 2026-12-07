package com.mualimi.app.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mualimi.app.core.util.ArabicDates
import com.mualimi.app.domain.academy.CalcMethod
import com.mualimi.app.domain.academy.PaymentInfo
import com.mualimi.app.domain.academy.PaymentStatus
import com.mualimi.app.domain.academy.PaymentType
import com.mualimi.app.domain.academy.Student

fun PaymentStatus.label(): String = when (this) {
    PaymentStatus.Paid -> "تم الدفع"
    PaymentStatus.Due -> "مستحق الدفع"
    PaymentStatus.Late -> "متأخر"
    PaymentStatus.NotDue -> "غير مستحق الدفع"
}

fun PaymentStatus.style(): PaymentStatusStyle = when (this) {
    PaymentStatus.Paid -> PaymentStatusStyle.Paid
    PaymentStatus.Due -> PaymentStatusStyle.Due
    PaymentStatus.Late -> PaymentStatusStyle.Late
    PaymentStatus.NotDue -> PaymentStatusStyle.NotDue
}

@Composable
fun StatusBadgeFor(status: PaymentStatus, modifier: Modifier = Modifier) = PaymentStatusBadge(status.label(), status.style(), modifier)

fun PaymentType.label(): String = if (this == PaymentType.Advance) "مقدم" else "مؤخر"

fun Double.money(): String = if (this % 1.0 == 0.0) toLong().toString() else "%.2f".format(this)

fun Student.calcLabel(): String =
    if (calcMethod == CalcMethod.Monthly) "شهري" else "عدد حصص ${lessonCounter.coerceAtLeast(0)}/$lessonsPerCycle"

/** "القادم: …" text of the student card. */
fun Student.nextText(info: PaymentInfo): String =
    if (calcMethod == CalcMethod.Monthly) info.dueFrom?.let { ArabicDates.shortDate(it) }.orEmpty()
    else if (info.status == PaymentStatus.Due) "الآن" else "بعد ${info.lessonsRemaining} حصص"
