package com.mtlive.iptv.data

import fi.iki.elonen.NanoHTTPD

/**
 * خادم إقران محلي: الموبايل (على نفس الواي فاي) يفتح الرابط، يملأ البيانات،
 * فتصل للشاشة ويتم تسجيل الدخول. بدون أي سيرفر خارجي.
 */
class PairServer(
    port: Int,
    private val onCreds: (host: String, user: String, pass: String) -> Unit
) : NanoHTTPD(port) {

    override fun serve(session: IHTTPSession): Response {
        return try {
            if (session.method == Method.POST) {
                val body = HashMap<String, String>()
                session.parseBody(body)
                val p = session.parms
                val user = (p["user"] ?: "").trim()
                val pass = (p["pass"] ?: "").trim()
                val host = (p["host"] ?: "").trim()
                if (user.isNotEmpty() && pass.isNotEmpty()) {
                    onCreds(host, user, pass)
                    newFixedLengthResponse(Response.Status.OK, "text/html", donePage())
                } else {
                    newFixedLengthResponse(Response.Status.OK, "text/html", formPage(true))
                }
            } else {
                newFixedLengthResponse(Response.Status.OK, "text/html", formPage(false))
            }
        } catch (e: Exception) {
            newFixedLengthResponse(Response.Status.OK, "text/html", formPage(false))
        }
    }

    private fun formPage(error: Boolean): String {
        val err = if (error) "<p style='color:#ff6b81'>اكتب اسم المستخدم وكلمة المرور</p>" else ""
        return """
<!doctype html><html lang="ar" dir="rtl"><head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>A&S 4K</title>
<style>
 body{margin:0;background:#07122b;color:#fff;font-family:system-ui,Arial;display:flex;min-height:100vh;align-items:center;justify-content:center}
 .card{background:#0e1d3f;border:1px solid #37a8ff;border-radius:18px;padding:22px;width:90%;max-width:380px;box-shadow:0 0 24px #0af4}
 h2{margin:0 0 4px;text-align:center}
 .s{color:#9fd0ff;text-align:center;margin-bottom:16px;font-size:13px}
 input{width:100%;box-sizing:border-box;margin:8px 0;padding:14px;border-radius:12px;border:1px solid #2a4c8e;background:#13264f;color:#fff;font-size:16px}
 button{width:100%;margin-top:14px;padding:15px;border:0;border-radius:12px;background:linear-gradient(90deg,#37a8ff,#0e3a8a);color:#fff;font-size:17px;font-weight:bold}
</style></head><body>
<form class="card" method="post" action="/">
 <h2>A&S 4K</h2><div class="s">تسجيل الدخول عبر الموبايل</div>
 $err
 <input name="user" placeholder="اسم المستخدم" autocomplete="off" autocapitalize="off">
 <input name="pass" type="password" placeholder="كلمة المرور">
 <input name="host" placeholder="الهوست (اختياري)" autocomplete="off" autocapitalize="off" dir="ltr">
 <button type="submit">إرسال إلى الشاشة</button>
</form></body></html>""".trimIndent()
    }

    private fun donePage(): String = """
<!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>A&S 4K</title>
<style>body{margin:0;background:#07122b;color:#fff;font-family:system-ui,Arial;display:flex;min-height:100vh;align-items:center;justify-content:center;text-align:center}
.card{background:#0e1d3f;border:1px solid #37a8ff;border-radius:18px;padding:30px}</style></head>
<body><div class="card"><h2>تم الإرسال ✅</h2><p>ارجع إلى الشاشة</p></div></body></html>""".trimIndent()
}
