package com.rotagozu.app.domain.detection

import com.rotagozu.app.domain.model.LocationSample
import org.junit.Assert.assertEquals
import org.junit.Test

class DrivingEventDetectorTest {

    private fun run(vararg speedAndBearing: Pair<Float, Float>) = DrivingEventDetector().apply {
        speedAndBearing.forEachIndexed { i, (speed, bearing) ->
            add(LocationSample(41.0, 29.0, 5f, speed, bearing, i * 1_000L))
        }
    }

    @Test
    fun `yumusak yavaslama sayilmaz sert fren bir kez sayilir`() {
        assertEquals(0, run(15f to 0f, 13f to 0f, 11f to 0f).harshBrakes)
        assertEquals(1, run(20f to 0f, 14f to 0f, 8f to 0f, 2f to 0f).harshBrakes)
    }

    @Test
    fun `hizli donus sert viraj yavas donus degildir`() {
        assertEquals(1, run(14f to 0f, 14f to 30f).harshTurns)
        assertEquals(0, run(3f to 0f, 3f to 80f).harshTurns)
    }

    @Test
    fun `kuzeyden gecen kucuk yon degisimi viraj sayilmaz`() {
        assertEquals(0, run(14f to 355f, 14f to 5f).harshTurns)
    }
}
