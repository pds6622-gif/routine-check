package com.pds.routinecheck.sleep

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.pds.routinecheck.data.AppDatabase
import com.pds.routinecheck.data.DayRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/**
 * 충전 기록으로 수면 추정.
 * 밤 9시~새벽 4시 사이 처음 충전이 확인된 시각 = 취침,
 * 그 뒤 아침 4시~12시 사이 충전 분리가 확인된 시각 = 기상.
 * 10분마다 충전 상태를 확인하므로 오차는 대략 ±10분.
 */
object SleepTracker {
    private const val FILE = "sleep_tracker"
    private const val ACTION = "com.pds.routinecheck.SLEEP_TICK"
    private const val REQUEST_CODE = 100
    private const val INTERVAL_MIN = 10L

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun isEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean("enabled", true)

    fun setEnabled(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean("enabled", on).apply()
        schedule(ctx)
    }

    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            ctx,
            REQUEST_CODE,
            Intent(ctx, SleepReceiver::class.java).setAction(ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.cancel(pi)
        if (!isEnabled(ctx)) return

        val now = LocalDateTime.now()
        val next = if (now.hour in 12..20) now.toLocalDate().atTime(21, 0) else now.plusMinutes(INTERVAL_MIN)
        val trigger = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        try {
            if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        }
    }

    private fun isPlugged(ctx: Context): Boolean {
        val i = ctx.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return (i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
    }

    suspend fun tick(ctx: Context) {
        if (!isEnabled(ctx)) return
        val now = LocalDateTime.now()
        val h = now.hour
        if (h in 12..20) return

        // 이번 밤의 기준 날짜 = 일어나는 날
        val nightDate = if (h >= 21) now.toLocalDate().plusDays(1) else now.toLocalDate()
        val p = prefs(ctx)
        if (p.getString("session", null) != nightDate.toString()) {
            p.edit()
                .putString("session", nightDate.toString())
                .remove("plugStart").remove("unplugAt").remove("savedUnplug")
                .apply()
        }

        // 확인 간격의 절반만큼 앞당겨 실제 시각에 가깝게 추정
        val estMs = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() - INTERVAL_MIN * 30_000
        val plugStart = p.getLong("plugStart", 0L).takeIf { it > 0 }

        if (isPlugged(ctx)) {
            if (plugStart == null) {
                if (h >= 21 || h < 4) p.edit().putLong("plugStart", estMs).apply()
            } else {
                p.edit().remove("unplugAt").apply() // 잠깐 뺐다가 다시 꽂은 경우
            }
        } else if (plugStart != null) {
            if (!p.contains("unplugAt")) p.edit().putLong("unplugAt", estMs).apply()
            val unplugAt = p.getLong("unplugAt", estMs)
            val unplugTime = toLocal(unplugAt)
            val isMorning = unplugTime.hour in 4..11 && unplugTime.toLocalDate() == nightDate
            if (isMorning && p.getLong("savedUnplug", 0L) != unplugAt) {
                save(ctx, nightDate, plugStart, unplugAt)
                p.edit().putLong("savedUnplug", unplugAt).apply()
            }
        }
    }

    private suspend fun save(ctx: Context, nightDate: LocalDate, start: Long, end: Long) {
        val dao = AppDatabase.get(ctx).dao()
        val key = nightDate.toString()
        val cur = dao.getDay(key)
        if (cur != null && cur.sleepMinutes != null && !cur.sleepAuto) return // 직접 입력한 값 우선
        val minutes = ((end - start) / 60_000).toInt()
        if (minutes <= 0) return
        val base = cur ?: DayRecord(date = key)
        dao.upsertDay(
            base.copy(bedTime = hm(start), wakeTime = hm(end), sleepMinutes = minutes, sleepAuto = true),
        )
    }

    private fun toLocal(ms: Long): LocalDateTime =
        LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), ZoneId.systemDefault())

    private fun hm(ms: Long): String {
        val t = toLocal(ms)
        return String.format(Locale.US, "%02d:%02d", t.hour, t.minute)
    }
}

class SleepReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SleepTracker.tick(ctx)
            } finally {
                SleepTracker.schedule(ctx)
                pending.finish()
            }
        }
    }
}
