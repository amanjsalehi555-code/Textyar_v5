package app.matn

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Design System — TextYar Premium
 * Primary: Sky Blue  |  Surfaces: clean white / deep navy
 * Supports light & dark via Prefs.themeMode
 */
object Theme {
    var gold = false
    val onPrimary get() = if (gold) Color.BLACK else Color.WHITE
    // Sky Blue family
    val PRIMARY get() = Color.parseColor(if (gold) "#E8B93C" else "#1EA7FF")
    val PRIMARY_DARK  = Color.parseColor("#0284C7")
    val PRIMARY_SOFT get() = Color.parseColor(if (gold) "#3A2E10" else "#12345C")
    val ACCENT get() = Color.parseColor(if (gold) "#FFD978" else "#4FE3FF")
    val TEAL get() = Color.parseColor(if (gold) "#B8901F" else "#0E9FBF")
    val PURPLE get() = Color.parseColor(if (gold) "#A87B16" else "#2F6BFF")
    val SUCCESS       = Color.parseColor("#10B981")
    val WARNING       = Color.parseColor("#F59E0B")
    val DANGER        = Color.parseColor("#EF4444")

    // Light surfaces
    val L_BG          = Color.parseColor("#F8FAFC")
    val L_SURFACE     = Color.parseColor("#FFFFFF")
    val L_CARD        = Color.parseColor("#FFFFFF")
    val L_BORDER      = Color.parseColor("#E2E8F0")
    val L_TEXT        = Color.parseColor("#0F172A")
    val L_TEXT_SEC    = Color.parseColor("#475569")
    val L_MUTED       = Color.parseColor("#94A3B8")

    // Dark surfaces
    val D_BG get() = Color.parseColor(if (gold) "#050403" else "#050D1F")
    val D_SURFACE get() = Color.parseColor(if (gold) "#12100B" else "#0A1833")
    val D_CARD get() = Color.parseColor(if (gold) "#B3171309" else "#B30E2247")
    val D_BORDER get() = Color.parseColor(if (gold) "#99D4A537" else "#8038BDF8")
    val D_TEXT        = Color.parseColor("#F1F5F9")
    val D_TEXT_SEC    = Color.parseColor("#CBD5E1")
    val D_MUTED       = Color.parseColor("#94A3B8")

    fun isDark(c: Context): Boolean { gold = Prefs.skin(c) == 1; return true }

    fun bg(c: Context) = if (isDark(c)) D_BG else L_BG
    fun surface(c: Context) = if (isDark(c)) D_SURFACE else L_SURFACE
    fun card(c: Context) = if (isDark(c)) D_CARD else L_CARD
    fun border(c: Context) = if (isDark(c)) D_BORDER else L_BORDER
    fun text(c: Context) = if (isDark(c)) D_TEXT else L_TEXT
    fun textSec(c: Context) = if (isDark(c)) D_TEXT_SEC else L_TEXT_SEC
    fun muted(c: Context) = if (isDark(c)) D_MUTED else L_MUTED
}

// Compatibility aliases used by existing code
val BG get() = Theme.D_BG
val BLUE get() = Theme.PRIMARY
val SKY get() = Theme.ACCENT
val MUTED get() = Theme.D_MUTED
val SUCCESS get() = Theme.SUCCESS
val PURPLE get() = Theme.PURPLE
val TEAL get() = Theme.TEAL
val DANGER get() = Theme.DANGER
val CYAN get() = Theme.ACCENT
val TEXT_PRIMARY get() = Theme.D_TEXT
val TEXT_SECOND get() = Theme.D_TEXT_SEC
val BG_CARD get() = Theme.D_CARD
val BG_ELEVATED get() = Theme.D_CARD
val CARD_BORDER get() = Theme.D_BORDER
val MUTED_DIM get() = Color.parseColor("#64748B")
val WARNING get() = Theme.WARNING
val ELECTRIC get() = Theme.ACCENT

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
fun Context.dpF(v: Float) = v * resources.displayMetrics.density

fun Context.round(r: Int, vararg colors: Int) = GradientDrawable(
    GradientDrawable.Orientation.TL_BR,
    if (colors.size == 1) intArrayOf(colors[0], colors[0]) else colors
).apply { cornerRadius = dp(r).toFloat() }

fun Context.roundStroke(r: Int, fill: Int, strokeColor: Int, strokeWidthDp: Int = 1) =
    GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(r).toFloat()
        setColor(fill)
        setStroke(dp(strokeWidthDp), strokeColor)
    }

fun Context.cardBg(r: Int = 18) = GradientDrawable(
    GradientDrawable.Orientation.TL_BR,
    intArrayOf(Color.parseColor(if (Theme.gold) "#CC2A2211" else "#CC143566"), Theme.card(this), Theme.card(this))
).apply {
    cornerRadius = dp(r).toFloat()
    setStroke(dp(1), Theme.border(this@cardBg))
}

