package com.rotagozu.app.data.recording

import com.rotagozu.app.domain.detection.Anomaly
import com.rotagozu.app.domain.detection.DetectionResult
import com.rotagozu.app.domain.model.MovementMode
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordingRepositoryTest {

    @Test
    fun `anomali grafikte tepe noktasina isaretlenir ve sayilir`() {
        val repository = RecordingRepository()
        repository.onStarted(MovementMode.DRIVING, 0)
        repository.onSample(DetectionResult(20, 9f, 4f, null))
        repository.onSample(DetectionResult(40, 1f, 4f, Anomaly(20, 9f, 0.5f)))

        assertEquals(listOf(20L), repository.graph.value.filter { it.isAnomaly }.map { it.timeMillis })
        assertEquals(1, repository.state.value.anomalyCount)
    }
}
