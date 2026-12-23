package com.rotagozu.app.data.location

import android.annotation.SuppressLint
import android.content.Context
import android.os.Looper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.rotagozu.app.domain.model.LocationSample

/** FusedLocationProvider üzerinden düzenli konum alır. */
class LocationSource(context: Context) {

    private val client = LocationServices.getFusedLocationProviderClient(context)
    private var callback: LocationCallback? = null

    /**
     * Konum izni verilmiş olmalıdır; servis bunu başlamadan önce kontrol eder.
     * Sonuçlar [looper] iş parçacığında iletilir.
     */
    @SuppressLint("MissingPermission")
    fun start(looper: Looper, onLocation: (LocationSample) -> Unit) {
        stop()
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, INTERVAL_MILLIS).build()
        val newCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { location ->
                    onLocation(
                        LocationSample(
                            latitude = location.latitude,
                            longitude = location.longitude,
                            accuracyMeters = location.accuracy,
                            speed = if (location.hasSpeed()) location.speed else null,
                            elapsedMillis = location.elapsedRealtimeNanos / 1_000_000,
                        ),
                    )
                }
            }
        }
        callback = newCallback
        client.requestLocationUpdates(request, newCallback, looper)
    }

    fun stop() {
        callback?.let(client::removeLocationUpdates)
        callback = null
    }

    private companion object {
        const val INTERVAL_MILLIS = 1_000L
    }
}
