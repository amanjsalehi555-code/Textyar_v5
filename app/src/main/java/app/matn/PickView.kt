package app.matn

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

class Line(val text: String, val box: Rect, var selected: Boolean = false)

class PickView(context: Context, val bmp: Bitmap) : View(context) {

    private var shownAt = 0L
    var lines: List<Line> = emptyList()
        set(value) {
            field = value
            shownAt = System.currentTimeMillis()
            invalidate()
        }
    var busy = false
        set(value) {
            field = value
            invalidate()
        }
    var area = Rect(0, 0, bmp.width, bmp.height)
    var onTap: () -> Unit = {}
    var onCrop: (Rect) -> Unit = {}

    private val matrix = Matrix()
    private val inverse = Matrix()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var downX = 0f
    private var downY = 0f
    private var dragRect: RectF? = null

    override fun onDraw(canvas: Canvas) {
        matrix.setRectToRect(
            RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat()),
            RectF(0f, 0f, width.toFloat(), height.toFloat()),
            Matrix.ScaleToFit.CENTER
        )
        matrix.invert(inverse)
        canvas.drawBitmap(bmp, matrix, null)

        val d = resources.displayMetrics.density
        val age = System.currentTimeMillis() - shownAt

        lines.forEachIndexed { i, line ->
            val progress = ((age - i * 26L) / 280f).coerceIn(0f, 1f)
            val r = RectF(line.box)
            matrix.mapRect(r)
            r.inset(-4.5f * d * (1.5f - progress), -3.2f * d * (1.5f - progress))

            paint.style = Paint.Style.FILL
            paint.color = if (line.selected) BLUE else Color.parseColor("#0EA5E9")
            paint.alpha = ((if (line.selected) 150 else 48) * progress).toInt()
            canvas.drawRoundRect(r, 9 * d, 9 * d, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2f * d
            paint.color = SKY
            paint.alpha = (220 * progress).toInt()
            canvas.drawRoundRect(r, 9 * d, 9 * d, paint)
        }
        if (age < 280 + lines.size * 26) postInvalidateOnAnimation()

        dragRect?.let {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.8f * d
            paint.color = SKY
            paint.alpha = 230
            canvas.drawRoundRect(it, 12 * d, 12 * d, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#331E88E5")
            canvas.drawRoundRect(it, 12 * d, 12 * d, paint)
        }

        if (busy) {
            drawScan(canvas, d)
            postInvalidateOnAnimation()
        }
    }

    private fun drawScan(canvas: Canvas, d: Float) {
        val r = RectF(area)
        matrix.mapRect(r)
        paint.style = Paint.Style.FILL
        paint.color = 0x99000B1A.toInt()
        canvas.drawRect(r, paint)

        val t = (System.currentTimeMillis() % 1700) / 1700f
        val reach = hypot(r.width(), r.height()) / 2f

        var y = r.top + 16 * d
        while (y < r.bottom) {
            var x = r.left + 16 * d
            while (x < r.right) {
                val dist = abs(hypot(x - r.centerX(), y - r.centerY()) - t * reach)
                val near = (1f - dist / (48 * d)).coerceAtLeast(0f)
                paint.color = SKY
                paint.alpha = (18 + 210 * near).toInt()
                canvas.drawCircle(x, y, (1.3f + 2.6f * near) * d, paint)
                x += 26 * d
            }
            y += 26 * d
        }

        val breath = (5.5f + 5.5f * sin(t * 2 * PI).toFloat()) * d
        r.inset(breath, breath)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4.2f * d
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = Color.WHITE
        paint.alpha = 230
        val len = min(34 * d, min(r.width(), r.height()) / 3.1f)
        for ((x, sx) in listOf(r.left to 1f, r.right to -1f)) {
            for ((yy, sy) in listOf(r.top to 1f, r.bottom to -1f)) {
                canvas.drawLine(x, yy, x + len * sx, yy, paint)
                canvas.drawLine(x, yy, x, yy + len * sy, paint)
            }
        }
        paint.strokeCap = Paint.Cap.BUTT
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (busy) return true
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
            }
            MotionEvent.ACTION_MOVE -> {
                if (hypot(event.x - downX, event.y - downY) > 26) {
                    dragRect = RectF(min(downX, event.x), min(downY, event.y),
                        max(downX, event.x), max(downY, event.y))
                }
            }
            MotionEvent.ACTION_UP -> {
                val drag = dragRect
                dragRect = null
                if (drag != null) {
                    inverse.mapRect(drag)
                    val r = Rect()
                    drag.roundOut(r)
                    if (r.intersect(0, 0, bmp.width, bmp.height) && r.width() > 22 && r.height() > 22) {
                        onCrop(r)
                    }
                } else {
                    val pt = floatArrayOf(event.x, event.y)
                    inverse.mapPoints(pt)
                    lines.firstOrNull { it.box.contains(pt[0].toInt(), pt[1].toInt()) }?.let {
                        it.selected = !it.selected
                        onTap()
                        performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> dragRect = null
        }
        invalidate()
        return true
    }
}
