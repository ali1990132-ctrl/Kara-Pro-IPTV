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
        val web = v.findViewById<android.webkit.WebView>(R.id.webAd)
        val title = v.findViewById<android.widget.TextView>(R.id.tvAdTitle)
        val btnOpen = v.findViewById<android.widget.Button>(R.id.btnAdOpen)
        val btnEnter = v.findViewById<android.widget.Button>(R.id.btnAdEnter)

        if (!ad.title.isNullOrBlank()) { title.visibility = android.view.View.VISIBLE; title.text = ad.title }
        if (!ad.image.isNullOrBlank()) {
            coil.Coil.imageLoader(this).enqueue(
                coil.request.ImageRequest.Builder(this).data(ad.image).target(img).build()
            )
        } else img.visibility = android.view.View.GONE

        // تشغيل الفيديو داخل التطبيق بالصوت (بدون التحويل لليوتيوب)
        val vid = extractYouTubeId(ad.video)
        if (vid != null) {
            web.visibility = android.view.View.VISIBLE
            web.settings.javaScriptEnabled = true
            web.settings.domStorageEnabled = true
            web.settings.mediaPlaybackRequiresUserGesture = false
            web.webChromeClient = android.webkit.WebChromeClient()
            val html = """
                <html><body style="margin:0;background:#000">
                <iframe width="100%" height="100%"
                 src="https://www.youtube.com/embed/$vid?autoplay=1&playsinline=1&rel=0&modestbranding=1"
                 frameborder="0" allow="autoplay; encrypted-media; fullscreen" allowfullscreen></iframe>
                </body></html>
            """.trimIndent()
            web.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "utf-8", null)
        }

        // إعلان بملء الشاشة
        val dialog = android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.setContentView(v)
        dialog.window?.setLayout(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT
        )

        if (!ad.url.isNullOrBlank()) {
            btnOpen.visibility = android.view.View.VISIBLE
            btnOpen.setOnClickListener {
                try { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(ad.url))) } catch (e: Exception) {}
            }
            if (vid == null) img.setOnClickListener {
                try { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(ad.url))) } catch (e: Exception) {}
            }
        }
        btnEnter.setOnClickListener { dialog.dismiss() }
        dialog.setOnDismissListener {
            try { web.loadUrl("about:blank"); web.destroy() } catch (e: Exception) {}
        }
        dialog.show()
    }

    private fun extractYouTubeId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val patterns = listOf(
            "youtu\\.be/([A-Za-z0-9_-]{6,})",
            "[?&]v=([A-Za-z0-9_-]{6,})",
            "youtube\\.com/embed/([A-Za-z0-9_-]{6,})",
            "youtube\\.com/shorts/([A-Za-z0-9_-]{6,})",
            "youtube\\.com/live/([A-Za-z0-9_-]{6,})"
        )
        for (p in patterns) {
            val m = Regex(p).find(url)
            if (m != null) return m.groupValues[1]
        }
        // رابط فيه المعرّف فقط
        if (Regex("^[A-Za-z0-9_-]{6,}$").matches(url.trim())) return url.trim()
        return null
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
