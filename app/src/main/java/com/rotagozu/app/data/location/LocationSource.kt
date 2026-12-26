package com.rotagozu.app.data.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.rotagozu.app.domain.model.LocationSample
import kotlinx.coroutines.tasks.await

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
                    onLocation(location.toSample())
                }
            }
        }
        callback = newCallback
        client.requestLocationUpdates(request, newCallback, looper)
    }

    /** Tek seferlik, taze konum; alınamazsa null. Konum izni verilmiş olmalıdır. */
    @SuppressLint("MissingPermission")
    suspend fun current(): LocationSample? {
        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setDurationMillis(CURRENT_TIMEOUT_MILLIS)
            .setMaxUpdateAgeMillis(CURRENT_MAX_AGE_MILLIS)
            .build()
        return try {
            client.getCurrentLocation(request, null).await()?.toSample()
        } catch (_: ApiException) {
            null // Cihazda konum hizmeti kapalı ya da kullanılamıyor.
        }
    }

    fun stop() {
        callback?.let(client::removeLocationUpdates)
        callback = null
    }

    private fun Location.toSample() = LocationSample(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracy,
        speed = if (hasSpeed()) speed else null,
        bearing = if (hasBearing()) bearing else null,
        elapsedMillis = elapsedRealtimeNanos / 1_000_000,
    )

    private companion object {
        const val INTERVAL_MILLIS = 1_000L
        const val CURRENT_TIMEOUT_MILLIS = 15_000L
        const val CURRENT_MAX_AGE_MILLIS = 5_000L
    }
}
