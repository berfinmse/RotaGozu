package com.rotagozu.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.rotagozu.app.domain.model.MovementMode
import kotlinx.coroutines.flow.Flow

@Dao
interface ObstacleDao {

    @Transaction
    @Query("SELECT * FROM obstacle_points")
    fun observeAll(): Flow<List<ObstacleWithDetails>>

    @Query("SELECT * FROM obstacle_points WHERE id = :id")
    suspend fun findPoint(id: String): ObstaclePointEntity?

    @Query(
        "SELECT * FROM obstacle_points WHERE latitude BETWEEN :minLat AND :maxLat " +
            "AND longitude BETWEEN :minLon AND :maxLon",
    )
    suspend fun findPointsInBox(minLat: Double, maxLat: Double, minLon: Double, maxLon: Double): List<ObstaclePointEntity>

    @Insert
    suspend fun insertPoint(point: ObstaclePointEntity)

    @Update
    suspend fun updatePoint(point: ObstaclePointEntity)

    @Query("DELETE FROM obstacle_points WHERE id = :id")
    suspend fun deletePoint(id: String)

    @Query("SELECT * FROM reports WHERE id = :id")
    suspend fun findReport(id: String): ReportEntity?

    @Query("SELECT * FROM reports WHERE pointId = :pointId")
    suspend fun findReportsOf(pointId: String): List<ReportEntity>

    @Insert
    suspend fun insertReport(report: ReportEntity)

    @Upsert
    suspend fun upsertReport(report: ReportEntity)

    @Update
    suspend fun updateReport(report: ReportEntity)

    @Query("DELETE FROM reports WHERE id = :id")
    suspend fun deleteReport(id: String)

    /** Kullanıcı bu noktayı daha önce yanıtladıysa eklemez ve -1 döndürür. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVerification(verification: VerificationEntity): Long

    @Upsert
    suspend fun upsertVerification(verification: VerificationEntity)

    /** Noktayı kayıtlarının ortasına taşır; kaydı kalmadıysa siler. */
    @Transaction
    suspend fun refreshPoint(pointId: String) {
        val reports = findReportsOf(pointId)
        if (reports.isEmpty()) {
            deletePoint(pointId)
        } else {
            updatePoint(
                ObstaclePointEntity(
                    id = pointId,
                    latitude = reports.map { it.latitude }.average(),
                    longitude = reports.map { it.longitude }.average(),
                ),
            )
        }
    }

    // --- Katkı özeti ---

    @Query("SELECT * FROM reports WHERE userId = :userId")
    fun observeReportsOf(userId: String): Flow<List<ReportEntity>>

    @Query("SELECT COUNT(*) FROM verifications WHERE userId = :userId")
    fun observeVerificationCount(userId: String): Flow<Int>

    @Query("UPDATE reports SET userName = :name, pending = 1 WHERE userId = :userId")
    suspend fun renameReporter(userId: String, name: String)

    // --- Senkronizasyon ---

    @Query("SELECT * FROM reports WHERE pending = 1 AND userId = :userId")
    suspend fun findPendingReports(userId: String): List<ReportEntity>

    @Query("SELECT * FROM verifications WHERE pending = 1 AND userId = :userId")
    suspend fun findPendingVerifications(userId: String): List<VerificationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeletedReport(deleted: DeletedReportEntity)

    @Query("SELECT * FROM deleted_reports WHERE userId = :userId")
    suspend fun findDeletedReports(userId: String): List<DeletedReportEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM deleted_reports WHERE reportId = :reportId)")
    suspend fun isDeletedLocally(reportId: String): Boolean

    @Query("DELETE FROM deleted_reports WHERE reportId = :reportId")
    suspend fun forgetDeletedReport(reportId: String)

    @Query("SELECT position FROM sync_cursors WHERE name = :name")
    suspend fun findCursor(name: String): Long?

    @Upsert
    suspend fun saveCursor(cursor: SyncCursorEntity)

    /** Verilen andan sonraki, noktasının türü henüz hiç belirtilmemiş tespitler; en şiddetlisi önce. */
    @Query(
        "SELECT * FROM reports WHERE source = 'SENSOR' AND createdAt >= :since AND mode = :mode " +
            "AND pointId NOT IN (SELECT pointId FROM reports WHERE category != 'UNCLASSIFIED') " +
            "ORDER BY severity DESC",
    )
    suspend fun findUnclassifiedDetections(since: Long, mode: MovementMode): List<ReportEntity>
}
