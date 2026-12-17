package com.pds.routinecheck.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 하루 기록. date = "yyyy-MM-dd" */
@Entity(tableName = "day_record")
data class DayRecord(
    @PrimaryKey val date: String,
    val breakfast: Int? = null,   // 0 단식 ~ 4 과식
    val lunch: Int? = null,
    val dinner: Int? = null,
    val bedTime: String? = null,  // 전날 밤 취침 "HH:mm"
    val wakeTime: String? = null, // 이날 아침 기상 "HH:mm"
    val sleepMinutes: Int? = null,
    val sleepAuto: Boolean = false, // 충전 기록으로 추정된 값인지 (3단계)
    val weight: Double? = null,
    val memo: String? = null,
)

@Entity(tableName = "snack", indices = [Index("date")])
data class Snack(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val amount: Int, // 0 소량, 1 보통, 2 많이
    val time: String,
    val content: String? = null, // 예: 과자, 빵 (DB 버전 2에서 추가)
)

@Entity(tableName = "exercise", indices = [Index("date")])
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val type: Int, // 0 걷기, 1 뛰기, 2 근력
    val minutes: Int,
)

/** 하지 말아야 할 행동 */
@Entity(tableName = "habit")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val active: Boolean = true,
    val sortOrder: Int = 0,
)

@Entity(tableName = "habit_log", primaryKeys = ["date", "habitId"])
data class HabitLog(
    val date: String,
    val habitId: Long,
    val kept: Boolean, // true 지킴, false 어김
)

object Labels {
    val MEAL_SLOTS = listOf("아침", "점심", "저녁")
    val MEAL_LEVELS = listOf("단식", "절반", "적정", "초과", "과식")
    val SNACK_AMOUNTS = listOf("소량", "보통", "많이")
    val EXERCISE_TYPES = listOf("걷기", "뛰기", "근력")
}
