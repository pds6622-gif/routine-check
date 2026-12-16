package com.pds.routinecheck.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pds.routinecheck.data.AppDatabase
import com.pds.routinecheck.sleep.SleepTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 알림 시각이 되면 실행: 오늘 기록이 없을 때만 알림을 띄우고, 내일 알림을 다시 예약 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        val r = intent.getStringExtra(ReminderScheduler.EXTRA)
            ?.let { name -> Reminder.entries.firstOrNull { it.name == name } }
            ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (ReminderPrefs.isEnabled(ctx, r) && !isDone(ctx, r)) {
                    Notifier.show(ctx, r, messageFor(ctx, r))
                }
                ReminderScheduler.schedule(ctx, r)
            } finally {
                pending.finish()
            }
        }
    }

    /** 수면이 충전 기록으로 추정돼 있으면 확인 요청 문구로 */
    private suspend fun messageFor(ctx: Context, r: Reminder): String {
        if (r != Reminder.SLEEP) return r.message
        val day = AppDatabase.get(ctx).dao().getDay(LocalDate.now().toString())
        val m = day?.sleepMinutes
        if (day == null || !day.sleepAuto || m == null) return r.message
        return "충전 기록 추정: ${day.bedTime} ~ ${day.wakeTime} (${m / 60}시간 ${m % 60}분). 맞는지 확인하세요"
    }

    private suspend fun isDone(ctx: Context, r: Reminder): Boolean {
        val dao = AppDatabase.get(ctx).dao()
        val today = LocalDate.now().toString()
        val day = dao.getDay(today)
        return when (r) {
            Reminder.WEIGHT -> day?.weight != null
            Reminder.SLEEP -> day?.sleepMinutes != null && !day.sleepAuto
            Reminder.BREAKFAST -> day?.breakfast != null
            Reminder.LUNCH -> day?.lunch != null
            Reminder.DINNER -> day?.dinner != null
            Reminder.EXERCISE -> dao.exerciseCount(today) > 0
            Reminder.HABIT -> {
                val total = dao.activeHabitCount()
                total == 0 || dao.activeHabitLogCount(today) >= total
            }
        }
    }
}

/** 재부팅, 앱 업데이트, 시간 변경, 정확한 알림 권한 변경 시 알림 다시 예약 */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.scheduleAll(context.applicationContext)
        SleepTracker.schedule(context.applicationContext)
    }
}
