package com.prod.contentnews.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.prod.contentnews.MainActivity
import com.prod.contentnews.R
import com.prod.contentnews.core.model.DAILY_RITUAL_GOAL

/**
 * Home-screen Daily Spark / Mind Fuel progress glance.
 * Updated from [DailySparkWidgetUpdater] whenever learned progress changes.
 */
class DailySparkWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val snapshot = DailySparkWidgetStore.read(context)
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context, snapshot))
        }
    }

    companion object {
        fun buildViews(context: Context, snapshot: DailySparkSnapshot): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_daily_spark)
            val learned = snapshot.learnedToday.coerceIn(0, DAILY_RITUAL_GOAL)
            val progress = if (learned >= DAILY_RITUAL_GOAL) {
                "Done · $DAILY_RITUAL_GOAL/$DAILY_RITUAL_GOAL"
            } else {
                "$learned/$DAILY_RITUAL_GOAL learned"
            }
            val streakLine = when {
                snapshot.streakDays > 0 ->
                    if (snapshot.streakDays == 1) "1-day streak" else "${snapshot.streakDays}-day streak"
                else -> "Start your streak"
            }
            views.setTextViewText(R.id.widget_title, "Mind Fuel")
            views.setTextViewText(R.id.widget_progress, progress)
            views.setTextViewText(
                R.id.widget_cta,
                snapshot.teaser?.takeIf { it.isNotBlank() } ?: streakLine,
            )

            val open = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_MIND_FUEL, true)
            }
            val pending = PendingIntent.getActivity(
                context,
                0,
                open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            return views
        }

        const val EXTRA_OPEN_MIND_FUEL = "com.prod.contentnews.OPEN_MIND_FUEL"
    }
}

data class DailySparkSnapshot(
    val learnedToday: Int = 0,
    val streakDays: Int = 0,
    val teaser: String? = null,
)

object DailySparkWidgetStore {
    private const val PREFS = "daily_spark_widget"
    private const val KEY_LEARNED = "learned_today"
    private const val KEY_STREAK = "streak_days"
    private const val KEY_TEASER = "teaser"

    fun read(context: Context): DailySparkSnapshot {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return DailySparkSnapshot(
            learnedToday = prefs.getInt(KEY_LEARNED, 0),
            streakDays = prefs.getInt(KEY_STREAK, 0),
            teaser = prefs.getString(KEY_TEASER, null),
        )
    }

    fun write(context: Context, snapshot: DailySparkSnapshot) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_LEARNED, snapshot.learnedToday)
            .putInt(KEY_STREAK, snapshot.streakDays)
            .putString(KEY_TEASER, snapshot.teaser)
            .apply()
    }
}

object DailySparkWidgetUpdater {
    fun publish(context: Context, learnedToday: Int, streakDays: Int, teaser: String? = null) {
        val appContext = context.applicationContext
        DailySparkWidgetStore.write(
            appContext,
            DailySparkSnapshot(
                learnedToday = learnedToday,
                streakDays = streakDays,
                teaser = teaser,
            ),
        )
        val manager = AppWidgetManager.getInstance(appContext)
        val component = ComponentName(appContext, DailySparkWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isEmpty()) return
        val views = DailySparkWidgetProvider.buildViews(
            appContext,
            DailySparkWidgetStore.read(appContext),
        )
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }
}
