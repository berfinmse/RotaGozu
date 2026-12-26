package com.rotagozu.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rotagozu.app.domain.reward.Badge

/** Kullanıcının bu cihazdaki profil verisi. Ad ve e-posta oturum bilgisinde durur. */
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val userId: String,
    val avatarName: String? = null,
    val avatarUrl: String? = null,
    val walkedMeters: Double = 0.0,
    val createdAt: Long,
    /** Buluttaki profil bu cihaza bir kez aktarıldı mı? */
    val restoredFromCloud: Boolean = false,
    val pending: Boolean = true,
)

/** Kazanılan rozet, katkılar sonradan silinse de geri alınmaz. */
@Entity(tableName = "earned_badges", primaryKeys = ["userId", "badge"])
data class EarnedBadgeEntity(val userId: String, val badge: Badge, val earnedAt: Long)

/** Kayıt özeti. Buluta gönderilmez; konum noktaları hiç saklanmaz. */
@Entity(tableName = "sessions", indices = [Index("userId")])
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: String,
    val startedAt: Long,
    val durationMillis: Long,
    val walkedMeters: Double,
    val drivenMeters: Double,
    val detectionCount: Int,
    val harshBrakes: Int,
    val harshTurns: Int,
)

/** Cihazda silinmiş, silindiği buluta henüz bildirilmemiş kayıt. */
@Entity(tableName = "deleted_reports")
data class DeletedReportEntity(@PrimaryKey val reportId: String, val userId: String)

/** Buluttan en son hangi ana kadar veri alındığı. */
@Entity(tableName = "sync_cursors")
data class SyncCursorEntity(@PrimaryKey val name: String, @ColumnInfo(name = "position") val position: Long)
