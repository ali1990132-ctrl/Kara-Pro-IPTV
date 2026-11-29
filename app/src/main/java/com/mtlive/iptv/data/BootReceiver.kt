package com.mtlive.iptv.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** يعيد جدولة التنبيهات بعد إعادة التشغيل أو تحديث التطبيق */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        ExpiryReminder.rescheduleFromSaved(ctx)
    }
}
