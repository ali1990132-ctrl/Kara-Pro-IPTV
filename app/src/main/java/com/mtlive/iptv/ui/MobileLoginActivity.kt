package com.mtlive.iptv.ui

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.mtlive.iptv.R
import com.mtlive.iptv.data.AccountsStore
import com.mtlive.iptv.data.Cache
import com.mtlive.iptv.data.PairServer
import com.mtlive.iptv.data.PosterCache
import com.mtlive.iptv.data.SavedAccount
import com.mtlive.iptv.data.Session
import com.mtlive.iptv.data.SessionStore
import com.mtlive.iptv.data.XtreamApi
import com.mtlive.iptv.databinding.ActivityMobileLoginBinding
import kotlinx.coroutines.launch
import java.net.NetworkInterface

/** شاشة تسجيل الدخول عبر الموبايل (QR + خادم محلي على نفس الواي فاي) */
class MobileLoginActivity : AppCompatActivity() {

    private lateinit var b: ActivityMobileLoginBinding
    private var server: PairServer? = null
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!guardTamper()) return
        b = ActivityMobileLoginBinding.inflate(layoutInflater)
        setContentView(b.root)
        fullscreen()

        PosterCache.load(this).let { if (it.isNotEmpty()) b.posterWall.setPosters(it) }
        b.btnBack.setOnClickListener { finish() }

        val ip = localIp()
        if (ip == null) {
            b.imgQr.visibility = View.GONE
            b.tvUrl.text = getString(R.string.mobile_login_wifi_needed)
            return
        }
        val port = startServer()
        if (port <= 0) { b.tvUrl.text = getString(R.string.mobile_login_wifi_needed); return }
        val url = "http://$ip:$port/"
        b.tvUrl.text = url
        b.imgQr.setImageBitmap(qr(url, 480))
        b.btnBack.requestFocus()
    }

    private fun startServer(): Int {
        for (port in 8686..8695) {
            try {
                val s = PairServer(port) { host, user, pass -> runOnUiThread { onCreds(host, user, pass) } }
                s.start(NanoTimeout, false)
                server = s
                return port
            } catch (e: Exception) { }
        }
        return -1
    }

    private fun onCreds(host: String, user: String, pass: String) {
        if (busy) return
        busy = true
        b.tvWaiting.text = getString(R.string.logging_in)
        lifecycleScope.launch {
            try {
                val normalized: String
                val info: com.mtlive.iptv.data.XUser
                if (host.isEmpty()) {
                    val pair = XtreamApi.autoLogin(user, pass)
                    normalized = pair.first; info = pair.second
                } else {
                    normalized = XtreamApi.normalize(host)
                    info = XtreamApi(normalized, user, pass).login()
                }
                val s = Session(normalized, user, pass, info.expDate, info.activeCons, info.maxConnections)
                SessionStore.save(this@MobileLoginActivity, s)
                SessionStore.rememberLast(this@MobileLoginActivity, normalized, user)
                AccountsStore.add(this@MobileLoginActivity, SavedAccount(normalized, user, pass))
                Cache.clear(); Cache.session = s
                startActivity(android.content.Intent(this@MobileLoginActivity, HomeActivity::class.java)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
                finish()
            } catch (e: Exception) {
                busy = false
                b.tvWaiting.text = getString(R.string.mobile_login_waiting)
                Toast.makeText(this@MobileLoginActivity, e.message ?: "خطأ بالاتصال", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun qr(text: String, size: Int): Bitmap {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (x in 0 until size) for (y in 0 until size)
            bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
        return bmp
    }

    private fun localIp(): String? {
        try {
            for (ni in NetworkInterface.getNetworkInterfaces()) {
                if (!ni.isUp || ni.isLoopback) continue
                for (addr in ni.inetAddresses) {
                    if (addr.isLoopbackAddress) continue
                    val h = addr.hostAddress ?: continue
                    if (h.indexOf(':') < 0 && addr.isSiteLocalAddress) return h
                }
            }
        } catch (e: Exception) { }
        return null
    }

    override fun onDestroy() {
        try { server?.stop() } catch (e: Exception) { }
        server = null
        super.onDestroy()
    }

    companion object { private const val NanoTimeout = 5000 }
}
