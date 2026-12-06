package app.rakhsh.downloader.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.rakhsh.downloader.data.db.DownloadPartEntity

/**
 * One small bar per connection. You can see at a glance whether the speed comes from
 * every connection pulling evenly or from one slow straggler.
 */
@Composable
fun PartsBar(
    parts: List<DownloadPartEntity>,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = MaterialTheme.colorScheme.primary
    val doneColor = MaterialTheme.colorScheme.secondary

    Canvas(modifier.fillMaxWidth().height(height)) {
        val radius = CornerRadius(size.height / 2f)
        if (parts.isEmpty()) {
            drawRoundRect(trackColor, cornerRadius = radius)
            return@Canvas
        }

        val totalSize = parts.sumOf { it.size }.toFloat().coerceAtLeast(1f)
        val gap = if (parts.size > 48) 0f else 1.5.dp.toPx()
        var x = 0f

        parts.forEach { part ->
            val segment = size.width * (part.size / totalSize)
            val barWidth = (segment - gap).coerceAtLeast(0.5f)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(x, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = radius,
            )

            val fraction = if (part.size > 0) {
                (part.downloaded.toFloat() / part.size).coerceIn(0f, 1f)
            } else {
                0f
            }
            if (fraction > 0f) {
                drawRoundRect(
                    color = if (part.done) doneColor else activeColor,
                    topLeft = Offset(x, 0f),
                    size = Size((barWidth * fraction).coerceAtLeast(0.5f), size.height),
                    cornerRadius = radius,
                )
            }
            x += segment
        }
    }
}

@Composable
fun SpeedChart(points: List<Float>, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary

    Canvas(modifier.fillMaxWidth().height(64.dp)) {
        if (points.size < 2) return@Canvas
        val max = points.max().coerceAtLeast(1f)
        val stepX = size.width / (points.size - 1)
        val path = Path()

        points.forEachIndexed { index, value ->
            val x = index * stepX
            val y = size.height - (value / max) * size.height
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
