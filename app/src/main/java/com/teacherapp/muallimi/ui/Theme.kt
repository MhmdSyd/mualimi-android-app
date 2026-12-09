package com.teacherapp.muallimi.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import com.teacherapp.muallimi.R

/** Design tokens, copied from the web app's style.css (same colors everywhere). */
object Mu {
    val Pri = Color(0xFF0F766E)
    val PriD = Color(0xFF0B5A54)
    val Bg = Color(0xFFF4F7F6)
    val Ink = Color(0xFF14302D)
    val Mut = Color(0xFF4A6360)
    val Line = Color(0xFFDCE6E4)
    val Bd = Color(0xFFB8C9C6)
    val Red = Color(0xFF991B1B)
    val Card = Color.White
    val Scrim = Color(0x8C0A1E1C)

    // badges: green / orange / red / gray
    val GreenBg = Color(0xFFDCFCE7); val GreenFg = Color(0xFF166534)
    val OrangeBg = Color(0xFFFEF3C7); val OrangeFg = Color(0xFF92400E)
    val RedBg = Color(0xFFFEE2E2); val RedFg = Color(0xFF991B1B)
    val GrayBg = Color(0xFFE3ECEA); val GrayFg = Mut

    // schedule states (like Google Calendar / Teams)
    val TodayBg = Color(0xFFE5F6EC); val TodayBd = Color(0xFF7CCB9B)
    val PastDayBg = Color(0xFFEEF1F0); val PastDayBd = Color(0xFFDDE3E2); val PastDayInk = Color(0xFF7A8C89)
    val PastBg = Color(0xFFF4F6F6)
    val CancelBg = Color(0xFFF1F3F3)
    val ChipBg = Color(0xFFD3EDE9)
    val NowLine = Color(0xFFDC2626)
}

@OptIn(ExperimentalTextApi::class)
private fun cairo(weight: Int) = Font(R.font.cairo, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val CairoFamily = FontFamily(cairo(400), cairo(600), cairo(700))

private val base = TextStyle(fontFamily = CairoFamily, color = Mu.Ink)
private val typography = Typography(
    bodyLarge = base.copy(fontSize = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp)),
    bodyMedium = base, bodySmall = base, titleLarge = base, titleMedium = base, titleSmall = base,
    labelLarge = base, labelMedium = base, labelSmall = base, headlineSmall = base, headlineMedium = base
)

/** The whole app is Arabic: always right-to-left, light theme, Cairo font. */
@Composable
fun MuTheme(content: @Composable () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val dark = isSystemInDarkTheme()   // the web app has no dark mode: same here
    MaterialTheme(
        colorScheme = lightColorScheme(primary = Mu.Pri, onPrimary = Color.White, background = Mu.Bg, surface = Color.White, onSurface = Mu.Ink, error = Mu.Red),
        typography = typography
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
    }
}
