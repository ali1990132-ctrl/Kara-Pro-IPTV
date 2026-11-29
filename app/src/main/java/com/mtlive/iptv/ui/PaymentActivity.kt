package com.mtlive.iptv.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.mtlive.iptv.R
import com.mtlive.iptv.data.Plans
import com.mtlive.iptv.databinding.ActivityPaymentBinding

/** واجهة الدفع: رقم الدفع + بيانات الزبون + إرسال الطلب للواتساب */
class PaymentActivity : AppCompatActivity() {

    private lateinit var b: ActivityPaymentBinding
    private var pkg: Plans.Package? = null
    private var method: Plans.PayMethod? = null
    private var kind: String? = null   // "family" أو "youth"
    private var receipt: Uri? = null

    private val pickReceipt = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            receipt = uri
            b.imgReceipt.visibility = View.VISIBLE
            b.imgReceipt.setImageURI(uri)
            b.btnAttach.text = getString(R.string.receipt_attached)
            Toast.makeText(this, R.string.receipt_attached, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!guardTamper()) return
        b = ActivityPaymentBinding.inflate(layoutInflater)
        setContentView(b.root)
        fullscreen()

        pkg = Plans.packageById(intent.getStringExtra(EXTRA_PKG))
        method = Plans.methodById(intent.getStringExtra(EXTRA_METHOD))
        if (pkg == null || method == null) { finish(); return }

        val p = pkg!!; val m = method!!
        b.tvSummary.text = getString(R.string.price_iqd, Plans.formatPrice(p.price))
            .let { price -> "${getString(p.nameRes)}  •  $price\n${getString(R.string.pay_methods_label)}: ${getString(m.nameRes)}" }

        if (m.number.isBlank()) {
            b.rowNumber.visibility = View.GONE
            b.tvCardNote.visibility = View.VISIBLE
        } else {
            b.tvNumber.text = m.number
            b.btnCopy.setOnClickListener { copy(m.number) }
        }

        b.btnBack.setOnClickListener { finish() }
        b.btnFamily.setOnClickListener { setKind("family") }
        b.btnYouth.setOnClickListener { setKind("youth") }
        b.btnAttach.setOnClickListener { pickReceipt.launch("image/*") }
        b.btnActivate.setOnClickListener { activate() }
    }

    private fun setKind(k: String) {
        kind = k
        b.btnFamily.isSelected = k == "family"
        b.btnYouth.isSelected = k == "youth"
    }

    private fun copy(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("number", text))
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    private fun activate() {
        val name = b.etName.text.toString().trim()
        if (name.isEmpty()) { Toast.makeText(this, R.string.need_name, Toast.LENGTH_SHORT).show(); return }
        if (kind == null) { Toast.makeText(this, R.string.need_kind, Toast.LENGTH_SHORT).show(); return }

        val p = pkg!!; val m = method!!
        val code = b.etDiscount.text.toString().trim().ifEmpty { getString(R.string.none) }
        val kindTxt = getString(if (kind == "family") R.string.kind_family else R.string.kind_youth)
        val price = getString(R.string.price_iqd, Plans.formatPrice(p.price))

        val msg = buildString {
            append(getString(R.string.wa_msg_header)).append("\n")
            append("——————————\n")
            append("📺 ${getString(R.string.sub_choose_package)}: ${getString(p.nameRes)} - $price\n")
            append("👤 ${getString(R.string.customer_name)}: $name\n")
            append("🏷️ ${getString(R.string.pkg_kind)}: $kindTxt\n")
            append("💳 ${getString(R.string.sub_choose_payment)}: ${getString(m.nameRes)}")
            if (m.number.isNotBlank()) append(" (${m.number})")
            append("\n")
            append("🎟️ ${getString(R.string.discount_code)}: $code")
        }
        sendWhatsApp(msg, receipt)
    }

    private fun waPackage(): String? {
        return listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull {
            try { packageManager.getPackageInfo(it, 0); true } catch (e: Exception) { false }
        }
    }

    private fun sendWhatsApp(message: String, image: Uri?) {
        val waPkg = waPackage()
        if (image != null && waPkg != null) {
            // واتساب أحياناً ما يحط النص كتعليق تلقائياً مع الصورة،
            // فننسخ المعلومات للحافظة حتى يقدر يلصقها كتعليق
            copy(message)
            Toast.makeText(this, R.string.wa_info_copied, Toast.LENGTH_LONG).show()
            val send = Intent(Intent.ACTION_SEND).apply {
                type = contentResolver.getType(image) ?: "image/*"
                putExtra(Intent.EXTRA_STREAM, image)
                putExtra(Intent.EXTRA_TEXT, message)
                clipData = ClipData.newRawUri("receipt", image)
                putExtra("jid", "${Plans.WHATSAPP}@s.whatsapp.net")
                setPackage(waPkg)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try { startActivity(send); return } catch (e: Exception) { }
        }
        // بدون صورة أو لو فشل: نفتح محادثة الرقم بالنص
        val url = "https://wa.me/${Plans.WHATSAPP}?text=" + Uri.encode(message)
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                if (waPkg != null) setPackage(waPkg)
            })
        } catch (e: Exception) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (e2: Exception) {
                Toast.makeText(this, R.string.wa_not_installed, Toast.LENGTH_LONG).show()
            }
        }
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_METHOD = "method"
    }
}
