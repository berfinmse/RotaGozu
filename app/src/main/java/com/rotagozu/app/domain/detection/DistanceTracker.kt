package com.rotagozu.app.domain.detection

import com.rotagozu.app.config.DetectionConfig
import com.rotagozu.app.domain.model.LocationSample
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** GPS hatalarını eleyerek kat edilen mesafeyi toplar. */
class DistanceTracker {

    var totalMeters = 0.0
        private set
    private var last: LocationSample? = null

    fun add(sample: LocationSample) {
        if (sample.accuracyMeters > DetectionConfig.MAX_LOCATION_ACCURACY_M) return
        val previous = last
        if (previous == null) {
            last = sample
            return
        }
        val distance = haversineMeters(
            previous.latitude, previous.longitude, sample.latitude, sample.longitude,
        )
        if (distance < DetectionConfig.MIN_DISPLACEMENT_M) return

        val seconds = (sample.elapsedMillis - previous.elapsedMillis) / 1000.0
        val plausible = seconds > 0 && distance / seconds <= DetectionConfig.MAX_PLAUSIBLE_SPEED
        if (plausible) totalMeters += distance
        // Sıçramada da referans yenilenir; yoksa hatalı bir ilk nokta sonraki ölçümleri bozar.
        last = sample
    }
}

private const val EARTH_RADIUS_M = 6_371_000.0

/** İki koordinat arasındaki kuş uçuşu mesafe (metre). */
fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * EARTH_RADIUS_M * asin(sqrt(a.coerceIn(0.0, 1.0)))
}
