package com.pds.routinecheck.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pds.routinecheck.data.Goals
import com.pds.routinecheck.data.Habit
import com.pds.routinecheck.data.Labels
import com.pds.routinecheck.stats.GraphData
import com.pds.routinecheck.stats.RangeData
import com.pds.routinecheck.stats.Scoring
import com.pds.routinecheck.stats.StatsViewModel
import java.time.LocalDate
import java.time.YearMonth

val SCORE_GOOD = Color(0xFF43A047)
val SCORE_MID = Color(0xFFFFB300)
val SCORE_BAD = Color(0xFFE53935)
val SLEEP_COLOR = Color(0xFF5C6BC0)
val EXERCISE_COLOR = Color(0xFF26A69A)

fun scoreColor(score: Int): Color = when {
    score >= 80 -> SCORE_GOOD
    score >= 50 -> SCORE_MID
    else -> SCORE_BAD
}

@Composable
fun StatsScreen(vm: StatsViewModel, onOpenDay: (LocalDate) -> Unit) {
    LaunchedEffect(Unit) { vm.reloadGoals() }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val goals by vm.goals.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val streaks by vm.streaks.collectAsStateWithLifecycle()

    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SegmentedSelector(listOf("캘린더", "그래프"), mode, { if (it != null) mode = it })
        }
        if (mode == 0) {
            item {
                val month by vm.month.collectAsStateWithLifecycle()
                val data by vm.monthData.collectAsStateWithLifecycle()
                CalendarCard(month, data, goals, { vm.setMonth(it) }, onOpenDay)
            }
            item {
                val month by vm.month.collectAsStateWithLifecycle()
                val data by vm.monthData.collectAsStateWithLifecycle()
                MonthSummary(month, data ?: RangeData(), goals)
            }
        } else {
            item {
                val days by vm.rangeDays.collectAsStateWithLifecycle()
                val options = listOf(7, 30, 90)
                SegmentedSelector(
                    listOf("1주", "1개월", "3개월"),
                    options.indexOf(days).takeIf { it >= 0 },
                    { if (it != null) vm.setRange(options[it]) },
                )
            }
            item {
                val g by vm.graphData.collectAsStateWithLifecycle()
                g?.let { Graphs(it, goals) }
            }
        }
        item { HabitStats(habits, streaks) }
    }
}

