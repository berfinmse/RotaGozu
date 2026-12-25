package com.rotagozu.app.ui.record

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rotagozu.app.R
import com.rotagozu.app.data.recording.RecordingState
import com.rotagozu.app.domain.model.ModeSelection
import com.rotagozu.app.service.SensorRecordingService
import com.rotagozu.app.ui.appViewModel
import com.rotagozu.app.ui.recordingPermissions
import java.util.Locale

/** Yol kaydını başlatıp durduran, canlı sayaç ve ivme grafiğini gösteren ekran. */
@Composable
fun RecordScreen(
    viewModel: RecordViewModel = appViewModel { RecordViewModel(it.recordingRepository) },
) {
    val context = LocalContext.current
    val recording by viewModel.recording.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val elapsed by viewModel.elapsedMillis.collectAsStateWithLifecycle()
    var permissionDenied by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        permissionDenied = !SensorRecordingService.canStart(context)
        SensorRecordingService.start(context, selection)
    }

    fun toggleRecording() = when {
        recording.isRecording -> SensorRecordingService.stop(context)
        SensorRecordingService.canStart(context) -> {
            permissionDenied = false
            SensorRecordingService.start(context, selection)
        }
        else -> permissionLauncher.launch(recordingPermissions)
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ModeSelector(selection, enabled = !recording.isRecording, onSelect = viewModel::select)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatCard("Süre", formatDuration(elapsed), Modifier.weight(1f))
            StatCard("Mesafe", formatDistance(recording.distanceMeters), Modifier.weight(1f))
            StatCard("Tespit", recording.anomalyCount.toString(), Modifier.weight(1f))
        }
        GraphCard(viewModel)
        Text(statusText(recording), textAlign = TextAlign.Center)
        RecordButton(recording.isRecording, ::toggleRecording)
        if (permissionDenied) {
            Text(
                "Kayıt için \"kesin konum\" izni gerekli.",
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            }) { Text("Uygulama ayarlarını aç") }
        }
    }
}

@Composable
private fun ModeSelector(selected: ModeSelection, enabled: Boolean, onSelect: (ModeSelection) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ModeSelection.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, ModeSelection.entries.size),
                enabled = enabled,
            ) { Text(mode.label, maxLines = 1) }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier.semantics(mergeDescendants = true) {}) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
        }
    }
}

/** Grafik akışı burada okunur; böylece her örnekte bütün ekran değil yalnızca bu kart yenilenir. */
@Composable
private fun GraphCard(viewModel: RecordViewModel) {
    val points by viewModel.graph.collectAsStateWithLifecycle()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Düşey ivme (m/s²)", style = MaterialTheme.typography.labelLarge)
            AccelerationGraph(points, Modifier.fillMaxWidth().height(200.dp))
            Text(
                "Kesikli çizgi: algılama eşiği · Kırmızı nokta: tespit",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun RecordButton(isRecording: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(136.dp),
        shape = CircleShape,
        colors = if (isRecording) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            )
        } else {
            ButtonDefaults.buttonColors()
        },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painterResource(if (isRecording) R.drawable.ic_stop else R.drawable.ic_play),
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
            Text(if (isRecording) "Durdur" else "Başlat", style = MaterialTheme.typography.titleMedium)
        }
    }
}

private fun statusText(recording: RecordingState): String = when {
    !recording.isRecording -> "Telefonu cebine ya da tutucuya koyup kaydı başlat."
    !recording.hasLocation -> "${recording.mode.label} modu · Konum aranıyor… Konum bulunana kadar tespitler haritaya eklenmez."
    else -> "${recording.mode.label} modu · Konum alınıyor"
}

private fun formatDuration(millis: Long): String {
    val seconds = millis / 1000
    val hours = seconds / 3600
    val minutesAndSeconds = String.format(Locale.ROOT, "%02d:%02d", seconds / 60 % 60, seconds % 60)
    return if (hours > 0) "$hours:$minutesAndSeconds" else minutesAndSeconds
}

private fun formatDistance(meters: Double): String =
    if (meters < 1000) "${meters.toInt()} m"
    else String.format(Locale.forLanguageTag("tr"), "%.2f km", meters / 1000)
