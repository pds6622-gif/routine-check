package com.pds.routinecheck.notify

import android.content.Context

enum class Reminder(val id: Int, val label: String, val defaultTime: String, val message: String) {
    WEIGHT(1, "몸무게", "07:30", "오늘 몸무게를 기록하세요"),
    SLEEP(2, "수면", "08:00", "어젯밤 수면 시간을 기록하세요"),
    BREAKFAST(3, "아침 식사", "09:30", "아침 식사를 기록하세요"),
    LUNCH(4, "점심 식사", "13:30", "점심 식사를 기록하세요"),
    DINNER(5, "저녁 식사", "20:00", "저녁 식사를 기록하세요"),
    EXERCISE(6, "운동", "21:00", "오늘 운동을 기록하세요"),
    HABIT(7, "금지행동", "22:30", "오늘 금지행동을 지켰는지 체크하세요"),
}

object ReminderPrefs {
    private const val FILE = "reminders"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun isEnabled(ctx: Context, r: Reminder): Boolean = prefs(ctx).getBoolean("enabled_${r.name}", false)

    fun time(ctx: Context, r: Reminder): String = prefs(ctx).getString("time_${r.name}", null) ?: r.defaultTime

    fun setEnabled(ctx: Context, r: Reminder, on: Boolean) {
        prefs(ctx).edit().putBoolean("enabled_${r.name}", on).apply()
    }

    fun setTime(ctx: Context, r: Reminder, time: String) {
        prefs(ctx).edit().putString("time_${r.name}", time).apply()
    }
}
