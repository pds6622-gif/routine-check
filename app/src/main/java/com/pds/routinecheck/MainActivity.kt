package com.pds.routinecheck

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.activity.viewModels
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.DateRange
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pds.routinecheck.stats.StatsViewModel
import com.pds.routinecheck.ui.StatsScreen
import com.pds.routinecheck.notify.ReminderScheduler
import com.pds.routinecheck.sleep.SleepTracker
import com.pds.routinecheck.ui.HabitManageScreen
import com.pds.routinecheck.ui.RecordScreen
import com.pds.routinecheck.ui.ReminderScreen

class MainActivity : ComponentActivity() {
    private val vm: DayViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReminderScheduler.scheduleAll(this)
        SleepTracker.schedule(this)
        setContent {
            RoutineTheme {
                RoutineApp(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshToday()
    }
}

@Composable
fun RoutineTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun RoutineApp(vm: DayViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = { Text("기록") },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Filled.DateRange, contentDescription = null) },
                    label = { Text("통계") },
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Filled.Warning, contentDescription = null) },
                    label = { Text("금지행동") },
                )
                NavigationBarItem(
                    selected = tab == 3,
                    onClick = { tab = 3 },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    label = { Text("설정") },
                )
            }
        },
    ) { padding ->
        // imePadding: 키보드가 올라오면 그만큼 화면을 줄여 입력칸이 가려지지 않게
        Box(Modifier.padding(padding).imePadding()) {
            when (tab) {
                0 -> RecordScreen(vm)
                1 -> {
                    val statsVm: StatsViewModel = viewModel()
                    StatsScreen(statsVm) { d ->
                        vm.setDate(d)
                        tab = 0
                    }
                }
                2 -> HabitManageScreen(vm)
                else -> ReminderScreen()
            }
        }
    }
}
