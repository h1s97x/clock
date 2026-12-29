package com.zenkit.clock

import android.content.Context
import com.zenkit.clock.alarm.AlarmScheduler
import com.zenkit.clock.alarm.AndroidAlarmScheduler
import com.zenkit.clock.alarm.CustomRingtoneStore
import com.zenkit.clock.data.AndroidTimeSource
import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.data.SharedPreferencesStore
import com.zenkit.clock.domain.time.TimeSource
import com.zenkit.clock.timer.AndroidTimerScheduler
import com.zenkit.clock.timer.TimerScheduler
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val timeSource: TimeSource = AndroidTimeSource()

    val repository: ClockRepository = ClockRepository(
        SharedPreferencesStore(
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        ),
    )

    val customRingtoneStore: CustomRingtoneStore = CustomRingtoneStore(File(appContext.filesDir, "ringtones"))

    val alarmScheduler: AlarmScheduler = AndroidAlarmScheduler(appContext)

    val timerScheduler: TimerScheduler = AndroidTimerScheduler(appContext)

    private companion object {
        const val PREFS_NAME = "zenkit_clock"
    }
}
