package com.pds.routinecheck.stats

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pds.routinecheck.data.AppDatabase
import com.pds.routinecheck.data.GoalPrefs
import com.pds.routinecheck.data.Goals
import com.pds.routinecheck.data.Habit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth

data class GraphData(val start: LocalDate, val days: Int, val data: RangeData)

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).dao()
    private val started = SharingStarted.WhileSubscribed(5000)

    val goals = MutableStateFlow(GoalPrefs.load(app))
    val month = MutableStateFlow(YearMonth.now())
    val rangeDays = MutableStateFlow(30)

    fun reloadGoals() {
        goals.value = GoalPrefs.load(getApplication())
    }

    fun setMonth(m: YearMonth) {
        month.value = if (m.isAfter(YearMonth.now())) YearMonth.now() else m
    }

    fun setRange(days: Int) {
        rangeDays.value = days
    }

    private fun rangeFlow(start: LocalDate, end: LocalDate): Flow<RangeData> {
        val s = start.toString()
        val e = end.toString()
        return combine(
            dao.daysBetween(s, e),
            dao.exercisesBetween(s, e),
            dao.snacksBetween(s, e),
            dao.habitLogsBetween(s, e),
        ) { days, ex, sn, lg ->
            RangeData(
                days = days.associateBy { it.date },
                exercises = ex.groupBy { it.date },
                snacks = sn.groupBy { it.date },
                logs = lg.groupBy { it.date },
            )
        }
    }

    val monthData: StateFlow<RangeData?> =
        month.flatMapLatest { m -> rangeFlow(m.atDay(1), m.atEndOfMonth()) }
            .stateIn(viewModelScope, started, null)

    val graphData: StateFlow<GraphData?> =
        rangeDays.flatMapLatest { n ->
            val end = LocalDate.now()
            val start = end.minusDays(n - 1L)
            rangeFlow(start, end).map { GraphData(start, n, it) }
        }.stateIn(viewModelScope, started, null)

    val habits: StateFlow<List<Habit>> =
        dao.observeActiveHabits().stateIn(viewModelScope, started, emptyList())

    val streaks: StateFlow<Map<Long, Int>> =
        dao.observeAllHabitLogs().map { Scoring.streaks(it, LocalDate.now()) }
            .stateIn(viewModelScope, started, emptyMap())
}
