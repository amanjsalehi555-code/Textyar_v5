package app.matn

import android.app.Activity
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.CancellationSignal
import org.json.JSONObject
import java.io.File

private val keys = listOf("notes", "history", "trash")

fun Activity.unlock(onOk: () -> Unit, onFail: () -> Unit) {
    if (!getSystemService(KeyguardManager::class.java).isDeviceSecure) {
        toast("روی گوشی قفل صفحه تنظیم نشده است"); onOk(); return
    }
    BiometricPrompt.Builder(this).setTitle("تأیید هویت")
        .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
        .build().authenticate(CancellationSignal(), mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) = onOk()
            override fun onAuthenticationError(code: Int, msg: CharSequence) = onFail()
        })
}

fun Activity.backup() {
    val json = JSONObject()
    val prefs = getSharedPreferences("textyar", Activity.MODE_PRIVATE)
    keys.forEach { json.put(it, prefs.getString(it, "[]")) }
    val file = File(cacheDir, "textyar_backup.json")
    file.writeText(json.toString())
    shareFile(file, "application/json")
}

fun Activity.restore(uri: Uri) {
    runCatching {
        val json = JSONObject(contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() })
        require(keys.any { json.has(it) })
        val prefs = getSharedPreferences("textyar", Activity.MODE_PRIVATE)
        keys.forEach { key ->
            val old = Store.list(this, key)
            prefs.edit().putString("import", json.optString(key, "[]")).commit()
            val merged = (old + Store.list(this, "import")).distinctBy { it.time to it.body }
            Store.save(this, key, merged)
        }
        prefs.edit().remove("import").apply()
    }.onSuccess { toast("بازیابی شد") }.onFailure { toast("فایل پشتیبان معتبر نیست") }
}
