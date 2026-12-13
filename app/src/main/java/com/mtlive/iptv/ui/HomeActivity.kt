package com.mtlive.iptv.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.mtlive.iptv.R
import com.mtlive.iptv.data.Cache
import android.os.Build
import androidx.core.app.ActivityCompat
import com.mtlive.iptv.data.ContentType
import com.mtlive.iptv.data.ExpiryReminder
import com.mtlive.iptv.data.SessionStore
import com.mtlive.iptv.databinding.ActivityHomeBinding
import kotlinx.coroutines.launch

class HomeActivity : AppCompatActivity() {
    private lateinit var b: ActivityHomeBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!requireSession()) return
        b = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(b.root)
        fullscreen()
        requestNotifPermission()

        b.tileLive.setOnClickListener { startActivity(SectionActivity.intent(this, ContentType.LIVE)) }
        b.tileSeries.setOnClickListener { startActivity(SectionActivity.intent(this, ContentType.SERIES)) }
        b.tileMovies.setOnClickListener { startActivity(SectionActivity.intent(this, ContentType.MOVIE)) }
        b.tileRenew.setOnClickListener { startActivity(Intent(this, SubscriptionActivity::class.java)) }
        b.btnUpdateApp.setOnClickListener { Updater.manualCheck(this, lifecycleScope) }
        b.btnReload.setOnClickListener { Cache.clear(); refreshCounts(true) }
        b.btnLogout.setOnClickListener {
            AlertDialog.Builder(this)
                .setMessage(R.string.logout_confirm)
                .setPositiveButton(R.string.yes) { _, _ ->
                    SessionStore.clear(this)
                    Cache.session = null
                    startActivity(Intent(this, LoginActivity::class.java))
                    finishAffinity()
                }
                .setNegativeButton(R.string.no, null)
                .show()
        }
        b.tileLive.requestFocus()

        // التحديث إجباري: إذا نزل تحديث وهو مفتوح تطلع شاشة التحديث
        Updater.enforce(this, lifecycleScope)
    }

    override fun onResume() {
        super.onResume()
        if (Cache.session == null || !::b.isInitialized) return
        setupTopbar(b.topbar, Tabs.HOME)
        val s = Cache.session!!
        b.tvAccount.text = getString(R.string.account_id, s.username)
        ExpiryReminder.onSession(this, s.expDate)
        refreshCounts(false)
        loadWallPosters()
        maybeShowRemoteExtras()
    }

    private fun refreshCounts(force: Boolean) {
        val subs = mapOf(
            ContentType.LIVE to (b.countLive to R.string.tile_live_sub),
            ContentType.MOVIE to (b.countMovies to R.string.tile_movies_sub),
            ContentType.SERIES to (b.countSeries to R.string.tile_series_sub)
        )
        subs.forEach { (type, pair) ->
            val (tv, sub) = pair
            val cached = Cache.items(type)
            if (cached != null && !force) { tv.text = "${getString(sub)} • ${cached.size}"; return@forEach }
            tv.text = getString(sub)
            lifecycleScope.launch {
                try {
                    val n = Cache.load(type, force).second.size
                    tv.text = "${getString(sub)} • $n"
                } catch (e: Exception) { tv.text = getString(sub) }
            }
        }
    }

    private var extrasShown = false
    private fun maybeShowRemoteExtras() {
        if (extrasShown) return
        extrasShown = true
        lifecycleScope.launch {
            com.mtlive.iptv.data.RemoteConfig.refresh(this@HomeActivity)
            showAnnouncementThenAd()
        }
    }

    private fun showAnnouncementThenAd() {
        val ann = com.mtlive.iptv.data.RemoteConfig.announcementToShow(this)
        if (ann != null) {
            com.mtlive.iptv.data.RemoteConfig.markAnnouncementSeen(this)
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(ann.title ?: getString(R.string.app_name))
                .setMessage(ann.message)
                .setPositiveButton(android.R.string.ok) { _, _ -> showAd() }
                .setOnDismissListener { showAd() }
                .show()
        } else showAd()
    }

    private fun showAd() {
        val ad = com.mtlive.iptv.data.RemoteConfig.adToShow(this) ?: return
        com.mtlive.iptv.data.RemoteConfig.markAdSeen(this)
        val v = layoutInflater.inflate(R.layout.dialog_ad, null)
        val img = v.findViewById<android.widget.ImageView>(R.id.imgAd)
        val title = v.findViewById<android.widget.TextView>(R.id.tvAdTitle)
        if (!ad.title.isNullOrBlank()) { title.visibility = android.view.View.VISIBLE; title.text = ad.title }
        if (!ad.image.isNullOrBlank()) {
            coil.Coil.imageLoader(this).enqueue(
                coil.request.ImageRequest.Builder(this).data(ad.image).target(img).build()
            )
        } else img.visibility = android.view.View.GONE
        val openVideo = {
            try { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(ad.video))) } catch (e: Exception) {}
        }
        // ضغط الصورة يفتح الفيديو إن وُجد، وإلا الرابط
        if (!ad.video.isNullOrBlank()) img.setOnClickListener { openVideo() }
        else if (!ad.url.isNullOrBlank()) img.setOnClickListener {
            try { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(ad.url))) } catch (e: Exception) {}
        }
        val b = androidx.appcompat.app.AlertDialog.Builder(this).setView(v)
        if (!ad.video.isNullOrBlank()) b.setPositiveButton("شاهد الفيديو ▶") { _, _ -> openVideo() }
        if (!ad.url.isNullOrBlank()) b.setNeutralButton(R.string.ad_open) { _, _ ->
            try { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(ad.url))) } catch (e: Exception) {}
        }
        b.setNegativeButton(R.string.ad_close, null)
        b.show()
    }

    private fun loadWallPosters() {
        lifecycleScope.launch {
            val urls = ArrayList<String>()
            try { Cache.load(ContentType.MOVIE).second.forEach { it.logo?.let { u -> if (u.isNotBlank()) urls.add(u) } } } catch (e: Exception) {}
            try { Cache.load(ContentType.SERIES).second.forEach { it.logo?.let { u -> if (u.isNotBlank()) urls.add(u) } } } catch (e: Exception) {}
            if (urls.isNotEmpty()) {
                b.posterWall.setPosters(urls)
                com.mtlive.iptv.data.PosterCache.save(this@HomeActivity, urls)
            }
        }
    }

    private fun requestNotifPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            try { ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 55) } catch (e: Exception) {}
        }
    }
}
