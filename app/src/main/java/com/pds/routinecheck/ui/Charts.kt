package com.pds.routinecheck.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.max

val GOAL_COLOR = Color(0xFFE53935)

fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)

@Composable
private fun NoData() {
    Text(
        "기록 없음",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 24.dp),
    )
}

@Composable
fun AxisLabels(first: String, last: String) {
    Row(Modifier.fillMaxWidth().padding(start = 40.dp)) {
        Text(first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text(last, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 점 = 매일 값, 선 = 평균선(smooth), 빨간 점선 = 목표 */
@Composable
fun LineChart(values: List<Float?>, smooth: List<Float?>?, goal: Float?) {
    if (values.all { it == null }) {
        NoData()
        return
    }
    val measurer = rememberTextMeasurer()
    val primary = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val all = values.filterNotNull() + smooth.orEmpty().filterNotNull() + listOfNotNull(goal)
    var lo = all.min()
    var hi = all.max()
    if (hi - lo < 1f) {
        lo -= 0.5f
        hi += 0.5f
    }
    val pad = (hi - lo) * 0.1f
    lo -= pad
    hi += pad
    val style = TextStyle(fontSize = 10.sp, color = labelColor)

    Column {
        Canvas(Modifier.fillMaxWidth().height(180.dp)) {
            val left = 40.dp.toPx()
            val w = size.width - left
            val h = size.height
            fun x(i: Int) = left + if (values.size <= 1) w / 2 else w * i / (values.size - 1)
            fun y(v: Float) = h - (v - lo) / (hi - lo) * h

            drawText(textMeasurer = measurer, text = fmt1(hi), topLeft = Offset(0f, 0f), style = style)
            drawText(textMeasurer = measurer, text = fmt1(lo), topLeft = Offset(0f, h - 14.dp.toPx()), style = style)

            if (goal != null) {
                drawLine(
                    GOAL_COLOR, Offset(left, y(goal)), Offset(size.width, y(goal)),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                )
            }
            values.forEachIndexed { i, v ->
                if (v != null) drawCircle(primary.copy(alpha = 0.45f), 3.dp.toPx(), Offset(x(i), y(v)))
            }
            val line = smooth ?: values
            var prev: Offset? = null
            line.forEachIndexed { i, v ->
                if (v == null) {
                    if (smooth == null) return@forEachIndexed // 원본 선은 빈 날을 건너뛰고 이어줌
                    prev = null
                } else {
                    val p = Offset(x(i), y(v))
                    val before = prev
                    if (before != null) drawLine(primary, before, p, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                    prev = p
                }
            }
        }
    }
}

/** 막대 그래프. 빨간 점선 = 목표 */
@Composable
fun BarChart(values: List<Float>, goal: Float?, color: Color) {
    if (values.all { it <= 0f }) {
        NoData()
        return
    }
    val measurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val hi = max(values.max(), goal ?: 0f) * 1.1f
    val style = TextStyle(fontSize = 10.sp, color = labelColor)

    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
        val left = 40.dp.toPx()
        val w = size.width - left
        val h = size.height
        val slot = w / values.size
        val bw = slot * 0.7f
        drawText(textMeasurer = measurer, text = fmt1(hi), topLeft = Offset(0f, 0f), style = style)
        drawText(textMeasurer = measurer, text = "0", topLeft = Offset(0f, h - 14.dp.toPx()), style = style)
        values.forEachIndexed { i, v ->
            if (v > 0f) {
                val bh = v / hi * h
                drawRect(color = color, topLeft = Offset(left + i * slot + (slot - bw) / 2, h - bh), size = Size(bw, bh))
            }
        }
        if (goal != null && goal > 0f) {
            val gy = h - goal / hi * h
            drawLine(
                GOAL_COLOR, Offset(left, gy), Offset(size.width, gy),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
            )
        }
    }
}
