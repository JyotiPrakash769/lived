package app.lived.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import app.lived.LivedApplication
import app.lived.R
import app.lived.data.Dates
import app.lived.data.Item
import app.lived.data.LivedData
import app.lived.data.Sections

/**
 * The board's "This weekend" sticky, on the home screen. Shuffle for another idea, or tick
 * it off right there; tapping the idea opens its page.
 */
class WeekendWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = render(context, manager, ids)

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SHUFFLE -> {
                prefs(context).edit().putInt(KEY_INDEX, prefs(context).getInt(KEY_INDEX, 0) + 1).apply()
                refresh(context)
            }
            ACTION_TICK -> {
                val id = intent.getStringExtra(EXTRA_ITEM) ?: return
                repo(context).update { Sections.setLived(it, id, true, Dates.today()) }
                // The repository change refreshes every widget (see LivedApplication).
            }
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        private const val ACTION_SHUFFLE = "app.lived.widget.SHUFFLE"
        private const val ACTION_TICK = "app.lived.widget.TICK"
        private const val EXTRA_ITEM = "item"
        private const val KEY_INDEX = "index"

        private fun repo(context: Context) = (context.applicationContext as LivedApplication).repository
        private fun prefs(context: Context) = context.getSharedPreferences("weekend_widget", Context.MODE_PRIVATE)

        fun candidates(data: LivedData): List<Item> =
            Sections.upNext(data.itemsOf(data.activeNotebookId)).ifEmpty { Sections.upNext(data.items) }

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WeekendWidget::class.java))
            if (ids.isNotEmpty()) render(context, manager, ids)
        }

        private fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val data = repo(context).state.value
            val list = candidates(data)
            val item = list.getOrNull(Math.floorMod(prefs(context).getInt(KEY_INDEX, 0), maxOf(1, list.size)))
            val views = RemoteViews(context.packageName, R.layout.widget_weekend)
            if (item == null) {
                views.setTextViewText(R.id.widget_title, "All lived. Write the next one down.")
                views.setViewVisibility(R.id.widget_tick, View.GONE)
                views.setViewVisibility(R.id.widget_shuffle, View.GONE)
                views.setOnClickPendingIntent(R.id.widget_title, DeepLink.pendingIntent(context, DeepLink.Page(data.activeNotebookId, null), 1))
            } else {
                views.setTextViewText(R.id.widget_title, item.title)
                views.setViewVisibility(R.id.widget_tick, View.VISIBLE)
                views.setViewVisibility(R.id.widget_shuffle, if (list.size > 1) View.VISIBLE else View.INVISIBLE)
                views.setOnClickPendingIntent(R.id.widget_title, DeepLink.pendingIntent(context, DeepLink.Page(item.notebookId, item.id), 1))
                views.setOnClickPendingIntent(R.id.widget_shuffle, broadcast(context, ACTION_SHUFFLE, null, 2))
                views.setOnClickPendingIntent(R.id.widget_tick, broadcast(context, ACTION_TICK, item.id, 3))
                views.setContentDescription(R.id.widget_tick, "Mark ${item.title} as lived")
            }
            manager.updateAppWidget(ids, views)
        }

        private fun broadcast(context: Context, action: String, itemId: String?, code: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context, code,
                Intent(context, WeekendWidget::class.java).setAction(action).putExtra(EXTRA_ITEM, itemId),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
