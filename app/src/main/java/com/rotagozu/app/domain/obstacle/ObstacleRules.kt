package com.rotagozu.app.domain.obstacle

import com.rotagozu.app.config.ObstacleConfig
import com.rotagozu.app.domain.detection.haversineMeters
import com.rotagozu.app.domain.model.MovementMode
import com.rotagozu.app.domain.model.Obstacle
import com.rotagozu.app.domain.model.ObstacleCategory
import com.rotagozu.app.domain.model.ObstacleReport
import com.rotagozu.app.domain.model.ReportSource

/** Haritanın üstündeki filtreler. */
enum class ObstacleFilter(val label: String) {
    ALL("Tümü"),
    WALKING("Yürüyüş"),
    DRIVING("Sürüş"),
    VERIFIED("Doğrulanmış"),
    MINE("Benimkiler"),
}

val Obstacle.isVerified: Boolean
    get() = confidence >= ObstacleConfig.VERIFIED_THRESHOLD

/** Kullanıcının bu nokta için "Hâlâ var mı?" sorusunu yanıtlama durumu. */
enum class VerificationStatus { ALLOWED, ALREADY_ANSWERED, OWN_REPORT }

/** Herkes bir kez yanıtlar; noktayı elle bildiren kişi kendi bildirimini doğrulayamaz. */
fun Obstacle.verificationStatusFor(userId: String): VerificationStatus = when {
    verifications.any { it.userId == userId } -> VerificationStatus.ALREADY_ANSWERED
    reports.any { it.userId == userId && it.source == ReportSource.MANUAL } -> VerificationStatus.OWN_REPORT
    else -> VerificationStatus.ALLOWED
}

fun Obstacle.matches(filter: ObstacleFilter, userId: String): Boolean = when (filter) {
    ObstacleFilter.ALL -> true
    ObstacleFilter.WALKING -> concerns(MovementMode.WALKING)
    ObstacleFilter.DRIVING -> concerns(MovementMode.DRIVING)
    ObstacleFilter.VERIFIED -> isVerified
    ObstacleFilter.MINE -> reports.any { it.userId == userId }
}

private fun Obstacle.concerns(mode: MovementMode) =
    mode in category.modes || reports.any { it.mode == mode }

/** En çok bildirilen tür; eşitlikte en yeni bildirimin türü. Türsüz tespitler oy sayılmaz. */
fun categoryOf(reports: List<ObstacleReport>): ObstacleCategory {
    val classified = reports
        .filter { it.category != ObstacleCategory.UNCLASSIFIED }
        .sortedByDescending { it.createdAt }
    return classified.groupingBy { it.category }.eachCount()
        .maxByOrNull { it.value }?.key ?: ObstacleCategory.UNCLASSIFIED
}

/** [candidates] içinde birleştirme yarıçapındaki en yakın öğe; yoksa null. */
fun <T> nearestWithinMergeRadius(
    latitude: Double,
    longitude: Double,
    candidates: List<T>,
    position: (T) -> Pair<Double, Double>,
): T? = candidates
    .map { it to position(it).let { (lat, lon) -> haversineMeters(latitude, longitude, lat, lon) } }
    .filter { (_, distance) -> distance <= ObstacleConfig.MERGE_RADIUS_M }
    .minByOrNull { (_, distance) -> distance }
    ?.first
