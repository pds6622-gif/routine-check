package com.pds.routinecheck.stats

import com.pds.routinecheck.data.DayRecord
import com.pds.routinecheck.data.Exercise
import com.pds.routinecheck.data.Goals
import com.pds.routinecheck.data.HabitLog
import com.pds.routinecheck.data.Snack
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** 기간 데이터. 키는 "yyyy-MM-dd" */
data class RangeData(
    val days: Map<String, DayRecord> = emptyMap(),
    val exercises: Map<String, List<Exercise>> = emptyMap(),
    val snacks: Map<String, List<Snack>> = emptyMap(),
    val logs: Map<String, List<HabitLog>> = emptyMap(),
) {
    fun hasRecord(key: String): Boolean =
        days.containsKey(key) || exercises.containsKey(key) || snacks.containsKey(key) || logs.containsKey(key)
}

object Scoring {
    // 단식, 절반, 적정 = 좋음 / 초과 = 절반 / 과식 = 0
    private val MEAL_SCORE = listOf(1.0, 1.0, 1.0, 0.5, 0.0)
    // 간식 소량 0, 보통 -0.25, 많이 -0.5
    private val SNACK_PENALTY = listOf(0.0, 0.25, 0.5)

    /**
     * 하루 점수 0~100. 입력한 항목만 평균.
     * 식사(+간식 감점), 운동(일일 목표 대비), 수면(목표 ±1시간이면 만점), 금지행동(지킴 비율)
     */
    fun score(key: String, d: RangeData, g: Goals): Int? {
        val parts = mutableListOf<Double>()
        val day = d.days[key]

        val meals = listOfNotNull(day?.breakfast, day?.lunch, day?.dinner)
        val snacks = d.snacks[key].orEmpty()
        if (meals.isNotEmpty() || snacks.isNotEmpty()) {
            val base = if (meals.isEmpty()) 1.0 else meals.map { MEAL_SCORE.getOrElse(it) { 0.5 } }.average()
            val penalty = snacks.sumOf { SNACK_PENALTY.getOrElse(it.amount) { 0.25 } }
            parts += (base - penalty).coerceIn(0.0, 1.0)
        }

        day?.sleepMinutes?.let { m ->
            val diff = abs(m - g.sleepHours * 60)
            parts += (1.0 - (diff - 60).coerceAtLeast(0.0) / 120.0).coerceIn(0.0, 1.0)
        }

        val logs = d.logs[key].orEmpty()
        if (logs.isNotEmpty()) parts += logs.count { it.kept }.toDouble() / logs.size

        val ex = d.exercises[key].orEmpty().sumOf { it.minutes }
        if (parts.isNotEmpty() || ex > 0) {
            val daily = (g.weeklyExercise / 7.0).coerceAtLeast(1.0)
            parts += min(1.0, ex / daily)
        }

        if (parts.isEmpty()) return null
        return (parts.average() * 100).roundToInt()
    }

    /** 금지행동별 연속 지킴 일수. 오늘 아직 체크 안 했으면 어제부터 셈 */
    fun streaks(logs: List<HabitLog>, today: LocalDate): Map<Long, Int> =
        logs.groupBy { it.habitId }.mapValues { (_, list) ->
            val byDate = list.associate { it.date to it.kept }
            var d = today
            if (byDate[d.toString()] == null) d = d.minusDays(1)
            var count = 0
            while (byDate[d.toString()] == true) {
                count++
                d = d.minusDays(1)
            }
            count
        }
}
