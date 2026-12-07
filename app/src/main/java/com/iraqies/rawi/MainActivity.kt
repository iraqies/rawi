package com.iraqies.rawi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iraqies.rawi.data.SettingsRepository
import com.iraqies.rawi.ui.RawiRoot
import com.iraqies.rawi.ui.theme.RawiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val container = (application as RawiApplication).container
            val settings by container.settings.settings.collectAsStateWithLifecycle(
                initialValue = SettingsRepository.Settings(),
            )
            val darkTheme = when (settings.theme) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            RawiTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor) {
                RawiRoot(container)
            }
        }
    }
}
