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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.zenkit.clock.navigation.ClockApp
import com.zenkit.clock.navigation.ClockTab
import com.zenkit.common.designsystem.ZenKitTheme

class MainActivity : ComponentActivity() {
    private var selectedTabOrdinal by mutableIntStateOf(ClockTab.CLOCK.ordinal)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        selectedTabOrdinal = savedInstanceState?.getInt(KEY_TAB, ClockTab.CLOCK.ordinal)
            ?: tabFromIntent(intent)
        setContent {
            ZenKitTheme(darkTheme = isSystemInDarkTheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    ClockApp(
                        selectedTab = ClockTab.entries.getOrElse(selectedTabOrdinal) { ClockTab.CLOCK },
                        onTabSelected = { selectedTabOrdinal = it.ordinal },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // A notification tap carries EXTRA_TAB to jump straight to the alarm tab.
        if (intent.hasExtra(EXTRA_TAB)) {
            selectedTabOrdinal = tabFromIntent(intent)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, selectedTabOrdinal)
    }

    private fun tabFromIntent(intent: Intent?): Int {
        val fallback = ClockTab.CLOCK.ordinal
        val raw = intent?.getIntExtra(EXTRA_TAB, fallback) ?: fallback
        return raw.coerceIn(0, ClockTab.entries.size - 1)
    }

    companion object {
        const val EXTRA_TAB = "extra_tab"
        private const val KEY_TAB = "key_selected_tab"
    }
}
