// (c) 2026 Ilya-PS Labs. See LICENSE.
package com.ilyapslabs.nexoweb

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.SpannableString
import android.text.method.LinkMovementMethod
import android.text.style.*
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class SourceActivity : AppCompatActivity() {
    companion object { var source = ""; var base = "" }
    private var query = ""
    private var queryRegex: Regex? = null
    private var at = -1
    private val lines by lazy { source.replace("><", ">\n<").lineSequence().flatMap { it.chunked(400).ifEmpty { listOf("") } }.toList() }
    private val colors = listOf(
        Regex("</?[\\w!-]+|/?>") to "#5AB4FF", Regex("[\\w:-]+(?==)") to "#FFB454",
        Regex("\"[^\"]*\"|'[^']*'") to "#7EE787", Regex("<!--.*?-->") to "#8B949E")
    private val link = Regex("(?<=(href|src)=\")[^\"]+")

    private val saver = registerForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri != null) Thread {
            val ok = runCatching {
                contentResolver.openOutputStream(uri)?.use { it.write(source.toByteArray()) } ?: return@runCatching false
                true
            }.getOrDefault(false)
            runOnUiThread {
                Toast.makeText(applicationContext, if (ok) getString(R.string.done) else getString(R.string.fail), Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    private fun paint(number: Int, line: String): CharSequence {
        val prefix = "${number + 1}  "
        val s = SpannableString(prefix + line)
        fun span(what: Any, from: Int, to: Int) = s.setSpan(what, from, to, 33)
        fun each(r: Regex, use: (MatchResult, Int, Int) -> Unit) =
            r.findAll(line).forEach { use(it, it.range.first + prefix.length, it.range.last + 1 + prefix.length) }
        span(ForegroundColorSpan(Color.GRAY), 0, prefix.length)
        colors.forEach { (r, c) -> each(r) { _, a, b -> span(ForegroundColorSpan(Color.parseColor(c)), a, b) } }
        each(link) { m, a, b ->
            span(object : ClickableSpan() {
                override fun onClick(widget: View) {
                    val target = runCatching { java.net.URL(java.net.URL(base), m.value).toString() }.getOrNull() ?: return
                    if (target.startsWith("http://", true) || target.startsWith("https://", true)) { setResult(RESULT_OK, Intent().setData(Uri.parse(target))); finish() }
                }
            }, a, b)
        }
        queryRegex?.let { qr ->
            each(qr) { _, a, b ->
                span(BackgroundColorSpan(Color.parseColor("#806B00")), a, b)
            }
        }
        return s
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val density = resources.displayMetrics.density
        fun px(v: Int): Int = (v * density).toInt()
        val d = px(1)
        val list = RecyclerView(this).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR; setBackgroundColor(Color.parseColor("#0D1117")) }
        val manager = LinearLayoutManager(this)
        list.layoutManager = manager
        val adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            override fun getItemCount() = lines.size
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val text = TextView(parent.context).apply {
                    layoutParams = RecyclerView.LayoutParams(-1, -2); typeface = Typeface.MONOSPACE; textSize = 12f
                    setTextColor(Color.parseColor("#E6EDF3")); setPadding(px(8), d, px(8), d)
                    textDirection = View.TEXT_DIRECTION_LTR; movementMethod = LinkMovementMethod.getInstance()
                }
                return object : RecyclerView.ViewHolder(text) {}
            }
            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                (holder.itemView as TextView).text = paint(position, lines[position])
            }
        }
        list.adapter = adapter
        val search = EditText(this).apply {
            hint = "ابحث في الكود"; isSingleLine = true; imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextColor(Color.parseColor("#E6EDF3"))
            setHintTextColor(Color.parseColor("#8B949E"))
            setOnEditorActionListener { v, _, _ ->
                if (v.text.toString() != query) {
                    query = v.text.toString()
                    queryRegex = if (query.isNotEmpty()) Regex(Regex.escape(query), RegexOption.IGNORE_CASE) else null
                    at = -1
                }
                val found = lines.indices.filter { query.isNotEmpty() && lines[it].contains(query, true) }
                at = found.firstOrNull { it > at } ?: found.firstOrNull() ?: -1
                adapter.notifyDataSetChanged()
                if (at >= 0) manager.scrollToPositionWithOffset(at, 0)
                Toast.makeText(context, if (at < 0) "لا نتائج" else "${found.indexOf(at) + 1}/${found.size}", Toast.LENGTH_SHORT).show()
                true
            }
        }
        fun action(name: String, run: () -> Unit) = Button(this).apply { text = name; setOnClickListener { run() } }
        val bar = LinearLayout(this).apply {
            setBackgroundColor(Color.parseColor("#161B22"))
            addView(action("‹") { finish() }.apply { contentDescription = getString(R.string.back) }, px(48), -2)
            addView(search, LinearLayout.LayoutParams(0, -2, 1f))
            addView(action("نسخ") {
                val ok = runCatching { getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("source", source)) != null }.getOrDefault(false)
                Toast.makeText(context, if (ok) "تم النسخ" else "الملف كبير، استخدم حفظ", Toast.LENGTH_SHORT).show()
            }.apply { contentDescription = "نسخ المصدر" }, px(72), -2)
            addView(action("حفظ") { saver.launch((Uri.parse(base).host ?: "page") + "-source.html") }.apply { contentDescription = getString(R.string.save) }, px(72), -2)
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; fitsSystemWindows = true
            addView(bar); addView(list, -1, -1)
        })
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            source = ""
            base = ""
        }
        super.onDestroy()
    }
}
