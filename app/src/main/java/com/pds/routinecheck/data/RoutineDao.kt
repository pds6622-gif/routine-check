package com.pds.routinecheck.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutineDao {
    // 하루 기록
    @Query("SELECT * FROM day_record WHERE date = :date")
    fun observeDay(date: String): Flow<DayRecord?>

    @Query("SELECT * FROM day_record WHERE date = :date")
    suspend fun getDay(date: String): DayRecord?

    @Upsert
    suspend fun upsertDay(day: DayRecord)

    @Query("SELECT weight FROM day_record WHERE date < :date AND weight IS NOT NULL ORDER BY date DESC LIMIT 1")
    fun observePrevWeight(date: String): Flow<Double?>

    // 간식
    @Query("SELECT * FROM snack WHERE date = :date ORDER BY time")
    fun observeSnacks(date: String): Flow<List<Snack>>

    @Insert
    suspend fun insertSnack(snack: Snack)

    @Delete
    suspend fun deleteSnack(snack: Snack)

    // 운동
    @Query("SELECT * FROM exercise WHERE date = :date ORDER BY id")
    fun observeExercises(date: String): Flow<List<Exercise>>

    @Insert
    suspend fun insertExercise(exercise: Exercise)

    @Delete
    suspend fun deleteExercise(exercise: Exercise)

    // 금지행동
    @Query("SELECT * FROM habit WHERE active = 1 ORDER BY sortOrder, id")
    fun observeActiveHabits(): Flow<List<Habit>>

    @Query("SELECT COUNT(*) FROM habit")
    suspend fun habitCount(): Int

    @Insert
    suspend fun insertHabit(habit: Habit): Long

    @Update
    suspend fun updateHabit(habit: Habit)

    @Query("SELECT * FROM habit_log WHERE date = :date")
    fun observeHabitLogs(date: String): Flow<List<HabitLog>>

    @Upsert
    suspend fun upsertHabitLog(log: HabitLog)

    // 통계용: 기간 조회
    @Query("SELECT * FROM day_record WHERE date BETWEEN :start AND :end")
    fun daysBetween(start: String, end: String): Flow<List<DayRecord>>

    @Query("SELECT * FROM exercise WHERE date BETWEEN :start AND :end")
    fun exercisesBetween(start: String, end: String): Flow<List<Exercise>>

    @Query("SELECT * FROM snack WHERE date BETWEEN :start AND :end")
    fun snacksBetween(start: String, end: String): Flow<List<Snack>>

    @Query("SELECT * FROM habit_log WHERE date BETWEEN :start AND :end")
    fun habitLogsBetween(start: String, end: String): Flow<List<HabitLog>>

    @Query("SELECT * FROM habit_log ORDER BY date DESC")
    fun observeAllHabitLogs(): Flow<List<HabitLog>>

    // 백업용: 전체 조회 / 전체 삭제 / 일괄 입력
    @Query("SELECT * FROM day_record ORDER BY date")
    suspend fun allDays(): List<DayRecord>

    @Query("SELECT * FROM snack ORDER BY date, time")
    suspend fun allSnacks(): List<Snack>

    @Query("SELECT * FROM exercise ORDER BY date, id")
    suspend fun allExercises(): List<Exercise>

    @Query("SELECT * FROM habit ORDER BY id")
    suspend fun allHabits(): List<Habit>

    @Query("SELECT * FROM habit_log ORDER BY date")
    suspend fun allHabitLogs(): List<HabitLog>

    @Query("DELETE FROM day_record")
    suspend fun clearDays()

    @Query("DELETE FROM snack")
    suspend fun clearSnacks()

    @Query("DELETE FROM exercise")
    suspend fun clearExercises()

    @Query("DELETE FROM habit")
    suspend fun clearHabits()

    @Query("DELETE FROM habit_log")
    suspend fun clearHabitLogs()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDays(list: List<DayRecord>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnacks(list: List<Snack>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(list: List<Exercise>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabits(list: List<Habit>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabitLogs(list: List<HabitLog>)

    // 알림용: 오늘 기록 여부 확인
    @Query("SELECT COUNT(*) FROM exercise WHERE date = :date")
    suspend fun exerciseCount(date: String): Int

    @Query("SELECT COUNT(*) FROM habit WHERE active = 1")
    suspend fun activeHabitCount(): Int

    @Query("SELECT COUNT(*) FROM habit_log l INNER JOIN habit h ON h.id = l.habitId WHERE l.date = :date AND h.active = 1")
    suspend fun activeHabitLogCount(date: String): Int

    @Query("DELETE FROM habit_log WHERE date = :date AND habitId = :habitId")
    suspend fun deleteHabitLog(date: String, habitId: Long)
}
