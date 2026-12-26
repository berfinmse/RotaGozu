package com.rotagozu.app.data.obstacle

import androidx.room.withTransaction
import com.rotagozu.app.config.ObstacleConfig
import com.rotagozu.app.data.local.AppDatabase
import com.rotagozu.app.data.local.DeletedReportEntity
import com.rotagozu.app.data.local.ObstaclePointEntity
import com.rotagozu.app.data.local.ObstacleWithDetails
import com.rotagozu.app.data.local.ReportEntity
import com.rotagozu.app.data.local.VerificationEntity
import com.rotagozu.app.domain.model.AppUser
import com.rotagozu.app.domain.model.DetectedAnomaly
import com.rotagozu.app.domain.model.MovementMode
import com.rotagozu.app.domain.model.Obstacle
import com.rotagozu.app.domain.model.ObstacleCategory
import com.rotagozu.app.domain.model.ObstacleReport
import com.rotagozu.app.domain.model.ReportSource
import com.rotagozu.app.domain.model.Verification
import com.rotagozu.app.domain.obstacle.ConfidenceCalculator
import com.rotagozu.app.domain.obstacle.categoryOf
import com.rotagozu.app.domain.obstacle.nearestWithinMergeRadius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.util.UUID
import kotlin.math.cos

/** Bildirim formunun kullanıcıdan aldığı bilgiler. */
data class ReportDraft(
    val category: ObstacleCategory,
    val note: String,
    val photoName: String?,
    val photoUrl: String? = null,
)

/**
 * Engel noktalarının tek kaynağı. Yeni kayıtları yakındaki noktayla birleştirir,
 * tür ve güven skorunu bağlı kayıtlardan hesaplar.
 */
class ObstacleRepository(
    private val database: AppDatabase,
    private val photoStore: PhotoStore,
    /** Buluta gönderilecek bir değişiklik olduğunda çağrılır. */
    private val onLocalChange: () -> Unit = {},
) {
    private val dao = database.obstacleDao()

    val obstacles: Flow<List<Obstacle>> = dao.observeAll()
        .map { rows -> rows.map { it.toObstacle() } }
        .flowOn(Dispatchers.Default)

    suspend fun addDetection(anomaly: DetectedAnomaly, user: AppUser) = insertReport(
        user = user,
        source = ReportSource.SENSOR,
        draft = ReportDraft(ObstacleCategory.UNCLASSIFIED, note = "", photoName = null),
        latitude = anomaly.location.latitude,
        longitude = anomaly.location.longitude,
        createdAt = anomaly.detectedAt,
        mode = anomaly.mode,
        severity = anomaly.severity,
    )

    suspend fun addReport(draft: ReportDraft, latitude: Double, longitude: Double, user: AppUser) =
        insertReport(user, ReportSource.MANUAL, draft, latitude, longitude, System.currentTimeMillis())

    private suspend fun insertReport(
        user: AppUser,
        source: ReportSource,
        draft: ReportDraft,
        latitude: Double,
        longitude: Double,
        createdAt: Long,
        mode: MovementMode? = null,
        severity: Float? = null,
    ) {
        database.withTransaction {
            val point = findNearbyPoint(latitude, longitude)
                ?: ObstaclePointEntity(newId(), latitude, longitude).also { dao.insertPoint(it) }
            dao.insertReport(
                ReportEntity(
                    id = newId(),
                    pointId = point.id,
                    userId = user.uid,
                    userName = user.displayName,
                    source = source,
                    category = draft.category,
                    note = draft.note.trim(),
                    photoName = draft.photoName,
                    mode = mode,
                    severity = severity,
                    latitude = latitude,
                    longitude = longitude,
                    createdAt = createdAt,
                ),
            )
            dao.refreshPoint(point.id)
        }
        onLocalChange()
    }

    /** Yalnızca kaydın sahibi değiştirebilir; başkasının kaydıysa hiçbir şey yapmaz. */
    suspend fun updateReport(reportId: String, draft: ReportDraft, userId: String) {
        val old = dao.findReport(reportId)?.takeIf { it.userId == userId } ?: return
        dao.updateReport(
            old.copy(
                category = draft.category,
                note = draft.note.trim(),
                photoName = draft.photoName,
                photoUrl = draft.photoUrl,
                pending = true,
            ),
        )
        if (old.photoName != null && old.photoName != draft.photoName) photoStore.delete(old.photoName)
        onLocalChange()
    }

    /** Yalnızca kaydın sahibi silebilir. Son kaydı silinen nokta haritadan da kalkar. */
    suspend fun deleteReport(reportId: String, userId: String) {
        val report = dao.findReport(reportId)?.takeIf { it.userId == userId } ?: return
        database.withTransaction {
            dao.deleteReport(reportId)
            dao.insertDeletedReport(DeletedReportEntity(reportId, userId))
            dao.refreshPoint(report.pointId)
        }
        report.photoName?.let(photoStore::delete)
        onLocalChange()
    }

    /** Kullanıcının daha önce verdiği yanıt varsa değişmez. */
    suspend fun verify(pointId: String, stillThere: Boolean, userId: String) {
        dao.insertVerification(VerificationEntity(pointId, userId, stillThere, System.currentTimeMillis()))
        onLocalChange()
    }

    /** Kayıttan sonra kullanıcıya ne olduğu sorulacak noktalar; en şiddetlisi önce. */
    suspend fun pointsToAskAbout(sinceMillis: Long): List<String> =
        dao.findUnclassifiedDetections(sinceMillis, MovementMode.WALKING)
            .map { it.pointId }
            .distinct()
            .take(ObstacleConfig.MAX_FOLLOW_UP_QUESTIONS)

    private suspend fun findNearbyPoint(latitude: Double, longitude: Double): ObstaclePointEntity? {
        // Önce kaba bir kutuyla aday sayısı azaltılır, sonra gerçek mesafe ölçülür.
        val latDelta = ObstacleConfig.MERGE_RADIUS_M / METERS_PER_DEGREE
        val lonDelta = latDelta / cos(Math.toRadians(latitude)).coerceAtLeast(MIN_COSINE)
        val candidates = dao.findPointsInBox(
            latitude - latDelta, latitude + latDelta, longitude - lonDelta, longitude + lonDelta,
        )
        return nearestWithinMergeRadius(latitude, longitude, candidates) { it.latitude to it.longitude }
    }

    private fun newId() = UUID.randomUUID().toString()

    private companion object {
        const val METERS_PER_DEGREE = 111_000.0

        /** Kutuplara yakın enlemlerde sıfıra bölmeyi önler. */
        const val MIN_COSINE = 0.01
    }
}

private fun ObstacleWithDetails.toObstacle(): Obstacle {
    val reports = reports.map { it.toReport() }.sortedByDescending { it.createdAt }
    val verifications = verifications.map { Verification(it.userId, it.stillThere) }
    return Obstacle(
        id = point.id,
        latitude = point.latitude,
        longitude = point.longitude,
        category = categoryOf(reports),
        confidence = ConfidenceCalculator.calculate(reports, verifications),
        reports = reports,
        verifications = verifications,
    )
}

fun ReportEntity.toReport() = ObstacleReport(
    id = id,
    pointId = pointId,
    userId = userId,
    userName = userName,
    source = source,
    category = category,
    note = note,
    photoName = photoName,
    photoUrl = photoUrl,
    mode = mode,
    severity = severity,
    latitude = latitude,
    longitude = longitude,
    createdAt = createdAt,
)
