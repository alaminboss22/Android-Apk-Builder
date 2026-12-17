package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.configureAppCheck
import com.example.data.local.AppPreferences
import com.example.di.AppContainer
import com.example.ui.navigation.MatrixApp
import com.example.ui.theme.AiMatrixTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        val container = AppContainer(applicationContext)

        setContent {
            val prefs by remember(container) {
                container.preferencesRepository.preferencesFlow
            }.collectAsStateWithLifecycle(initialValue = AppPreferences())

            AiMatrixTheme(themeMode = prefs.themeMode) {
                MatrixApp(container = container)
            }
        }
    }
}
