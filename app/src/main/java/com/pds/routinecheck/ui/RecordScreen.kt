package com.pds.routinecheck.ui

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pds.routinecheck.DayViewModel
import com.pds.routinecheck.data.DayRecord
import com.pds.routinecheck.data.Exercise
import com.pds.routinecheck.data.Habit
import com.pds.routinecheck.data.HabitLog
import com.pds.routinecheck.data.Labels
import com.pds.routinecheck.data.Snack
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun RecordScreen(vm: DayViewModel) {
    val date by vm.date.collectAsStateWithLifecycle()
    val day by vm.day.collectAsStateWithLifecycle()
    val snacks by vm.snacks.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val habits by vm.habits.collectAsStateWithLifecycle()
    val logs by vm.habitLogs.collectAsStateWithLifecycle()
    val prevWeight by vm.prevWeight.collectAsStateWithLifecycle()
    val streaks by vm.streaks.collectAsStateWithLifecycle()

    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { DateHeader(date) { vm.setDate(it) } }
        item {
            MealSection(
                day = day,
                snacks = snacks,
                onMeal = { slot, level -> vm.setMeal(slot, level) },
                onAddSnack = { a, t, c -> vm.addSnack(a, t, c) },
                onDeleteSnack = { vm.deleteSnack(it) },
            )
        }
        item {
            ExerciseSection(
                exercises = exercises,
                onAdd = { type, min -> vm.addExercise(type, min) },
                onDelete = { vm.deleteExercise(it) },
            )
        }
        item { SleepSection(date, day, onConfirm = { vm.confirmSleep() }) { b, w -> vm.setSleep(b, w) } }
        item { WeightSection(date, day?.weight, prevWeight) { vm.setWeight(it) } }
        item { HabitSection(habits, logs, streaks) { id, kept -> vm.setHabit(id, kept) } }
        item { MemoSection(date, day?.memo) { vm.setMemo(it) } }
    }
}

@Composable
private fun DateHeader(date: LocalDate, onChange: (LocalDate) -> Unit) {
    val ctx = LocalContext.current
    val today = LocalDate.now()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange(date.minusDays(1)) }) {
            Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "이전 날")
        }
        Column(
            Modifier
                .weight(1f)
                .clickable {
                    val dlg = DatePickerDialog(
                        ctx,
                        { _, y, m, d -> onChange(LocalDate.of(y, m + 1, d)) },
                        date.year, date.monthValue - 1, date.dayOfMonth,
                    )
                    dlg.datePicker.maxDate =
                        today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 86_399_000L
                    dlg.show()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(formatDate(date), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (date == today) {
                Text("오늘", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            } else {
                Text(
                    "오늘로 이동",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable { onChange(today) },
                )
            }
        }
        IconButton(onClick = { onChange(date.plusDays(1)) }, enabled = date.isBefore(today)) {
            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "다음 날")
        }
    }
}

@Composable
private fun MealSection(
    day: DayRecord?,
    snacks: List<Snack>,
    onMeal: (Int, Int?) -> Unit,
    onAddSnack: (Int, String, String?) -> Unit,
    onDeleteSnack: (Snack) -> Unit,
) {
    var showAdd by remember { mutableStateOf(false) }
    SectionCard("식사") {
        val values = listOf(day?.breakfast, day?.lunch, day?.dinner)
        Labels.MEAL_SLOTS.forEachIndexed { i, name ->
            Text(name, style = MaterialTheme.typography.labelLarge)
            SegmentedSelector(Labels.MEAL_LEVELS, values[i], { onMeal(i, it) }, MEAL_COLORS)
        }
        HorizontalDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("간식", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = { showAdd = true }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text("추가")
            }
        }
        if (snacks.isEmpty()) {
            Text("없음", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        snacks.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${s.time}   ${Labels.SNACK_AMOUNTS.getOrElse(s.amount) { "?" }}" +
                        (s.content?.let { "  ·  $it" } ?: ""),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onDeleteSnack(s) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "삭제")
                }
            }
        }
    }
    if (showAdd) {
        AddSnackDialog(onDismiss = { showAdd = false }, onAdd = onAddSnack)
    }
}

