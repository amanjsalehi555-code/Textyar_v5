package app.matn

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity

class SettingsActivity : ComponentActivity() {

    private val restorer = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) restore(uri) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val bg = Theme.bg(this)
        val textCol = Theme.text(this)
        val muted = Theme.muted(this)

        val scroll = ScrollView(this).apply { background = Scene(Theme.gold) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }

        root.addView(pageHeader("تنظیمات") { finish() })

        fun section(title: String) {
            root.addView(TextView(this).apply {
                text = title
                textSize = 12.5f
                setTextColor(muted)
                setPadding(dp(4), dp(20), dp(4), dp(8))
                setTypeface(typeface, Typeface.BOLD)
            })
        }

        fun row(label: String, value: String? = null, action: (() -> Unit)? = null): TextView {
            val v = TextView(this).apply {
                text = if (value != null) "$label\n$value" else label
                textSize = 15f
                setTextColor(textCol)
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = cardBg(14)
                if (action != null) {
                    setOnClickListener { action() }
                    press()
                }
            }
            root.addView(v, LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(0, dp(4), 0, dp(4))
            })
            return v
        }

        // Appearance
        section("ظاهر")
        val skins = arrayOf("Blue Night", "Black & Gold")
        row("تم برنامه", skins[Prefs.skin(this).coerceIn(0, 1)]) {
            AlertDialog.Builder(this).setItems(skins) { _, i -> Prefs.setSkin(this, i); recreate() }.show()
        }

        row("انیمیشن‌ها", if (Prefs.animEnabled(this)) "فعال" else "غیرفعال") {
            Prefs.setAnim(this, !Prefs.animEnabled(this))
            recreate()
        }

        row("بازخورد لمسی", if (Prefs.hapticEnabled(this)) "فعال" else "غیرفعال") {
            Prefs.setHaptic(this, !Prefs.hapticEnabled(this))
            if (Prefs.hapticEnabled(this)) vibrate(30)
            recreate()
        }

        // OCR
        section("موتور OCR")
        val modes = listOf(
            "English (ML Kit)",
            "فارسی / کوردی + انگلیسی",
            "عربی + انگلیسی",
            "ترکی + انگلیسی",
            "خودکار (همه زبان‌ها، کندتر)"
        )
        row("زبان تشخیص", modes.getOrElse(Prefs.ocrMode(this)) { modes[1] }) {
            AlertDialog.Builder(this)
                .setTitle("زبان OCR")
                .setItems(modes.toTypedArray()) { _, i ->
                    Prefs.setOcrMode(this, i)
                    Ocr.setMode(this, i)
                    recreate()
                }
                .setNegativeButton("انصراف", null).show()
        }

        // Storage
        section("حافظه و داده")
        row("پاک کردن تاریخچه") {
            AlertDialog.Builder(this)
                .setMessage("همه تاریخچه کپی‌ها پاک شود؟")
                .setPositiveButton("بله") { _, _ ->
                    Store.clear(this, "history")
                    toast("تاریخچه پاک شد")
                }
                .setNegativeButton("خیر", null).show()
        }

        row("پاک کردن حافظه موقت") {
            try {
                cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                toast("حافظه موقت پاک شد")
            } catch (_: Exception) {
                toast("خطا در پاک‌سازی")
            }
        }

        fun toggle(label: String, k: String, d: Boolean) =
            row(label, if (Prefs.flag(this, k, d)) "فعال" else "غیرفعال") {
                val flip = { Prefs.setFlag(this, k, !Prefs.flag(this, k, d)); recreate() }
                if (k == "lock") unlock(flip, { toast("تأیید انجام نشد") }) else flip()
            }
        toggle("ذخیره تاریخچه", "keep_history", true)
        toggle("قفل یادداشت‌ها و تاریخچه", "lock", false)
        row("اندازه متن", Prefs.textSize(this).toString()) {
            Prefs.setTextSize(this, if (Prefs.textSize(this) >= 24) 15 else Prefs.textSize(this) + 3); recreate()
        }
        val levels = arrayOf("سریع", "متعادل", "دقیق (کندتر)")
        row("کیفیت OCR", levels[Prefs.quality(this).coerceIn(0, 2)]) {
            AlertDialog.Builder(this).setItems(levels) { _, i -> Prefs.setQuality(this, i); recreate() }.show()
        }
        row("سطل بازیافت") {
            startActivity(android.content.Intent(this, ListActivity::class.java).putExtra("key", "trash"))
        }
        row("پشتیبان‌گیری") {
            if (Prefs.flag(this, "lock", false)) unlock({ backup() }, {}) else backup()
        }
        row("بازیابی پشتیبان") { restorer.launch(arrayOf("*/*")) }

        // About
        section("درباره")
        row("نسخه برنامه", "۵.۳ Premium")
        row("درباره تێکستیار") {
            AlertDialog.Builder(this)
                .setTitle("تێکستیار")
                .setMessage(
                    "استخراج متن از تصویر و صفحه نمایش\n\n" +
                    "• OCR ترکیبی (ML Kit + Tesseract)\n" +
                    "• پشتیبانی فارسی، کوردی، عربی، انگلیسی و ترکی\n" +
                    "• کپی از صفحه با Accessibility\n" +
                    "• یادداشت، تاریخچه، TTS، خروجی TXT و PDF\n\n" +
                    "نسخه ۵.۳ Premium"
                )
                .setPositiveButton("باشه", null).show()
        }

        root.addView(TextView(this).apply {
            text = "Text Yar  ·  طراحی حرفه‌ای"
            textSize = 12f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, dp(28), 0, dp(12))
        })

        scroll.addView(root)
        setContentView(scroll)
    }
}
