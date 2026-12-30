package com.zenkit.clock.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenkit.clock.ClockApplication

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_FIRE_TIMER) return
        val app = context.applicationContext as? ClockApplication ?: return
        val timerId = intent.getLongExtra(EXTRA_TIMER_ID, -1L)
        val repository = app.container.repository
        val timers = repository.loadTimers()
        when (val outcome = TimerFiring.handle(timers, timerId, System.currentTimeMillis())) {
            TimerFireOutcome.Ignored -> Unit
            is TimerFireOutcome.ReArm -> {
                app.container.timerScheduler.schedule(outcome.timer.id, outcome.triggerAtMillis, outcome.timer.label)
            }

            is TimerFireOutcome.Finished -> {
                repository.saveTimers(outcome.timers)
                // Play sound + vibration from a foreground service so completion stays audible
                // even when POST_NOTIFICATIONS is denied; fall back to a notification if blocked.
                if (!TimerRingService.start(context, outcome.timer)) {
                    TimerNotifier.notifyFinished(context, outcome.timer)
                }
            }
        }
    }

    companion object {
        const val ACTION_FIRE_TIMER = "com.zenkit.clock.action.FIRE_TIMER"
        const val EXTRA_TIMER_ID = "extra_timer_id"
        const val EXTRA_LABEL = "extra_timer_label"
    }
}
