package app.matn

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.TileService
import android.view.Display
import android.view.accessibility.AccessibilityEvent

class CaptureService : AccessibilityService() {
    companion object {
        var instance: CaptureService? = null
        var shot: Bitmap? = null
        var screenText = ""
    }

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    fun capture() {
        performGlobalAction(
            if (android.os.Build.VERSION.SDK_INT >= 31)
                GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE
            else GLOBAL_ACTION_BACK
        )
        Handler(Looper.getMainLooper()).postDelayed({
            val found = mutableListOf<String>()
            fun walk(n: android.view.accessibility.AccessibilityNodeInfo?) {
                if (n == null || n.isPassword) return
                if (n.isVisibleToUser) (n.text ?: n.contentDescription)?.toString()?.takeIf { it.isNotBlank() }?.let { found.add(it) }
                for (i in 0 until n.childCount) walk(n.getChild(i))
            }
            screenText = runCatching { walk(rootInActiveWindow); found.joinToString("\n") }.getOrDefault("")
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                override fun onSuccess(result: ScreenshotResult) {
                    try {
                        val hw = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace) ?: return
                        shot = hw.copy(Bitmap.Config.ARGB_8888, false)
                        hw.recycle()
                        result.hardwareBuffer.close()
                        startActivity(Intent(this@CaptureService, ScanActivity::class.java)
                            .putExtra("screen", true)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                    } catch (_: Exception) {
                        toast("خطا در تصویر صفحه")
                    }
                }
                override fun onFailure(errorCode: Int) {
                    toast("گرفتن تصویر ممکن نشد")
                }
            })
        }, 450)
    }
}

class CopyTile : TileService() {
    override fun onClick() {
        CaptureService.instance?.capture()
            ?: toast("اول سرویس تێکستیار را در دسترسی‌پذیری روشن کنید")
    }
}
