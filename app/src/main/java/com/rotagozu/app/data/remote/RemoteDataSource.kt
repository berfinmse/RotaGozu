package com.rotagozu.app.data.remote

import com.rotagozu.app.domain.model.AccessibilityProfile
import com.rotagozu.app.domain.model.MovementMode
import com.rotagozu.app.domain.model.ObstacleCategory
import com.rotagozu.app.domain.model.ReportSource
import com.rotagozu.app.domain.reward.Badge
import java.io.File

data class RemoteReport(
    val id: String,
    val pointId: String,
    val userId: String,
    val userName: String,
    val source: ReportSource,
    val category: ObstacleCategory,
    val note: String,
    val photoUrl: String?,
    val mode: MovementMode?,
    val severity: Float?,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Long,
)

data class RemoteVerification(
    val pointId: String,
    val userId: String,
    val stillThere: Boolean,
    val createdAt: Long,
)

/** `users/{uid}` belgesinin içeriği. */
data class RemoteProfile(
    val name: String,
    val avatarUrl: String?,
    val accessibilityProfile: AccessibilityProfile,
    val points: Int,
    val badges: Set<Badge>,
    val walkedMeters: Double,
    val createdAt: Long,
)

/** Son alınandan beri değişen kayıtlar. */
data class ReportChanges(
    val updated: List<RemoteReport>,
    val deletedIds: List<String>,
    /** Bir sonraki istekte verilecek konum. */
    val cursor: Long,
)

data class VerificationChanges(val added: List<RemoteVerification>, val cursor: Long)

/**
 * Kullanıcılar arasında paylaşılan verinin uzak kaynağı. Firebase varsa
 * [FirebaseRemoteDataSource], yoksa [InMemoryRemoteDataSource] kullanılır.
 */
interface RemoteDataSource {

    /** Dosyayı yükler ve adresini döndürür; depolama hizmeti kullanılamıyorsa null. */
    suspend fun uploadImage(path: String, file: File): String?

    suspend fun deleteImage(path: String)

    suspend fun pushReport(report: RemoteReport)

    /** İçeriği siler, geriye yalnızca diğer cihazların öğrenmesi için "silindi" işareti bırakır. */
    suspend fun deleteReport(reportId: String, userId: String)

    /** Kullanıcı bu noktayı daha önce yanıtladıysa ilk yanıtı korunur. */
    suspend fun pushVerification(verification: RemoteVerification)

    suspend fun pushProfile(userId: String, profile: RemoteProfile)

    suspend fun fetchProfile(userId: String): RemoteProfile?

    suspend fun reportChangesSince(cursor: Long): ReportChanges

    suspend fun verificationChangesSince(cursor: Long): VerificationChanges
}
