package com.rotagozu.app.ui.record

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rotagozu.app.config.DetectionConfig
import com.rotagozu.app.data.recording.GraphPoint
import kotlin.math.abs
import kotlin.math.max

/** Grafiğin düşey ekseninde her zaman gösterilen en küçük aralık (m/s²). */
private const val MIN_AXIS_RANGE = 12f

/**
 * Düşey ivmenin canlı grafiği. Kesikli çizgiler o anki algılama eşiğini, kırmızı
 * noktalar algılanan anomalileri gösterir. En yeni örnek sağdadır.
 */
@Composable
fun AccelerationGraph(points: List<GraphPoint>, modifier: Modifier = Modifier) {
    val lineColor = MaterialTheme.colorScheme.primary
    val axisColor = MaterialTheme.colorScheme.outline
    val anomalyColor = MaterialTheme.colorScheme.error

    Canvas(
        modifier.semantics {
            contentDescription = "Canlı ivme grafiği. Kırmızı noktalar algılanan sarsıntılardır."
        },
    ) {
        val range = points.fold(MIN_AXIS_RANGE) { acc, p -> max(acc, max(abs(p.value), p.threshold)) }
        val stepX = size.width / (DetectionConfig.GRAPH_SAMPLE_COUNT - 1)
        val startX = size.width - (points.size - 1) * stepX
        fun x(index: Int) = startX + index * stepX
        fun y(value: Float) = size.height / 2 * (1 - value / range)

        drawLine(axisColor, Offset(0f, y(0f)), Offset(size.width, y(0f)), 1.dp.toPx())
        if (points.size < 2) return@Canvas

        val valuePath = Path()
        val upperPath = Path()
        val lowerPath = Path()
        points.forEachIndexed { i, point ->
            if (i == 0) {
                valuePath.moveTo(x(i), y(point.value))
                upperPath.moveTo(x(i), y(point.threshold))
                lowerPath.moveTo(x(i), y(-point.threshold))
            } else {
                valuePath.lineTo(x(i), y(point.value))
                upperPath.lineTo(x(i), y(point.threshold))
                lowerPath.lineTo(x(i), y(-point.threshold))
            }
        }
        val dashed = Stroke(
            width = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())),
        )
        drawPath(upperPath, axisColor, style = dashed)
        drawPath(lowerPath, axisColor, style = dashed)
        drawPath(valuePath, lineColor, style = Stroke(2.dp.toPx()))
        points.forEachIndexed { i, point ->
            if (point.isAnomaly) drawCircle(anomalyColor, 6.dp.toPx(), Offset(x(i), y(point.value)))
        }
    }
}
