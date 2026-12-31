package com.zenkit.clock.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.widget.RemoteViews
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.MainActivity
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.ThemeMode
import java.time.Instant
import java.time.ZoneId

/**
 * Home screen clock widget: digital (TextClock, optional seconds) or an analog face rendered
 * into a bitmap, with configurable style and theme. Tapping opens the app on the world clock tab.
 */
class ClockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> updateWidget(context, appWidgetManager, id) }
        scheduleNextRefresh(context)
    }

    override fun onEnabled(context: Context) {
        refreshAll(context)
    }

    override fun onDisabled(context: Context) {
        cancelRefresh(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { id -> ClockWidgetPrefs.remove(context, id) }
        scheduleNextRefresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            -> refreshAll(context)
        }
    }

    private fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
        if (ids.isEmpty()) {
            cancelRefresh(context)
            return
        }
        ids.forEach { id -> updateWidget(context, manager, id) }
        scheduleNextRefresh(context)
    }

    /** Schedules the next refresh: every minute while any analog widget is placed, otherwise at midnight. */
    private fun scheduleNextRefresh(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
        if (ids.isEmpty()) {
            cancelRefresh(context)
            return
        }
        val needsMinuteTick = ids.any { ClockWidgetPrefs.load(context, it).style == WidgetClockStyle.ANALOG }
        val zone = ZoneId.systemDefault()
        val zonedNow = Instant.ofEpochMilli(System.currentTimeMillis()).atZone(zone)
        val next = if (needsMinuteTick) {
            zonedNow.withSecond(0).withNano(0).plusMinutes(1).toInstant().toEpochMilli() + 300L
        } else {
            zonedNow.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + 300L
        }
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        runCatching { alarmManager.set(AlarmManager.RTC, next, refreshPendingIntent(context)) }
    }

    private fun cancelRefresh(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(refreshPendingIntent(context))
    }

    private fun refreshPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ClockWidgetProvider::class.java).setAction(ACTION_REFRESH)
        return PendingIntent.getBroadcast(
            context,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_REFRESH = "com.zenkit.clock.action.REFRESH_CLOCK_WIDGET"

        /** Asks all placed clock widgets to re-read configuration, the date and the next alarm. */
        fun requestRefresh(context: Context) {
            val intent = Intent(context, ClockWidgetProvider::class.java).setAction(ACTION_REFRESH)
            runCatching { context.sendBroadcast(intent) }
        }

        /** Renders a single placed clock widget from its saved configuration. */
        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val config = ClockWidgetPrefs.load(context, widgetId)
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val container = (context.applicationContext as? ClockApplication)?.container
            val appTheme = container?.repository?.loadSettings()?.themeMode ?: ThemeMode.SYSTEM
            val dark = WidgetTheme.resolveDark(config.theme, isSystemDark(context), appTheme)
            val nextTrigger = container?.let {
                ClockWidgetText.nextAlarmTrigger(it.repository.loadAlarms(), now)
            }
            val layout = when {
                config.style == WidgetClockStyle.ANALOG -> R.layout.widget_clock_analog
                config.showSeconds -> R.layout.widget_clock_seconds
                else -> R.layout.widget_clock
            }
            val views = RemoteViews(context.packageName, layout).apply {
                setInt(
                    R.id.widget_root,
                    "setBackgroundResource",
                    if (dark) R.drawable.widget_clock_background_dark else R.drawable.widget_clock_background_light,
                )
                setTextViewText(
                    R.id.widget_date,
                    ClockWidgetText.dateLine(Instant.ofEpochMilli(now).atZone(zone).toLocalDate()),
                )
                setTextColor(R.id.widget_date, context.getColor(secondaryColorRes(dark)))
                setTextViewText(R.id.widget_next_alarm, ClockWidgetText.nextAlarmLine(nextTrigger, now, zone))
                setTextColor(R.id.widget_next_alarm, context.getColor(accentColorRes(dark)))
                setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context))
            }
            if (config.style == WidgetClockStyle.ANALOG) {
                val sizePx = (context.resources.displayMetrics.density * ANALOG_SIZE_DP).toInt().coerceAtLeast(96)
                val bitmap = AnalogClockRenderer.render(
                    sizePx = sizePx,
                    hands = ClockWidgetText.clockHands(now, zone),
                    handColor = context.getColor(primaryColorRes(dark)),
                    tickColor = context.getColor(secondaryColorRes(dark)),
                    accentColor = context.getColor(accentColorRes(dark)),
                    ringColor = context.getColor(strokeColorRes(dark)),
                    drawSeconds = false,
                )
                views.setImageViewBitmap(R.id.widget_analog, bitmap)
            } else {
                views.setTextColor(R.id.widget_time, context.getColor(primaryColorRes(dark)))
            }
            manager.updateAppWidget(widgetId, views)
        }

        private const val ANALOG_SIZE_DP = 122f

        private fun isSystemDark(context: Context): Boolean =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES

        private fun primaryColorRes(dark: Boolean): Int =
            if (dark) R.color.widget_clock_text_primary_dark else R.color.widget_clock_text_primary_light

        private fun secondaryColorRes(dark: Boolean): Int =
            if (dark) R.color.widget_clock_text_secondary_dark else R.color.widget_clock_text_secondary_light

        private fun accentColorRes(dark: Boolean): Int =
            if (dark) R.color.widget_clock_accent_dark else R.color.widget_clock_accent_light

        private fun strokeColorRes(dark: Boolean): Int =
            if (dark) R.color.widget_clock_stroke_dark else R.color.widget_clock_stroke_light

        private fun openAppPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_LAUNCHER)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_WORLD)
            }
            return PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
