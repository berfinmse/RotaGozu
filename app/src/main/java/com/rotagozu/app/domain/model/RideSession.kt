package com.rotagozu.app.domain.model

/** Tamamlanmış bir kaydın özeti. Rota ya da konum noktaları saklanmaz. */
data class RideSession(
    val startedAt: Long,
    val durationMillis: Long,
    val walkedMeters: Double,
    val drivenMeters: Double,
    val detectionCount: Int,
    val harshBrakes: Int,
    val harshTurns: Int,
) {
    val distanceMeters: Double get() = walkedMeters + drivenMeters
}
