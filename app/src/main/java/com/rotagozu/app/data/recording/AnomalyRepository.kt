package com.rotagozu.app.data.recording

import com.rotagozu.app.domain.model.DetectedAnomaly
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Sensör tespitlerinin saklandığı yer. */
interface AnomalyRepository {
    val anomalies: Flow<List<DetectedAnomaly>>
    fun add(anomaly: DetectedAnomaly)
}

/** Tespitleri uygulama açık kaldığı sürece bellekte tutar. 2. aşamada yerini Room alacak. */
class InMemoryAnomalyRepository : AnomalyRepository {

    private val _anomalies = MutableStateFlow<List<DetectedAnomaly>>(emptyList())
    override val anomalies: Flow<List<DetectedAnomaly>> = _anomalies.asStateFlow()

    override fun add(anomaly: DetectedAnomaly) = _anomalies.update { it + anomaly }
}
