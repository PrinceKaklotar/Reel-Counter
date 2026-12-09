package com.prince.reelcounter

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.prince.reelcounter.ui.navigation.ReelCounterApp
import com.prince.reelcounter.ui.theme.ReelCounterTheme

/**
 * Single-activity host for the ReelCounter Compose UI.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            ReelCounterTheme {
                ReelCounterApp()
            }
        }
    }
}
