package ir.rakhsh.dl.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import ir.rakhsh.dl.MainActivity
import ir.rakhsh.dl.R
import ir.rakhsh.dl.RakhshApp
import ir.rakhsh.dl.util.formatSpeed
import ir.rakhsh.dl.util.ltr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * A small status tile for the home screen: how many files are moving and how fast.
 *
 * It reads the same live flow the UI uses, so it never needs a separate sync path.
 */
class RakhshWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id -> render(context, appWidgetManager, id) }
        observe(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        observe(context)
    }

    companion object {
        private var observing = false

        private fun render(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_rakhsh)

            views.setOnClickPendingIntent(R.id.widget_root, openApp(context))

            val container = (context.applicationContext as? RakhshApp)?.container
            val live = container?.manager?.live?.value.orEmpty()

            val active = live.size
            val speed = live.values.sumOf { it.speedBps }
            val downloaded = live.values.sumOf { it.downloaded }
            val total = live.values.sumOf { it.total.coerceAtLeast(0) }

            views.setTextViewText(R.id.widget_title, context.getString(R.string.app_name))
            views.setTextViewText(
                R.id.widget_status,
                when {
                    active == 0 -> context.getString(R.string.widget_idle)
                    else -> context.getString(R.string.widget_active, active, ltr(formatSpeed(speed)))
                },
            )

            val percent = if (total > 0) (downloaded * 100 / total).toInt().coerceIn(0, 100) else 0
            views.setProgressBar(R.id.widget_progress, 100, percent, active == 0 || total <= 0)

            manager.updateAppWidget(widgetId, views)
        }

        private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        /** One collector for all widget instances, started the first time a widget appears. */
        private fun observe(context: Context) {
            if (observing) return
            val app = context.applicationContext as? RakhshApp ?: return
            observing = true

            CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
                combine(app.container.manager.live, app.container.manager.pausedAll) { _, _ -> Unit }
                    .collect { refreshAll(app) }
            }
        }

        private fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, RakhshWidgetProvider::class.java),
            )
            ids.forEach { id -> render(context, manager, id) }
        }
    }
}
