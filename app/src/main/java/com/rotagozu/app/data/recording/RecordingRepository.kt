package com.rotagozu.app.data.recording

import com.rotagozu.app.config.DetectionConfig
import com.rotagozu.app.domain.detection.DetectionResult
import com.rotagozu.app.domain.model.MovementMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Süren ya da son biten kaydın sayaçları. */
data class RecordingState(
    val isRecording: Boolean = false,
    val mode: MovementMode = MovementMode.WALKING,
    val startedElapsedMillis: Long = 0,
    /** Kayıt bittiğinde sabitlenen toplam süre. */
    val finishedDurationMillis: Long = 0,
    val distanceMeters: Double = 0.0,
    val anomalyCount: Int = 0,
    val hasLocation: Boolean = false,
)

/** Canlı grafikteki tek nokta. */
data class GraphPoint(
    val timeMillis: Long,
    val value: Float,
    val threshold: Float,
    val isAnomaly: Boolean = false,
)

/**
 * Kayıt servisi ile arayüz arasındaki köprü: servis yazar, ViewModel okur.
 * Grafik saniyede onlarca kez değiştiği için sayaçlardan ayrı bir akıştadır.
 */
class RecordingRepository {

    private val _state = MutableStateFlow(RecordingState())
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    private val _graph = MutableStateFlow<List<GraphPoint>>(emptyList())
    val graph: StateFlow<List<GraphPoint>> = _graph.asStateFlow()

    fun onStarted(mode: MovementMode, elapsedMillis: Long) {
        _graph.value = emptyList()
        _state.value = RecordingState(isRecording = true, mode = mode, startedElapsedMillis = elapsedMillis)
    }

    fun onStopped(elapsedMillis: Long) = _state.update {
        if (!it.isRecording) it
        else it.copy(isRecording = false, finishedDurationMillis = elapsedMillis - it.startedElapsedMillis)
    }

    fun onLocation(mode: MovementMode, distanceMeters: Double) =
        _state.update { it.copy(mode = mode, distanceMeters = distanceMeters, hasLocation = true) }

    fun onModeChanged(mode: MovementMode) = _state.update { it.copy(mode = mode) }

    fun onSample(result: DetectionResult) {
        val point = GraphPoint(result.timeMillis, result.verticalAcceleration, result.threshold)
        _graph.update { points ->
            val updated = points.takeLast(DetectionConfig.GRAPH_SAMPLE_COUNT - 1) + point
            // Anomali, tepeden kısa süre sonra kesinleşir; işaret geriye dönük olarak tepeye konur.
            val peakMillis = result.anomaly?.timeMillis ?: return@update updated
            updated.map { if (it.timeMillis == peakMillis) it.copy(isAnomaly = true) else it }
        }
        if (result.anomaly != null) _state.update { it.copy(anomalyCount = it.anomalyCount + 1) }
    }
}
