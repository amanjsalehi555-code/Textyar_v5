package app.matn

import android.content.Context
import android.graphics.*
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

object Ocr {

    // Modes: 0=English(MLKit), 1=Farsi+Kurdish+Eng, 2=Arabic+Eng, 3=Turkish+Eng, 4=More
    private val LANG_MAP = listOf(
        "eng",
        "fas+eng",
        "ara+eng",
        "tur+eng",
        "fas+ara+eng+tur"
    )

    private var api: TessBaseAPI? = null
    private var loaded = ""

    fun mode(c: Context) = Prefs.ocrMode(c)
    fun setMode(c: Context, m: Int) = Prefs.setOcrMode(c, m)

    private fun langsFor(c: Context, m: Int): String {
        val base = LANG_MAP.getOrElse(m) { "fas+eng" }
        val sorani = (m == 1 || m == 4) && c.assets.list("tessdata")?.contains("ckb.traineddata") == true
        return if (sorani) "ckb+$base" else base
    }

    private fun fix(s: String) = s
        .replace('ي', 'ی')
        .replace('ك', 'ک')
        .trim()

    private fun preprocess(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = ColorMatrix(floatArrayOf(
            0.3f, 0.59f, 0.11f, 0f, 0f,
            0.3f, 0.59f, 0.11f, 0f, 0f,
            0.3f, 0.59f, 0.11f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        ))
        val contrast = 1.32f
        val translate = (-0.5f * contrast + 0.5f) * 255f
        cm.postConcat(ColorMatrix(floatArrayOf(
            contrast, 0f, 0f, 0f, translate,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        )))
        var sum = 0L
        for (x in 0 until 32) for (y in 0 until 32) {
            val px = src.getPixel(x * (w - 1) / 31, y * (h - 1) / 31)
            sum += (Color.red(px) * 3 + Color.green(px) * 6 + Color.blue(px)) / 10
        }
        if (sum / 1024 < 100) cm.postConcat(ColorMatrix(floatArrayOf(
            -1f, 0f, 0f, 0f, 255f, 0f, -1f, 0f, 0f, 255f, 0f, 0f, -1f, 0f, 255f, 0f, 0f, 0f, 1f, 0f)))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    private fun scaleIfNeeded(src: Bitmap, limit: Int): Pair<Bitmap, Float> {
        val big = maxOf(src.width, src.height)
        return when {
            big > limit -> {
                val k = limit.toFloat() / big
                Bitmap.createScaledBitmap(src, (src.width * k).toInt().coerceAtLeast(1),
                    (src.height * k).toInt().coerceAtLeast(1), true) to k
            }
            big < 480 -> {
                val k = 1.7f
                Bitmap.createScaledBitmap(src, (src.width * k).toInt().coerceAtLeast(1),
                    (src.height * k).toInt().coerceAtLeast(1), true) to k
            }
            else -> src to 1f
        }
    }

    private fun engine(c: Context, langs: String): TessBaseAPI {
        api?.let {
            if (loaded == langs) return it
            it.recycle()
        }
        api = null
        val dir = File(c.filesDir, "tessdata").apply { mkdirs() }
        val needed = langs.split("+")
        for (lang in needed) {
            val dest = File(dir, "$lang.traineddata")
            if (!dest.exists()) {
                try {
                    val tmp = File(dir, "$lang.tmp")
                    c.assets.open("tessdata/$lang.traineddata").use { input ->
                        tmp.outputStream().use { input.copyTo(it) }
                    }
                    tmp.renameTo(dest)
                } catch (_: Exception) {}
            }
        }
        val tess = TessBaseAPI()
        if (!tess.init(c.filesDir.absolutePath, langs)) {
            tess.recycle()
            if (langs.startsWith("ckb+")) return engine(c, langs.removePrefix("ckb+"))
            throw IllegalStateException("موتور OCR راه‌اندازی نشد")
        }
        tess.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
        api = tess
        loaded = langs
        return tess
    }

    @Synchronized
    fun warm(c: Context) {
        try {
            if (mode(c) != 0) engine(c, langsFor(c, mode(c)))
        } catch (_: Exception) {}
    }

    @Synchronized
    fun read(c: Context, src: Bitmap): List<Line> {
        val (scaled, scale) = scaleIfNeeded(src, intArrayOf(1200, 1700, 2500)[Prefs.quality(c).coerceIn(0, 2)])
        val processed = preprocess(scaled)
        val out = mutableListOf<Line>()

        fun add(text: String, box: Rect) {
            val clean = fix(text)
            if (clean.isNotBlank()) {
                out.add(Line(clean, Rect(
                    (box.left / scale).toInt(),
                    (box.top / scale).toInt(),
                    (box.right / scale).toInt(),
                    (box.bottom / scale).toInt()
                )))
            }
        }

        val m = mode(c)
        if (m == 0) {
            runMlKit(processed, ::add)
            return out
        }

        try {
            runMlKit(processed) { text, box ->
                val latin = text.count { it in 'A'..'Z' || it in 'a'..'z' || it.isDigit() }
                    .toFloat() / maxOf(1, text.length)
                if (latin > 0.55f) add(text, box)
            }
        } catch (_: Exception) {}

        val latinCount = out.size
        val langs = langsFor(c, m)
        val tess = engine(c, langs)
        tess.setImage(processed)
        tess.getUTF8Text()
        val it = tess.resultIterator
        if (it != null) {
            val level = TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE
            it.begin()
            do {
                add(it.getUTF8Text(level) ?: "", it.getBoundingRect(level))
            } while (it.next(level))
            it.delete()
        }
        tess.clear()
        val latin = out.take(latinCount)
        val rest = out.drop(latinCount).filter { l ->
            latin.none { l.box.centerY() in it.box.top..it.box.bottom && Rect.intersects(it.box, l.box) && l.box.width() < it.box.width() * 1.4f }
        }
        return (latin + rest).sortedWith(compareBy<Line> { it.box.centerY() / 24 }.thenBy { it.box.left })
    }

    private fun runMlKit(bmp: Bitmap, add: (String, Rect) -> Unit) {
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            val res = Tasks.await(client.process(InputImage.fromBitmap(bmp, 0)))
            for (block in res.textBlocks) {
                for (line in block.lines) {
                    line.boundingBox?.let { add(line.text, it) }
                }
            }
        } finally {
            client.close()
        }
    }

    fun readQr(b: Bitmap): String? = try {
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(b.width, b.height, px)))).text
    } catch (_: Exception) {
        null
    }
}
