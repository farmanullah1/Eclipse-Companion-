package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.domain.EqBand

@Composable
fun EqMiniSparkline(
    bands: List<EqBand>,
    lineColor: Color,
    fillColor: Color = lineColor.copy(alpha = 0.22f),
    zeroLineColor: Color = lineColor.copy(alpha = 0.25f),
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f || bands.isEmpty()) return@Canvas

        val midY = height / 2f
        drawLine(
            color = zeroLineColor,
            start = Offset(0f, midY),
            end = Offset(width, midY),
            strokeWidth = 1.dp.toPx()
        )

        val stepX = if (bands.size > 1) width / (bands.size - 1) else width
        val padY = 2.dp.toPx()
        val usableH = (height - padY * 2f).coerceAtLeast(2f)

        val points = bands.mapIndexed { index, band ->
            val normY = ((12f - band.gainDb) / 24f).coerceIn(0f, 1f)
            Offset(index * stepX, padY + normY * usableH)
        }

        val path = Path()
        val fillPath = Path()
        path.moveTo(points.first().x, points.first().y)
        fillPath.moveTo(points.first().x, height)
        fillPath.lineTo(points.first().x, points.first().y)

        for (i in 0 until points.size - 1) {
            val p0 = points[i]
            val p1 = points[i + 1]
            val c1x = p0.x + (p1.x - p0.x) * 0.5f
            path.cubicTo(c1x, p0.y, c1x, p1.y, p1.x, p1.y)
            fillPath.cubicTo(c1x, p0.y, c1x, p1.y, p1.x, p1.y)
        }

        fillPath.lineTo(points.last().x, height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(fillColor, Color.Transparent),
                startY = 0f,
                endY = height
            )
        )

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}
