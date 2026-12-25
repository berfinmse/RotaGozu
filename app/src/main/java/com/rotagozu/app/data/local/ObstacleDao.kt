package com.rotagozu.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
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

    @Update
    suspend fun updateReport(report: ReportEntity)

    @Query("DELETE FROM reports WHERE id = :id")
    suspend fun deleteReport(id: String)

    /** Kullanıcı bu noktayı daha önce yanıtladıysa eklemez ve -1 döndürür. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVerification(verification: VerificationEntity): Long

    /** Verilen andan sonraki, noktasının türü henüz hiç belirtilmemiş tespitler; en şiddetlisi önce. */
    @Query(
        "SELECT * FROM reports WHERE source = 'SENSOR' AND createdAt >= :since AND mode = :mode " +
            "AND pointId NOT IN (SELECT pointId FROM reports WHERE category != 'UNCLASSIFIED') " +
            "ORDER BY severity DESC",
    )
    suspend fun findUnclassifiedDetections(since: Long, mode: MovementMode): List<ReportEntity>
}
