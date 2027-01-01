package app.matn

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.util.Patterns
import android.view.*
import android.widget.*
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import kotlin.concurrent.thread

class ScanActivity : Activity() {

    private lateinit var pickView: PickView
    private lateinit var resultEdit: EditText
    private lateinit var resultPanel: LinearLayout
    private lateinit var emptyHint: TextView
    private lateinit var progressLabel: TextView
    private val chips = mutableListOf<TextView>()
    private var tts: TtsHelper? = null
    private var currentMode = 1
    private var ocrThread: Thread? = null
    @Volatile private var job = 0

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TtsHelper(this)
        Theme.isDark(this)
        currentMode = Prefs.ocrMode(this)
        Ocr.setMode(this, currentMode)

        val isScreen = intent.getBooleanExtra("screen", false)
        val bmp = if (isScreen) {
            CaptureService.shot ?: run { toast("تصویر صفحه نیست"); finish(); return }
        } else {
            val uri = intent.data ?: intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                ?: run { toast("عکسی نیست"); finish(); return }
            try {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { d, info, _ ->
                    d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val max = maxOf(info.size.width, info.size.height)
                    if (max > 2500) d.setTargetSize(info.size.width * 2500 / max, info.size.height * 2500 / max)
                }.copy(Bitmap.Config.ARGB_8888, false)
            } catch (_: Exception) {
                toast("عکس باز نشد"); finish(); return
            }
        }

        pickView = PickView(this, bmp)

