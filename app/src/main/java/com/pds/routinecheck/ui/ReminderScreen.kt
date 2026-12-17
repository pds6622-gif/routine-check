package com.pds.routinecheck.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.rememberCoroutineScope
import com.pds.routinecheck.data.Backup
import com.pds.routinecheck.data.BackupSummary
import kotlinx.coroutines.launch
import com.pds.routinecheck.data.GoalPrefs
import com.pds.routinecheck.data.Goals
import com.pds.routinecheck.notify.Notifier
import com.pds.routinecheck.notify.Reminder
import com.pds.routinecheck.notify.ReminderPrefs
import com.pds.routinecheck.notify.ReminderScheduler
import com.pds.routinecheck.sleep.SleepTracker

private data class ReminderState(val enabled: Boolean, val time: String)

private fun loadStates(ctx: Context): Map<Reminder, ReminderState> =
    Reminder.entries.associateWith { ReminderState(ReminderPrefs.isEnabled(ctx, it), ReminderPrefs.time(ctx, it)) }

@SuppressLint("BatteryLife")
@Composable
fun ReminderScreen() {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }

    val notifOk = remember(refresh) { Notifier.hasPermission(ctx) }
    val exactOk = remember(refresh) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ctx.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
    }
    val batteryOk = remember(refresh) {
        ctx.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(ctx.packageName) == true
    }
    var states by remember { mutableStateOf(loadStates(ctx)) }
    var sleepAuto by remember { mutableStateOf(SleepTracker.isEnabled(ctx)) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refresh++
        ReminderScheduler.scheduleAll(ctx)
    }

    fun update(r: Reminder, enabled: Boolean, time: String) {
        ReminderPrefs.setEnabled(ctx, r, enabled)
        ReminderPrefs.setTime(ctx, r, time)
        ReminderScheduler.schedule(ctx, r)
        states = loadStates(ctx)
    }

    fun open(intent: Intent) {
        try {
            ctx.startActivity(intent)
        } catch (e: Exception) {
            ctx.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")),
            )
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { GoalsCard() }

        item {
            Text("수면 자동 추정", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("충전 시간으로 수면 기록", fontWeight = FontWeight.Medium)
                        Text(
                            "밤 9시 이후 충전기를 꽂은 시각을 취침, 아침에 뺀 시각을 기상으로 기록해요. 오차는 10분 정도이고, 직접 입력한 값은 덮어쓰지 않아요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = sleepAuto,
                        onCheckedChange = {
                            SleepTracker.setEnabled(ctx, it)
                            sleepAuto = it
                        },
                    )
                }
            }
        }

        item {
            Text("알림", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "켜 둔 항목을 정한 시간까지 오늘 기록하지 않았으면 알려줘요. 이미 기록했으면 알림이 오지 않아요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (!notifOk) {
            item {
                WarnCard("알림 권한이 꺼져 있어요.", "허용하기") {
                    if (Build.VERSION.SDK_INT >= 33) {
                        permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
        }
        if (!exactOk) {
            item {
                WarnCard("정확한 시간 알림이 꺼져 있어서 몇 분 늦게 올 수 있어요.", "설정 열기") {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}")))
                    }
                }
            }
        }
        if (!batteryOk) {
            item {
                WarnCard("배터리 최적화 때문에 알림이 오지 않을 수 있어요.", "제외하기") {
                    open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")))
                }
            }
        }

        items(Reminder.entries) { r ->
            val s = states[r] ?: ReminderState(false, r.defaultTime)
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(r.label, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        showTimePicker(ctx, s.time) { t -> update(r, s.enabled, t) }
                    }) { Text(s.time, style = MaterialTheme.typography.titleMedium) }
                    Switch(
                        checked = s.enabled,
                        onCheckedChange = { on ->
                            update(r, on, s.time)
                            if (on && !Notifier.hasPermission(ctx) && Build.VERSION.SDK_INT >= 33) {
                                permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = {
                    if (Notifier.hasPermission(ctx)) {
                        Notifier.showTest(ctx)
                    } else {
                        Toast.makeText(ctx, "먼저 알림 권한을 허용하세요", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("테스트 알림 보내기") }
        }

        item { BackupCard() }
    }
}

@Composable
private fun BackupCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var last by remember { mutableStateOf(Backup.lastBackup(ctx)) }
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun summary(s: BackupSummary) =
        "${s.days}일 기록, 운동 ${s.exercises}건, 간식 ${s.snacks}건, 금지행동 체크 ${s.habitLogs}건"

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    val s = Backup.export(ctx, uri)
                    last = Backup.lastBackup(ctx)
                    Toast.makeText(ctx, "백업 완료: ${summary(s)}", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(ctx, "백업 실패: ${e.message}", Toast.LENGTH_LONG).show()
                } finally {
                    busy = false
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingRestore = uri
    }

    SectionCard("백업") {
        Text(
            "기록은 이 폰에만 저장돼요. 폰을 바꾸거나 잃어버릴 때를 대비해 가끔 백업 파일을 만들어 두세요. 저장 위치로 Google 드라이브를 고르면 폰 밖에 안전하게 보관돼요.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            if (last == null) "아직 백업한 적이 없어요" else "마지막 백업: $last",
            fontWeight = FontWeight.Medium,
        )
        Button(
            onClick = { exportLauncher.launch(Backup.defaultFileName()) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("백업 파일 만들기") }
        OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("백업 파일에서 복원") }
    }

    val target = pendingRestore
    if (target != null) {
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("복원할까요?") },
            text = { Text("지금 폰에 있는 기록을 모두 지우고 백업 파일 내용으로 바꿉니다. 되돌릴 수 없어요.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    busy = true
                    scope.launch {
                        try {
                            val s = Backup.import(ctx, target)
                            Toast.makeText(ctx, "복원 완료: ${summary(s)}", Toast.LENGTH_LONG).show()
                        } catch (e: Exception) {
                            Toast.makeText(ctx, "복원 실패: ${e.message}", Toast.LENGTH_LONG).show()
                        } finally {
                            busy = false
                        }
                    }
                }) { Text("복원") }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("취소") } },
        )
    }
}

