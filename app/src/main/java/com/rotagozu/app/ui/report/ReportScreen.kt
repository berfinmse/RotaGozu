package com.rotagozu.app.ui.report

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotagozu.app.R
import com.rotagozu.app.config.ObstacleConfig
import com.rotagozu.app.domain.model.ObstacleCategory
import com.rotagozu.app.ui.appViewModel
import com.rotagozu.app.ui.components.EmptyState
import com.rotagozu.app.ui.components.LoadingScreen
import com.rotagozu.app.ui.components.PrimaryButton
import com.rotagozu.app.ui.components.StoredPhoto
import com.rotagozu.app.ui.components.ScreenHeader
import com.rotagozu.app.ui.hasAnyLocationPermission
import com.rotagozu.app.ui.hasPermission
import com.rotagozu.app.ui.locationPermissions

/** Fotoğraf, tür ve notla engel bildirme ya da var olan kaydı düzenleme ekranı. */
@Composable
fun ReportScreen(
    pointId: String?,
    reportId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onSignInClick: () -> Unit,
    viewModel: ReportViewModel = appViewModel {
        ReportViewModel(
            pointId, reportId, it.obstacleRepository, it.authRepository, it.locationSource, it.photoStore,
        )
    },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onSaved()
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader(if (state.isEditing) "Kaydı düzenle" else "Engel bildir", onBack)
        when {
            state.isLoading -> LoadingScreen()
            state.isMissing -> EmptyState(
                icon = R.drawable.ic_warning,
                title = "Bu kayıt artık yok",
                message = "Silinmiş ya da başka bir noktayla birleşmiş olabilir.",
            )
            state.user == null -> EmptyState(
                icon = R.drawable.ic_person,
                title = "Önce giriş yapmalısın",
                message = "Bildirimlerin adınla görünür ve istediğinde silebilirsin.",
                actionLabel = "Giriş yap veya kayıt ol",
                onAction = onSignInClick,
            )
            else -> ReportForm(state, viewModel)
        }
    }
}

@Composable
private fun ReportForm(state: ReportUiState, viewModel: ReportViewModel) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PhotoSection(state.photoName, state.photoUrl, viewModel)

        Text("Ne tür bir engel?", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ObstacleCategory.selectable.forEach { category ->
                FilterChip(
                    selected = category == state.category,
                    onClick = { viewModel.onCategoryChange(category) },
                    label = { Text(category.label) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
        OutlinedTextField(
            value = state.note,
            onValueChange = viewModel::onNoteChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Not (isteğe bağlı)") },
            supportingText = { Text("${state.note.length} / ${ObstacleConfig.MAX_NOTE_LENGTH}") },
            minLines = 2,
        )
        LocationSection(state.location, viewModel::findLocation)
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

@Composable
private fun PhotoSection(photoName: String?, photoUrl: String?, viewModel: ReportViewModel) {
    val context = LocalContext.current
    var hasCamera by remember { mutableStateOf(context.hasPermission(Manifest.permission.CAMERA)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }

    when {
        photoName != null || photoUrl != null -> {
            StoredPhoto(photoName, photoUrl, "Çektiğin fotoğraf", Modifier.fillMaxWidth().height(280.dp))
            OutlinedButton(viewModel::removePhoto, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Fotoğrafı kaldır ve yeniden çek")
            }
        }
        hasCamera -> CameraCapture(
            newPhotoName = viewModel::newPhotoName,
            photoFile = viewModel::photoFile,
            onPhotoTaken = viewModel::onPhotoTaken,
            onError = viewModel::onPhotoFailed,
        )
        else -> OutlinedButton(
            onClick = { launcher.launch(Manifest.permission.CAMERA) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) { Text("Fotoğraf için kamera izni ver") }
    }
    Text(
        "Fotoğrafta insan yüzü ve araç plakası olmamasına dikkat et. " +
            "Fotoğraf eklemezsen bildirimin güven skoru daha düşük olur.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun LocationSection(location: ReportLocation, findLocation: () -> Unit) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { if (context.hasAnyLocationPermission()) findLocation() }

    LaunchedEffect(Unit) {
        if (location == ReportLocation.PermissionNeeded && context.hasAnyLocationPermission()) findLocation()
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            when (location) {
                ReportLocation.PermissionNeeded -> "Engelin yeri için konum izni gerekli."
                ReportLocation.Searching -> "Konumun bulunuyor…"
                ReportLocation.Unavailable -> "Konum alınamadı. Konum hizmetinin açık olduğundan emin ol."
                is ReportLocation.TooInaccurate ->
                    "Konum çok belirsiz (±${location.accuracyMeters} m). Açık bir alanda tekrar dene."
                is ReportLocation.Current -> "Bulunduğun yere eklenecek (±${location.accuracyMeters} m)."
                is ReportLocation.ExistingPoint -> "Haritadaki mevcut noktaya bağlı."
            },
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        when (location) {
            ReportLocation.PermissionNeeded ->
                TextButton(onClick = { launcher.launch(locationPermissions) }) { Text("İzin ver") }
            ReportLocation.Unavailable, is ReportLocation.TooInaccurate, is ReportLocation.Current ->
                TextButton(findLocation) { Text("Yenile") }
            ReportLocation.Searching, is ReportLocation.ExistingPoint -> Unit
        }
    }
}
