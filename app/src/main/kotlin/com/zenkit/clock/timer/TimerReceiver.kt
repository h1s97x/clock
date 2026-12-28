package com.zenkit.clock.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.domain.time.Countdown
import com.zenkit.clock.domain.time.CountdownState

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_FIRE_TIMER) return
        val app = context.applicationContext as? ClockApplication ?: return
        val timerId = intent.getLongExtra(EXTRA_TIMER_ID, -1L)
        val repository = app.container.repository
        val timers = repository.loadTimers()
        val timer = timers.firstOrNull { it.id == timerId } ?: return
        val state = timer.state
        if (state.status != CountdownState.Status.RUNNING) return
        val endAt = state.endAtMillis ?: return
        val now = System.currentTimeMillis()
        // Clock moved backwards: re-arm for the real remaining time instead of firing early.
        if (endAt > now + 1_000L) {
            app.container.timerScheduler.schedule(timer.id, endAt, timer.label)
            return
        }
        val finished = timer.copy(state = Countdown.finish(state))
        val updated = timers.map { if (it.id == timerId) finished else it }
        repository.saveTimers(updated)
        TimerNotifier.notifyFinished(context, finished)
    }

    companion object {
        const val ACTION_FIRE_TIMER = "com.zenkit.clock.action.FIRE_TIMER"
        const val EXTRA_TIMER_ID = "extra_timer_id"
        const val EXTRA_LABEL = "extra_timer_label"
    }
}
