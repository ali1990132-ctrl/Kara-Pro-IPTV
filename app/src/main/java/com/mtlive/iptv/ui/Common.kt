package com.mtlive.iptv.ui

import android.app.Activity
import android.content.Intent
import android.view.View
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.mtlive.iptv.R
import com.mtlive.iptv.data.Cache
import com.mtlive.iptv.data.ContentType
import com.mtlive.iptv.data.SessionStore
import com.mtlive.iptv.databinding.LayoutTopbarBinding

fun Activity.isTvDevice(): Boolean {
    val pm = packageManager
    val ui = (getSystemService(android.content.Context.UI_MODE_SERVICE) as? android.app.UiModeManager)
    if (ui?.currentModeType == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION) return true
    if (pm.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)) return true
    if (!pm.hasSystemFeature(android.content.pm.PackageManager.FEATURE_TOUCHSCREEN)) return true
    return false
}

object Tabs { const val HOME = 0; const val LIVE = 1; const val MOVIES = 2; const val SERIES = 3; const val SUBS = 4; const val SETTINGS = 5 }

fun Activity.fullscreen() {
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    WindowCompat.setDecorFitsSystemWindows(window, false)
    val c = WindowInsetsControllerCompat(window, window.decorView)
    c.hide(WindowInsetsCompat.Type.systemBars())
    c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
}

/** يتأكد من وجود جلسة؛ إذا ما موجودة يرجع لتسجيل الدخول */
/** يسدّ التطبيق لو التوقيع متعدّل */
fun Activity.guardTamper(): Boolean {
    if (!com.mtlive.iptv.App.tampered) return true
    androidx.appcompat.app.AlertDialog.Builder(this)
        .setCancelable(false)
        .setTitle(com.mtlive.iptv.R.string.tamper_title)
        .setMessage(com.mtlive.iptv.R.string.tamper_msg)
        .setPositiveButton(android.R.string.ok) { _, _ -> finishAffinity() }
        .show()
    return false
}

fun Activity.requireSession(): Boolean {
    if (!guardTamper()) return false
    if (Cache.session == null) Cache.session = SessionStore.load(this)
    if (Cache.session == null) {
        startActivity(Intent(this, LoginActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
        return false
    }
    return true
}

fun Activity.setupTopbar(tb: LayoutTopbarBinding, current: Int) {
    val tabs = listOf(tb.tabHome, tb.tabLive, tb.tabMovies, tb.tabSeries, tb.tabSubs, tb.tabSettings)
    tabs.forEachIndexed { i, v ->
        v.isSelected = i == current
        v.setOnClickListener {
            if (i == current) return@setOnClickListener
            when (i) {
                Tabs.HOME -> {
                    startActivity(Intent(this, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    if (this !is HomeActivity) finish()
                }
                Tabs.SUBS -> {
                    startActivity(Intent(this, SubscriptionActivity::class.java))
                    if (this !is HomeActivity) finish()
                }
                Tabs.SETTINGS -> {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    if (this !is HomeActivity) finish()
                }
                else -> {
                    val type = when (i) { Tabs.LIVE -> ContentType.LIVE; Tabs.MOVIES -> ContentType.MOVIE; else -> ContentType.SERIES }
                    startActivity(SectionActivity.intent(this, type))
                    if (this !is HomeActivity) finish()
                }
            }
        }
    }
    val lang = androidx.core.os.ConfigurationCompat.getLocales(resources.configuration)[0]?.language ?: "ar"
    val exp = Cache.session?.expiryPretty(lang)
    tb.tvExpiry.visibility = View.VISIBLE
    tb.tvExpiry.text = getString(R.string.expires_short, exp ?: getString(R.string.unlimited))
}
