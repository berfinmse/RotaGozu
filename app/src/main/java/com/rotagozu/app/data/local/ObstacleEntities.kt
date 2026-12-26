package com.rotagozu.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.rotagozu.app.domain.model.MovementMode
import com.rotagozu.app.domain.model.ObstacleCategory
import com.rotagozu.app.domain.model.ReportSource

/** Konumu, bağlı kayıtların ortalamasıdır. */
@Entity(tableName = "obstacle_points", indices = [Index("latitude", "longitude")])
data class ObstaclePointEntity(
    @PrimaryKey val id: String,
    val latitude: Double,
    val longitude: Double,
)

@Entity(
    tableName = "reports",
    foreignKeys = [
        ForeignKey(
            entity = ObstaclePointEntity::class,
            parentColumns = ["id"],
            childColumns = ["pointId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("pointId"), Index("userId")],
)
data class ReportEntity(
    @PrimaryKey val id: String,
    val pointId: String,
    val userId: String,
    val userName: String,
    val source: ReportSource,
    val category: ObstacleCategory,
    val note: String,
    val photoName: String?,
    val mode: MovementMode?,
    val severity: Float?,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long,
    /** Fotoğrafın buluttaki adresi; yalnızca bu cihazdaysa null. */
    val photoUrl: String? = null,
    /** Bu cihazda değişti, buluta henüz gönderilmedi. */
    @ColumnInfo(defaultValue = "1") val pending: Boolean = true,
)

/** Birincil anahtar (nokta, kullanıcı) olduğu için bir kullanıcı aynı noktayı ikinci kez doğrulayamaz. */
@Entity(
    tableName = "verifications",
    primaryKeys = ["pointId", "userId"],
    foreignKeys = [
        ForeignKey(
            entity = ObstaclePointEntity::class,
            parentColumns = ["id"],
            childColumns = ["pointId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class VerificationEntity(
    val pointId: String,
    val userId: String,
    val stillThere: Boolean,
    val createdAt: Long,
    @ColumnInfo(defaultValue = "1") val pending: Boolean = true,
)

/** Nokta ile ona bağlı bütün kayıtlar. */
data class ObstacleWithDetails(
    @Embedded val point: ObstaclePointEntity,
    @Relation(parentColumn = "id", entityColumn = "pointId")
    val reports: List<ReportEntity>,
    @Relation(parentColumn = "id", entityColumn = "pointId")
    val verifications: List<VerificationEntity>,
)