@Composable
private fun AddSnackDialog(onDismiss: () -> Unit, onAdd: (Int, String, String?) -> Unit) {
    val ctx = LocalContext.current
    var amount by remember { mutableStateOf<Int?>(1) }
    var time by remember { mutableStateOf(nowHm()) }
    var content by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("간식 추가") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(30) },
                    label = { Text("내용 (예: 과자, 빵, 커피)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("양")
                SegmentedSelector(Labels.SNACK_AMOUNTS, amount, { amount = it })
                OutlinedButton(onClick = { showTimePicker(ctx, time) { time = it } }) {
                    Text("시간: $time")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = amount != null,
                onClick = {
                    amount?.let { onAdd(it, time, content) }
                    onDismiss()
                },
            ) { Text("추가") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}

@Composable
private fun ExerciseSection(
    exercises: List<Exercise>,
    onAdd: (Int, Int) -> Unit,
    onDelete: (Exercise) -> Unit,
) {
    var showAdd by remember { mutableStateOf(false) }
    SectionCard(
        "운동",
        trailing = {
            TextButton(onClick = { showAdd = true }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text("추가")
            }
        },
    ) {
        if (exercises.isEmpty()) {
            Text("기록 없음", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val total = exercises.sumOf { it.minutes }
            Text("총 ${formatMinutes(total)}", fontWeight = FontWeight.Bold)
        }
        exercises.forEach { e ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${Labels.EXERCISE_TYPES.getOrElse(e.type) { "?" }}   ${formatMinutes(e.minutes)}",
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onDelete(e) }) {
                    Icon(Icons.Filled.Delete, contentDescription = "삭제")
                }
            }
        }
    }
    if (showAdd) {
        AddExerciseDialog(onDismiss = { showAdd = false }, onAdd = onAdd)
    }
}

@Composable
private fun AddExerciseDialog(onDismiss: () -> Unit, onAdd: (Int, Int) -> Unit) {
    var type by remember { mutableStateOf<Int?>(0) }
    var minutes by remember { mutableStateOf("30") }
    val m = minutes.toIntOrNull()
    val valid = type != null && m != null && m in 1..600
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("운동 추가") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SegmentedSelector(Labels.EXERCISE_TYPES, type, { type = it })
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { v -> if (v.length <= 3 && v.all { it.isDigit() }) minutes = v },
                    label = { Text("시간(분)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(10, 20, 30, 60).forEach { q ->
                        OutlinedButton(onClick = { minutes = q.toString() }, modifier = Modifier.weight(1f)) {
                            Text("$q")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val t = type
                    if (t != null && m != null) onAdd(t, m)
                    onDismiss()
                },
            ) { Text("추가") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } },
    )
}

