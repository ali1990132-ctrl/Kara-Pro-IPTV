package com.mtlive.iptv

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.mtlive.iptv.data.ExpiryReminder
import com.mtlive.iptv.data.RemoteConfig
import com.mtlive.iptv.data.SecurityGuard

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        tampered = !SecurityGuard.verify(this)
        RemoteConfig.loadCached(this)
        createChannel()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                ExpiryReminder.CHANNEL,
                getString(R.string.notif_channel),
                NotificationManager.IMPORTANCE_HIGH
            )
            (getSystemService(NotificationManager::class.java))?.createNotificationChannel(ch)
        }
    }

    companion object {
        /** صار true لو التطبيق متعدّل/معاد توقيعه */
        @JvmStatic
        var tampered: Boolean = false
            private set
    }
}
