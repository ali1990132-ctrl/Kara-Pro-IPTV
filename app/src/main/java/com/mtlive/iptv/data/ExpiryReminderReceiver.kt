package com.mtlive.iptv.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.mtlive.iptv.R

/** يعرض تنبيه قرب انتهاء الاشتراك */
class ExpiryReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val expiry = intent.getLongExtra(ExpiryReminder.EXTRA_EXPIRY, 0L)
        if (expiry <= 0) return
        val days = ExpiryReminder.daysLeft(expiry)
        val text = if (days <= 0) ctx.getString(R.string.notif_expiry_today)
                   else ctx.getString(R.string.notif_expiry_days, days)

        // فتح التطبيق عند الضغط
        val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        var f = PendingIntent.FLAG_UPDATE_CURRENT
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) f = f or PendingIntent.FLAG_IMMUTABLE
        val pi = if (launch != null) PendingIntent.getActivity(ctx, 7200, launch, f) else null

        val n = NotificationCompat.Builder(ctx, ExpiryReminder.CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(ctx.getString(R.string.notif_expiry_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .apply { if (pi != null) setContentIntent(pi) }
            .build()

        try {
            NotificationManagerCompat.from(ctx).notify(9100 + days.coerceIn(0, 99), n)
        } catch (e: SecurityException) {
            // ما عنده إذن الإشعارات
        }
    }
}
