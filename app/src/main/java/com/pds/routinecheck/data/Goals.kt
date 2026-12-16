package com.pds.routinecheck.data

import android.content.Context

data class Goals(
    val weight: Double? = null,     // 목표 몸무게 kg
    val sleepHours: Double = 7.0,   // 목표 수면 시간
    val weeklyExercise: Int = 150,  // 주간 운동 목표(분)
)

object GoalPrefs {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("goals", Context.MODE_PRIVATE)

    fun load(ctx: Context): Goals {
        val p = prefs(ctx)
        return Goals(
            weight = p.getFloat("weight", -1f).takeIf { it > 0f }?.toDouble(),
            sleepHours = p.getFloat("sleep", 7f).toDouble(),
            weeklyExercise = p.getInt("exercise", 150),
        )
    }

    fun save(ctx: Context, g: Goals) {
        prefs(ctx).edit()
            .putFloat("weight", (g.weight ?: -1.0).toFloat())
            .putFloat("sleep", g.sleepHours.toFloat())
            .putInt("exercise", g.weeklyExercise)
            .apply()
    }
}
