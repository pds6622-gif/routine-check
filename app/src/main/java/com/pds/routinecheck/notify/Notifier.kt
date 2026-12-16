package com.pds.routinecheck.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pds.routinecheck.MainActivity
import com.pds.routinecheck.R

object Notifier {
    private const val CHANNEL = "reminders"
    private const val TEST_ID = 99

    fun hasPermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "기록 알림", NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    fun show(ctx: Context, r: Reminder, text: String = r.message) =
        post(ctx, r.id, "루틴체크 · ${r.label}", text)

    fun showTest(ctx: Context) = post(ctx, TEST_ID, "루틴체크", "알림이 정상적으로 동작해요")

    fun cancel(ctx: Context, r: Reminder) {
        NotificationManagerCompat.from(ctx).cancel(r.id)
    }

    private fun post(ctx: Context, id: Int, title: String, text: String) {
        if (!hasPermission(ctx)) return
        ensureChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx,
            0,
            Intent(ctx, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(id, n)
        } catch (e: SecurityException) {
            // 권한이 없으면 조용히 무시
        }
    }
}
