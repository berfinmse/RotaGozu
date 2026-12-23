package com.rotagozu.app.domain.detection

import com.rotagozu.app.config.DetectionConfig
import com.rotagozu.app.domain.model.ModeSelection
import com.rotagozu.app.domain.model.MovementMode

/**
 * Etkin modu belirler. Kullanıcı mod seçtiyse o kullanılır; "Otomatik" seçiliyse GPS hızına bakılır.
 *
 * Sürüşe geçiş hemen olur. Yürüyüşe dönüş için hızın bir süre düşük kalması ya da
 * birkaç adım atılması gerekir; böylece trafikte durmak modu değiştirmez.
 */
class ModeResolver(private val selection: ModeSelection) {

    var mode: MovementMode = selection.fixedMode ?: MovementMode.WALKING
        private set

    private var slowSinceMillis: Long? = null
    private var stepsWhileSlow = 0

    fun onSpeed(speed: Float, timeMillis: Long) {
        if (selection.fixedMode != null) return
        when {
            speed >= DetectionConfig.DRIVING_MIN_SPEED -> {
                mode = MovementMode.DRIVING
                clearSlowState()
            }
            speed > DetectionConfig.WALKING_MAX_SPEED -> clearSlowState()
            mode == MovementMode.DRIVING -> {
                val since = slowSinceMillis ?: timeMillis.also { slowSinceMillis = it }
                if (timeMillis - since >= DetectionConfig.WALKING_HOLD_MILLIS) switchToWalking()
            }
        }
    }

    fun onStep() {
        if (selection.fixedMode != null || slowSinceMillis == null) return
        if (++stepsWhileSlow >= DetectionConfig.WALKING_CONFIRM_STEPS) switchToWalking()
    }

    private fun switchToWalking() {
        mode = MovementMode.WALKING
        clearSlowState()
    }

    private fun clearSlowState() {
        slowSinceMillis = null
        stepsWhileSlow = 0
    }
}
