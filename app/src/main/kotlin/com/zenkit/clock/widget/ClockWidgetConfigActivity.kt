package com.zenkit.clock.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.RadioGroup
import android.widget.Switch
import com.zenkit.clock.R

/** Launches when a clock widget is placed or reconfigured from the launcher. */
class ClockWidgetConfigActivity : Activity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        appWidgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setContentView(R.layout.activity_widget_config)

        val styleGroup = findViewById<RadioGroup>(R.id.widget_config_style_group)
        val themeGroup = findViewById<RadioGroup>(R.id.widget_config_theme_group)
        val secondsSwitch = findViewById<Switch>(R.id.widget_config_seconds)
        val current = ClockWidgetPrefs.load(this, appWidgetId)

        styleGroup.check(
            if (current.style == WidgetClockStyle.ANALOG) {
                R.id.widget_config_style_analog
            } else {
                R.id.widget_config_style_digital
            },
        )
        themeGroup.check(
            when (current.theme) {
                WidgetTheme.SYSTEM -> R.id.widget_config_theme_system
                WidgetTheme.FOLLOW_APP -> R.id.widget_config_theme_follow_app
                WidgetTheme.LIGHT -> R.id.widget_config_theme_light
                WidgetTheme.DARK -> R.id.widget_config_theme_dark
            },
        )
        secondsSwitch.isChecked = current.showSeconds
        val syncSecondsSwitch = {
            secondsSwitch.isEnabled = styleGroup.checkedRadioButtonId == R.id.widget_config_style_digital
            secondsSwitch.alpha = if (secondsSwitch.isEnabled) 1f else 0.5f
        }
        syncSecondsSwitch()
        styleGroup.setOnCheckedChangeListener { _, _ -> syncSecondsSwitch() }

        findViewById<Button>(R.id.widget_config_cancel).setOnClickListener { finish() }
        findViewById<Button>(R.id.widget_config_done).setOnClickListener {
            val style = if (styleGroup.checkedRadioButtonId == R.id.widget_config_style_analog) {
                WidgetClockStyle.ANALOG
            } else {
                WidgetClockStyle.DIGITAL
            }
            val theme = when (themeGroup.checkedRadioButtonId) {
                R.id.widget_config_theme_follow_app -> WidgetTheme.FOLLOW_APP
                R.id.widget_config_theme_light -> WidgetTheme.LIGHT
                R.id.widget_config_theme_dark -> WidgetTheme.DARK
                else -> WidgetTheme.SYSTEM
            }
            ClockWidgetPrefs.save(
                this,
                appWidgetId,
                ClockWidgetConfig(
                    style = style,
                    theme = theme,
                    showSeconds = style == WidgetClockStyle.DIGITAL && secondsSwitch.isChecked,
                ),
            )
            ClockWidgetProvider.updateWidget(this, AppWidgetManager.getInstance(this), appWidgetId)
            setResult(
                RESULT_OK,
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
            )
            finish()
        }
    }
}
