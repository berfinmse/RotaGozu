package com.rotagozu.app.domain.detection

import com.rotagozu.app.config.DetectionConfig
import com.rotagozu.app.config.ModeThresholds
import com.rotagozu.app.domain.model.MovementMode
import com.rotagozu.app.domain.model.Sensitivity
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/** Tamamlanmış bir sarsıntı. [timeMillis] tepe noktasının sensör zamanıdır. */
data class Anomaly(val timeMillis: Long, val peak: Float, val severity: Float)

/** Bir ivmeölçer örneğinin işlenme sonucu; canlı grafik de bunu kullanır. */
data class DetectionResult(
    val timeMillis: Long,
    val verticalAcceleration: Float,
    val threshold: Float,
    val anomaly: Anomaly?,
)

/**
 * İvmeölçer verisinden zemin bozukluklarını bulan algoritma.
 *
 * 1. Alçak geçiren filtre yerçekimi yönünü bulur ve ivmeden çıkarır.
 * 2. Kalan ivmenin yerçekimi yönündeki izdüşümü alınır. Böylece telefonun cepte
 *    ya da tutucuda hangi açıyla durduğu sonucu değiştirmez.
 * 3. İkinci alçak geçiren filtre sensör gürültüsünü yumuşatır.
 * 4. Kayan penceredeki ortalama ve sapmadan uyarlanır eşik hesaplanır.
 * 5. Eşik aşılınca kısa bir süre gerçek tepe aranır; ardından tek bir anomali üretilir.
 *
 * @param sensitivity Kullanıcının ayarlardan seçtiği hassasiyet; taban eşiği ölçekler.
 *
 * Android'e bağımlı değildir. Thread-safe değildir; tek bir iş parçacığından çağrılmalıdır.
 */
class AnomalyDetector(mode: MovementMode, private val sensitivity: Sensitivity = Sensitivity.NORMAL) {

    var mode: MovementMode = mode
        private set

    private var thresholds = thresholdsFor(mode)
    private var window = SlidingWindow(thresholds.windowMillis)

    private val gravityX = LowPassFilter(DetectionConfig.GRAVITY_TIME_CONSTANT_S)
    private val gravityY = LowPassFilter(DetectionConfig.GRAVITY_TIME_CONSTANT_S)
    private val gravityZ = LowPassFilter(DetectionConfig.GRAVITY_TIME_CONSTANT_S)
    private val noiseFilter = LowPassFilter(DetectionConfig.NOISE_TIME_CONSTANT_S)

    private var lastSampleMillis: Long? = null
    private var ignoreUntilMillis = Long.MIN_VALUE
    private var event: Event? = null

    /** Eşik aşımıyla başlayan ve tepe araması süren sarsıntı. */
    private class Event(val startMillis: Long) {
        var peakMillis = startMillis
        var peak = 0f
        var maxRotation = 0f
    }

    /** Mod değişince eski modun istatistikleri geçersiz olur; pencere yeniden doldurulur. */
    fun setMode(newMode: MovementMode) {
        if (newMode == mode) return
        mode = newMode
        thresholds = thresholdsFor(newMode)
        window = SlidingWindow(thresholds.windowMillis)
        event = null
    }

    /**
     * @param x,y,z Yerçekimi dahil ham ivme (m/s²).
     * @param rotationRate Jiroskoptan dönüş hızının büyüklüğü (rad/s); jiroskop yoksa 0.
     */
    fun process(timeMillis: Long, x: Float, y: Float, z: Float, rotationRate: Float = 0f): DetectionResult {
        val dt = ((timeMillis - (lastSampleMillis ?: timeMillis)).coerceAtLeast(0L)) / 1000f
        lastSampleMillis = timeMillis

        val vertical = noiseFilter.update(verticalAcceleration(x, y, z, dt), dt)

        // Eşik, yeni örnek pencereye eklenmeden hesaplanır; tepe kendi eşiğini yükseltmez.
        val ready = window.isReady
        val threshold = max(
            thresholds.minPeak,
            abs(window.mean()) + thresholds.stdMultiplier * window.standardDeviation(),
        )
        window.add(timeMillis, vertical)

        if (event == null && ready && timeMillis >= ignoreUntilMillis && abs(vertical) > threshold) {
            event = Event(timeMillis)
        }
        val anomaly = event?.let { updateEvent(it, timeMillis, abs(vertical), rotationRate) }
        return DetectionResult(timeMillis, vertical, threshold, anomaly)
    }

    private fun verticalAcceleration(x: Float, y: Float, z: Float, dt: Float): Float {
        val gx = gravityX.update(x, dt)
        val gy = gravityY.update(y, dt)
        val gz = gravityZ.update(z, dt)
        val magnitude = sqrt(gx * gx + gy * gy + gz * gz)
        if (magnitude < MIN_GRAVITY) return 0f
        return ((x - gx) * gx + (y - gy) * gy + (z - gz) * gz) / magnitude
    }

    /** Tepeyi günceller; arama süresi bittiyse ve olay geçerliyse anomaliyi döndürür. */
    private fun updateEvent(event: Event, timeMillis: Long, magnitude: Float, rotationRate: Float): Anomaly? {
        if (magnitude > event.peak) {
            event.peak = magnitude
            event.peakMillis = timeMillis
        }
        event.maxRotation = max(event.maxRotation, rotationRate)
        if (timeMillis - event.startMillis < DetectionConfig.PEAK_SEARCH_MILLIS) return null

        this.event = null
        ignoreUntilMillis = timeMillis + thresholds.cooldownMillis
        if (event.maxRotation > DetectionConfig.MAX_ROTATION_RAD_S) return null
        return Anomaly(event.peakMillis, event.peak, severityOf(event.peak))
    }

    /** Tepeyi [ModeThresholds.minPeak]..[ModeThresholds.severePeak] aralığından 0..1'e taşır. */
    private fun severityOf(peak: Float): Float =
        ((peak - thresholds.minPeak) / (thresholds.severePeak - thresholds.minPeak)).coerceIn(0f, 1f)

    private fun thresholdsFor(mode: MovementMode): ModeThresholds {
        val base = when (mode) {
            MovementMode.WALKING -> DetectionConfig.WALKING
            MovementMode.DRIVING -> DetectionConfig.DRIVING
        }
        return base.copy(minPeak = base.minPeak * sensitivity.thresholdFactor)
    }

    private companion object {
        /** Serbest düşüş gibi yönün belirsiz olduğu durumlarda sıfıra bölmeyi önler. */
        const val MIN_GRAVITY = 1f
    }
}