@Composable
private fun CalendarCard(
    month: YearMonth,
    data: RangeData?,
    goals: Goals,
    onMonth: (YearMonth) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    SectionCard("캘린더") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onMonth(month.minusMonths(1)) }) {
                Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "이전 달")
            }
            Text(
                "${month.year}년 ${month.monthValue}월",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            IconButton(onClick = { onMonth(month.plusMonths(1)) }, enabled = month.isBefore(YearMonth.now())) {
                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "다음 달")
            }
        }
        val dow = listOf("일", "월", "화", "수", "목", "금", "토")
        Row(Modifier.fillMaxWidth()) {
            dow.forEachIndexed { i, d ->
                Text(
                    d,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = when (i) {
                        0 -> SCORE_BAD
                        6 -> Color(0xFF1E88E5)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
        val offset = month.atDay(1).dayOfWeek.value % 7 // 일요일 = 0
        val length = month.lengthOfMonth()
        val rows = (offset + length + 6) / 7
        val rd = data ?: RangeData()
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val dayNum = r * 7 + c - offset + 1
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp)) {
                        if (dayNum in 1..length) {
                            val date = month.atDay(dayNum)
                            val key = date.toString()
                            val score = Scoring.score(key, rd, goals)
                            val bg = when {
                                score != null -> scoreColor(score)
                                rd.hasRecord(key) -> MaterialTheme.colorScheme.outlineVariant
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            val future = date.isAfter(today)
                            var m = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (future) Color.Transparent else bg)
                            if (date == today) {
                                m = m.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                            }
                            if (!future) m = m.clickable { onOpenDay(date) }
                            Box(m, contentAlignment = Alignment.Center) {
                                Text(
                                    "$dayNum",
                                    color = if (score != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Legend(SCORE_GOOD, "80점 이상")
            Legend(SCORE_MID, "50~79")
            Legend(SCORE_BAD, "50 미만")
        }
        Text(
            "날짜를 누르면 그날 기록으로 이동해요.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(" $label", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row {
        Text(label, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun MonthSummary(month: YearMonth, d: RangeData, goals: Goals) {
    val today = LocalDate.now()
    val dates = (1..month.lengthOfMonth()).map { month.atDay(it) }.filter { !it.isAfter(today) }
    val keys = dates.map { it.toString() }
    val recorded = keys.count { d.hasRecord(it) }
    val scores = keys.mapNotNull { Scoring.score(it, d, goals) }
    val sleeps = d.days.values.mapNotNull { it.sleepMinutes }
    val exTotal = d.exercises.values.flatten().sumOf { it.minutes }
    val logs = d.logs.values.flatten()
    val weights = d.days.values.filter { it.weight != null }.sortedBy { it.date }

    SectionCard("${month.monthValue}월 요약") {
        StatLine("기록한 날", "${recorded}일 / ${dates.size}일")
        StatLine("평균 점수", if (scores.isEmpty()) "-" else "${scores.average().toInt()}점")
        StatLine("평균 수면", if (sleeps.isEmpty()) "-" else formatMinutes(sleeps.average().toInt()))
        StatLine("운동 합계", if (exTotal == 0) "-" else formatMinutes(exTotal))
        StatLine(
            "금지행동 지킴률",
            if (logs.isEmpty()) "-" else "${logs.count { it.kept } * 100 / logs.size}% (${logs.count { it.kept }}/${logs.size})",
        )
        if (weights.isNotEmpty()) {
            val first = weights.first().weight ?: 0.0
            val last = weights.last().weight ?: 0.0
            val diff = last - first
            val sign = if (diff > 0) "+" else ""
            StatLine("몸무게", "${formatWeight(first)} → ${formatWeight(last)}kg ($sign${formatWeight(diff)})")
        }
    }
}

@Composable
private fun Graphs(g: GraphData, goals: Goals) {
    val dates = (0 until g.days).map { g.start.plusDays(it.toLong()) }
    val keys = dates.map { it.toString() }
    val d = g.data
    val first = formatMonthDay(dates.first())
    val last = formatMonthDay(dates.last())

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 몸무게
        val weights = keys.map { d.days[it]?.weight?.toFloat() }
        val avg = weights.indices.map { i ->
            val window = weights.subList((i - 6).coerceAtLeast(0), i + 1).filterNotNull()
            if (window.isEmpty()) null else window.average().toFloat()
        }
        SectionCard("몸무게") {
            val recent = weights.lastOrNull { it != null }
            val firstW = weights.firstOrNull { it != null }
            if (recent != null && firstW != null) {
                val diff = recent - firstW
                val sign = if (diff > 0) "+" else ""
                Text("최근 ${formatWeight(recent.toDouble())}kg · 기간 변화 $sign${formatWeight(diff.toDouble())}kg", fontWeight = FontWeight.Medium)
            }
            LineChart(weights, avg, goals.weight?.toFloat())
            AxisLabels(first, last)
            Text(
                "점: 매일 기록 · 선: 7일 평균" + if (goals.weight != null) " · 빨간 점선: 목표" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 수면
        val sleep = keys.map { (d.days[it]?.sleepMinutes ?: 0) / 60f }
        SectionCard("수면") {
            val recorded = sleep.filter { it > 0f }
            if (recorded.isNotEmpty()) {
                Text("평균 ${formatMinutes((recorded.average() * 60).toInt())} · 목표 ${fmt1(goals.sleepHours.toFloat())}시간", fontWeight = FontWeight.Medium)
            }
            BarChart(sleep, goals.sleepHours.toFloat(), SLEEP_COLOR)
            AxisLabels(first, last)
        }

        // 운동
        val daily = keys.map { k -> d.exercises[k].orEmpty().sumOf { it.minutes }.toFloat() }
        SectionCard("운동") {
            val last7 = daily.takeLast(7).sum().toInt()
            Text("최근 7일 ${formatMinutes(last7)} / 목표 ${formatMinutes(goals.weeklyExercise)}", fontWeight = FontWeight.Medium)
            if (g.days <= 7) {
                BarChart(daily, goals.weeklyExercise / 7f, EXERCISE_COLOR)
                AxisLabels(first, last)
                Text("막대: 하루 운동(분)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val weekly = daily.reversed().chunked(7).reversed().map { it.sum() }
                BarChart(weekly, goals.weeklyExercise.toFloat(), EXERCISE_COLOR)
                AxisLabels(first, last)
                Text("막대: 7일 단위 운동 합계(분)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val byType = Labels.EXERCISE_TYPES.mapIndexed { i, name ->
                name to d.exercises.values.flatten().filter { it.type == i }.sumOf { it.minutes }
            }
            Text(
                byType.joinToString(" · ") { (n, m) -> "$n ${if (m == 0) "0분" else formatMinutes(m)}" },
                style = MaterialTheme.typography.bodySmall,
            )
        }

        // 식사
        SectionCard("식사") {
            val counts = IntArray(5)
            keys.forEach { k ->
                val day = d.days[k]
                listOfNotNull(day?.breakfast, day?.lunch, day?.dinner).forEach { if (it in 0..4) counts[it]++ }
            }
            val total = counts.sum()
            if (total == 0) {
                Text("기록 없음", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(Modifier.fillMaxWidth().height(24.dp).clip(RoundedCornerShape(6.dp))) {
                    counts.forEachIndexed { i, c ->
                        if (c > 0) Box(Modifier.weight(c.toFloat()).height(24.dp).background(MEAL_COLORS[i]))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Labels.MEAL_LEVELS.forEachIndexed { i, n -> Legend(MEAL_COLORS[i], "$n ${counts[i]}") }
                }
            }
            val snacks = keys.flatMap { d.snacks[it].orEmpty() }
            Text("간식 ${snacks.size}회", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun HabitStats(habits: List<Habit>, streaks: Map<Long, Int>) {
    SectionCard("연속 달성일") {
        if (habits.isEmpty()) {
            Text("금지행동 탭에서 항목을 추가하세요.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        habits.forEach { h ->
            val n = streaks[h.id] ?: 0
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(h.name, modifier = Modifier.weight(1f))
                Text(
                    if (n > 0) "${n}일째 지키는 중" else "-",
                    fontWeight = FontWeight.Bold,
                    color = if (n > 0) SCORE_GOOD else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
