package com.pds.routinecheck

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pds.routinecheck.data.AppDatabase
import com.pds.routinecheck.data.DayRecord
import com.pds.routinecheck.data.Exercise
import com.pds.routinecheck.data.Habit
import com.pds.routinecheck.data.HabitLog
import com.pds.routinecheck.data.Snack
import com.pds.routinecheck.notify.Notifier
import com.pds.routinecheck.notify.Reminder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import com.pds.routinecheck.stats.Scoring
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class DayViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).dao()

    private val _date = MutableStateFlow(LocalDate.now())
    val date: StateFlow<LocalDate> = _date.asStateFlow()

    private val started = SharingStarted.WhileSubscribed(5000)

    val day: StateFlow<DayRecord?> =
        _date.flatMapLatest { dao.observeDay(it.toString()) }.stateIn(viewModelScope, started, null)

    val snacks: StateFlow<List<Snack>> =
        _date.flatMapLatest { dao.observeSnacks(it.toString()) }.stateIn(viewModelScope, started, emptyList())

    val exercises: StateFlow<List<Exercise>> =
        _date.flatMapLatest { dao.observeExercises(it.toString()) }.stateIn(viewModelScope, started, emptyList())

    val habitLogs: StateFlow<List<HabitLog>> =
        _date.flatMapLatest { dao.observeHabitLogs(it.toString()) }.stateIn(viewModelScope, started, emptyList())

    val prevWeight: StateFlow<Double?> =
        _date.flatMapLatest { dao.observePrevWeight(it.toString()) }.stateIn(viewModelScope, started, null)

    val habits: StateFlow<List<Habit>> =
        dao.observeActiveHabits().stateIn(viewModelScope, started, emptyList())

    val streaks: StateFlow<Map<Long, Int>> =
        dao.observeAllHabitLogs().map { Scoring.streaks(it, LocalDate.now()) }
            .stateIn(viewModelScope, started, emptyMap())

    private var lastToday: LocalDate = LocalDate.now()

    /** 앱을 다시 열었을 때 날짜가 바뀌었으면 오늘로 이동 (오늘을 보고 있던 경우만) */
    fun refreshToday() {
        val now = LocalDate.now()
        if (now != lastToday) {
            if (_date.value == lastToday) _date.value = now
            lastToday = now
        }
    }

    /** 오늘 기록을 입력하면 해당 알림을 지움 */
    private fun clearNotice(r: Reminder) {
        if (_date.value == LocalDate.now()) Notifier.cancel(getApplication(), r)
    }

    fun setDate(d: LocalDate) {
        val today = LocalDate.now()
        _date.value = if (d.isAfter(today)) today else d
    }

    private fun editDay(transform: (DayRecord) -> DayRecord) {
        val key = _date.value.toString()
        viewModelScope.launch {
            val cur = dao.getDay(key) ?: DayRecord(date = key)
            dao.upsertDay(transform(cur))
        }
    }

    fun setMeal(slot: Int, level: Int?) {
        if (level != null) clearNotice(listOf(Reminder.BREAKFAST, Reminder.LUNCH, Reminder.DINNER)[slot.coerceIn(0, 2)])
        editDay {
            when (slot) {
                0 -> it.copy(breakfast = level)
                1 -> it.copy(lunch = level)
                else -> it.copy(dinner = level)
            }
        }
    }

    fun setSleep(bed: String?, wake: String?) {
        if (bed != null && wake != null) clearNotice(Reminder.SLEEP)
        editDay { it.copy(bedTime = bed, wakeTime = wake, sleepMinutes = sleepMinutes(bed, wake), sleepAuto = false) }
    }

    /** 충전 기록으로 추정한 수면을 맞다고 확인 */
    fun confirmSleep() {
        clearNotice(Reminder.SLEEP)
        editDay { it.copy(sleepAuto = false) }
    }

    fun setWeight(w: Double?) {
        if (w != null) clearNotice(Reminder.WEIGHT)
        editDay { it.copy(weight = w) }
    }

    fun setMemo(m: String?) {
        editDay { it.copy(memo = m?.takeIf { s -> s.isNotBlank() }) }
    }

    fun addSnack(amount: Int, time: String, content: String?) {
        val key = _date.value.toString()
        val c = content?.trim()?.takeIf { it.isNotEmpty() }
        viewModelScope.launch { dao.insertSnack(Snack(date = key, amount = amount, time = time, content = c)) }
    }

    fun renameHabit(h: Habit, name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        viewModelScope.launch { dao.updateHabit(h.copy(name = n)) }
    }

    fun deleteSnack(s: Snack) {
        viewModelScope.launch { dao.deleteSnack(s) }
    }

    fun addExercise(type: Int, minutes: Int) {
        clearNotice(Reminder.EXERCISE)
        val key = _date.value.toString()
        viewModelScope.launch { dao.insertExercise(Exercise(date = key, type = type, minutes = minutes)) }
    }

    fun deleteExercise(e: Exercise) {
        viewModelScope.launch { dao.deleteExercise(e) }
    }

    fun setHabit(habitId: Long, kept: Boolean?) {
        val key = _date.value.toString()
        viewModelScope.launch {
            if (kept == null) dao.deleteHabitLog(key, habitId)
            else dao.upsertHabitLog(HabitLog(date = key, habitId = habitId, kept = kept))
        }
    }

    fun addHabit(name: String) {
        viewModelScope.launch {
            val order = dao.habitCount()
            dao.insertHabit(Habit(name = name, sortOrder = order))
        }
    }

    /** 목록에서만 빼고 지난 기록은 보존 */
    fun removeHabit(h: Habit) {
        viewModelScope.launch { dao.updateHabit(h.copy(active = false)) }
    }

    companion object {
        fun sleepMinutes(bed: String?, wake: String?): Int? {
            if (bed == null || wake == null) return null
            val b = runCatching { LocalTime.parse(bed) }.getOrNull() ?: return null
            val w = runCatching { LocalTime.parse(wake) }.getOrNull() ?: return null
            var diff = w.toSecondOfDay() - b.toSecondOfDay()
            if (diff <= 0) diff += 24 * 3600
            return diff / 60
        }
    }
}