@Composable
private fun SleepSection(
    date: LocalDate,
    day: DayRecord?,
    onConfirm: () -> Unit,
    onSet: (String?, String?) -> Unit,
) {
    val ctx = LocalContext.current
    val bed = day?.bedTime
    val wake = day?.wakeTime
    SectionCard("수면") {
        Text(
            "${formatMonthDay(date.minusDays(1))} 밤 → ${formatMonthDay(date)} 아침",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { showTimePicker(ctx, bed ?: "23:00") { onSet(it, wake) } },
                modifier = Modifier.weight(1f),
            ) { Text("취침 ${bed ?: "--:--"}") }
            OutlinedButton(
                onClick = { showTimePicker(ctx, wake ?: "07:00") { onSet(bed, it) } },
                modifier = Modifier.weight(1f),
            ) { Text("기상 ${wake ?: "--:--"}") }
        }
        val mins = day?.sleepMinutes
        if (mins != null) {
            Text("총 ${formatMinutes(mins)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (mins != null && day?.sleepAuto == true) {
            Text(
                "충전 기록으로 추정한 값이에요. 맞으면 확인을, 다르면 시간을 눌러 고쳐 주세요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Button(onClick = onConfirm) { Text("맞아요") }
        }
        if (bed != null || wake != null) {
            TextButton(onClick = { onSet(null, null) }) { Text("지우기") }
        }
    }
}

/**
 * 좌우로 드래그해서 몸무게 조절. 오른쪽 = 증가, 왼쪽 = 감소.
 * 눈금 한 칸(6dp) = 0.01kg, 10칸마다 긴 눈금(0.1kg). 한 칸마다 진동.
 */
@Composable
private fun WeightDragBar(current: () -> Double, onChange: (Double) -> Unit) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val stepPx = with(density) { 6.dp.toPx() }
    var acc by remember { mutableFloatStateOf(0f) }      // 아직 반영 안 된 드래그 거리
    var offset by remember { mutableFloatStateOf(0f) }   // 눈금 그림 이동량
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val centerColor = MaterialTheme.colorScheme.primary
    val dragState = rememberDraggableState { delta ->
        acc += delta
        offset += delta
        val steps = (acc / stepPx).toInt()
        if (steps != 0) {
            acc -= steps * stepPx
            val v = (Math.round((current() + steps * 0.01) * 100) / 100.0).coerceIn(20.0, 300.0)
            onChange(v)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStopped = { acc = 0f },
                ),
        ) {
            val cx = size.width / 2
            val shift = offset % (stepPx * 10)
            // 손가락을 따라 눈금이 움직이도록 그림
            var i = -((cx / stepPx).toInt() + 12)
            while (i <= (cx / stepPx).toInt() + 12) {
                val x = cx + i * stepPx + shift
                if (x in 0f..size.width) {
                    val long = Math.floorMod(i, 10) == 0
                    val h = if (long) size.height * 0.6f else size.height * 0.3f
                    drawLine(
                        tickColor.copy(alpha = if (long) 0.8f else 0.4f),
                        Offset(x, (size.height - h) / 2),
                        Offset(x, (size.height + h) / 2),
                        strokeWidth = if (long) 2.dp.toPx() else 1.dp.toPx(),
                    )
                }
                i++
            }
            drawLine(centerColor, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 3.dp.toPx())
        }
        Text(
            "◀ 감소   좌우로 드래그 (한 칸 0.01kg)   증가 ▶",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun WeightSection(date: LocalDate, weight: Double?, prev: Double?, onSave: (Double?) -> Unit) {
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    var text by remember(date, weight) { mutableStateOf(weight?.let { formatWeight(it) } ?: "") }
    SectionCard("몸무게") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { v ->
                    val ok = v.length <= 6 && v.all { it.isDigit() || it == '.' } &&
                        v.count { it == '.' } <= 1 && v.substringAfter('.', "").length <= 2
                    if (ok) text = v
                },
                label = { Text("kg") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            Button(onClick = {
                val v = text.toDoubleOrNull()
                if (text.isBlank()) {
                    onSave(null)
                    focus.clearFocus()
                } else if (v == null || v < 20.0 || v > 300.0) {
                    Toast.makeText(ctx, "20~300 사이 숫자를 입력하세요", Toast.LENGTH_SHORT).show()
                } else {
                    onSave(v)
                    focus.clearFocus()
                }
            }) { Text("저장") }
        }
        if (prev != null) {
            OutlinedButton(onClick = { text = formatWeight(prev) }, modifier = Modifier.fillMaxWidth()) {
                Text("직전 몸무게 가져오기 (${formatWeight(prev)}kg)")
            }
        }
        WeightDragBar(
            current = { text.toDoubleOrNull() ?: prev ?: weight ?: 60.0 },
            onChange = { text = formatWeight(it) },
        )
        if (prev != null) {
            if (weight != null) {
                val diff = weight - prev
                val sign = if (diff > 0) "+" else ""
                Text(
                    "이전 기록(${formatWeight(prev)}kg) 대비 $sign${formatWeight(diff)}kg",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    "이전 기록: ${formatWeight(prev)}kg",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HabitSection(
    habits: List<Habit>,
    logs: List<HabitLog>,
    streaks: Map<Long, Int>,
    onSet: (Long, Boolean?) -> Unit,
) {
    SectionCard("하지 말아야 할 행동") {
        if (habits.isEmpty()) {
            Text(
                "아래 '금지행동' 탭에서 항목을 추가하세요.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        habits.forEach { h ->
            val kept = logs.find { it.habitId == h.id }?.kept
            val sel = when (kept) {
                true -> 0
                false -> 1
                null -> null
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(h.name)
                    val n = streaks[h.id] ?: 0
                    if (n > 0) {
                        Text(
                            "${n}일째",
                            style = MaterialTheme.typography.labelSmall,
                            color = KEPT_COLOR,
                        )
                    }
                }
                SegmentedSelector(
                    options = listOf("지킴 O", "어김 X"),
                    selected = sel,
                    onSelect = { onSet(h.id, if (it == null) null else it == 0) },
                    colors = listOf(KEPT_COLOR, BROKEN_COLOR),
                    modifier = Modifier.width(170.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MemoSection(date: LocalDate, memo: String?, onSave: (String?) -> Unit) {
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val bringIntoView = remember { BringIntoViewRequester() }
    var text by remember(date, memo) { mutableStateOf(memo ?: "") }
    SectionCard("메모") {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it.take(500)
                scope.launch { bringIntoView.bringIntoView() }
            },
            placeholder = { Text("예: 회식, 감기") },
            minLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { state ->
                    if (state.isFocused) {
                        // 키보드가 다 올라온 뒤 입력칸과 저장 버튼이 보이도록 스크롤
                        scope.launch {
                            delay(350)
                            bringIntoView.bringIntoView()
                        }
                    }
                },
        )
        Button(
            modifier = Modifier.bringIntoViewRequester(bringIntoView),
            onClick = {
                onSave(text)
                focus.clearFocus()
                Toast.makeText(ctx, "저장했어요", Toast.LENGTH_SHORT).show()
            },
            enabled = text != (memo ?: ""),
        ) { Text("저장") }
    }
}
