package com.rotagozu.app.domain.detection

import com.rotagozu.app.domain.model.MovementMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class AnomalyDetectorTest {

    private val sampleMillis = 20L // 50 Hz

    /** [vertical] fonksiyonunun verdiği düşey ivmeyi, telefon düz dururken ölçülmüş gibi işler. */
    private fun run(
        detector: AnomalyDetector,
        durationMillis: Long,
        rotationRate: Float = 0f,
        vertical: (Long) -> Float,
    ): List<Anomaly> = (0..durationMillis step sampleMillis).mapNotNull { t ->
        detector.process(t, 0f, 0f, GRAVITY + vertical(t), rotationRate).anomaly
    }

    /** Verilen anda başlayan 100 ms'lik darbe. */
    private fun bump(t: Long, start: Long, amplitude: Float) = if (t in start until start + 100) amplitude else 0f

    @Test
    fun `duragan telefonda tespit olmaz`() {
        assertTrue(run(AnomalyDetector(MovementMode.WALKING), 10_000) { 0f }.isEmpty())
    }

    @Test
    fun `duzenli adimlar anomali sayilmaz`() {
        // Saniyede 2 adım, 4 m/s² genlik.
        val anomalies = run(AnomalyDetector(MovementMode.WALKING), 20_000) { t ->
            4f * sin(2 * PI * 2 * t / 1000.0).toFloat()
        }
        assertTrue(anomalies.isEmpty())
    }

    @Test
    fun `adimlar arasindaki sert darbe bir kez algilanir`() {
        val anomalies = run(AnomalyDetector(MovementMode.WALKING), 10_000) { t ->
            2f * sin(2 * PI * 2 * t / 1000.0).toFloat() + bump(t, 5_000, 20f)
        }
        assertEquals(1, anomalies.size)
        assertTrue(anomalies.single().timeMillis in 5_000L..5_250L)
    }

    @Test
    fun `asagi yonlu darbe de algilanir`() {
        assertEquals(1, run(AnomalyDetector(MovementMode.DRIVING), 6_000) { bump(it, 4_000, -8f) }.size)
    }

    @Test
    fun `ayni darbe suruste algilanir yuruyuste algilanmaz`() {
        val signal = { t: Long -> bump(t, 4_000, 6.5f) }
        assertEquals(1, run(AnomalyDetector(MovementMode.DRIVING), 6_000, vertical = signal).size)
        assertEquals(0, run(AnomalyDetector(MovementMode.WALKING), 6_000, vertical = signal).size)
    }

    @Test
    fun `birbirinden uzak iki darbe ayri sayilir`() {
        val anomalies = run(AnomalyDetector(MovementMode.DRIVING), 12_000) {
            bump(it, 4_000, 10f) + bump(it, 9_000, 10f)
        }
        assertEquals(2, anomalies.size)
    }

    @Test
    fun `sert darbenin siddeti daha yuksektir ve bir ile sinirlidir`() {
        val mild = run(AnomalyDetector(MovementMode.DRIVING), 6_000) { bump(it, 4_000, 7f) }.single()
        val hard = run(AnomalyDetector(MovementMode.DRIVING), 6_000) { bump(it, 4_000, 60f) }.single()
        assertTrue(mild.severity in 0f..hard.severity)
        assertEquals(1f, hard.severity, 0.001f)
    }

    @Test
    fun `telefon elde cevrilirken olusan darbe yok sayilir`() {
        val anomalies = run(AnomalyDetector(MovementMode.DRIVING), 6_000, rotationRate = 8f) {
            bump(it, 4_000, 15f)
        }
        assertTrue(anomalies.isEmpty())
    }

    @Test
    fun `sonuc telefonun durus acisindan bagimsizdir`() {
        val flat = AnomalyDetector(MovementMode.DRIVING)
        val tilted = AnomalyDetector(MovementMode.DRIVING)
        for (t in 0L..6_000L step sampleMillis) {
            val a = GRAVITY + bump(t, 4_000, 10f)
            val expected = flat.process(t, 0f, 0f, a)
            val actual = tilted.process(t, a * 0.6f, a * 0.8f, 0f)
            assertTrue(abs(expected.verticalAcceleration - actual.verticalAcceleration) < 0.01f)
            assertEquals(expected.anomaly == null, actual.anomaly == null)
        }
    }

    private companion object {
        const val GRAVITY = 9.81f
    }
}