@Composable
private fun GoalsCard() {
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    val saved = remember { GoalPrefs.load(ctx) }
    var weight by remember { mutableStateOf(saved.weight?.let { formatWeight(it) } ?: "") }
    var sleep by remember { mutableStateOf(fmt1(saved.sleepHours.toFloat())) }
    var exercise by remember { mutableStateOf(saved.weeklyExercise.toString()) }

    SectionCard("목표") {
        OutlinedTextField(
            value = weight,
            onValueChange = { v -> if (v.length <= 6 && v.all { it.isDigit() || it == '.' }) weight = v },
            label = { Text("목표 몸무게 (kg, 비워두면 없음)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = sleep,
            onValueChange = { v -> if (v.length <= 4 && v.all { it.isDigit() || it == '.' }) sleep = v },
            label = { Text("목표 수면 (시간)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = exercise,
            onValueChange = { v -> if (v.length <= 4 && v.all { it.isDigit() }) exercise = v },
            label = { Text("주간 운동 목표 (분)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = {
            val w = weight.toDoubleOrNull()
            val s = sleep.toDoubleOrNull()
            val e = exercise.toIntOrNull()
            when {
                weight.isNotBlank() && (w == null || w < 20.0 || w > 300.0) ->
                    Toast.makeText(ctx, "몸무게는 20~300 사이로 입력하세요", Toast.LENGTH_SHORT).show()
                s == null || s < 3.0 || s > 14.0 ->
                    Toast.makeText(ctx, "수면은 3~14시간 사이로 입력하세요", Toast.LENGTH_SHORT).show()
                e == null || e < 0 || e > 3000 ->
                    Toast.makeText(ctx, "운동은 0~3000분 사이로 입력하세요", Toast.LENGTH_SHORT).show()
                else -> {
                    GoalPrefs.save(ctx, Goals(weight = if (weight.isBlank()) null else w, sleepHours = s, weeklyExercise = e))
                    focus.clearFocus()
                    Toast.makeText(ctx, "목표를 저장했어요", Toast.LENGTH_SHORT).show()
                }
            }
        }) { Text("저장") }
    }
}

@Composable
private fun WarnCard(text: String, button: String, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text, color = MaterialTheme.colorScheme.onErrorContainer)
            Button(onClick = onClick) { Text(button) }
        }
    }
}
