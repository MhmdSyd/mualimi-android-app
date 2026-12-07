@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.mualimi.app.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLayoutDirection
import com.mualimi.app.R

/** Approved palette (see the UI design's "نظام التصميم"). */
object AppColors {
    val Primary = Color(0xFF0F766E)
    val Background = Color(0xFFF4F7F6)
    val Surface = Color(0xFFFFFFFF)
    val Text = Color(0xFF14302D)
    val TextMuted = Color(0xFF4A6360)
    val Border = Color(0xFFDCE6E4)
    val InputBorder = Color(0xFFB8C9C6)
    val Disabled = Color(0xFF8AA09D)
    val Tint = Color(0xFFE3ECEA)
    // Payment status colors (shared so every feature renders statuses identically)
    val PaidBg = Color(0xFFDCFCE7); val PaidFg = Color(0xFF166534)
    val DueBg = Color(0xFFFEF3C7); val DueFg = Color(0xFF92400E)
    val LateBg = Color(0xFFFEE2E2); val LateFg = Color(0xFF991B1B)
}

private fun cairo(weight: FontWeight) = Font(
    resId = R.font.cairo,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val CairoFamily = FontFamily(cairo(FontWeight.Normal), cairo(FontWeight.SemiBold), cairo(FontWeight.Bold))

private fun style(size: Int, weight: FontWeight) =
    TextStyle(fontFamily = CairoFamily, fontWeight = weight, fontSize = size.sp, lineHeight = (size * 1.5f).sp)

val AppTypography = Typography(
    headlineLarge = style(28, FontWeight.Bold),
    titleLarge = style(20, FontWeight.Bold),
    titleMedium = style(16, FontWeight.Bold),
    bodyLarge = style(16, FontWeight.Normal),
    bodyMedium = style(14, FontWeight.Normal),
    bodySmall = style(13, FontWeight.Normal),
    labelLarge = style(16, FontWeight.Bold),
    labelMedium = style(12, FontWeight.SemiBold),
    labelSmall = style(13, FontWeight.SemiBold),
)

private val Scheme = lightColorScheme(
    primary = AppColors.Primary, onPrimary = Color.White,
    background = AppColors.Background, onBackground = AppColors.Text,
    surface = AppColors.Surface, onSurface = AppColors.Text,
    surfaceVariant = AppColors.Tint, onSurfaceVariant = AppColors.TextMuted,
    outline = AppColors.InputBorder, outlineVariant = AppColors.Border,
    error = AppColors.LateFg, errorContainer = AppColors.LateBg, onErrorContainer = AppColors.LateFg,
)

/** Light theme only (as designed). Forces RTL regardless of device locale. */
@Composable
fun MualimiTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = Scheme, typography = AppTypography, content = content)
    }
}
