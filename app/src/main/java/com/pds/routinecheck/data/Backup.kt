package com.pds.routinecheck.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

data class BackupSummary(val days: Int, val snacks: Int, val exercises: Int, val habits: Int, val habitLogs: Int)

/** 전체 기록을 JSON 파일로 내보내고 가져오기 */
object Backup {
    private const val APP = "routinecheck"
    private const val VERSION = 1

    fun defaultFileName(): String = "routinecheck-backup-${LocalDate.now()}.json"

    fun lastBackup(ctx: Context): String? =
        ctx.getSharedPreferences("backup", Context.MODE_PRIVATE).getString("lastAt", null)

    private fun markBackup(ctx: Context) {
        ctx.getSharedPreferences("backup", Context.MODE_PRIVATE).edit()
            .putString("lastAt", LocalDate.now().toString()).apply()
    }

    suspend fun export(ctx: Context, uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val dao = AppDatabase.get(ctx).dao()
        val days = dao.allDays()
        val snacks = dao.allSnacks()
        val exercises = dao.allExercises()
        val habits = dao.allHabits()
        val logs = dao.allHabitLogs()
        val goals = GoalPrefs.load(ctx)

        val root = JSONObject()
            .put("app", APP)
            .put("version", VERSION)
            .put("exportedAt", LocalDateTime.now().toString())
            .put("days", JSONArray().apply {
                days.forEach { d ->
                    put(
                        JSONObject()
                            .put("date", d.date)
                            .putOpt("breakfast", d.breakfast)
                            .putOpt("lunch", d.lunch)
                            .putOpt("dinner", d.dinner)
                            .putOpt("bedTime", d.bedTime)
                            .putOpt("wakeTime", d.wakeTime)
                            .putOpt("sleepMinutes", d.sleepMinutes)
                            .put("sleepAuto", d.sleepAuto)
                            .putOpt("weight", d.weight)
                            .putOpt("memo", d.memo),
                    )
                }
            })
            .put("snacks", JSONArray().apply {
                snacks.forEach {
                    put(
                        JSONObject().put("id", it.id).put("date", it.date).put("amount", it.amount)
                            .put("time", it.time).putOpt("content", it.content),
                    )
                }
            })
            .put("exercises", JSONArray().apply {
                exercises.forEach { put(JSONObject().put("id", it.id).put("date", it.date).put("type", it.type).put("minutes", it.minutes)) }
            })
            .put("habits", JSONArray().apply {
                habits.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("active", it.active).put("sortOrder", it.sortOrder)) }
            })
            .put("habitLogs", JSONArray().apply {
                logs.forEach { put(JSONObject().put("date", it.date).put("habitId", it.habitId).put("kept", it.kept)) }
            })
            .put("goals", JSONObject()
                .putOpt("weight", goals.weight)
                .put("sleepHours", goals.sleepHours)
                .put("weeklyExercise", goals.weeklyExercise))

        val out = ctx.contentResolver.openOutputStream(uri, "wt")
            ?: throw IllegalStateException("파일을 열 수 없어요")
        out.use { it.write(root.toString(2).toByteArray(Charsets.UTF_8)) }
        markBackup(ctx)
        BackupSummary(days.size, snacks.size, exercises.size, habits.size, logs.size)
    }

    /** 백업 파일 내용으로 현재 기록을 모두 바꿈 */
    suspend fun import(ctx: Context, uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val input = ctx.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("파일을 열 수 없어요")
        val text = input.use { it.readBytes().toString(Charsets.UTF_8) }
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw IllegalArgumentException("루틴체크 백업 파일이 아니에요")
        }
        if (root.optString("app") != APP) throw IllegalArgumentException("루틴체크 백업 파일이 아니에요")

        fun JSONObject.intOrNull(k: String): Int? = if (isNull(k)) null else getInt(k)
        fun JSONObject.strOrNull(k: String): String? = if (isNull(k)) null else getString(k)
        fun JSONObject.dblOrNull(k: String): Double? = if (isNull(k)) null else getDouble(k)
        fun JSONArray?.objects(): List<JSONObject> =
            if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }

        val days = root.optJSONArray("days").objects().map { o ->
            DayRecord(
                date = o.getString("date"),
                breakfast = o.intOrNull("breakfast"),
                lunch = o.intOrNull("lunch"),
                dinner = o.intOrNull("dinner"),
                bedTime = o.strOrNull("bedTime"),
                wakeTime = o.strOrNull("wakeTime"),
                sleepMinutes = o.intOrNull("sleepMinutes"),
                sleepAuto = o.optBoolean("sleepAuto", false),
                weight = o.dblOrNull("weight"),
                memo = o.strOrNull("memo"),
            )
        }
        val snacks = root.optJSONArray("snacks").objects().map { o ->
            Snack(
                id = o.optLong("id", 0),
                date = o.getString("date"),
                amount = o.getInt("amount"),
                time = o.getString("time"),
                content = o.strOrNull("content"),
            )
        }
        val exercises = root.optJSONArray("exercises").objects().map { o ->
            Exercise(id = o.optLong("id", 0), date = o.getString("date"), type = o.getInt("type"), minutes = o.getInt("minutes"))
        }
        val habits = root.optJSONArray("habits").objects().map { o ->
            Habit(id = o.getLong("id"), name = o.getString("name"), active = o.optBoolean("active", true), sortOrder = o.optInt("sortOrder", 0))
        }
        val logs = root.optJSONArray("habitLogs").objects().map { o ->
            HabitLog(date = o.getString("date"), habitId = o.getLong("habitId"), kept = o.getBoolean("kept"))
        }

        val db = AppDatabase.get(ctx)
        val dao = db.dao()
        db.withTransaction {
            dao.clearHabitLogs()
            dao.clearHabits()
            dao.clearSnacks()
            dao.clearExercises()
            dao.clearDays()
            dao.insertDays(days)
            dao.insertSnacks(snacks)
            dao.insertExercises(exercises)
            dao.insertHabits(habits)
            dao.insertHabitLogs(logs)
        }

        root.optJSONObject("goals")?.let { g ->
            GoalPrefs.save(
                ctx,
                Goals(
                    weight = g.dblOrNull("weight"),
                    sleepHours = g.optDouble("sleepHours", 7.0),
                    weeklyExercise = g.optInt("weeklyExercise", 150),
                ),
            )
        }
        BackupSummary(days.size, snacks.size, exercises.size, habits.size, logs.size)
    }
}
