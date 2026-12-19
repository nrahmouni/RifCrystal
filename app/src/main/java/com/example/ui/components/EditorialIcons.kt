package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Custom thin-line luxury mineralogy vector icons matching the editorial specimen design.
 */
@Composable
fun CrystalEmblemIcon(
    color: Color,
    strokeWidthPx: Float = 2.6f,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val top = Offset(w * 0.50f, h * 0.06f)
        val ul = Offset(w * 0.22f, h * 0.34f)
        val ur = Offset(w * 0.78f, h * 0.34f)
        val ll = Offset(w * 0.24f, h * 0.72f)
        val lr = Offset(w * 0.76f, h * 0.72f)
        val bot = Offset(w * 0.50f, h * 0.95f)
        val midL = Offset(w * 0.42f, h * 0.50f)
        val midR = Offset(w * 0.60f, h * 0.50f)

        val outline = Path().apply {
            moveTo(top.x, top.y)
            lineTo(ur.x, ur.y)
            lineTo(lr.x, lr.y)
            lineTo(bot.x, bot.y)
            lineTo(ll.x, ll.y)
            lineTo(ul.x, ul.y)
            close()
        }
        val stroke = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(outline, color = color, style = stroke)
        // Internal facet ridge lines
        drawLine(color, top, midL, strokeWidth = strokeWidthPx * 0.8f)
        drawLine(color, top, midR, strokeWidth = strokeWidthPx * 0.8f)
        drawLine(color, midL, bot, strokeWidth = strokeWidthPx * 0.8f)
        drawLine(color, midR, bot, strokeWidth = strokeWidthPx * 0.8f)
        drawLine(color, ul, midL, strokeWidth = strokeWidthPx * 0.7f)
        drawLine(color, ur, midR, strokeWidth = strokeWidthPx * 0.7f)
        drawLine(color, midL, midR, strokeWidth = strokeWidthPx * 0.7f)
    }
}

@Composable
fun WaveformBarsIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val heights = floatArrayOf(0.28f, 0.58f, 0.92f, 0.66f, 0.40f)
        val step = w / 5f
        val cy = h * 0.5f
        heights.forEachIndexed { idx, frac ->
            val x = step * idx + step * 0.5f
            val half = h * frac * 0.46f
            drawLine(
                color = color,
                start = Offset(x, cy - half),
                end = Offset(x, cy + half),
                strokeWidth = w * 0.08f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun DiamondOutlineIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.25f, h * 0.22f)
            lineTo(w * 0.75f, h * 0.22f)
            lineTo(w * 0.94f, h * 0.44f)
            lineTo(w * 0.50f, h * 0.88f)
            lineTo(w * 0.06f, h * 0.44f)
            close()
        }
        val sw = w * 0.065f
        drawPath(p, color, style = Stroke(sw, join = StrokeJoin.Round))
        drawLine(color, Offset(w * 0.06f, h * 0.44f), Offset(w * 0.94f, h * 0.44f), sw * 0.85f)
        drawLine(color, Offset(w * 0.36f, h * 0.22f), Offset(w * 0.50f, h * 0.88f), sw * 0.8f)
        drawLine(color, Offset(w * 0.64f, h * 0.22f), Offset(w * 0.50f, h * 0.88f), sw * 0.8f)
    }
}

@Composable
fun TetrahedronOutlineIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val top = Offset(w * 0.50f, h * 0.12f)
        val bl = Offset(w * 0.10f, h * 0.82f)
        val br = Offset(w * 0.90f, h * 0.82f)
        val center = Offset(w * 0.50f, h * 0.62f)
        val sw = w * 0.065f
        val p = Path().apply {
            moveTo(top.x, top.y)
            lineTo(br.x, br.y)
            lineTo(bl.x, bl.y)
            close()
        }
        drawPath(p, color, style = Stroke(sw, join = StrokeJoin.Round))
        drawLine(color, top, center, sw * 0.85f)
        drawLine(color, bl, center, sw * 0.85f)
        drawLine(color, br, center, sw * 0.85f)
    }
}

@Composable
fun FractureBranchIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.085f
        drawLine(color, Offset(w * 0.22f, h * 0.16f), Offset(w * 0.44f, h * 0.48f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.44f, h * 0.48f), Offset(w * 0.72f, h * 0.44f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.44f, h * 0.48f), Offset(w * 0.30f, h * 0.84f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.72f, h * 0.44f), Offset(w * 0.86f, h * 0.24f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.72f, h * 0.44f), Offset(w * 0.82f, h * 0.78f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.22f, h * 0.56f), Offset(w * 0.10f, h * 0.44f), sw * 0.8f, StrokeCap.Round)
    }
}

@Composable
fun AnvilNavIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.07f
        val p = Path().apply {
            moveTo(w * 0.08f, h * 0.30f)
            lineTo(w * 0.90f, h * 0.30f)
            lineTo(w * 0.90f, h * 0.44f)
            lineTo(w * 0.66f, h * 0.52f)
            lineTo(w * 0.68f, h * 0.72f)
            lineTo(w * 0.82f, h * 0.84f)
            lineTo(w * 0.18f, h * 0.84f)
            lineTo(w * 0.32f, h * 0.72f)
            lineTo(w * 0.34f, h * 0.52f)
            lineTo(w * 0.10f, h * 0.44f)
            close()
        }
        drawPath(p, color, style = Stroke(sw, join = StrokeJoin.Round))
    }
}

@Composable
fun VaultBoxNavIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.072f
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.14f, h * 0.14f),
            size = Size(w * 0.72f, h * 0.72f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = Stroke(sw)
        )
        drawCircle(color = color, radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(sw))
        drawCircle(color = color, radius = w * 0.055f, center = Offset(w * 0.50f, h * 0.50f))
        drawCircle(color = color, radius = w * 0.045f, center = Offset(w * 0.72f, h * 0.28f))
    }
}
