package com.rotagozu.app.ui.profile

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotagozu.app.ui.appViewModel
import com.rotagozu.app.ui.components.LoadingScreen
import com.rotagozu.app.ui.components.PrimaryButton
import com.rotagozu.app.ui.components.ScreenHeader
import com.rotagozu.app.ui.hasPermission
import com.rotagozu.app.ui.report.CameraCapture

/** Ad ve profil fotoğrafı. Fotoğraf galeriden seçilebilir ya da çekilebilir. */
@Composable
fun EditProfileScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: EditProfileViewModel = appViewModel {
        EditProfileViewModel(it.authRepository, it.profileRepository, it.photoStore)
    },
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showCamera by rememberSaveable { mutableStateOf(false) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(viewModel::onPhotoPicked)
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        showCamera = it
    }

    LaunchedEffect(state.isSaved) { if (state.isSaved) onSaved() }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Profili düzenle", onBack)
        if (state.user == null) return LoadingScreen()
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (showCamera) {
                CameraCapture(
                    newPhotoName = viewModel::newPhotoName,
                    photoFile = viewModel::photoFile,
                    onPhotoTaken = {
                        showCamera = false
                        viewModel.onPhotoTaken(it)
                    },
                    onError = viewModel::onPhotoFailed,
                    camera = CameraSelector.DEFAULT_FRONT_CAMERA,
                )
            } else {
                Avatar(state.avatarName, state.avatarUrl, Modifier.size(128.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        showCamera = false
                        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text("Galeriden seç") }
                OutlinedButton(
                    onClick = {
                        when {
                            showCamera -> showCamera = false
                            context.hasPermission(Manifest.permission.CAMERA) -> showCamera = true
                            else -> cameraPermission.launch(Manifest.permission.CAMERA)
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text(if (showCamera) "Kamerayı kapat" else "Fotoğraf çek") }
            }
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::onNameChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Ad") },
                supportingText = { Text("Bildirimlerinde bu ad görünür.") },
                singleLine = true,
            )
            state.message?.let {
                Text(
                    it,
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = MaterialTheme.colorScheme.error,
                )
            }
            PrimaryButton("Kaydet", viewModel::save, enabled = !state.isSaving)
        }
    }
}
