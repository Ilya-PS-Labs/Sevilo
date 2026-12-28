// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb.engine.api

/** The browser's own error page. Pure strings, so it is tested off device. */
object ErrorPage {
    fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")

    /** Heading and advice for a Chromium "net::ERR_…" description. */
    fun explain(description: String): Pair<String, String> {
        val d = description.uppercase()
        return when {
            "INTERNET_DISCONNECTED" in d || "NETWORK_CHANGED" in d ->
                "لا يوجد اتصال بالإنترنت" to "تحقق من الواي فاي أو بيانات الهاتف ثم أعد المحاولة."
            "NAME_NOT_RESOLVED" in d -> "لم يُعثر على الموقع" to "تأكد من كتابة العنوان بشكل صحيح."
            "TIMED_OUT" in d -> "استغرق الموقع وقتاً طويلاً" to "الخادم لا يستجيب الآن. حاول بعد قليل."
            "CONNECTION" in d || "ADDRESS_UNREACHABLE" in d ->
                "تعذّر الاتصال بالموقع" to "قد يكون الخادم متوقفاً أو الشبكة تحجبه."
            "SSL" in d || "CERT" in d -> "الاتصال غير آمن" to "شهادة الموقع أو إعداد التشفير فيه غير صالح."
            "REDIRECTS" in d -> "تحويلات لا تنتهي" to "جرّب مسح كوكيز هذا الموقع."
            else -> "تعذّر فتح الصفحة" to "حدث خطأ أثناء تحميل الصفحة."
        }
    }

    fun html(url: String, description: String, heading: String, advice: String, linkUrl: String?, linkText: String): String {
        val link = if (linkUrl != null && (linkUrl.startsWith("http://", true) || linkUrl.startsWith("https://", true)))
            "<a href=\"${escape(linkUrl)}\">${escape(linkText)}</a>" else ""
        return """<!doctype html><html dir="rtl" lang="ar"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><meta name="color-scheme" content="dark light">
<style>
:root{--bg:#0b0b0f;--card:#15151c;--line:#282833;--text:#f4f4f6;--dim:#a2a2ae;--accent:#e11d48}
@media(prefers-color-scheme:light){:root{--bg:#f3f4f6;--card:#fff;--line:#e2e3e8;--text:#111114;--dim:#5c5c66;--accent:#c8102e}}
*{box-sizing:border-box}html,body{margin:0;height:100%}
body{display:flex;align-items:center;justify-content:center;padding:24px;background:var(--bg);color:var(--text);font-family:system-ui,sans-serif}
main{width:100%;max-width:420px;text-align:center}
svg{width:88px;height:88px;margin-bottom:18px;color:var(--accent)}
h1{margin:0 0 8px;font-size:21px}p{margin:0 0 20px;color:var(--dim);font-size:14px;line-height:1.7}
.box{background:var(--card);border:1px solid var(--line);border-radius:16px;padding:12px 14px;margin-bottom:22px;font-size:12px;color:var(--dim);direction:ltr;word-break:break-all}
a{display:block;padding:14px;border-radius:14px;background:var(--accent);color:#fff;text-decoration:none;font-weight:700}
</style></head><body><main>
<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="9.5"/><path d="M12 7.5v5.5M12 16.4v.1"/></svg>
<h1>${escape(heading)}</h1><p>${escape(advice)}</p>
<div class="box">${escape(url)}<br>${escape(description)}</div>
$link
</main></body></html>"""
    }
}
