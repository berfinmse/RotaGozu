package com.rotagozu.app.domain.route

import com.rotagozu.app.config.RouteConfig
import com.rotagozu.app.domain.model.AccessibilityProfile
import com.rotagozu.app.domain.model.Obstacle
import com.rotagozu.app.domain.model.ObstacleCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteTest {

    // Biri 41.000, öbürü 41.002 enleminde doğuya giden iki paralel yol (araları yaklaşık 220 m).
    private val short = route(41.0, seconds = 600.0)
    private val long = route(41.002, seconds = 720.0)

    private fun route(latitude: Double, seconds: Double) =
        Route(listOf(Coordinate(latitude, 29.0), Coordinate(latitude, 29.01)), 840.0, seconds)

    private fun obstacle(category: ObstacleCategory, latitude: Double = 41.0, confidence: Double = 1.0) =
        Obstacle("id", latitude, 29.005, category, confidence, emptyList(), emptyList())

    private fun best(obstacles: List<Obstacle>, profile: AccessibilityProfile) =
        RouteScorer.rank(listOf(short, long), obstacles, profile).first().route

    @Test
    fun `engel yoksa kisa rota secilir ve skoru yuzdur`() {
        val ranked = RouteScorer.rank(listOf(long, short), emptyList(), AccessibilityProfile.WHEELCHAIR)
        assertEquals(short, ranked.first().route)
        assertEquals(100, ranked.first().accessibilityScore)
    }

    @Test
    fun `merdiven tekerlekli sandalyeyi uzun yola yonlendirir surucuyu etkilemez`() {
        val stairs = listOf(obstacle(ObstacleCategory.STAIRS))
        assertEquals(long, best(stairs, AccessibilityProfile.WHEELCHAIR))
        assertEquals(short, best(stairs, AccessibilityProfile.DRIVER))
        assertEquals(short, best(stairs, AccessibilityProfile.PEDESTRIAN))
    }

    @Test
    fun `guven skoru dusuk engel daha az ceza getirir`() {
        fun penalty(confidence: Double) = RouteScorer.score(
            short, listOf(obstacle(ObstacleCategory.POTHOLE, confidence = confidence)), AccessibilityProfile.DRIVER,
        ).penaltySeconds
        assertEquals(penalty(1.0) / 2, penalty(0.5), 1e-9)
    }

    @Test
    fun `yalnizca rotaya yakin engeller sayilir`() {
        val near = obstacle(ObstacleCategory.POTHOLE, latitude = 41.0001) // yaklaşık 11 m
        val far = obstacle(ObstacleCategory.POTHOLE, latitude = 41.0003) // yaklaşık 33 m
        val scored = RouteScorer.score(short, listOf(near, far), AccessibilityProfile.PEDESTRIAN)
        assertEquals(listOf(near), scored.obstacles)
    }

    @Test
    fun `her profilde her tur icin agirlik tanimlidir`() {
        AccessibilityProfile.entries.forEach { profile ->
            assertEquals(ObstacleCategory.entries.toSet(), RouteConfig.PENALTY_SECONDS.getValue(profile).keys)
        }
    }

    @Test
    fun `polyline cozumleme`() {
        // Google'ın biçim belgesindeki örnek.
        val expected = listOf(Coordinate(38.5, -120.2), Coordinate(40.7, -120.95), Coordinate(43.252, -126.453))
        assertEquals(expected, decodePolyline("_p~iF~ps|U_ulLnnqC_mqNvxq`@"))
    }

    @Test
    fun `ayni yoldan geri donen sapma silinir`() {
        val (a, b, c, d) = List(4) { Coordinate(41.0, 29.0 + it / 1000.0) }
        val spur = Coordinate(41.001, 29.001)
        val end = Coordinate(41.002, 29.001)
        assertEquals(listOf(a, b, c, d), withoutBacktracking(listOf(a, b, spur, end, end, spur, b, c, d)))
        assertEquals(listOf(a, b, c), withoutBacktracking(listOf(a, b, c)))
    }

    @Test
    fun `ara noktalar cizginin iki ayri yanindadir`() {
        val from = Coordinate(41.0, 29.0)
        val to = Coordinate(41.0, 29.01)
        assertTrue(detourPoint(from, to, 1.0).latitude > 41.0)
        assertTrue(detourPoint(from, to, -1.0).latitude < 41.0)
        assertEquals(29.005, detourPoint(from, to, 1.0).longitude, 1e-9)
    }
}
