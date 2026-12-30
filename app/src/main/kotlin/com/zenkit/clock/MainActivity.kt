package com.zenkit.clock

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.zenkit.clock.domain.time.FontScale
import com.zenkit.clock.domain.time.ThemeMode
import com.zenkit.clock.navigation.ClockApp
import com.zenkit.clock.navigation.ClockTab
import com.zenkit.clock.ui.theme.ClockTheme

class MainActivity : ComponentActivity() {
    private var selectedTabOrdinal by mutableIntStateOf(ClockTab.ALARM.ordinal)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        selectedTabOrdinal = savedInstanceState?.getInt(KEY_TAB, ClockTab.ALARM.ordinal)
            ?: tabFromIntent(intent)
        val repository = (application as ClockApplication).container.repository
        setContent {
            val settings by repository.settings.collectAsState()
            val baseDensity = LocalDensity.current
            val fontScale = FontScale.resolve(settings.fontScale, baseDensity.fontScale)
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale),
            ) {
                ClockTheme(
                    darkTheme = darkTheme,
                    dynamicColor = settings.dynamicColor,
                    pureBlack = settings.pureBlack,
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        ClockApp(
                            selectedTab = ClockTab.entries.getOrElse(selectedTabOrdinal) { ClockTab.ALARM },
                            onTabSelected = { selectedTabOrdinal = it.ordinal },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // A notification tap carries EXTRA_TAB to jump straight to the matching tab.
        if (intent.hasExtra(EXTRA_TAB)) {
            selectedTabOrdinal = tabFromIntent(intent)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, selectedTabOrdinal)
    }

    private fun tabFromIntent(intent: Intent?): Int {
        val fallback = ClockTab.ALARM.ordinal
        val raw = intent?.getIntExtra(EXTRA_TAB, fallback) ?: fallback
        return raw.coerceIn(0, ClockTab.entries.size - 1)
    }

    companion object {
        const val EXTRA_TAB = "extra_tab"
        const val TAB_ALARM = 0
        const val TAB_WORLD = 1
        const val TAB_STOPWATCH = 2
        const val TAB_TIMER = 3
        private const val KEY_TAB = "key_selected_tab"
    }
}
