package com.zenkit.clock.widget

import android.content.Context
import android.content.SharedPreferences

/** Stores each placed clock widget's configuration in app-private preferences. */
object ClockWidgetPrefs {
    private const val PREFS_NAME = "clock_widget_prefs"
    private const val KEY_PREFIX = "widget_"

    fun load(context: Context, widgetId: Int): ClockWidgetConfig =
        ClockWidgetConfigCodec.decode(preferences(context)?.getString(key(widgetId), null))

    fun save(context: Context, widgetId: Int, config: ClockWidgetConfig) {
        preferences(context)?.edit()?.putString(key(widgetId), ClockWidgetConfigCodec.encode(config))?.apply()
    }

    fun remove(context: Context, widgetId: Int) {
        preferences(context)?.edit()?.remove(key(widgetId))?.apply()
    }

    private fun preferences(context: Context): SharedPreferences? =
        runCatching { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }.getOrNull()

    private fun key(widgetId: Int): String = "$KEY_PREFIX$widgetId"
}
