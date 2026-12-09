package com.teacherapp.muallimi.ui

import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private fun rr(x: Float, y: Float, w: Float, h: Float) = Pair(Offset(x, y), Size(w, h))

/** The animated app logo (cap on a calendar): floating, swinging tassel, pulsing gold day, tap = pop. */
@Composable
fun Logo(size: Dp = 96.dp) {
    val inf = rememberInfiniteTransition(label = "logo")
    val swing by inf.animateFloat(-7f, 7f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "swing")
    val pulse by inf.animateFloat(1f, 1.14f, infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val float by inf.animateFloat(-5f, 0f, infiniteRepeatable(tween(2250, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "float")
    val pop = remember { Animatable(1f) }
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val header = remember { PathParser().parsePathString("M272 578a58 58 0 0 1 58-58h364a58 58 0 0 1 58 58v22H272z").toPath() }
    Canvas(Modifier.size(size).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
        scope.launch { spin.snapTo(0f); spin.animateTo(360f, tween(550)) }
        scope.launch { pop.animateTo(1.18f, tween(180)); pop.animateTo(1f, tween(370)) }
    }) {
        val k = this.size.width / 1024f
        translate(0f, float.dp.toPx()) {
            scale(k, k, pivot = Offset.Zero) {
                scale(pop.value, pop.value, pivot = Offset(512f, 512f)) { rotate(if (spin.value == 0f) 0f else spin.value, pivot = Offset(512f, 512f)) { drawLogo(header, swing, pulse) } }
            }
        }
    }
}

private fun DrawScope.drawLogo(header: Path, swing: Float, pulse: Float) {
    val full = Size(1024f, 1024f); val r = CornerRadius(228f, 228f)
    drawRoundRect(Brush.linearGradient(listOf(Color(0xFF1CB5A3), Color(0xFF0A5F58)), Offset(0f, 0f), Offset(1024f, 1024f)), size = full, cornerRadius = r)
    val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, 1024f, 1024f, r)) }
    androidx.compose.ui.graphics.drawscope.clipPath(clip) {
        drawCircle(Brush.radialGradient(listOf(Color(0x6B7FF2DF), Color(0x007FF2DF)), Offset(800f, 170f), 470f), 470f, Offset(800f, 170f))
    }
    val (o, s) = rr(272f, 520f, 480f, 270f); val c58 = CornerRadius(58f, 58f)
    drawRoundRect(Color(0x29000000), Offset(o.x, o.y + 14f), s, c58)
    drawRoundRect(Color.White, o, s, c58)
    drawPath(header, Color(0xFFCFF1EC))
    drawCircle(Color(0xFF0F766E), 11f, Offset(352f, 560f)); drawCircle(Color(0x730F766E), 11f, Offset(392f, 560f)); drawCircle(Color(0x730F766E), 11f, Offset(432f, 560f))
    val cell = Color(0xFFBFE6E0); val cr = CornerRadius(13f, 13f); val cs = Size(64f, 48f)
    listOf(345f to 638f, 435f to 638f, 615f to 638f, 345f to 711f, 435f to 711f, 525f to 711f, 615f to 711f).forEach { (x, y) -> drawRoundRect(cell, Offset(x, y), cs, cr) }
    scale(pulse, pulse, pivot = Offset(557f, 662f)) {
        drawRoundRect(Color(0xFFFBBF24), Offset(525f, 638f), cs, cr)
        val tick = Path().apply { moveTo(541f, 662f); lineTo(553f, 674f); lineTo(575f, 650f) }
        drawPath(tick, Color.White, style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    // cap
    drawPath(Path().apply { moveTo(362f, 360f); lineTo(362f, 450f); quadraticBezierTo(512f, 510f, 662f, 450f); lineTo(662f, 360f); close() }, Color(0xFFCFE9E5))
    fun diamond(dy: Float) = Path().apply { moveTo(512f, 222f + dy); lineTo(796f, 332f + dy); lineTo(512f, 442f + dy); lineTo(228f, 332f + dy); close() }
    drawPath(diamond(14f), Color(0x29000000)); drawPath(diamond(0f), Color.White)
    drawCircle(Color(0xFF0F766E), 17f, Offset(512f, 332f))
    drawLine(Color(0xFFFBBF24), Offset(512f, 332f), Offset(752f, 340f), 9f, StrokeCap.Round)
    rotate(swing, pivot = Offset(752f, 340f)) {
        drawLine(Color(0xFFFBBF24), Offset(752f, 340f), Offset(752f, 424f), 9f, StrokeCap.Round)
        drawRoundRect(Color(0xFFFBBF24), Offset(738f, 420f), Size(28f, 44f), CornerRadius(12f, 12f))
    }
}
