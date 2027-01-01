package app.matn

import android.app.Activity
import android.app.AlertDialog
import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Online translation through the free MyMemory API: the text leaves the phone. */
fun Activity.translateDialog(text: String) {
    if (text.isBlank()) { toast("متنی نیست"); return }
    if (text.length > 3000) { toast("حداکثر ۳۰۰۰ نویسه"); return }
    val names = arrayOf("کوردی (سورانی)", "فارسی", "عربی", "English", "ترکی")
    val codes = arrayOf("ckb", "fa", "ar", "en", "tr")
    AlertDialog.Builder(this).setTitle("ترجمه به (متن به اینترنت ارسال می‌شود)")
        .setItems(names) { _, i ->
            toast("در حال ترجمه…")
            thread {
                val result = runCatching { text.split("\n").joinToString("\n") { line -> translateLine(line, codes[i]) } }
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) result.onSuccess { openResult(it) }
                        .onFailure { toast("ترجمه ناموفق بود: اینترنت یا سهمیه روزانه را بررسی کنید") }
                }
            }
        }.show()
}

private fun translateLine(line: String, target: String): String {
    // The API accepts at most 500 bytes per request.
    val parts = mutableListOf<String>()
    var part = ""
    for (word in line.split(" ").filter { it.isNotBlank() }) {
        val next = if (part.isEmpty()) word else "$part $word"
        if (next.toByteArray().size > 450 && part.isNotEmpty()) { parts.add(part); part = word } else part = next
    }
    if (part.isNotEmpty()) parts.add(part)
    return parts.joinToString(" ") { q ->
        val url = URL("https://api.mymemory.translated.net/get?q=${Uri.encode(q)}&langpair=${Uri.encode("Autodetect|$target")}")
        val con = url.openConnection() as HttpURLConnection
        con.connectTimeout = 10000
        con.readTimeout = 15000
        try {
            val json = JSONObject(con.inputStream.bufferedReader().use { it.readText() })
            check(json.optInt("responseStatus") == 200)
            json.getJSONObject("responseData").getString("translatedText")
        } finally { con.disconnect() }
    }
}
