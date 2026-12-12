package com.mtlive.iptv.data

import android.content.Context

/** يحفظ عينة من روابط أغلفة الأفلام ليستخدمها جدار الخلفية بشاشة الدخول (قبل تسجيل الدخول) */
object PosterCache {
    private const val PREF = "mt_posters"
    private const val KEY = "urls"

    fun save(ctx: Context, urls: List<String>) {
        val set = urls.filter { it.isNotBlank() }.distinct().take(80).toHashSet()
        if (set.isEmpty()) return
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putStringSet(KEY, set).apply()
    }

    fun load(ctx: Context): List<String> =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getStringSet(KEY, emptySet())?.toList() ?: emptyList()
}
