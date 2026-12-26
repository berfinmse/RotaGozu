package com.rotagozu.app.domain.detection

import com.rotagozu.app.config.DrivingConfig
import com.rotagozu.app.domain.model.LocationSample
import kotlin.math.abs

/**
 * Ardışık GPS ölçümlerinden sert fren ve virajları sayar.
 *
 * İvmeölçer yerine GPS kullanılır; çünkü telefonun araçtaki yönü bilinmediğinden
 * ivmenin öne mi yana mı olduğu ayırt edilemez.
 */
class DrivingEventDetector {

    var harshBrakes = 0
        private set
    var harshTurns = 0
        private set

    private var last: LocationSample? = null
    private var ignoreBrakesUntil = Long.MIN_VALUE
    private var ignoreTurnsUntil = Long.MIN_VALUE

    fun add(sample: LocationSample) {
        val previous = last
        last = sample
        val speed = sample.speed ?: return
        val previousSpeed = previous?.speed ?: return
        val gap = sample.elapsedMillis - previous.elapsedMillis
        if (gap !in 1..DrivingConfig.MAX_SAMPLE_GAP_MILLIS) return
        val seconds = gap / 1000f

        val deceleration = (previousSpeed - speed) / seconds
        if (deceleration >= DrivingConfig.HARSH_BRAKE && sample.elapsedMillis >= ignoreBrakesUntil) {
            harshBrakes++
            ignoreBrakesUntil = sample.elapsedMillis + DrivingConfig.COOLDOWN_MILLIS
        }

        val bearing = sample.bearing ?: return
        val previousBearing = previous.bearing ?: return
        if (minOf(speed, previousSpeed) < DrivingConfig.MIN_TURN_SPEED) return
        val turnRate = Math.toRadians(angleBetween(previousBearing, bearing).toDouble()).toFloat() / seconds
        if (speed * turnRate >= DrivingConfig.HARSH_TURN && sample.elapsedMillis >= ignoreTurnsUntil) {
            harshTurns++
            ignoreTurnsUntil = sample.elapsedMillis + DrivingConfig.COOLDOWN_MILLIS
        }
    }

    /** İki yön arasındaki en küçük açı; 350° ile 10° arası 20°'dir. */
    private fun angleBetween(a: Float, b: Float): Float {
        val difference = abs(a - b) % 360
        return if (difference > 180) 360 - difference else difference
    }
}
