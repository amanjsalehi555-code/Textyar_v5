package app.matn

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot

/** The kitten in the header: walks, sleeps, likes petting, dislikes fast taps. */
@SuppressLint("ViewConstructor")
class MascotView(c: Context) : View(c) {
    companion object { var copied = false }

    private val ids = mapOf("sit" to R.drawable.cat_sit, "blink" to R.drawable.cat_blink, "love" to R.drawable.cat_love,
        "sleep" to R.drawable.cat_sleep, "jump" to R.drawable.cat_jump, "sad" to R.drawable.cat_sad,
        "happy" to R.drawable.cat_happy, "walk0" to R.drawable.cat_walk0, "walk1" to R.drawable.cat_walk1,
        "walk2" to R.drawable.cat_walk2, "walk3" to R.drawable.cat_walk3)
    private val frames = ids.mapValues { BitmapFactory.decodeResource(resources, it.value) }
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val box = RectF()
    private var state = "sit"
    private var since = now()
    private var touched = now()
    private var x = 0f
    private var dir = 1
    private var lx = 0f
    private var ly = 0f
    private var moved = 0f
    private var petted = 0f
    private val taps = ArrayDeque<Long>()

    private fun now() = SystemClock.uptimeMillis()
    private fun go(s: String) { state = s; since = now(); invalidate() }

    override fun onDraw(canvas: Canvas) {
        val t = now()
        val age = t - since
        val size = height.toFloat()
        val max = (width - size).coerceAtLeast(0f)
        if (copied && state != "sad") { copied = false; go("happy") }
        when {
            state == "love" && age > 1300 || state == "happy" && age > 1500 -> { touched = t; go("sit") }
            state == "jump" && age > 700 -> { petted = 0f; go("sad") }
            state == "sit" && t - touched > 20000 -> go("sleep")
            state == "sit" && age > 5000 && Prefs.animEnabled(context) -> go("walk")
            state == "walk" -> {
                x = (x + dir * max / 240f).coerceIn(0f, max)
                if (x <= 0f && dir < 0 || x >= max && dir > 0) { dir = -dir; go("sit") }
            }
        }
        val key = when {
            state == "walk" -> "walk" + (age / 180 % 4)
            state == "sit" && t % 3200 < 150 -> "blink"
            else -> state
        }
        val lift = if (state == "jump" || state == "happy") -size * .12f * kotlin.math.sin(Math.PI * (age.coerceAtMost(600) / 600.0)).toFloat() else 0f
        box.set(x, lift, x + size, size + lift)
        canvas.save()
        if (state == "walk" && dir < 0) canvas.scale(-1f, 1f, box.centerX(), 0f)
        frames[key]?.let { canvas.drawBitmap(it, null, box, paint) }
        canvas.restore()
        postInvalidateDelayed(if (state == "walk" || state == "jump" || state == "happy") 16L else 100L)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (e.x < x || e.x > x + height) return false
                parent.requestDisallowInterceptTouchEvent(true)
                lx = e.x; ly = e.y; moved = 0f; touched = now()
                if (state == "walk" || state == "sleep") go("sit")
            }
            MotionEvent.ACTION_MOVE -> {
                val d = hypot(e.x - lx, e.y - ly)
                lx = e.x; ly = e.y; moved += d
                val dp = resources.displayMetrics.density
                if (moved > 12 * dp && state != "jump") {
                    if (state == "sad") { petted += d; if (petted > 220 * dp) go("love") }
                    else if (state == "love") since = now()
                    else go("love")
                }
                touched = now()
            }
            MotionEvent.ACTION_UP -> if (moved <= 12 * resources.displayMetrics.density) {
                val t = now()
                taps.addLast(t)
                while (taps.isNotEmpty() && t - taps.first() > 900) taps.removeFirst()
                if (taps.size >= 3 && state != "sad") { taps.clear(); context.vibrate(60); go("jump") }
            }
        }
        return true
    }
}
