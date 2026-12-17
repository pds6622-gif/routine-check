package com.pds.routinecheck.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pds.routinecheck.DayViewModel
import com.pds.routinecheck.data.Habit

@Composable
fun HabitManageScreen(vm: DayViewModel) {
    val habits by vm.habits.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<Habit?>(null) }
    var toEdit by remember { mutableStateOf<Habit?>(null) }
    var editName by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("하지 말아야 할 행동", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            "예: 야식, 음주, 흡연, 자기 전 휴대폰. 여기서 추가한 항목을 기록 화면에서 매일 지킴/어김으로 체크해요.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(20) },
                label = { Text("새 항목") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = {
                if (name.isNotBlank()) {
                    vm.addHabit(name.trim())
                    name = ""
                }
            }) { Text("추가") }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(habits, key = { it.id }) { h ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(h.name, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            editName = h.name
                            toEdit = h
                        }) {
                            Icon(Icons.Filled.Edit, contentDescription = "수정")
                        }
                        IconButton(onClick = { toDelete = h }) {
                            Icon(Icons.Filled.Delete, contentDescription = "삭제")
                        }
                    }
                }
            }
        }
    }

    val editing = toEdit
    if (editing != null) {
        AlertDialog(
            onDismissRequest = { toEdit = null },
            title = { Text("항목 수정") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it.take(20) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "이름만 바뀌고 지난 기록과 연속 달성일은 그대로예요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = editName.isNotBlank(),
                    onClick = {
                        vm.renameHabit(editing, editName)
                        toEdit = null
                    },
                ) { Text("저장") }
            },
            dismissButton = { TextButton(onClick = { toEdit = null }) { Text("취소") } },
        )
    }

    val target = toDelete
    if (target != null) {
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("삭제할까요?") },
            text = { Text("'${target.name}' 항목을 목록에서 뺍니다. 지난 기록은 남아 있어요.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.removeHabit(target)
                    toDelete = null
                }) { Text("삭제") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("취소") } },
        )
    }
}
