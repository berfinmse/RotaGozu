package com.rotagozu.app.domain.detection

import com.rotagozu.app.domain.model.LocationSample
import org.junit.Assert.assertEquals
import org.junit.Test

class DistanceTrackerTest {

    private fun sample(lat: Double, seconds: Long, accuracy: Float = 5f) =
        LocationSample(lat, 29.0, accuracy, null, null, seconds * 1000)

    @Test
    fun `ilerleyen noktalarin mesafesi toplanir`() {
        val tracker = DistanceTracker()
        // 0.0001 derece enlem yaklaşık 11,1 metredir.
        repeat(11) { tracker.add(sample(41.0 + it * 0.0001, it * 10L)) }
        assertEquals(111.2, tracker.totalMeters, 0.5)
    }

    @Test
    fun `dururken gps oynamasi mesafe eklemez`() {
        val tracker = DistanceTracker()
        repeat(60) { tracker.add(sample(41.0 + (it % 2) * 0.00001, it.toLong())) }
        assertEquals(0.0, tracker.totalMeters, 0.0)
    }

    @Test
    fun `dogrulugu kotu konum ve imkansiz sicrama sayilmaz`() {
        val tracker = DistanceTracker()
        tracker.add(sample(41.0, 0))
        tracker.add(sample(41.001, 10, accuracy = 80f))
        tracker.add(sample(42.0, 11))
        assertEquals(0.0, tracker.totalMeters, 0.0)
    }
}
