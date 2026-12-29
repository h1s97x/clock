package com.zenkit.clock.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.MainActivity
import com.zenkit.clock.R
import java.time.Instant
import java.time.ZoneId

/**
 * Home screen clock widget: a system [android.widget.TextClock] for the live time,
 * plus the current date and the next enabled alarm. Tapping opens the app on the world clock tab.
 */
class ClockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> updateWidget(context, appWidgetManager, id) }
        scheduleMidnightRefresh(context)
    }

    override fun onEnabled(context: Context) {
        refreshAll(context)
    }

    override fun onDisabled(context: Context) {
        cancelMidnightRefresh(context)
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
            cancelMidnightRefresh(context)
            return
        }
        ids.forEach { id -> updateWidget(context, manager, id) }
        scheduleMidnightRefresh(context)
    }

    private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val container = (context.applicationContext as? ClockApplication)?.container
        val nextTrigger = container?.let {
            ClockWidgetText.nextAlarmTrigger(it.repository.loadAlarms(), now)
        }
        val views = RemoteViews(context.packageName, R.layout.widget_clock).apply {
            setTextViewText(
                R.id.widget_date,
                ClockWidgetText.dateLine(Instant.ofEpochMilli(now).atZone(zone).toLocalDate()),
            )
            setTextViewText(R.id.widget_next_alarm, ClockWidgetText.nextAlarmLine(nextTrigger, now, zone))
            setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent(context))
        }
        manager.updateAppWidget(widgetId, views)
    }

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

    private fun refreshPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ClockWidgetProvider::class.java).setAction(ACTION_REFRESH)
        return PendingIntent.getBroadcast(
            context,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** Schedules an inexact refresh just after the next local midnight so the date line rolls over promptly. */
    private fun scheduleMidnightRefresh(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val zone = ZoneId.systemDefault()
        val nextMidnight = Instant.ofEpochMilli(System.currentTimeMillis())
            .atZone(zone)
            .toLocalDate()
            .plusDays(1)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
        runCatching {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, nextMidnight, refreshPendingIntent(context))
        }
    }

    private fun cancelMidnightRefresh(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(refreshPendingIntent(context))
    }

    companion object {
        const val ACTION_REFRESH = "com.zenkit.clock.action.REFRESH_CLOCK_WIDGET"

        /** Asks all placed clock widgets to re-read the date and next alarm immediately. */
        fun requestRefresh(context: Context) {
            val intent = Intent(context, ClockWidgetProvider::class.java).setAction(ACTION_REFRESH)
            runCatching { context.sendBroadcast(intent) }
        }
    }
}
