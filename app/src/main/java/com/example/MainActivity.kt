package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ThemePreferences
import com.example.firebase.configureAppCheck
import com.example.notifications.AstroNotificationHelper
import com.example.ui.HadronApp
import com.example.ui.theme.HadronTheme
import com.example.ui.theme.HadronThemeMode
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        // Ensure astronomical event notification channel is registered
        AstroNotificationHelper.ensureChannel(this)

        enableEdgeToEdge()

        setContent {
            val prefs = remember { ThemePreferences(applicationContext) }
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = HadronThemeMode.LIGHT)
            val scope = rememberCoroutineScope()

            HadronTheme(themeMode = themeMode) {
                HadronApp(
                    themeMode = themeMode,
                    onSelectTheme = { mode ->
                        scope.launch { prefs.setThemeMode(mode) }
                    }
                )
            }
        }
    }
}
