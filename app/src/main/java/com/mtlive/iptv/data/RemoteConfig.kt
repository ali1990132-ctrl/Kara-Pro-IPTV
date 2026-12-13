package com.mtlive.iptv.data

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.Request

/**
 * إعدادات التطبيق عن بُعد (لوحة التحكم): يقرأ ملف config.json من GitHub
 * فيتحكم المالك بالهوستات والرسائل والإعلانات بدون تحديث التطبيق.
 */
object RemoteConfig {

    private const val URL =
        "https://raw.githubusercontent.com/ali1990132-ctrl/Kara-Pro-IPTV/main/config.json"
    private const val PREF = "mt_remote"
    private const val KEY_JSON = "cfg"
    private const val KEY_SEEN_ANN = "seen_ann"
    private const val KEY_SEEN_AD = "seen_ad"

    class Cfg {
        var hosts: List<String>? = null
        var announcement: Ann? = null
        var ad: Ad? = null
        var support_whatsapp: String? = null
    }
    class Ann { var enabled = false; var id: String? = null; var title: String? = null; var message: String? = null; var always = false }
    class Ad { var enabled = false; var id: String? = null; var image: String? = null; var url: String? = null; var title: String? = null; var video: String? = null; var always = false }

    @Volatile var hosts: List<String> = emptyList(); private set
    @Volatile var announcement: Ann? = null; private set
    @Volatile var ad: Ad? = null; private set
    @Volatile var supportWa: String? = null; private set

    private val gson = Gson()

    fun loadCached(ctx: Context) {
        val json = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_JSON, null) ?: return
        apply(json)
    }

    suspend fun refresh(ctx: Context) = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$URL?t=${System.currentTimeMillis()}")
                .cacheControl(CacheControl.FORCE_NETWORK).build()
            XtreamApi.client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@withContext
                val json = r.body?.string() ?: return@withContext
                apply(json)
                ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_JSON, json).apply()
            }
        } catch (e: Exception) { }
    }

    private fun apply(json: String) {
        try {
            val c = gson.fromJson(json, Cfg::class.java) ?: return
            hosts = c.hosts?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
            announcement = c.announcement
            ad = c.ad
            supportWa = c.support_whatsapp?.trim()?.ifEmpty { null }
        } catch (e: Exception) { }
    }

    fun announcementToShow(ctx: Context): Ann? {
        val a = announcement ?: return null
        if (!a.enabled || a.message.isNullOrBlank()) return null
        if (a.always) return a
        val seen = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_SEEN_ANN, "")
        if ((a.id ?: a.message) == seen) return null
        return a
    }
    fun markAnnouncementSeen(ctx: Context) {
        val a = announcement ?: return
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_SEEN_ANN, a.id ?: a.message).apply()
    }

    fun adToShow(ctx: Context): Ad? {
        val a = ad ?: return null
        if (!a.enabled || (a.image.isNullOrBlank() && a.video.isNullOrBlank())) return null
        if (a.always) return a
        val seen = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_SEEN_AD, "")
        if ((a.id ?: a.image ?: a.video) == seen) return null
        return a
    }
    fun markAdSeen(ctx: Context) {
        val a = ad ?: return
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_SEEN_AD, a.id ?: a.image ?: a.video).apply()
    }
}
