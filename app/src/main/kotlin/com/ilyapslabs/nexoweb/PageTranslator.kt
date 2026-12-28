// (c) 2026 Ilya-PS Labs. See LICENSE.
package com.ilyapslabs.nexoweb

import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.tasks.Task
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.ilyapslabs.nexoweb.engine.api.BrowserTab
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONTokener
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** ترجمة داخل الصفحة على الجهاز (ML Kit) مع إلغاء فوري دون إعادة تحميل. */
class PageTranslator(private val activity: AppCompatActivity, private val tab: BrowserTab) {
    private val languages = listOf("العربية" to "ar", "English" to "en", "Français" to "fr",
        "Türkçe" to "tr", "Русский" to "ru", "Deutsch" to "de", "Español" to "es")

    fun choose() {
        val items = listOf("عرض الأصل") + languages.map { it.first }
        AlertDialog.Builder(activity).setTitle("ترجمة الصفحة").setItems(items.toTypedArray()) { _, i ->
            if (i == 0) tab.evaluateJavaScript("(window.__nx||[]).forEach((n,i)=>n.nodeValue=window.__no[i])")
            else translate(languages[i - 1].second)
        }.show()
    }

    private fun say(text: String) = Toast.makeText(activity, text, Toast.LENGTH_SHORT).show()

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
        addOnSuccessListener { if (c.isActive) c.resume(it) }
        addOnFailureListener { if (c.isActive) c.resumeWithException(it) }
    }

    private fun translate(target: String) {
        val collect = "(function(){if(window.__nx)window.__nx.forEach((n,i)=>n.nodeValue=window.__no[i]);" +
            "var w=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT),a=[],n;" +
            "while((n=w.nextNode())&&a.length<1500){if(n.nodeValue.trim().length>1&&n.parentElement&&!n.parentElement.closest('script,style,noscript,code,pre,textarea'))a.push(n)}" +
            "window.__nx=a;window.__no=a.map(n=>n.nodeValue);return JSON.stringify(window.__no)})()"
        tab.evaluateJavaScript(collect) { raw ->
            activity.lifecycleScope.launch {
                runCatching {
                    if (raw.isNullOrBlank() || raw == "null") return@runCatching say("تعذّرت الترجمة")
                    val texts = JSONArray(JSONTokener(raw).nextValue() as String).let { a -> List(a.length()) { a.getString(it) } }
                    val idClient = LanguageIdentification.getClient()
                    val source = try {
                        idClient.identifyLanguage(texts.joinToString(" ").take(2000)).await()
                    } finally {
                        idClient.close()
                    }
                    val from = if (source == "und") "en" else source.substringBefore('-')
                    if (from == target) return@runCatching say("الصفحة بهذه اللغة")
                    val translator = Translation.getClient(TranslatorOptions.Builder()
                        .setSourceLanguage(from).setTargetLanguage(target).build())
                    try {
                        say("جارٍ الترجمة…")
                        translator.downloadModelIfNeeded().await()
                        texts.chunked(20).forEachIndexed { index, part ->
                            val done = JSONArray(part.map { translator.translate(it).await() })
                            tab.evaluateJavaScript("$done.forEach((v,i)=>{var n=window.__nx&&window.__nx[${index * 20}+i];if(n)n.nodeValue=v;})")
                        }
                    } finally {
                        translator.close()
                    }
                }.onFailure { say("تعذّرت الترجمة") }
            }
        }
    }
}
