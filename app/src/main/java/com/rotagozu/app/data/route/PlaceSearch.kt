package com.rotagozu.app.data.route

import com.rotagozu.app.domain.route.Coordinate
import org.json.JSONArray
import org.json.JSONException
import java.io.IOException
import java.net.URLEncoder

data class Place(val name: String, val coordinate: Coordinate)

/** OpenStreetMap'in Nominatim servisiyle Türkiye içinde adres arar. */
class PlaceSearch {

    /**
     * "41.0082, 28.9784" gibi koordinatlar internete çıkmadan çözülür.
     * @throws IOException Servise ulaşılamazsa.
     */
    suspend fun search(query: String): List<Place> {
        parseCoordinate(query)?.let { return listOf(Place(query.trim(), it)) }
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val response = httpGet("https://nominatim.openstreetmap.org/search?format=jsonv2&countrycodes=tr&limit=5&q=$encoded")
        try {
            val results = JSONArray(response)
            return List(results.length()) { results.getJSONObject(it) }.map {
                Place(it.getString("display_name"), Coordinate(it.getDouble("lat"), it.getDouble("lon")))
            }
        } catch (e: JSONException) {
            throw IOException("Beklenmeyen arama yanıtı", e)
        }
    }

    private fun parseCoordinate(query: String): Coordinate? {
        val (latitude, longitude) = COORDINATE.matchEntire(query.trim())?.destructured ?: return null
        return Coordinate(latitude.toDouble(), longitude.toDouble())
            .takeIf { it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 }
    }

    private companion object {
        val COORDINATE = Regex("(-?\\d{1,2}\\.\\d+)\\s*[, ]\\s*(-?\\d{1,3}\\.\\d+)")
    }
}
