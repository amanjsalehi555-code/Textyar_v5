package app.matn

import android.graphics.*
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import kotlin.concurrent.thread

class BatchActivity : ComponentActivity() {
    private lateinit var status: TextView
    private lateinit var out: EditText
    @Volatile private var job = 0
    private val picker = registerForActivityResult(OpenMultipleDocuments()) { if (it.isNotEmpty()) process(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = column(16).apply { background = Scene(Theme.isDark(this@BatchActivity) && Theme.gold) }
        root.addView(pageHeader("چند عکس و PDF") { finish() })
        root.button("انتخاب فایل‌ها") { picker.launch(arrayOf("image/*", "application/pdf")) }
        status = TextView(this).apply { setTextColor(Theme.D_TEXT) }
        root.addView(status)
        out = EditText(this).apply {
            setTextColor(Theme.D_TEXT); background = cardBg(14); gravity = android.view.Gravity.TOP
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        root.addView(out, LinearLayout.LayoutParams(-1, 0, 1f))
        root.button("باز کردن در صفحه کامل") { openResult(out.text.toString()) }
        root.button("کپی همه") { copy(out.text.toString()) }
        root.button("ذخیره در یادداشت‌ها") {
            Store.add(this, "notes", "استخراج گروهی", out.text.toString()); toast("ذخیره شد")
        }
        setContentView(root)
    }

    private fun process(uris: List<Uri>) {
        val id = ++job
        out.setText("")
        thread {
            var done = 0
            fun read(b: Bitmap) {
                val text = Ocr.read(applicationContext, b).joinToString("\n") { it.text }
                b.recycle()
                done++
                runOnUiThread { if (id == job) { out.append(text + "\n\n"); status.text = "$done صفحه خوانده شد" } }
            }
            var failed = 0
            for (uri in uris) {
                if (id != job) break
                runOnUiThread { status.text = "در حال خواندن…" }
                runCatching {
                    if (contentResolver.getType(uri) == "application/pdf") {
                        contentResolver.openFileDescriptor(uri, "r")!!.use { fd ->
                            PdfRenderer(fd).use { pdf ->
                                for (i in 0 until pdf.pageCount) {
                                    if (id != job) break
                                    pdf.openPage(i).use { page ->
                                        val k = 1700f / maxOf(page.width, page.height)
                                        val b = Bitmap.createBitmap((page.width * k).toInt(), (page.height * k).toInt(), Bitmap.Config.ARGB_8888)
                                        b.eraseColor(Color.WHITE)
                                        page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        read(b)
                                    }
                                }
                            }
                        }
                    } else {
                        read(ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { d, info, _ ->
                            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                            val m = maxOf(info.size.width, info.size.height)
                            if (m > 2500) d.setTargetSize(info.size.width * 2500 / m, info.size.height * 2500 / m)
                        }.copy(Bitmap.Config.ARGB_8888, false))
                    }
                }.onFailure { failed++ }
            }
            runOnUiThread { if (id == job) status.text = "تمام شد: $done صفحه، $failed فایل ناموفق" }
        }
    }

    override fun onDestroy() { job++; super.onDestroy() }
}
