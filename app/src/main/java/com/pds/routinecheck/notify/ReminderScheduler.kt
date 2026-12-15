package com.pds.routinecheck.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object ReminderScheduler {
    const val ACTION = "com.pds.routinecheck.REMINDER"
    const val EXTRA = "reminder"

    fun scheduleAll(ctx: Context) {
        Reminder.entries.forEach { schedule(ctx, it) }
    }

    fun schedule(ctx: Context, r: Reminder) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = pendingIntent(ctx, r)
        am.cancel(pi)
        if (!ReminderPrefs.isEnabled(ctx, r)) return

        val trigger = nextTrigger(ReminderPrefs.time(ctx, r))
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        try {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        }
    }

    private fun pendingIntent(ctx: Context, r: Reminder): PendingIntent {
        val intent = Intent(ctx, ReminderReceiver::class.java)
            .setAction(ACTION)
            .putExtra(EXTRA, r.name)
        return PendingIntent.getBroadcast(
            ctx,
            r.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** 다음 알림 시각. 지금으로부터 1분 이내이거나 지났으면 내일로. */
    private fun nextTrigger(time: String): Long {
        val t = runCatching { LocalTime.parse(time) }.getOrDefault(LocalTime.of(9, 0))
        val now = LocalDateTime.now()
        var target = LocalDate.now().atTime(t)
        if (!target.isAfter(now.plusMinutes(1))) target = target.plusDays(1)
        return target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
}
