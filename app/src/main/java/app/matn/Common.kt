package app.matn

import android.app.Activity
import android.content.*
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.*
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("textyar", Context.MODE_PRIVATE)

    fun animEnabled(c: Context) = p(c).getBoolean("anim", true)
    fun setAnim(c: Context, v: Boolean) = p(c).edit().putBoolean("anim", v).apply()

    fun hapticEnabled(c: Context) = p(c).getBoolean("haptic", true)
    fun setHaptic(c: Context, v: Boolean) = p(c).edit().putBoolean("haptic", v).apply()

    fun ocrMode(c: Context) = p(c).getInt("ocr_mode", 1)
    fun setOcrMode(c: Context, m: Int) = p(c).edit().putInt("ocr_mode", m).apply()

    fun skin(c: Context) = p(c).getInt("skin", 0)
    fun setSkin(c: Context, v: Int) = p(c).edit().putInt("skin", v).apply()

    fun flag(c: Context, k: String, d: Boolean) = p(c).getBoolean(k, d)
    fun setFlag(c: Context, k: String, v: Boolean) = p(c).edit().putBoolean(k, v).apply()
    fun quality(c: Context) = p(c).getInt("quality", 1)
    fun setQuality(c: Context, v: Int) = p(c).edit().putInt("quality", v).apply()
    fun textSize(c: Context) = p(c).getInt("text_size", 15)
    fun setTextSize(c: Context, v: Int) = p(c).edit().putInt("text_size", v).apply()

    /** 0 = follow system, 1 = light, 2 = dark */
    fun themeMode(c: Context) = p(c).getInt("theme_mode", 0)
    fun setThemeMode(c: Context, m: Int) = p(c).edit().putInt("theme_mode", m).apply()
}

fun Activity.column(padding: Int = 20) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(padding), dp(padding), dp(padding), dp(padding))
    layoutDirection = View.LAYOUT_DIRECTION_RTL
}

fun LinearLayout.button(
    text: String,
    bg: Int = Theme.PRIMARY,
    onClick: () -> Unit
) = Button(context).also {
    it.text = text
    it.isAllCaps = false
    it.background = context.round(14, bg)
    it.stateListAnimator = null
    it.setTextColor(Theme.onPrimary)
    it.setOnClickListener { onClick() }
    it.press()
    addView(it, LinearLayout.LayoutParams(-1, context.dp(48)).apply {
        setMargins(0, context.dp(6), 0, context.dp(6))
    })
}

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

fun Context.vibrate(ms: Long = 28) {
    if (!Prefs.hapticEnabled(this)) return
    try {
        val v = if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }
        if (Build.VERSION.SDK_INT >= 26) {
            v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(ms)
        }
    } catch (_: Exception) {}
}

fun Context.copy(text: String) {
    if (text.isBlank()) {
        toast("متنی برای کپی وجود ندارد")
        return
    }
    getSystemService(ClipboardManager::class.java)
        .setPrimaryClip(ClipData.newPlainText("textyar", text))
    MascotView.copied = true
    if (Prefs.flag(this, "keep_history", true)) Store.add(this, "history", "", text)
    vibrate()
    toast("کپی شد ✓")
}

data class Item(val title: String, val body: String, val time: Long = System.currentTimeMillis(), val fav: Boolean = false, val cat: String = "")

object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("textyar", Context.MODE_PRIVATE)

    fun list(c: Context, key: String): MutableList<Item> {
        val raw = prefs(c).getString(key, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            MutableList(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                Item(o.optString("t"), o.optString("b"), o.optLong("ts", 0), o.optBoolean("f"), o.optString("c"))
            }
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun save(c: Context, key: String, items: List<Item>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().put("t", it.title).put("b", it.body).put("ts", it.time).put("f", it.fav).put("c", it.cat))
        }
        prefs(c).edit().putString(key, arr.toString()).apply()
    }

    fun add(c: Context, key: String, title: String, body: String) {
        if (body.isBlank()) return
        val list = list(c, key)
        list.add(0, Item(title, body))
        if (key == "history" && list.size > 100) {
            while (list.size > 100) list.removeAt(list.lastIndex)
        }
        save(c, key, list)
    }

    fun clear(c: Context, key: String) = save(c, key, emptyList())

    fun removeAt(c: Context, key: String, indices: Collection<Int>) {
        val list = list(c, key)
        val sorted = indices.sortedDescending()
        val gone = sorted.filter { it in list.indices }.map { list.removeAt(it) }
        if (key != "trash") save(c, "trash", (gone + list(c, "trash")).take(100))
        save(c, key, list)
    }
}

