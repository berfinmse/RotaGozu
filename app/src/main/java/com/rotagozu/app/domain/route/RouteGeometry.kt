package com.rotagozu.app.domain.route

import com.rotagozu.app.config.RouteConfig
import com.rotagozu.app.domain.detection.haversineMeters
import kotlin.math.cos

/**
 * İki noktayı birleştiren çizginin ortasından dik yönde sapan ara nokta.
 * @param side Sapmanın yönü ve oranı: 1 bir yana, -1 öbür yana tam sapma.
 */
fun detourPoint(from: Coordinate, to: Coordinate, side: Double): Coordinate {
    val shrink = cos(Math.toRadians(from.latitude)) // Boylam dereceleri enleme göre kısalır.
    val dx = (to.longitude - from.longitude) * shrink
    val dy = to.latitude - from.latitude
    val ratio = RouteConfig.DETOUR_RATIO * side
    return Coordinate(
        latitude = (from.latitude + to.latitude) / 2 + dx * ratio,
        longitude = (from.longitude + to.longitude) / 2 - dy * ratio / shrink,
    )
}

/**
 * Bir sokağa girip aynı yoldan geri çıkan kısımları siler. Ara nokta yolun kenarına
 * düştüğünde rota servisi böyle gereksiz sapmalar üretir.
 */
fun withoutBacktracking(points: List<Coordinate>): List<Coordinate> {
    val result = mutableListOf<Coordinate>()
    for (point in points) {
        when (point) {
            result.lastOrNull() -> Unit // Yinelenen nokta
            result.getOrNull(result.size - 2) -> result.removeAt(result.lastIndex) // Geri dönülüyor
            else -> result += point
        }
    }
    return result
}

fun lengthMeters(points: List<Coordinate>): Double = points.zipWithNext().sumOf { (a, b) ->
    haversineMeters(a.latitude, a.longitude, b.latitude, b.longitude)
}

/** Google/OSRM "encoded polyline" (5 basamak) metnini koordinatlara çevirir. */
fun decodePolyline(encoded: String): List<Coordinate> {
    val points = mutableListOf<Coordinate>()
    var index = 0
    var latitude = 0
    var longitude = 0

    fun nextDelta(): Int {
        var result = 0
        var shift = 0
        var chunk: Int
        do {
            chunk = encoded[index++].code - 63
            result = result or ((chunk and 0x1f) shl shift)
            shift += 5
        } while (chunk >= 0x20)
        return if (result and 1 != 0) (result shr 1).inv() else result shr 1
    }

    while (index < encoded.length) {
        latitude += nextDelta()
        longitude += nextDelta()
        points += Coordinate(latitude / 1e5, longitude / 1e5)
    }
    return points
}
