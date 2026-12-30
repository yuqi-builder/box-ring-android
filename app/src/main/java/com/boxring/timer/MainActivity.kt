package com.boxring.timer

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.boxring.timer.ui.BoxRingViewModel
import com.boxring.timer.ui.stage.MainStageScreen
import com.boxring.timer.ui.theme.RingTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: BoxRingViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )

        val app = application as BoxRingApplication

        // Keep screen on strictly while active & unpaused (or within 60s pause grace),
        // releasing automatically on READY, COMPLETE, or paused > 60s per PRD §4.3.6.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    app.timerEngine.state.collect {
                        syncKeepScreenOn(app.timerEngine.isKeepScreenOnRequired())
                    }
                }
                launch {
                    while (isActive) {
                        delay(5_000L)
                        syncKeepScreenOn(app.timerEngine.isKeepScreenOnRequired())
                    }
                }
            }
        }

        val colorScheme = lightColorScheme(
            primary = RingTokens.Colors.ObsidianBottom,
            onPrimary = RingTokens.Colors.OnDark,
            background = RingTokens.Colors.CanvasLight,
            surface = RingTokens.Colors.HeroCardSurface,
            onBackground = RingTokens.Colors.InkPrimary,
            onSurface = RingTokens.Colors.InkPrimary,
        )

        setContent {
            MaterialTheme(colorScheme = colorScheme) {
                MainStageScreen(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as BoxRingApplication
        app.timerEngine.tick()
        syncKeepScreenOn(app.timerEngine.isKeepScreenOnRequired())
    }

    private fun syncKeepScreenOn(keepOn: Boolean) {
        if (keepOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}