fun Context.exportPdf(text: String, title: String = "TextYar"): File? = try {
    val doc = PdfDocument()
    val paint = android.text.TextPaint(1).apply { textSize = 12f; color = Color.BLACK }
    val all = "$title\n\n$text"
    val layout = android.text.StaticLayout.Builder.obtain(all, 0, all.length, paint, 515)
        .setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL).build()
    var line = 0
    var page = 1
    while (line < layout.lineCount) {
        val top = layout.getLineTop(line)
        var end = line
        while (end < layout.lineCount && layout.getLineBottom(end) - top <= 762) end++
        if (end == line) end++
        val pg = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, page++).create())
        pg.canvas.translate(40f, 40f - top)
        pg.canvas.clipRect(0, top, 515, layout.getLineBottom(end - 1))
        layout.draw(pg.canvas)
        doc.finishPage(pg)
        line = end
    }
    val file = File(cacheDir, "textyar_${System.currentTimeMillis()}.pdf")
    FileOutputStream(file).use { doc.writeTo(it) }
    doc.close()
    file
} catch (_: Exception) { null }

fun Context.exportDocx(text: String): File {
    val file = File(cacheDir, "textyar_${System.currentTimeMillis()}.docx")
    val body = text.filter { it >= ' ' || it == '\n' || it == '\t' }.split("\n").joinToString("") {
        val rtl = it.any { ch -> ch in '\u0600'..'\u06FF' }
        "<w:p>" + (if (rtl) "<w:pPr><w:bidi/></w:pPr>" else "") + "<w:r>" + (if (rtl) "<w:rPr><w:rtl/></w:rPr>" else "") +
            "<w:t xml:space=\"preserve\">" + android.text.TextUtils.htmlEncode(it) + "</w:t></w:r></w:p>"
    }
    val ns = "http://schemas.openxmlformats.org"
    java.util.zip.ZipOutputStream(FileOutputStream(file)).use { z ->
        fun put(name: String, xml: String) {
            z.putNextEntry(java.util.zip.ZipEntry(name)); z.write(xml.toByteArray()); z.closeEntry()
        }
        put("[Content_Types].xml", "<Types xmlns=\"$ns/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/></Types>")
        put("_rels/.rels", "<Relationships xmlns=\"$ns/package/2006/relationships\"><Relationship Id=\"r1\" Type=\"$ns/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/></Relationships>")
        put("word/document.xml", "<w:document xmlns:w=\"$ns/wordprocessingml/2006/main\"><w:body>$body</w:body></w:document>")
    }
    return file
}

fun Context.shareFile(file: File, mime: String) {
    val uri = FileProvider.getUriForFile(this, "app.matn.files", file)
    startActivity(Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        "اشتراک فایل"
    ))
}

class TtsHelper(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false

    private val locales = listOf(
        Locale("fa"), Locale("ckb"), Locale("ku"), Locale("ar"),
        Locale.US, Locale("tr"), Locale("fr"), Locale("de"), Locale("ru")
    )

    init {
        tts = TextToSpeech(context) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                for (loc in locales) {
                    val r = tts?.setLanguage(loc)
                    if (r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED) break
                }
            }
        }
    }

    fun speak(text: String, langHint: Int = 1) {
        if (text.isBlank()) {
            context.toast("متنی برای خواندن نیست")
            return
        }
        if (!ready) {
            context.toast("موتور گفتار آماده نیست")
            return
        }
        val prefer = when (langHint) {
            0 -> Locale.US
            2 -> Locale("ar")
            else -> Locale("fa")
        }
        tts?.language = prefer
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "textyar")
        context.vibrate(18)
    }

    fun stop() = tts?.stop()
    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