        // ── Language chips ────────────────────────────────────────
        val top = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(10), dp(6), dp(8))
            setBackgroundColor(Theme.D_BG)
        }
        listOf("English", "فارسی/کوردی", "عربی", "ترکی", "خودکار").forEachIndexed { i, name ->
            val chip = TextView(this).apply {
                text = name
                setTextColor(Color.WHITE)
                textSize = 12f
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setOnClickListener {
                    if (!pickView.busy) {
                        Prefs.setOcrMode(this@ScanActivity, i)
                        Ocr.setMode(this@ScanActivity, i)
                        currentMode = i
                        updateChips()
                        runOcr(bmp, pickView.area)
                    }
                }
                press()
            }
            chips.add(chip)
            top.addView(chip, LinearLayout.LayoutParams(-2, -2).apply {
                setMargins(dp(3), 0, dp(3), 0)
            })
        }

        // ── Result panel ──────────────────────────────────────────
        resultEdit = EditText(this).apply {
            hint = "متن استخراج‌شده…"
            maxLines = 8
            minLines = 3
            setTextColor(Color.WHITE)
            setHintTextColor(MUTED)
            textSize = Prefs.textSize(this@ScanActivity).toFloat()
            background = round(14, Theme.D_CARD)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setTextIsSelectable(true)
        }

        emptyHint = TextView(this).apply {
            text = "متنی پیدا نشد\nناحیه را بزرگ‌تر کنید یا زبان را عوض کنید"
            setTextColor(MUTED)
            gravity = Gravity.CENTER
            textSize = 13.5f
            setPadding(0, dp(14), 0, dp(6))
            visibility = View.GONE
        }

        progressLabel = TextView(this).apply {
            text = "در حال استخراج…"
            setTextColor(SKY)
            gravity = Gravity.CENTER
            textSize = 13f
            setPadding(0, dp(8), 0, dp(4))
            visibility = View.GONE
        }

        resultPanel = column(12).apply {
            background = round(20, Theme.D_SURFACE)
            visibility = View.GONE
            elevation = dp(10).toFloat()
        }
        resultPanel.addView(progressLabel)
        resultPanel.addView(resultEdit)
        resultPanel.addView(emptyHint)

        // Primary actions
        val primary = LinearLayout(this)
        fun pBtn(label: String, color: Int, action: () -> Unit) {
            val b = TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                textSize = 13f
                setPadding(0, dp(12), 0, dp(12))
                background = round(12, color)
                setOnClickListener { action() }
                press()
            }
            primary.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply {
                setMargins(dp(3), 0, dp(3), 0)
            })
        }
        pBtn("📋 کپی", BLUE) { copy(resultEdit.text.toString()) }
        pBtn("🔊 خواندن", Color.parseColor("#0EA5E9")) {
            tts?.speak(resultEdit.text.toString(), currentMode)
        }
        pBtn("📤 اشتراک", PURPLE) {
            val t = resultEdit.text.toString()
            if (t.isBlank()) { toast("متنی نیست"); return@pBtn }
            startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t),
                "اشتراک"
            ))
        }
        resultPanel.addView(primary, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        // Secondary actions
        val secondary = LinearLayout(this).apply { setPadding(0, dp(2), 0, 0) }
        fun sBtn(label: String, action: () -> Unit) {
            val b = TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                setTextColor(SKY)
                textSize = 12.5f
                setPadding(0, dp(10), 0, dp(8))
                setOnClickListener { action() }
                press(0.94f)
            }
            secondary.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        }
        sBtn("🔗 هوشمند") { smart() }
        sBtn("💾 ذخیره") {
            val t = resultEdit.text.toString()
            if (t.isBlank()) { toast("متنی نیست"); return@sBtn }
            Store.add(this, "notes", t.lineSequence().firstOrNull()?.take(40) ?: "بدون عنوان", t)
            toast("ذخیره شد"); vibrate()
        }
        sBtn("📄 TXT") { saveTxt() }
        sBtn("📕 PDF") { savePdf() }
        sBtn("📘 DOCX") {
            val t = resultEdit.text.toString()
            if (t.isBlank()) toast("متنی نیست")
            else shareFile(exportDocx(t), "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
        }
        sBtn("🌐 ترجمه") {
            val t = resultEdit.text.toString()
            if (t.isBlank()) { toast("متنی نیست"); return@sBtn }
            try {
                startActivity(Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://translate.google.com/?sl=auto&tl=fa&text=${Uri.encode(t)}")))
            } catch (_: Exception) { toast("مرورگر نیست") }
        }
        resultPanel.addView(secondary)

        // Select all / clear selection helper
        val extra = LinearLayout(this)
        fun eBtn(label: String, action: () -> Unit) {
            extra.addView(TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                setTextColor(MUTED)
                textSize = 12f
                setPadding(0, dp(6), 0, dp(4))
                setOnClickListener { action() }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        eBtn("انتخاب همه") {
            resultEdit.selectAll()
            resultEdit.requestFocus()
        }
        eBtn("لغو OCR") {
            job++
            pickView.busy = false
            progressLabel.visibility = View.GONE
            toast("عملیات لغو شد")
        }
        resultPanel.addView(extra)
        resultPanel.button("باز کردن در صفحه کامل", Theme.PRIMARY) { openResult(resultEdit.text.toString()) }

        // ── Root layout ───────────────────────────────────────────
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }
        root.addView(top)
        root.addView(pickView, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(TextView(this).apply {
            text = "کادر بکشید یا روی خط‌ها بزنید"
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            textSize = 12.5f
            setPadding(0, dp(6), 0, dp(4))
        })
        if (isScreen) {
            root.button("خواندن کل صفحه", Color.parseColor("#334155")) {
                if (!pickView.busy) runOcr(bmp, Rect(0, 0, bmp.width, bmp.height))
            }
        }
        if (isScreen && CaptureService.screenText.isNotBlank()) {
            root.button("متن دقیق صفحه (بدون OCR)", Theme.PRIMARY) {
                if (!pickView.busy) showText(listOf(Line(CaptureService.screenText, Rect())))
            }
        }
        if (!isScreen) root.button("↻ چرخاندن تصویر", Theme.PRIMARY) {
            if (!pickView.busy) {
                val turned = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(90f) }, true)
                val f = File(cacheDir, "rotated_${System.currentTimeMillis()}.png")
                f.outputStream().use { turned.compress(Bitmap.CompressFormat.PNG, 100, it) }
                startActivity(Intent(this, ScanActivity::class.java).setData(Uri.fromFile(f)))
                finish()
            }
        }
        root.addView(resultPanel)
        setContentView(root)

        updateChips()
        pickView.onTap = {
            val sel = pickView.lines.filter { it.selected }
            showText(if (sel.isNotEmpty()) sel else pickView.lines)
        }
        pickView.onCrop = { runOcr(bmp, it) }
        if (!isScreen) runOcr(bmp, pickView.area)
    }

    private fun updateChips() {
        chips.forEachIndexed { i, c ->
            c.background = if (i == Prefs.ocrMode(this)) round(18, SKY, BLUE)
            else round(18, Color.parseColor("#334155"))
        }
    }

    private fun showText(lines: List<Line>) {
        val text = lines.joinToString("\n") { it.text }
        resultEdit.setText(text)
        emptyHint.visibility = if (text.isBlank()) View.VISIBLE else View.GONE
        progressLabel.visibility = View.GONE
        if (resultPanel.visibility != View.VISIBLE && text.isNotBlank()) {
            resultPanel.visibility = View.VISIBLE
            resultPanel.slideUp()
        }
    }

    private fun runOcr(full: Bitmap, region: Rect) {
        val id = ++job
        pickView.lines = emptyList()
        pickView.area = region
        pickView.busy = true
        resultEdit.setText("")
        emptyHint.visibility = View.GONE
        progressLabel.visibility = View.VISIBLE
        progressLabel.text = "در حال استخراج متن…"
        if (resultPanel.visibility != View.VISIBLE) {
            resultPanel.visibility = View.VISIBLE
            resultPanel.slideUp()
        }

        ocrThread = thread {
            val part = try {
                Bitmap.createBitmap(full, region.left, region.top, region.width(), region.height())
            } catch (_: Exception) {
                runOnUiThread {
                    pickView.busy = false
                    progressLabel.visibility = View.GONE
                    toast("ناحیه نامعتبر")
                }
                return@thread
            }
            if (id != job) {
                if (part !== full) part.recycle()
                return@thread
            }

            val lines = runCatching { Ocr.read(applicationContext, part) }
                .getOrElse {
                    runOnUiThread {
                        pickView.busy = false
                        progressLabel.visibility = View.GONE
                        toast("خطا: ${it.message}")
                    }
                    return@thread
                }
            if (id != job) {
                if (part !== full) part.recycle()
                return@thread
            }

            val qr = Ocr.readQr(part)
            if (part !== full) part.recycle()

            runOnUiThread {
                if (id != job) return@runOnUiThread
                pickView.busy = false
                progressLabel.visibility = View.GONE
                lines.forEach { it.box.offset(region.left, region.top) }
                pickView.lines = lines
                var final = lines.joinToString("\n") { it.text }
                if (qr != null) final = if (final.isBlank()) qr else "$qr\n\n$final"
                resultEdit.setText(final)
                emptyHint.visibility = if (final.isBlank()) View.VISIBLE else View.GONE
                if (final.isNotBlank()) {
                    pickView.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    resultPanel.pulseOnce()
                } else toast("متنی پیدا نشد")
            }
        }
    }

    private fun smart() {
        val raw = resultEdit.text.toString()
        if (raw.isBlank()) { toast("متنی نیست"); return }
        val text = raw.map {
            when (it) {
                in '۰'..'۹' -> '0' + (it - '۰')
                in '٠'..'٩' -> '0' + (it - '٠')
                else -> it
            }
        }.joinToString("")
        val found = mutableListOf<Pair<String, String>>()
        fun collect(p: java.util.regex.Pattern, t: (String) -> String) {
            val m = p.matcher(text)
            while (m.find()) found.add((m.group() ?: continue) to t(m.group()!!))
        }
        collect(Patterns.EMAIL_ADDRESS) { "mailto:$it" }
        collect(Patterns.WEB_URL) { if (it.startsWith("http")) it else "https://$it" }
        collect(Patterns.PHONE) { "tel:$it" }
        Regex("""(?:\+98|0)?9\d{9}""").findAll(text).forEach {
            found.add(it.value to "tel:${it.value}")
        }
        val unique = found.distinctBy { it.first }
            .filter { !it.second.startsWith("tel:") || it.first.count(Char::isDigit) >= 7 }
        if (unique.isEmpty()) { toast("موردی پیدا نشد"); return }
        AlertDialog.Builder(this)
            .setTitle("موارد پیدا شده")
            .setItems(unique.map { it.first }.toTypedArray()) { _, i ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(unique[i].second)))
                } catch (_: Exception) { copy(unique[i].first) }
            }
            .setNegativeButton("بستن", null).show()
    }

    private fun saveTxt() {
        val text = resultEdit.text.toString()
        if (text.isBlank()) { toast("متنی نیست"); return }
        try {
            val file = File(cacheDir, "textyar_${System.currentTimeMillis()}.txt")
            FileOutputStream(file).use { it.write(text.toByteArray(Charsets.UTF_8)) }
            shareFile(file, "text/plain")
            toast("فایل TXT آماده شد")
        } catch (_: Exception) { toast("خطا در ساخت فایل") }
    }

    private fun savePdf() {
        val text = resultEdit.text.toString()
        if (text.isBlank()) { toast("متنی نیست"); return }
        val file = exportPdf(text, "TextYar")
        if (file != null) {
            shareFile(file, "application/pdf")
            toast("فایل PDF آماده شد")
        } else toast("خطا در ساخت PDF")
    }

    override fun onDestroy() {
        job++
        tts?.shutdown()
        super.onDestroy()
    }
}
