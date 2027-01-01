package app.matn

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.core.content.FileProvider
import java.io.File
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {

    private val photoUri by lazy {
        FileProvider.getUriForFile(this, "app.matn.files", File(cacheDir, "capture.jpg"))
    }
    private val cameraLauncher = registerForActivityResult(TakePicture()) { if (it) openScan(photoUri) }
    private val galleryLauncher = registerForActivityResult(PickVisualMedia()) { it?.let(::openScan) }

    private lateinit var statusPill: TextView

    private fun openScan(uri: Uri) {
        startActivity(
            Intent(this, ScanActivity::class.java).setData(uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        thread { runCatching { Ocr.warm(applicationContext) } }

        val dark = Theme.isDark(this)
        val bg = Theme.bg(this)
        val surface = Theme.surface(this)
        val textCol = Theme.text(this)
        val secCol = Theme.textSec(this)
        val muted = Theme.muted(this)

        val scroll = ScrollView(this).apply {
            background = Scene(Theme.gold)
            isFillViewport = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(24))
            layoutDirection = if (Lang.get(this@MainActivity) == "en") View.LAYOUT_DIRECTION_LTR else View.LAYOUT_DIRECTION_RTL
        }

        // ── Brand header ──────────────────────────────────────────
        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        brandRow.addView(TextView(this).apply {
            text = "تێکستیار"
            textSize = 25f
            setTextColor(Theme.PRIMARY)
            setTypeface(typeface, Typeface.BOLD)
        })
        brandRow.addView(MascotView(this), LinearLayout.LayoutParams(0, dp(92), 1f).apply {
            setMargins(dp(6), 0, dp(6), 0)
        })

        val settingsBtn = TextView(this).apply {
            text = "⚙"
            textSize = 22f
            setTextColor(secCol)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = round(14, if (dark) Theme.D_CARD else Theme.PRIMARY_SOFT)
            setOnClickListener {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }
            press()
        }
        brandRow.addView(settingsBtn)
        root.addView(brandRow)
        brandRow.fadeIn(0)

        root.addView(View(this), LinearLayout.LayoutParams(-1, dp(20)))

        // ── Primary action cards ──────────────────────────────────
        fun featureCard(
            emoji: String,
            title: String,
            desc: String,
            accent: Int,
            delay: Long,
            action: () -> Unit
        ) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), dp(16), dp(16), dp(16))
                background = cardBg(18)
                elevation = dp(3).toFloat()
                setOnClickListener { action() }
                press()
            }

            // accent bar
            val bar = View(this).apply {
                background = round(6, accent)
            }
            card.addView(bar, LinearLayout.LayoutParams(dp(5), dp(44)).apply {
                marginEnd = dp(14)
            })

            val icon = ImageView(this).apply {
                setImageResource(when (emoji) {
                    "📷" -> R.drawable.ic_camera
                    "🖼" -> R.drawable.ic_gallery
                    "📚" -> R.drawable.ic_files
                    "📝" -> R.drawable.ic_note
                    else -> R.drawable.ic_clock
                })
                setColorFilter(Theme.PRIMARY)
                setPadding(0, 0, dp(12), 0)
            }
            card.addView(icon)

            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            texts.addView(TextView(this).apply {
                text = title
                textSize = 16f
                setTextColor(textCol)
                setTypeface(typeface, Typeface.BOLD)
            })
            texts.addView(TextView(this).apply {
                text = desc
                textSize = 12.5f
                setTextColor(muted)
                setPadding(0, dp(3), 0, 0)
            })
            card.addView(texts)
            card.addView(TextView(this).apply { text = "‹"; textSize = 26f; setTextColor(Theme.PRIMARY) })

            root.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(0, dp(6), 0, dp(6))
            })
            card.fadeIn(delay)
        }

        featureCard("📷", t("دوربین"), t("عکس بگیرید و متن را استخراج کنید"),
            Theme.PRIMARY, 60) { cameraLauncher.launch(photoUri) }
        featureCard("🖼", t("گالری"), t("متن را از عکس‌های موجود بخوانید"),
            Theme.PRIMARY, 110) {
            galleryLauncher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
        }
        featureCard("📚", t("چند عکس و PDF"), t("چند فایل را پشت سر هم بخوانید"),
            Theme.PRIMARY, 130) { startActivity(Intent(this, BatchActivity::class.java)) }
        featureCard("📝", t("یادداشت‌ها"), t("متن‌های ذخیره‌شده را مدیریت کنید"),
            Theme.PRIMARY, 160) {
            startActivity(Intent(this, ListActivity::class.java).putExtra("key", "notes"))
        }
        featureCard("🕘", t("تاریخچه"), t("متن‌های اخیراً کپی‌شده"),
            Theme.PRIMARY, 210) {
            startActivity(Intent(this, ListActivity::class.java).putExtra("key", "history"))
        }

        // ── Screen capture section ────────────────────────────────
        root.addView(View(this).apply {
            setBackgroundColor(Theme.border(this@MainActivity))
        }, LinearLayout.LayoutParams(-1, dp(1)).apply {
            topMargin = dp(22); bottomMargin = dp(18)
        })

        root.addView(TextView(this).apply {
            text = t("کپی از صفحه")
            textSize = 15f
            setTextColor(textCol)
            setTypeface(typeface, Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = t("سرویس دسترسی‌پذیری را فعال کنید و کاشی «کپی متن» را به پنل سریع اضافه کنید.")
            textSize = 13f
            setTextColor(muted)
            setPadding(0, dp(6), 0, dp(12))
        })

        val quick = LinearLayout(this)
        fun chip(label: String, action: () -> Unit) = quick.addView(TextView(this).apply {
            text = label; gravity = Gravity.CENTER; textSize = 12.5f; setTextColor(textCol)
            setPadding(0, dp(12), 0, dp(12)); background = cardBg(14)
            setOnClickListener { action() }; press()
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), 0, dp(3), dp(12)) })
        chip("🌐\nزبان OCR") {
            android.app.AlertDialog.Builder(this).setItems(arrayOf("English", "فارسی/کوردی", "عربی", "ترکی", "خودکار")) { _, i ->
                Prefs.setOcrMode(this, i) }.show()
        }
        chip("🎨\nتغییر تم") { Prefs.setSkin(this, 1 - Prefs.skin(this)); recreate() }
        chip("🔍\nجست‌وجو") { startActivity(Intent(this, ListActivity::class.java).putExtra("key", "notes")) }
        chip("📊\nآمار") {
            val notes = Store.list(this, "notes")
            val history = Store.list(this, "history")
            android.app.AlertDialog.Builder(this).setTitle("آمار و گزارش").setMessage(
                "یادداشت‌ها: ${notes.size}\n" +
                "سنجاق‌شده: ${notes.count { it.fav }}\n" +
                "تاریخچه کپی: ${history.size}\n" +
                "سطل بازیافت: ${Store.list(this, "trash").size}\n" +
                "نویسه‌های ذخیره‌شده: ${notes.sumOf { it.body.length }}"
            ).setPositiveButton("باشه", null).show()
        }
        chip("🗣\n" + Lang.names[Lang.codes.indexOf(Lang.get(this))]) {
            android.app.AlertDialog.Builder(this).setItems(Lang.names) { _, i ->
                Lang.set(this, Lang.codes[i]); recreate() }.show()
        }
        root.addView(quick)

        statusPill = TextView(this).apply {
            textSize = 13.5f
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        root.addView(statusPill, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(10)
        })
        updateStatus()

        val accBtn = TextView(this).apply {
            text = t("فعال‌سازی سرویس دسترسی‌پذیری")
            gravity = Gravity.CENTER
            setTextColor(Theme.onPrimary)
            textSize = 14.5f
            setPadding(0, dp(14), 0, dp(14))
            background = round(18, Theme.ACCENT, Theme.PRIMARY, Theme.PURPLE)
            elevation = dp(8).toFloat()
            outlineSpotShadowColor = Theme.PRIMARY
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            press()
        }
        root.addView(accBtn, LinearLayout.LayoutParams(-1, -2))
        accBtn.fadeIn(280)

        // Footer
        root.addView(TextView(this).apply {
            text = "نسخه ۵.۴  ·  Text Yar Premium"
            textSize = 12f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, dp(32), 0, dp(8))
        })

        scroll.addView(root)
        setContentView(scroll)
        if (Prefs.flag(this, "first_run", true)) {
            Prefs.setFlag(this, "first_run", false)
            android.app.AlertDialog.Builder(this).setTitle("راهنمای شروع")
                .setMessage("۱. سرویس دسترسی‌پذیری را فعال کنید.\n۲. کاشی «کپی متن» را به پنل سریع اضافه کنید.\n۳. روی هر صفحه، کاشی را بزنید.")
                .setPositiveButton("فهمیدم", null).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (Theme.gold != (Prefs.skin(this) == 1)) { recreate(); return }
        if (::statusPill.isInitialized) updateStatus()
    }

    private fun updateStatus() {
        val active = CaptureService.instance != null
        statusPill.text = if (active) t("●  سرویس فعال است") else t("○  سرویس غیرفعال است")
        statusPill.setTextColor(if (active) Theme.SUCCESS else Theme.muted(this))
        statusPill.background = round(
            12,
            if (active) Color.parseColor(if (Theme.isDark(this)) "#0A2E22" else "#D1FAE5")
            else Theme.card(this)
        )
    }
}
