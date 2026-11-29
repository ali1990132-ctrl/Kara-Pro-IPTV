package com.mtlive.iptv.data

import com.mtlive.iptv.R

/** باقات الاشتراك وطرق الدفع (ثابتة) */
object Plans {

    data class Package(val id: String, val nameRes: Int, val price: Int)
    data class PayMethod(val id: String, val nameRes: Int, val number: String)

    val packages = listOf(
        Package("trial", R.string.pkg_trial, 1000),
        Package("month", R.string.pkg_month, 5000),
        Package("m3", R.string.pkg_3months, 10000),
        Package("m6", R.string.pkg_6months, 15000),
        Package("year", R.string.pkg_year, 25000)
    )

    val methods = listOf(
        PayMethod("zaincash", R.string.pay_zaincash, "07711608207"),
        PayMethod("superkey", R.string.pay_superkey, "7711608207"),
        PayMethod("asiahawala", R.string.pay_asiahawala, "07711608207"),
        PayMethod("asiacard", R.string.pay_asiacard, "")
    )

    /** رقم الواتساب لاستقبال الطلبات (دولي بدون +) */
    const val WHATSAPP = "9647711608207"

    fun packageById(id: String?) = packages.firstOrNull { it.id == id }
    fun methodById(id: String?) = methods.firstOrNull { it.id == id }

    fun formatPrice(v: Int): String = "%,d".format(v)
}
