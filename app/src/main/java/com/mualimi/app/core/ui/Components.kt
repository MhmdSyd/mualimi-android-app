package com.mualimi.app.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.mualimi.app.R
import com.mualimi.app.core.util.toLatinDigits
import com.mualimi.app.presentation.theme.AppColors

/* ---- Reusable components from the approved design system (shared by all features) ---- */

private val ButtonShape = RoundedCornerShape(12.dp)

/** زر أساسي: filled teal, 48dp, radius 12. */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = AppColors.Primary, contentColor = Color.White,
            disabledContainerColor = AppColors.Primary.copy(alpha = 0.6f), disabledContentColor = Color.White,
        ),
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.5.dp)
        else Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** زر ثانوي: white with teal outline (or [color] override, e.g. red for destructive). */
@Composable
fun AppOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    color: Color = AppColors.Primary,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = ButtonShape,
        border = BorderStroke(1.5.dp, color),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = color),
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = color, strokeWidth = 2.5.dp)
        else Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Label above a 44dp bordered field, matching the design's input style. */
@Composable
fun AppTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    ltr: Boolean = false,
    password: Boolean = false,
    numberOnly: Boolean = false,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
        BasicTextField(
            value = value,
            onValueChange = { v -> onValueChange(if (numberOnly) v.toLatinDigits().filter { it.isDigit() } else v) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboardType),
            visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = AppColors.Text,
                textDirection = if (ltr) TextDirection.Ltr else TextDirection.Content,
                textAlign = if (ltr) TextAlign.End else TextAlign.Start,
            ),
            cursorBrush = SolidColor(AppColors.Primary),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .background(Color.White, shape)
                .border(1.5.dp, if (errorText != null) AppColors.LateFg else AppColors.InputBorder, shape)
                .padding(horizontal = 12.dp),
            decorationBox = { inner ->
                Box(Modifier.heightIn(min = 44.dp), contentAlignment = Alignment.CenterStart) { inner() }
            },
        )
        if (errorText != null) Text(errorText, style = MaterialTheme.typography.bodySmall, color = AppColors.LateFg)
    }
}

/** Teal screen header (the design's `.h`). Status-bar area is painted by the app root. */
@Composable
fun AppHeader(title: String, modifier: Modifier = Modifier, actions: @Composable () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().background(AppColors.Primary).padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
        actions()
    }
}

/** White rounded card with hairline border (the design's `.c`). */
@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth()
            .background(Color.White, RoundedCornerShape(14.dp))
            .border(1.dp, AppColors.Border, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { content() }
}

/** Pill badge; use the PaymentStatusBadge presets so statuses look identical everywhere. */
@Composable
fun StatusBadge(text: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.background(container, RoundedCornerShape(99.dp)).padding(horizontal = 10.dp, vertical = 2.dp),
        color = content,
        style = MaterialTheme.typography.labelSmall,
    )
}

enum class PaymentStatusStyle(val container: Color, val content: Color) {
    Paid(AppColors.PaidBg, AppColors.PaidFg),
    Due(AppColors.DueBg, AppColors.DueFg),
    Late(AppColors.LateBg, AppColors.LateFg),
    NotDue(AppColors.Tint, AppColors.TextMuted),
}

@Composable
fun PaymentStatusBadge(text: String, status: PaymentStatusStyle, modifier: Modifier = Modifier) =
    StatusBadge(text, status.container, status.content, modifier)

@Composable
fun ErrorBanner(message: String, modifier: Modifier = Modifier) {
    Text(
        message,
        modifier = modifier.fillMaxWidth().background(AppColors.LateBg, RoundedCornerShape(12.dp)).padding(12.dp),
        color = AppColors.LateFg,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
fun LoadingContent(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = AppColors.Primary)
    }
}

/** Empty-state card with optional action (design: "لا توجد محاضرات", "لم تضف أي طالب بعد"). */
@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, actionText: String? = null, onAction: () -> Unit = {}) {
    AppCard(modifier.padding(vertical = 4.dp)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextMuted, textAlign = TextAlign.Center)
            if (actionText != null) AppButton(actionText, onAction, Modifier.padding(top = 8.dp, start = 24.dp, end = 24.dp))
        }
    }
}

/** Confirmation dialog for important actions (logout, delete, record payment...). */
@Composable
fun ConfirmDialog(title: String, body: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium, color = AppColors.TextMuted) },
        confirmButton = { TextButton(onConfirm) { Text(stringResource(R.string.confirm), color = AppColors.Primary, style = MaterialTheme.typography.labelLarge) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel), color = AppColors.TextMuted, style = MaterialTheme.typography.labelLarge) } },
        containerColor = Color.White,
    )
}

/** Standard content padding used by screens (design: 16dp, 12dp gaps). */
val ScreenPadding = PaddingValues(16.dp)
