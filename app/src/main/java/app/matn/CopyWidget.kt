package app.matn

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class CopyWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val tap = PendingIntent.getBroadcast(context, 0,
            Intent(context, CopyWidget::class.java).setAction("app.matn.CAPTURE"), PendingIntent.FLAG_IMMUTABLE)
        val views = RemoteViews(context.packageName, R.layout.widget)
        views.setOnClickPendingIntent(R.id.widget_button, tap)
        manager.updateAppWidget(ids, views)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == "app.matn.CAPTURE") {
            CaptureService.instance?.capture() ?: context.toast("اول سرویس دسترسی‌پذیری را روشن کنید")
        }
    }
}
