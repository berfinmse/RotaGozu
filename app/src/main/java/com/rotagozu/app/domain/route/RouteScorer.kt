package com.rotagozu.app.domain.route

import com.rotagozu.app.config.RouteConfig
import com.rotagozu.app.domain.model.AccessibilityProfile
import com.rotagozu.app.domain.model.Obstacle
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Rotaları seçili erişilebilirlik profiline göre puanlar.
 *
 * Rotanın üzerindeki her engel, profil ağırlığı × güven skoru kadar "ek saniye" ceza getirir.
 * Toplam maliyeti (süre + ceza) en düşük rota önerilir.
 */
object RouteScorer {

    /** En iyi rota ilk sıradadır. */
    fun rank(routes: List<Route>, obstacles: List<Obstacle>, profile: AccessibilityProfile): List<ScoredRoute> =
        routes.map { score(it, obstacles, profile) }.sortedBy { it.cost }

    fun score(route: Route, obstacles: List<Obstacle>, profile: AccessibilityProfile): ScoredRoute {
        val weights = RouteConfig.PENALTY_SECONDS.getValue(profile)
        // Profil için önemsiz engeller (ağırlığı 0) listede de gösterilmez.
        val onRoute = obstacles.filter {
            weights.getValue(it.category) > 0 && isOnRoute(it, route.points)
        }
        val penalty = onRoute.sumOf { weights.getValue(it.category) * it.confidence }
        val score = if (penalty == 0.0) 100.0 else 100 * route.durationSeconds / (route.durationSeconds + penalty)
        return ScoredRoute(route, onRoute, penalty, score.roundToInt())
    }

    private fun isOnRoute(obstacle: Obstacle, points: List<Coordinate>): Boolean {
        val position = Coordinate(obstacle.latitude, obstacle.longitude)
        return points.zipWithNext().any { (a, b) -> distanceToSegment(position, a, b) <= RouteConfig.ROUTE_BUFFER_M }
    }

    /**
     * Noktanın doğru parçasına uzaklığı (m). Sokak ölçeğinde dünya düz kabul edilebilir;
     * koordinatlar, nokta merkezde olacak şekilde metreye çevrilir.
     */
    internal fun distanceToSegment(p: Coordinate, a: Coordinate, b: Coordinate): Double {
        val metersPerLon = METERS_PER_DEGREE * cos(Math.toRadians(p.latitude))
        val ax = (a.longitude - p.longitude) * metersPerLon
        val ay = (a.latitude - p.latitude) * METERS_PER_DEGREE
        val dx = (b.longitude - a.longitude) * metersPerLon
        val dy = (b.latitude - a.latitude) * METERS_PER_DEGREE
        val lengthSquared = dx * dx + dy * dy
        val t = if (lengthSquared == 0.0) 0.0 else (-(ax * dx + ay * dy) / lengthSquared).coerceIn(0.0, 1.0)
        return hypot(ax + t * dx, ay + t * dy)
    }

    private const val METERS_PER_DEGREE = 111_195.0
}
