package com.rotagozu.app.domain.model

/** Algılama eşiklerini belirleyen hareket türü. */
enum class MovementMode(val label: String) {
    WALKING("Yürüyüş"),
    DRIVING("Sürüş"),
}

/** Kullanıcının kayıt ekranındaki seçimi. [fixedMode] boşsa mod GPS hızından bulunur. */
enum class ModeSelection(val label: String, val fixedMode: MovementMode?) {
    AUTO("Otomatik", null),
    WALKING("Yürüyüş", MovementMode.WALKING),
    DRIVING("Sürüş", MovementMode.DRIVING),
}

data class LocationSample(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    /** GPS hızı (m/s); cihaz hız bildirmediyse null. */
    val speed: Float?,
    /** Hareket yönü (derece, kuzeyden saat yönünde); bilinmiyorsa null. */
    val bearing: Float?,
    /** Cihaz açılışından beri geçen süre; saat değişikliklerinden etkilenmez. */
    val elapsedMillis: Long,
)

/**
 * Konumu bilinen, kaydedilmeye hazır sensör tespiti.
 *
 * @property severity 0 ile 1 arasında şiddet.
 */
data class DetectedAnomaly(
    val detectedAt: Long,
    val mode: MovementMode,
    val severity: Float,
    val location: LocationSample,
)
