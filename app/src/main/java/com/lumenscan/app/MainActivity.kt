package com.lumenscan.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import com.lumenscan.app.data.prefs.AppSettings
import com.lumenscan.app.ui.LumenRoot
import com.lumenscan.app.ui.theme.LumenTheme

/**
 * APP-001 … APP-019: single activity, edge-to-edge, appearance read from DataStore so a theme change
 * recomposes the whole tree without recreating the activity (UI-019, APP-013).
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as LumenApplication).container

        setContent {
            val settings by container.settings.settings.collectAsState(initial = AppSettings())

            LumenTheme(appearance = settings.appearance) {
                val dark = LumenTheme.palette.isDark
                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !dark
                    controller.isAppearanceLightNavigationBars = !dark
                }
                LumenRoot(container = container, settings = settings)
            }
        }
    }
}
