package com.rotagozu.app.domain.detection

import com.rotagozu.app.config.DetectionConfig
import com.rotagozu.app.domain.model.ModeSelection
import com.rotagozu.app.domain.model.MovementMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ModeResolverTest {

    private fun drivingResolver() = ModeResolver(ModeSelection.AUTO).apply { onSpeed(15f, 0) }

    @Test
    fun `kullanicinin secimi hizdan etkilenmez`() {
        val resolver = ModeResolver(ModeSelection.WALKING)
        resolver.onSpeed(30f, 0)
        assertEquals(MovementMode.WALKING, resolver.mode)
    }

    @Test
    fun `yuksek hizda suruse gecilir`() {
        assertEquals(MovementMode.DRIVING, drivingResolver().mode)
    }

    @Test
    fun `trafikte kisa duraklama modu degistirmez`() {
        val resolver = drivingResolver()
        resolver.onSpeed(0f, 1_000)
        resolver.onSpeed(0f, 31_000)
        assertEquals(MovementMode.DRIVING, resolver.mode)
    }

    @Test
    fun `uzun sure yavas kalinca yuruyuse donulur`() {
        val resolver = drivingResolver()
        resolver.onSpeed(1f, 1_000)
        resolver.onSpeed(1f, 1_000 + DetectionConfig.WALKING_HOLD_MILLIS)
        assertEquals(MovementMode.WALKING, resolver.mode)
    }

    @Test
    fun `yavasken atilan adimlar yuruyuse hemen gecirir`() {
        val resolver = drivingResolver()
        resolver.onSpeed(1f, 1_000)
        repeat(DetectionConfig.WALKING_CONFIRM_STEPS) { resolver.onStep() }
        assertEquals(MovementMode.WALKING, resolver.mode)
    }

    @Test
    fun `hizliyken gelen adimlar yok sayilir`() {
        val resolver = drivingResolver()
        repeat(50) { resolver.onStep() }
        assertEquals(MovementMode.DRIVING, resolver.mode)
    }
}
