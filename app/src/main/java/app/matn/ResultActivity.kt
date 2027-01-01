package app.matn

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.*
import androidx.activity.ComponentActivity

fun Context.openResult(text: String) {
    if (text.isBlank()) toast("متنی نیست")
    else startActivity(Intent(this, ResultActivity::class.java).putExtra("text", text.take(100_000)))
}

class ResultActivity : ComponentActivity() {
    private lateinit var edit: EditText
    private var before: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Theme.isDark(this)
        val root = column(14).apply { background = Scene(Theme.gold) }
        root.addView(pageHeader("متن استخراج‌شده") { finish() })
        val count = TextView(this).apply { setTextColor(Theme.D_MUTED); textSize = 12f }
        root.addView(count)
        edit = EditText(this).apply {
            setTextColor(Theme.D_TEXT); textSize = Prefs.textSize(this@ResultActivity).toFloat()
            background = cardBg(16); gravity = Gravity.TOP
            setPadding(dp(14), dp(14), dp(14), dp(14))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val t = s.toString()
                    count.text = "${t.split(Regex("\\s+")).count { it.isNotEmpty() }} کلمه، ${t.length} نویسه"
                }
            })
            setText(savedInstanceState?.getString("text") ?: intent.getStringExtra("text").orEmpty())
        }
        root.addView(edit, LinearLayout.LayoutParams(-1, 0, 1f))

        fun row(vararg buttons: Pair<String, () -> Unit>) {
            val line = LinearLayout(this)
            buttons.forEach { (label, action) ->
                line.addView(TextView(this).apply {
                    text = label; gravity = Gravity.CENTER; textSize = 14f; setTextColor(Theme.D_TEXT)
                    setPadding(0, dp(13), 0, dp(13)); background = cardBg(14)
                    setOnClickListener { action() }; press()
                }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(6), dp(3), 0) })
            }
            root.addView(line)
        }
        row("مرتب‌سازی متن" to { tidy() }, "بازگردانی" to { before?.let { edit.setText(it) } ?: toast("تغییری نیست") })
        row("TXT" to { saveTxt() }, "PDF" to {
            exportPdf(edit.text.toString())?.let { shareFile(it, "application/pdf") } ?: toast("خطا در ساخت PDF")
        }, "DOCX" to {
            shareFile(exportDocx(edit.text.toString()), "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
        })
        row("ذخیره" to {
            val t = edit.text.toString()
            Store.add(this, "notes", t.lineSequence().first().take(40), t); toast("ذخیره شد")
        }, "اشتراک" to {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, edit.text.toString()), "اشتراک"))
        })
        root.button("ترجمه داخل برنامه", Theme.PURPLE) { translateDialog(edit.text.toString()) }
        root.button("کپی همه") { copy(edit.text.toString()) }
        setContentView(root)
    }

    /** Joins wrapped lines into paragraphs (blank line = new paragraph) and trims extra spaces. */
    private fun tidy() {
        before = edit.text.toString()
        edit.setText(before!!.split(Regex("\\n\\s*\\n")).joinToString("\n\n") { p ->
            p.replace(Regex("\\s+"), " ").replace(Regex(" +([،؛؟.!:,])"), "$1").trim()
        })
    }

    private fun saveTxt() {
        val file = java.io.File(cacheDir, "textyar_${System.currentTimeMillis()}.txt")
        file.writeText(edit.text.toString())
        shareFile(file, "text/plain")
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("text", edit.text.toString())
        super.onSaveInstanceState(outState)
    }
}
