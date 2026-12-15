package com.pds.routinecheck.ui

import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

val MEAL_COLORS = listOf(
    Color(0xFF78909C), // 단식
    Color(0xFF81C784), // 절반
    Color(0xFF2E7D32), // 적정
    Color(0xFFFB8C00), // 초과
    Color(0xFFE53935), // 과식
)
val KEPT_COLOR = Color(0xFF2E7D32)
val BROKEN_COLOR = Color(0xFFE53935)

@Composable
fun SectionCard(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (trailing != null) trailing()
            }
            content()
        }
    }
}

/** 버튼 여러 개 중 하나 선택. 선택된 것을 다시 누르면 해제(null). */
@Composable
fun SegmentedSelector(
    options: List<String>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    colors: List<Color>? = null,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEachIndexed { i, label ->
            val isSel = selected == i
            val selColor = colors?.getOrNull(i) ?: MaterialTheme.colorScheme.primary
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSel) selColor else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onSelect(if (isSel) null else i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

private val DOW = arrayOf("월", "화", "수", "목", "금", "토", "일")

fun formatDate(d: LocalDate): String =
    "${d.year}년 ${d.monthValue}월 ${d.dayOfMonth}일 (${DOW[d.dayOfWeek.value - 1]})"

fun formatMonthDay(d: LocalDate): String = "${d.monthValue}/${d.dayOfMonth}"

fun formatWeight(w: Double): String = String.format(Locale.US, "%.1f", w)

fun formatMinutes(m: Int): String = when {
    m < 60 -> "${m}분"
    m % 60 == 0 -> "${m / 60}시간"
    else -> "${m / 60}시간 ${m % 60}분"
}

fun nowHm(): String {
    val t = LocalTime.now()
    return String.format(Locale.US, "%02d:%02d", t.hour, t.minute)
}

fun showTimePicker(ctx: Context, initial: String?, onPick: (String) -> Unit) {
    val t = initial?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: LocalTime.now()
    TimePickerDialog(
        ctx,
        { _, h, m -> onPick(String.format(Locale.US, "%02d:%02d", h, m)) },
        t.hour,
        t.minute,
        true,
    ).show()
}
