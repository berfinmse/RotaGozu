package com.rotagozu.app.domain.route

import com.rotagozu.app.domain.model.Obstacle

data class Coordinate(val latitude: Double, val longitude: Double)

/** Rota servisinden gelen, henüz puanlanmamış yol. */
data class Route(
    val points: List<Coordinate>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    /** Rota servisine ulaşılamadığında üretilen, sokakları izlemeyen örnek yol. */
    val isDemo: Boolean = false,
)

/**
 * @property penaltySeconds Üzerindeki engellerin seçili profile göre toplam cezası.
 * @property accessibilityScore 0-100; engelsiz yol 100'dür.
 */
data class ScoredRoute(
    val route: Route,
    val obstacles: List<Obstacle>,
    val penaltySeconds: Double,
    val accessibilityScore: Int,
) {
    /** Sıralama ölçütü: süre + engel cezası. */
    val cost: Double get() = route.durationSeconds + penaltySeconds
}
