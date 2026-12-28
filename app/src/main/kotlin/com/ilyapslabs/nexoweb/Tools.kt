// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb

/**
 * Toggleable, safe JavaScript page tools working on the active browser tab.
 */
object Tools {
    private fun toggleCss(id: String, css: String): String {
        val esc = css.replace("\\", "\\\\").replace("'", "\\'")
        return "(function(){var id='nexo-css-$id',el=document.getElementById(id);" +
            "if(el){el.remove();return '$id: off';}" +
            "el=document.createElement('style');el.id=id;el.textContent='$esc';" +
            "(document.head||document.documentElement).appendChild(el);return '$id: on';})()"
    }

    /**
     * Smart luminance-aware Dark Mode:
     * Detects whether the site is already dark (e.g. YouTube dark mode, GitHub dark)
     * so it NEVER blindly inverts dark sites into broken washed-out white blocks.
     */
    private const val SMART_DARK =
        "(function(){" +
            "var id='nexo-css-dark',el=document.getElementById(id);" +
            "if(el){el.remove();return 'الوضع الليلي: متوقف';}" +
            "function lum(c){var m=String(c||'').match(/[\\d.]+/g);if(!m||m.length<3)return 255;if(m.length>=4&&parseFloat(m[3])===0)return -1;return 0.2126*+m[0]+0.7152*+m[1]+0.0722*+m[2];}" +
            "var bl=lum(getComputedStyle(document.body||document.documentElement).backgroundColor);" +
            "var hl=lum(getComputedStyle(document.documentElement).backgroundColor);" +
            "var eff=bl>=0?bl:(hl>=0?hl:255);" +
            "var cs=(getComputedStyle(document.documentElement).colorScheme||'');" +
            "if(eff<95||(/dark/i.test(cs)&&eff<140)){return 'الموقع يستخدم الوضع الداكن بالفعل';}" +
            "el=document.createElement('style');el.id=id;" +
            "el.textContent='html{filter:brightness(0.86) contrast(1.06)!important;background:#111!important}body{background-color:#121216!important;color:#e8e8ec!important}article,main,section,div,header,nav,footer,p,span,li,h1,h2,h3,h4,h5,h6,td,th{border-color:rgba(255,255,255,0.12)!important}input,textarea,select{background-color:#1b1b22!important;color:#f5f5f7!important}a{color:#f87171!important}';" +
            "(document.head||document.documentElement).appendChild(el);" +
            "return 'الوضع الليلي الذكي: مفعّل';" +
        "})()"

    // The longest block of paragraphs wins when the page has no <article>.
    private const val READER =
        """(function(){
if(window.__nxReader){location.reload();return '';}
var best=document.querySelector('article'),score=best?best.innerText.length:0;
if(score<600){document.querySelectorAll('main,[role=main],section,div').forEach(function(e){
var n=0;for(var i=0;i<e.children.length;i++)if(e.children[i].tagName==='P')n+=e.children[i].innerText.length;
if(n>score){score=n;best=e;}});}
if(!best||score<300)return 'لا يوجد مقال مناسب لوضع القراءة';
var c=best.cloneNode(true);
c.querySelectorAll('script,style,iframe,noscript,nav,aside,form,button,footer,[aria-hidden=true]').forEach(function(e){e.remove();});
c.querySelectorAll('[style],[class]').forEach(function(e){e.removeAttribute('style');e.removeAttribute('class');});
var h=document.createElement('h1');h.textContent=document.title;
var s=document.createElement('style');
s.textContent='body{margin:0 auto!important;max-width:40em!important;padding:24px 20px 60px!important;background:#faf8f4!important;color:#1d1d1f!important;font:19px/1.9 system-ui,serif!important}img,video{max-width:100%!important;height:auto!important;border-radius:12px}h1{font-size:1.5em;line-height:1.4}a{color:#b3123a}pre{overflow:auto}@media(prefers-color-scheme:dark){body{background:#121216!important;color:#e6e6ea!important}a{color:#fb7185}}';
document.head.querySelectorAll('style,link[rel=stylesheet]').forEach(function(e){e.remove();});
document.head.appendChild(s);document.body.removeAttribute('style');document.body.removeAttribute('class');
document.body.innerHTML='';document.body.appendChild(h);document.body.appendChild(c);
window.scrollTo(0,0);window.__nxReader=1;return 'وضع القراءة';})()"""

    val all: List<Pair<String, String>> = listOf(
        "dark" to SMART_DARK,
        "grayscale" to toggleCss("gray", "html{filter:grayscale(1)!important}"),
        "warm" to toggleCss("warm", "html{filter:sepia(.38) brightness(.95)!important}"),
        "allow_copy" to toggleCss("copy", "*{user-select:text!important;-webkit-user-select:text!important}"),
        "auto_scroll" to "(function(){if(window.__nxAuto){window.__nxAuto=0;return 'تم إيقاف التمرير التلقائي';}window.__nxAuto=1;(function f(){if(!window.__nxAuto)return;window.scrollBy(0,1.25);requestAnimationFrame(f);})();return 'تم بدء التمرير التلقائي';})()",
        "remove_sticky" to "(function(){var n=0;document.querySelectorAll('*').forEach(function(e){var p=getComputedStyle(e).position;if(p==='fixed'||p==='sticky'){e.remove();n++;}});return 'تم حذف '+n+' عنصر ثابت';})()",
        "clean_url" to "(function(){try{var u=new URL(location.href);var rm=[];u.searchParams.forEach(function(_,k){if(/^(utm_|fbclid|gclid|dclid|msclkid|igshid|si$|mc_)/i.test(k))rm.push(k);});rm.forEach(function(k){u.searchParams.delete(k);});history.replaceState(null,'',u.toString());return 'تم حذف '+rm.length+' معامل تتبع';}catch(e){return 'تعذر تنظيف الرابط';}})()",
        "extract_text" to "(document.querySelector('article,main')||document.body).innerText.slice(0,12000)",
        "mute_media" to "(function(){var v=!window.__nxMuted;window.__nxMuted=v;var m=document.querySelectorAll('video,audio');m.forEach(function(e){e.muted=v;});return v?'تم كتم الوسائط':'تم إلغاء الكتم';})()",
        "speed_2x" to "(function(){var r=window.__nxFast?1:2;window.__nxFast=r===2;var m=document.querySelectorAll('video,audio');if(!m.length){window.__nxFast=false;return 'لا توجد وسائط في الصفحة';}m.forEach(function(e){e.playbackRate=r;});return 'السرعة: '+r+'x';})()",
        "reader" to READER
    )

    private val map = all.toMap()
    fun byId(id: String): String? = map[id]
}
