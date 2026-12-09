package com.teacherapp.muallimi.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The web app's SVG icons (24x24 stroke icons), drawn from the same path data. */
object IconPaths {
    const val home = "M3 11l9-8 9 8v10H3z"
    const val day = "M4 6h16v14H4zM4 10h16M9 3v4M15 3v4"
    const val students = "M16 20v-2a4 4 0 00-8 0v2M12 12a3 3 0 100-6 3 3 0 000 6z"
    const val pay = "M3 7h18v12H3zM3 11h18M7 15h3"
    const val settings = "M12 15a3 3 0 100-6 3 3 0 000 6zM12 2v3M12 19v3M2 12h3M19 12h3"
}

@Composable
fun StrokeIcon(path: String, color: Color, size: Dp = 22.dp, strokeWidth: Float = 2f, modifier: Modifier = Modifier) {
    val p = remember(path) { PathParser().parsePathString(path).toPath() }
    Canvas(modifier.size(size)) {
        val k = this.size.width / 24f
        scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(p, color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun GoogleG(size: Dp = 20.dp) {
    val paths = remember {
        listOf(
            0xFFEA4335 to "M24 9.5c3.5 0 6.6 1.2 9.1 3.6l6.8-6.8C35.8 2.4 30.3 0 24 0 14.6 0 6.5 5.4 2.6 13.2l7.9 6.1C12.4 13.6 17.7 9.5 24 9.5z",
            0xFF4285F4 to "M46.5 24.5c0-1.6-.1-3.1-.4-4.5H24v9h12.7c-.6 3-2.3 5.5-4.8 7.2l7.5 5.8c4.4-4.1 7.1-10.1 7.1-17.5z",
            0xFFFBBC05 to "M10.5 28.7c-.5-1.5-.8-3-.8-4.7s.3-3.2.8-4.7l-7.9-6.1C.9 16.4 0 20.1 0 24s.9 7.6 2.6 10.8l7.9-6.1z",
            0xFF34A853 to "M24 48c6.5 0 11.9-2.1 15.9-5.8l-7.5-5.8c-2.1 1.4-4.8 2.3-8.4 2.3-6.3 0-11.6-4.1-13.5-9.8l-7.9 6.1C6.5 42.6 14.6 48 24 48z"
        ).map { Color(it.first) to PathParser().parsePathString(it.second).toPath() }
    }
    Canvas(Modifier.size(size)) {
        val k = this.size.width / 48f
        scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) { paths.forEach { (c, p) -> drawPath(p, c) } }
    }
}
