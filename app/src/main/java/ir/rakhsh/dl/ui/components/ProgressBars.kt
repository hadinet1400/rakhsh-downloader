package ir.rakhsh.dl.ui.components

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
import ir.rakhsh.dl.data.db.DownloadPartEntity
import ir.rakhsh.dl.data.model.PartSlice
import kotlin.math.min

/**
 * The ADM-style segment view: one cell per connection.
 *
 * Cells are laid out across the file, so you can see uneven connections at a glance — every cell
 * of the transfer filling at its own pace instead of one anonymous percentage.
 */
@Composable
fun SegmentedProgress(
    parts: List<PartSlice>,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
    maxCells: Int = 32,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = MaterialTheme.colorScheme.primary
    val doneColor = MaterialTheme.colorScheme.secondary

    Canvas(modifier.fillMaxWidth().height(height)) {
        if (parts.isEmpty()) {
            drawRoundRect(trackColor, cornerRadius = CornerRadius(size.height / 2f))
            return@Canvas
        }

        val cells = min(parts.size, maxCells)
        val gap = 3.dp.toPx()
        val cellWidth = ((size.width - gap * (cells - 1)) / cells).coerceAtLeast(0.5f)
        val radius = CornerRadius(size.height / 2f)

        for (index in 0 until cells) {
            // Merge the parts that fall into this cell when there are more parts than cells.
            val from = index * parts.size / cells
            val to = ((index + 1) * parts.size / cells).coerceAtLeast(from + 1)
            val slice = parts.subList(from, to)
            val fraction = slice.map { it.progress }.average().toFloat().coerceIn(0f, 1f)
            val allDone = slice.all { it.done }

            val x = index * (cellWidth + gap)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(x, 0f),
                size = Size(cellWidth, size.height),
                cornerRadius = radius,
            )
            if (fraction > 0f) {
                drawRoundRect(
                    color = if (allDone) doneColor else activeColor,
                    topLeft = Offset(x, 0f),
                    size = Size((cellWidth * fraction).coerceAtLeast(1f), size.height),
                    cornerRadius = radius,
                )
            }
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
