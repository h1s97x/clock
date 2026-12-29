package com.zenkit.clock.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.zenkit.clock.MainActivity
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.RingAlert

class AndroidAlarmScheduler(context: Context) : AlarmScheduler {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun schedule(alarm: Alarm, triggerAtMillis: Long) {
        setRingAlarm(triggerAtMillis, ringPendingIntent(alarm.id), showPendingIntent(alarm.id))
    }

    override fun cancel(alarm: Alarm) {
        alarmManager.cancel(ringPendingIntent(alarm.id))
        alarmManager.cancel(upcomingPendingIntent(alarm.id))
        alarmManager.cancel(snoozePendingIntent(alarm.id))
    }

    override fun scheduleUpcoming(alarm: Alarm, triggerAtMillis: Long) {
        setAlarm(triggerAtMillis, upcomingPendingIntent(alarm.id))
    }

    override fun cancelUpcoming(alarm: Alarm) {
        alarmManager.cancel(upcomingPendingIntent(alarm.id))
    }

    override fun scheduleSnooze(alert: RingAlert, triggerAtMillis: Long) {
        setRingAlarm(triggerAtMillis, snoozePendingIntent(alert), showPendingIntent(alert.alarmId))
    }

    override fun cancelSnooze(alarmId: Long) {
        alarmManager.cancel(snoozePendingIntent(alarmId))
    }

    /**
     * Alarm rings use [AlarmManager.setAlarmClock] so the system treats them as user-visible alarms
     * (exempt from Doze, shown in the status bar, allowed to start the foreground ring service).
     * Without the exact-alarm permission it degrades to [AlarmManager.setAndAllowWhileIdle].
     */
    private fun setRingAlarm(triggerAtMillis: Long, operation: PendingIntent, showIntent: PendingIntent) {
        val canScheduleExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canScheduleExact) {
            try {
                alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent), operation)
                return
            } catch (_: SecurityException) {
                // Permission revoked between the check and the call; fall through to allow-while-idle.
            }
        }
        setAlarm(triggerAtMillis, operation)
    }

    private fun setAlarm(triggerAtMillis: Long, operation: PendingIntent) {
        val canScheduleExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        try {
            if (canScheduleExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
        }
    }

    private fun showPendingIntent(alarmId: Long): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_ALARM)
        }
        return PendingIntent.getActivity(
            appContext,
            SHOW_REQUEST_OFFSET + alarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ringPendingIntent(alarmId: Long): PendingIntent {
        val intent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE_ALARM
            data = Uri.parse("zenkitclock://alarm/$alarmId/ring")
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
        }
        return PendingIntent.getBroadcast(
            appContext,
            alarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun upcomingPendingIntent(alarmId: Long): PendingIntent {
        val intent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_UPCOMING_ALARM
            data = Uri.parse("zenkitclock://alarm/$alarmId/upcoming")
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
        }
        return PendingIntent.getBroadcast(
            appContext,
            alarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun snoozePendingIntent(alert: RingAlert): PendingIntent {
        val intent = RingAlertExtras.toSnoozeIntent(appContext, alert)
        return PendingIntent.getBroadcast(
            appContext,
            alert.alarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun snoozePendingIntent(alarmId: Long): PendingIntent {
        val intent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE_SNOOZE
            data = Uri.parse("zenkitclock://alarm/$alarmId/snooze")
        }
        return PendingIntent.getBroadcast(
            appContext,
            alarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val SHOW_REQUEST_OFFSET = 0x5100
    }
}
