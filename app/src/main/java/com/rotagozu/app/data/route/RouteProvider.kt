package com.rotagozu.app.data.route

import android.util.Log
import com.rotagozu.app.config.RouteConfig
import com.rotagozu.app.domain.model.MovementMode
import com.rotagozu.app.domain.route.Coordinate
import com.rotagozu.app.domain.route.Route
import com.rotagozu.app.domain.route.decodePolyline
import com.rotagozu.app.domain.route.detourPoint
import com.rotagozu.app.domain.route.lengthMeters
import com.rotagozu.app.domain.route.withoutBacktracking
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** Rota servisi. Başka bir servise (ör. Google Directions) geçmek için bunu uygulamak yeterlidir. */
interface RouteProvider {
    /** @throws IOException Servise ulaşılamazsa veya yol bulunamazsa. */
    suspend fun findRoutes(from: Coordinate, to: Coordinate, mode: MovementMode): List<Route>
}

/** OpenStreetMap verisiyle çalışan, anahtar istemeyen açık OSRM sunucusu. */
class OsrmRouteProvider : RouteProvider {

    override suspend fun findRoutes(from: Coordinate, to: Coordinate, mode: MovementMode): List<Route> {
        val routes = request(listOf(from, to), mode).toMutableList()
        // Sunucu çoğu zaman tek yol önerir; çizginin iki yanından geçen yollar da istenir.
        for (side in listOf(1.0, -1.0)) {
            if (routes.size >= RouteConfig.MAX_ALTERNATIVES) break
            try {
                routes += request(listOf(from, detourPoint(from, to, side), to), mode).map(::trimmed)
            } catch (e: IOException) {
                Log.i(TAG, "Ek alternatif bulunamadı", e)
            }
        }
        val shortest = routes.minOf { it.distanceMeters }
        return routes
            .distinctBy { it.distanceMeters.toInt() }
            .filter { it.distanceMeters <= shortest * RouteConfig.MAX_LENGTH_RATIO }
            .take(RouteConfig.MAX_ALTERNATIVES)
    }

    /** Kırpılan kısmın oranında süre ve mesafe de kısaltılır. */
    private fun trimmed(route: Route): Route {
        val points = withoutBacktracking(route.points)
        if (points.size < 2) return route
        val ratio = lengthMeters(points) / lengthMeters(route.points)
        return Route(points, route.distanceMeters * ratio, route.durationSeconds * ratio)
    }

    private suspend fun request(stops: List<Coordinate>, mode: MovementMode): List<Route> {
        val server = if (mode == MovementMode.DRIVING) "routed-car" else "routed-foot"
        val path = stops.joinToString(";") { "${it.longitude},${it.latitude}" }
        val response = httpGet("$BASE_URL/$server/route/v1/driving/$path?alternatives=true&overview=full")
        try {
            val routes = JSONObject(response).getJSONArray("routes")
            return List(routes.length()) { routes.getJSONObject(it) }.map {
                Route(
                    points = decodePolyline(it.getString("geometry")),
                    distanceMeters = it.getDouble("distance"),
                    durationSeconds = it.getDouble("duration"),
                )
            }.filter { it.points.size >= 2 }.ifEmpty { throw IOException("Rota bulunamadı") }
        } catch (e: JSONException) {
            throw IOException("Beklenmeyen rota yanıtı", e)
        }
    }

    private companion object {
        const val TAG = "OsrmRouteProvider"
        const val BASE_URL = "https://routing.openstreetmap.de"
    }
}

/** İnternetsiz demo için düz ve iki yandan kavisli örnek yollar üretir; sokakları izlemez. */
class MockRouteProvider : RouteProvider {

    override suspend fun findRoutes(from: Coordinate, to: Coordinate, mode: MovementMode): List<Route> {
        val speed = if (mode == MovementMode.DRIVING) 9.0 else 1.3
        return listOf(0.0, 1.0, -1.0).map { side ->
            val points = if (side == 0.0) listOf(from, to) else listOf(from, detourPoint(from, to, side), to)
            val distance = lengthMeters(points)
            Route(points, distance, distance / speed, isDemo = true)
        }
    }
}

/** Asıl servise ulaşılamazsa yedeğe geçer. */
class FallbackRouteProvider(
    private val primary: RouteProvider,
    private val fallback: RouteProvider,
) : RouteProvider {
    override suspend fun findRoutes(from: Coordinate, to: Coordinate, mode: MovementMode): List<Route> = try {
        primary.findRoutes(from, to, mode)
    } catch (e: IOException) {
        Log.w("RouteProvider", "Rota servisine ulaşılamadı, örnek rota gösteriliyor", e)
        fallback.findRoutes(from, to, mode)
    }
}