fun View.press(scale: Float = 0.97f) = setOnTouchListener { v, e ->
    when (e.action) {
        MotionEvent.ACTION_DOWN -> {
            if (Prefs.animEnabled(context))
                v.animate().scaleX(scale).scaleY(scale).setDuration(70).start()
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
            if (Prefs.animEnabled(context))
                v.animate().scaleX(1f).scaleY(1f).setDuration(160)
                    .setInterpolator(OvershootInterpolator(1.2f)).start()
            else {
                v.scaleX = 1f; v.scaleY = 1f
            }
        }
    }
    false
}

fun View.fadeIn(delay: Long = 0, duration: Long = 320) {
    if (!Prefs.animEnabled(context)) {
        alpha = 1f; translationY = 0f; return
    }
    alpha = 0f
    translationY = 20f
    animate().alpha(1f).translationY(0f)
        .setStartDelay(delay).setDuration(duration)
        .setInterpolator(DecelerateInterpolator(1.3f)).start()
}

fun View.slideUp(delay: Long = 0) {
    if (!Prefs.animEnabled(context)) {
        alpha = 1f; translationY = 0f; return
    }
    alpha = 0f
    translationY = 48f
    animate().alpha(1f).translationY(0f)
        .setStartDelay(delay).setDuration(340)
        .setInterpolator(DecelerateInterpolator(1.4f)).start()
}

fun View.pulseOnce() {
    if (!Prefs.animEnabled(context)) return
    animate().scaleX(1.03f).scaleY(1.03f).setDuration(100)
        .withEndAction {
            animate().scaleX(1f).scaleY(1f).setDuration(140)
                .setInterpolator(OvershootInterpolator(1.4f)).start()
        }.start()
}

/** Standard page header with back + title */
fun Context.pageHeader(title: String, onBack: () -> Unit): LinearLayout {
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), dp(12), dp(16), dp(8))
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }
    val back = TextView(this).apply {
        text = "→"
        textSize = 22f
        setTextColor(Theme.PRIMARY)
        setPadding(dp(12), dp(8), dp(12), dp(8))
        setOnClickListener { onBack() }
        press()
    }
    row.addView(back)
    row.addView(TextView(this).apply {
        text = title
        textSize = 20f
        setTextColor(Theme.text(this@pageHeader))
        setTypeface(typeface, Typeface.BOLD)
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
    })
    return row
}

/** Night mountains (Blue Night) or gold waves (Black & Gold), drawn in code. */
class Scene(private val gold: Boolean) : android.graphics.drawable.Drawable() {
    private val p = android.graphics.Paint(1)
    override fun draw(c: android.graphics.Canvas) {
        val w = bounds.width().toFloat(); val h = bounds.height().toFloat()
        fun col(s: String) = Color.parseColor(s)
        fun path(color: String, vararg v: Float) {
            val q = android.graphics.Path(); q.moveTo(0f, h)
            for (i in v.indices step 2) q.lineTo(v[i] * w, v[i + 1] * h)
            q.lineTo(w, h); p.color = col(color); c.drawPath(q, p)
        }
        p.style = android.graphics.Paint.Style.FILL
        c.drawColor(col(if (gold) "#050403" else "#050D1F"))
        if (gold) {
            p.style = android.graphics.Paint.Style.STROKE
            for (i in 0..22) {
                p.strokeWidth = if (i % 7 == 0) 4f else 1.2f
                p.color = Color.argb(30 + i * 3, 232, 185, 60)
                val q = android.graphics.Path(); val d = i * h * .006f
                q.moveTo(w, d); q.cubicTo(w * .35f, h * .2f + d, -w * .3f, h * .35f + d, w * .25f, h * .65f + d)
                q.cubicTo(w * .6f, h * .85f + d, w * .9f, h * .75f + d, w, h * .7f + d); c.drawPath(q, p)
            }
            p.style = android.graphics.Paint.Style.FILL
            path("#120E06", 0f, .9f, .14f, .93f, .3f, .97f, .8f, .99f, 1f, .94f)
        } else {
            p.color = col("#99FFFFFF")
            for (i in 0..70) c.drawCircle((i * 137 % 101) / 101f * w, (i * 61 % 97) / 97f * h * .5f, 1f + i % 3, p)
            p.color = col("#2238BDF8"); c.drawCircle(w * .15f, h * .08f, w * .18f, p)
            p.color = col("#DCEBFF"); c.drawCircle(w * .15f, h * .08f, w * .11f, p)
            path("#0D2A55", 0f, .66f, .25f, .5f, .45f, .68f, .75f, .54f, 1f, .7f)
            path("#081A38", 0f, .76f, .3f, .7f, .55f, .8f, .8f, .72f, 1f, .78f)
            path("#06122A", 0f, .86f, 1f, .86f)
            p.color = col("#3338BDF8")
            for (i in 0..9) c.drawRect(w * (.2f + i % 3 * .1f), h * (.88f + i * .011f), w * (.6f + i % 4 * .08f), h * (.882f + i * .011f), p)
        }
    }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: android.graphics.ColorFilter?) {}
    @Deprecated("") override fun getOpacity() = android.graphics.PixelFormat.OPAQUE
}
