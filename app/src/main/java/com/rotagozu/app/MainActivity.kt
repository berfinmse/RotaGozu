package com.rotagozu.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotagozu.app.domain.model.ThemeMode
import com.rotagozu.app.ui.components.LoadingScreen
import com.rotagozu.app.ui.navigation.RotaGozuNavigation
import com.rotagozu.app.ui.theme.RotaGozuTheme

/** Tek Activity; bütün ekranlar Compose ile çizilir. */
class MainActivity : ComponentActivity() {

    /** "Burada ne vardı?" bildirimine dokunulduysa, henüz açılmamış noktanın kimliği. */
    private var reportPointId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Ekran döndüğünde aynı bildirim ikinci kez işlenmesin.
        if (savedInstanceState == null) handleIntent(intent)
        val container = (application as RotaGozuApp).container
        val settingsFlow = container.settingsRepository.settings
        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = null)
            val isDark = when (settings?.theme) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM, null -> isSystemInDarkTheme()
            }
            // Durum çubuğu simgeleri de telefonun değil uygulamanın temasına uyar.
            LaunchedEffect(isDark) {
                val barStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark }
                enableEdgeToEdge(barStyle, barStyle)
            }
            RotaGozuTheme(isDark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when (val loaded = settings) {
                        null -> LoadingScreen()
                        else -> RotaGozuNavigation(
                            onboardingCompleted = loaded.onboardingCompleted,
                            reportPointId = reportPointId,
                            onReportPointHandled = { reportPointId = null },
                            rewards = container.rewardTracker.rewards,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        intent.getStringExtra(EXTRA_REPORT_POINT_ID)?.let { reportPointId = it }
    }

    companion object {
        const val EXTRA_REPORT_POINT_ID = "report_point_id"
    }
}
