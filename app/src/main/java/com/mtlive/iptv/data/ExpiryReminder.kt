package com.mtlive.iptv.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlin.math.ceil

/**
 * تنبيه قبل انتهاء الاشتراك — يشتغل حتى والتطبيق مغلق عبر AlarmManager.
 * يُجدول عدة تنبيهات: قبل 3 أيام، يوم، وساعتين من الانتهاء.
 */
object ExpiryReminder {

    const val CHANNEL = "expiry_alerts"
    const val EXTRA_EXPIRY = "expiry_ms"
    private const val PREF = "mt_reminder"
    private const val KEY = "expiry_ms"
    private const val BASE_CODE = 7100

    // المسافات قبل الانتهاء (ملّي ثانية): 3 أيام، يوم، ساعتين
    private val OFFSETS = longArrayOf(3L * 86_400_000L, 86_400_000L, 2L * 3_600_000L)

    /** يُستدعى عند معرفة تاريخ الانتهاء (ثواني Epoch من السيرفر) */
    fun onSession(ctx: Context, expDateSeconds: String?) {
        val secs = expDateSeconds?.toLongOrNull() ?: 0L
        val ms = if (secs > 0) secs * 1000L else 0L
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putLong(KEY, ms).apply()
        schedule(ctx, ms)
    }

    /** يُستدعى بعد إعادة التشغيل */
    fun rescheduleFromSaved(ctx: Context) {
        val ms = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getLong(KEY, 0L)
        if (ms > 0) schedule(ctx, ms)
    }

    private fun piFlags(): Int {
        var f = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) f = f or PendingIntent.FLAG_IMMUTABLE
        return f
    }

    private fun intentFor(ctx: Context, code: Int, expiryMs: Long): PendingIntent {
        val i = Intent(ctx, ExpiryReminderReceiver::class.java).putExtra(EXTRA_EXPIRY, expiryMs)
        return PendingIntent.getBroadcast(ctx, code, i, piFlags())
    }

    fun schedule(ctx: Context, expiryMs: Long) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        // إلغاء القديم
        OFFSETS.indices.forEach { am.cancel(intentFor(ctx, BASE_CODE + it, expiryMs)) }
        if (expiryMs <= 0) return
        val now = System.currentTimeMillis()
        OFFSETS.forEachIndexed { i, off ->
            val fireAt = expiryMs - off
            if (fireAt > now) {
                try {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fireAt, intentFor(ctx, BASE_CODE + i, expiryMs))
                } catch (e: Exception) {
                    try { am.set(AlarmManager.RTC_WAKEUP, fireAt, intentFor(ctx, BASE_CODE + i, expiryMs)) } catch (_: Exception) {}
                }
            }
        }
    }

    fun daysLeft(expiryMs: Long): Int {
        val diff = expiryMs - System.currentTimeMillis()
        if (diff <= 0) return 0
        return ceil(diff / 86_400_000.0).toInt()
    }
}
