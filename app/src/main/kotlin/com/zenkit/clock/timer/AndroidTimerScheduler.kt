package com.zenkit.clock.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

class AndroidTimerScheduler(context: Context) : TimerScheduler {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun schedule(timerId: Long, triggerAtMillis: Long, label: String) {
        val operation = pendingIntent(timerId, label)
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

    override fun cancel(timerId: Long) {
        alarmManager.cancel(pendingIntent(timerId, null))
    }

    private fun pendingIntent(timerId: Long, label: String?): PendingIntent {
        val intent = Intent(appContext, TimerReceiver::class.java).apply {
            action = TimerReceiver.ACTION_FIRE_TIMER
            data = Uri.parse("zenkitclock://timer/$timerId")
            putExtra(TimerReceiver.EXTRA_TIMER_ID, timerId)
            if (label != null) putExtra(TimerReceiver.EXTRA_LABEL, label)
        }
        return PendingIntent.getBroadcast(
            appContext,
            (timerId and 0x7FFFFFFF).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
