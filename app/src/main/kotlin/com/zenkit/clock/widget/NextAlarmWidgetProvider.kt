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
import com.zenkit.clock.domain.time.TimeFormat
import java.time.Instant
import java.time.ZoneId

/**
 * Next alarm widget: shows the earliest enabled alarm with its time, day and a countdown.
 * Tapping opens the app on the alarm tab; refreshes every minute while an alarm is scheduled.
 */
class NextAlarmWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val snapshot = loadSnapshot(context)
        appWidgetIds.forEach { id -> render(context, appWidgetManager, id, snapshot) }
        scheduleNext(context, snapshot.nextAlarm)
    }

    override fun onEnabled(context: Context) {
        refreshAll(context)
    }

    override fun onDisabled(context: Context) {
        cancelRefresh(context)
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
        val ids = manager.getAppWidgetIds(ComponentName(context, NextAlarmWidgetProvider::class.java))
        if (ids.isEmpty()) {
            cancelRefresh(context)
            return
        }
        val snapshot = loadSnapshot(context)
        ids.forEach { id -> render(context, manager, id, snapshot) }
        scheduleNext(context, snapshot.nextAlarm)
    }

    private fun loadSnapshot(context: Context): Snapshot {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val container = (context.applicationContext as? ClockApplication)?.container
        val alarms = container?.repository?.loadAlarms().orEmpty()
        val appTheme = container?.repository?.loadSettings()?.themeMode ?: ThemeMode.SYSTEM
        val dark = WidgetTheme.resolveDark(WidgetTheme.FOLLOW_APP, isSystemDark(context), appTheme)
        return Snapshot(now, zone, dark, ClockWidgetText.nextAlarmInfo(alarms, now, zone))
    }

    private fun render(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int,
        snapshot: Snapshot,
    ) {
        val info = snapshot.nextAlarm
        val dark = snapshot.dark
        val primary = context.getColor(if (dark) R.color.widget_clock_text_primary_dark else R.color.widget_clock_text_primary_light)
        val secondary = context.getColor(if (dark) R.color.widget_clock_text_secondary_dark else R.color.widget_clock_text_secondary_light)
        val accent = context.getColor(if (dark) R.color.widget_clock_accent_dark else R.color.widget_clock_accent_light)
        val timeText = info?.let { TimeFormat.formatHourMinute(it.triggerAtMillis, snapshot.zone.id) } ?: "—"
        val dayText = if (info == null) {
            context.getString(R.string.widget_alarm_empty)
        } else {
            ClockWidgetText.alarmDayLine(info.triggerAtMillis, snapshot.now, snapshot.zone, info.label)
        }
        val countdownText = info?.let { ClockWidgetText.countdownLine(it.triggerAtMillis, snapshot.now) }.orEmpty()
        val views = RemoteViews(context.packageName, R.layout.widget_next_alarm).apply {
            setInt(
                R.id.widget_root,
                "setBackgroundResource",
                if (dark) R.drawable.widget_clock_background_dark else R.drawable.widget_clock_background_light,
            )
            setTextViewText(R.id.widget_alarm_title, context.getString(R.string.widget_alarm_title))
            setTextColor(R.id.widget_alarm_title, secondary)
            setTextViewText(R.id.widget_alarm_time, timeText)
            setTextColor(R.id.widget_alarm_time, primary)
            setTextViewText(R.id.widget_alarm_day, dayText)
            setTextColor(R.id.widget_alarm_day, secondary)
            setTextViewText(R.id.widget_alarm_countdown, countdownText)
            setTextColor(R.id.widget_alarm_countdown, accent)
            setOnClickPendingIntent(R.id.widget_root, openAlarmPendingIntent(context))
        }
        manager.updateAppWidget(widgetId, views)
    }

    /** Refreshes at the next minute boundary so the countdown stays fresh; cancels when no alarm is set. */
    private fun scheduleNext(context: Context, nextAlarm: NextAlarmInfo?) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        if (nextAlarm == null) {
            alarmManager.cancel(refreshPendingIntent(context))
            return
        }
        val zone = ZoneId.systemDefault()
        val nextMinute = Instant.ofEpochMilli(System.currentTimeMillis())
            .atZone(zone)
            .withSecond(0)
            .withNano(0)
            .plusMinutes(1)
            .toInstant()
            .toEpochMilli() + 300L
        runCatching { alarmManager.set(AlarmManager.RTC, nextMinute, refreshPendingIntent(context)) }
    }

    private fun cancelRefresh(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(refreshPendingIntent(context))
    }

    private fun refreshPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, NextAlarmWidgetProvider::class.java).setAction(ACTION_REFRESH)
        return PendingIntent.getBroadcast(
            context,
            2,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private data class Snapshot(
        val now: Long,
        val zone: ZoneId,
        val dark: Boolean,
        val nextAlarm: NextAlarmInfo?,
    )

    private fun isSystemDark(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun openAlarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_ALARM)
        }
        return PendingIntent.getActivity(
            context,
            2,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_REFRESH = "com.zenkit.clock.action.REFRESH_NEXT_ALARM_WIDGET"

        /** Asks all placed next alarm widgets to re-read alarms, settings and the countdown. */
        fun requestRefresh(context: Context) {
            val intent = Intent(context, NextAlarmWidgetProvider::class.java).setAction(ACTION_REFRESH)
            runCatching { context.sendBroadcast(intent) }
        }
    }
}
