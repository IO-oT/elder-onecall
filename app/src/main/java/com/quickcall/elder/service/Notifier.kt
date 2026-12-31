package com.quickcall.elder.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.quickcall.elder.MainActivity
import com.quickcall.elder.R

object Notifier {
    private const val CHANNEL = "call_flow"
    private const val PROGRESS_ID = 1001
    private const val FAILURE_ID = 1002

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "呼叫进度", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    private fun openAppIntent(ctx: Context): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            ctx, 0, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun progress(ctx: Context, title: String, text: String, openApp: Boolean = true) {
        if (!canNotify(ctx)) return
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(if (openApp) openAppIntent(ctx) else null)
            .build()
        NotificationManagerCompat.from(ctx).notify(PROGRESS_ID, n)
    }

    fun cancelProgress(ctx: Context) {
        NotificationManagerCompat.from(ctx).cancel(PROGRESS_ID)
    }

    fun failure(ctx: Context, name: String, msg: String) {
        if (!canNotify(ctx)) return
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle("没拨出去：$name")
            .setContentText("$msg。点这里查看并重试")
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(ctx))
            .build()
        NotificationManagerCompat.from(ctx).notify(FAILURE_ID, n)
    }

    private fun canNotify(ctx: Context): Boolean =
        NotificationManagerCompat.from(ctx).areNotificationsEnabled()
}
