package com.mtlive.iptv.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.mtlive.iptv.R
import com.mtlive.iptv.data.Plans
import com.mtlive.iptv.databinding.ActivitySubscriptionBinding
import com.mtlive.iptv.databinding.ItemSelectBinding

/** شاشة أسعار الاشتراكات: اختيار الباقة وطريقة الدفع */
class SubscriptionActivity : AppCompatActivity() {

    private lateinit var b: ActivitySubscriptionBinding
    private var selectedPackage: String? = null
    private var selectedMethod: String? = null
    private val pkgRows = HashMap<String, View>()
    private val methodRows = HashMap<String, View>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!guardTamper()) return
        b = ActivitySubscriptionBinding.inflate(layoutInflater)
        setContentView(b.root)
        fullscreen()
        if (intent.getBooleanExtra(EXTRA_STANDALONE, false)) {
            b.topbar.root.visibility = View.GONE
        } else {
            setupTopbar(b.topbar, Tabs.SUBS)
        }

        Plans.packages.forEach { p ->
            val row = ItemSelectBinding.inflate(LayoutInflater.from(this), b.listPackages, false)
            row.tvName.setText(p.nameRes)
            row.tvValue.text = getString(R.string.price_iqd, Plans.formatPrice(p.price))
            row.root.setOnClickListener { selectPackage(p.id) }
            b.listPackages.addView(row.root)
            pkgRows[p.id] = row.root
        }

        Plans.methods.forEach { m ->
            val row = ItemSelectBinding.inflate(LayoutInflater.from(this), b.listMethods, false)
            row.tvName.setText(m.nameRes)
            row.tvValue.text = m.number
            row.tvValue.textDirection = View.TEXT_DIRECTION_LTR
            row.root.setOnClickListener { selectMethod(m.id) }
            b.listMethods.addView(row.root)
            methodRows[m.id] = row.root
        }

        b.btnContinue.setOnClickListener { goPayment() }
        (b.listPackages.getChildAt(0))?.requestFocus()
    }

    private fun selectPackage(id: String) {
        selectedPackage = id
        pkgRows.forEach { (k, v) -> v.isSelected = k == id }
    }

    private fun selectMethod(id: String) {
        selectedMethod = id
        methodRows.forEach { (k, v) -> v.isSelected = k == id }
    }

    private fun goPayment() {
        val p = selectedPackage
        val m = selectedMethod
        if (p == null || m == null) {
            Toast.makeText(this, R.string.sub_select_both, Toast.LENGTH_SHORT).show()
            return
        }
        startActivity(
            Intent(this, PaymentActivity::class.java)
                .putExtra(PaymentActivity.EXTRA_PKG, p)
                .putExtra(PaymentActivity.EXTRA_METHOD, m)
        )
    }

    companion object { const val EXTRA_STANDALONE = "standalone" }
}
