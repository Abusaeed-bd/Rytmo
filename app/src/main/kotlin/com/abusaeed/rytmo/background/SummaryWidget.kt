package com.abusaeed.rytmo.background

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.abusaeed.rytmo.Language
import com.abusaeed.rytmo.MainActivity
import com.abusaeed.rytmo.R
import com.abusaeed.rytmo.data.RytmoDatabase
import com.abusaeed.rytmo.data.Accent
import com.abusaeed.rytmo.data.Settings
import com.abusaeed.rytmo.ui.lookOf
import com.abusaeed.rytmo.data.toDomain
import com.abusaeed.rytmo.domain.Recovery
import com.abusaeed.rytmo.domain.RecoveryScore
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Today's Recovery, sleep and Load on the home screen. Shows nothing while app lock is on. */
class SummaryWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                draw(context, manager, ids)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        suspend fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, SummaryWidget::class.java))
            if (ids.isNotEmpty()) draw(context, manager, ids)
        }

        private suspend fun draw(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val words = Language.wrap(context)
            val settings = Settings(context)
            val today = LocalDate.now()
            val days = if (settings.appLock) emptyList() else
                RytmoDatabase.get(context).days().all().map { it.toDomain() }
            val day = days.firstOrNull { it.date == today }
            val recovery = RecoveryScore.compute(today, days, settings.sleepNeedMin)

            val views = RemoteViews(context.packageName, R.layout.widget_summary)
            val locale = words.resources.configuration.locales[0]
            views.setTextViewText(
                R.id.widget_title,
                if (settings.appLock) words.getString(R.string.widget_locked)
                else "Abeat Insight · " + DateTimeFormatter.ofPattern("d MMM", locale).format(today),
            )
            views.setTextViewText(R.id.widget_recovery, (recovery as? Recovery.Ready)?.score?.toString() ?: "—")
            views.setTextViewText(R.id.widget_recovery_label, words.getString(R.string.recovery))
            views.setTextViewText(R.id.widget_sleep, day?.asleepMin?.let { "%d:%02d".format(Locale.ENGLISH, it / 60, it % 60) } ?: "—")
            views.setTextViewText(R.id.widget_sleep_label, words.getString(R.string.sleep))
            views.setTextViewText(R.id.widget_load, day?.load?.let { "%.1f".format(Locale.ENGLISH, it) } ?: "—")
            views.setTextViewText(R.id.widget_load_label, words.getString(R.string.load_word))
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE),
            )
            // The widget wears the chosen colour, always in its dark form.
            val tones = lookOf(settings.accent).night
            views.setInt(
                R.id.widget_root, "setBackgroundResource",
                when (settings.accent) {
                    Accent.GREEN -> R.drawable.widget_bg_green
                    Accent.OCEAN -> R.drawable.widget_bg_ocean
                    Accent.PLUM -> R.drawable.widget_bg_plum
                    Accent.SUNSET -> R.drawable.widget_bg_sunset
                    Accent.ROSE -> R.drawable.widget_bg_rose
                    Accent.GRAPHITE -> R.drawable.widget_bg_graphite
                },
            )
            views.setTextColor(R.id.widget_recovery, tones.brand.toInt())
            views.setTextColor(R.id.widget_sleep, tones.sleep.toInt())
            listOf(R.id.widget_recovery_label, R.id.widget_sleep_label, R.id.widget_load_label)
                .forEach { views.setTextColor(it, tones.muted.toInt()) }
            manager.updateAppWidget(ids, views)
        }
    }
}
