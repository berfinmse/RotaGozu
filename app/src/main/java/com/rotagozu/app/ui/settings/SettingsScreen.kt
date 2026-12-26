package com.rotagozu.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotagozu.app.domain.model.Sensitivity
import com.rotagozu.app.domain.model.ThemeMode
import com.rotagozu.app.ui.appViewModel
import com.rotagozu.app.ui.components.LoadingScreen
import com.rotagozu.app.ui.components.ProfilePicker
import com.rotagozu.app.ui.components.ScreenHeader
import com.rotagozu.app.ui.hasAnyLocationPermission
import com.rotagozu.app.ui.locationPermissions

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = appViewModel {
        SettingsViewModel(
            it.settingsRepository, it.authRepository, it.profileRepository, it.locationSource, it.demoData,
        )
    },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Ayarlar", onBack)
        val state = uiState ?: return LoadingScreen()
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Section("Erişilebilirlik profili", "Rota önerileri bu profile göre hazırlanır.") {
                ProfilePicker(state.settings.profile, viewModel::setProfile)
            }
            Section(
                "Algılama hassasiyeti",
                "Yüksek seçenek daha hafif sarsıntıları da yakalar ama yanlış tespit artabilir. " +
                    "Bir sonraki kayıtta geçerli olur.",
            ) {
                SegmentedChoice(Sensitivity.entries, state.settings.sensitivity, { it.label }, viewModel::setSensitivity)
            }
            Section("Tema") {
                SegmentedChoice(ThemeMode.entries, state.settings.theme, { it.label }, viewModel::setTheme)
            }
            if (viewModel.isDemo) DemoSection(state.message, viewModel)
            if (state.user != null) {
                Section("Hesap", state.user.email) {
                    OutlinedButton(viewModel::signOut, Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text("Çıkış yap")
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, description: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        if (description != null) Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@Composable
private fun <T> SegmentedChoice(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
            ) { Text(label(option), maxLines = 1) }
        }
    }
}

@Composable
private fun DemoSection(message: String?, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (context.hasAnyLocationPermission()) viewModel.addDemoData()
    }
    Section(
        "Demo modu",
        "Firebase bağlı değil; veriler yalnızca bu telefonda. Sunum için çevrene örnek engeller ekleyebilirsin.",
    ) {
        OutlinedButton(
            onClick = {
                if (context.hasAnyLocationPermission()) viewModel.addDemoData()
                else launcher.launch(locationPermissions)
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("Örnek engeller ekle") }
        OutlinedButton(viewModel::removeDemoData, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Örnek engelleri sil")
        }
        if (message != null) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}
