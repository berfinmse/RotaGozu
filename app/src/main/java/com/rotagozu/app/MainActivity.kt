package com.rotagozu.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotagozu.app.ui.components.LoadingScreen
import com.rotagozu.app.ui.navigation.RotaGozuNavigation
import com.rotagozu.app.ui.theme.RotaGozuTheme

/** Tek Activity; bütün ekranlar Compose ile çizilir. */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsFlow = (application as RotaGozuApp).container.settingsRepository.settings
        setContent {
            RotaGozuTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = null)
                    when (val loaded = settings) {
                        null -> LoadingScreen()
                        else -> RotaGozuNavigation(loaded.onboardingCompleted)
                    }
                }
            }
        }
    }
}
