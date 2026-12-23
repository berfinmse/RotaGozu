package com.rotagozu.app.domain.detection

/**
 * Birinci dereceden alçak geçiren filtre: y += α · (x − y), α = dt / (τ + dt).
 *
 * α her örnekte gerçek zaman farkından hesaplandığı için sensör hızı cihazdan
 * cihaza değişse de filtre aynı davranır.
 */
class LowPassFilter(private val timeConstantSeconds: Float) {

    var value: Float = 0f
        private set
    private var initialized = false

    fun update(input: Float, dtSeconds: Float): Float {
        if (!initialized) {
            value = input
            initialized = true
        } else {
            val alpha = dtSeconds / (timeConstantSeconds + dtSeconds)
            value += alpha * (input - value)
        }
        return value
    }
}
