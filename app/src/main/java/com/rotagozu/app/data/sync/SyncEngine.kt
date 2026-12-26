package com.rotagozu.app.data.sync

import androidx.room.withTransaction
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.local.AppDatabase
import com.rotagozu.app.data.local.EarnedBadgeEntity
import com.rotagozu.app.data.local.ObstaclePointEntity
import com.rotagozu.app.data.local.ReportEntity
import com.rotagozu.app.data.local.SyncCursorEntity
import com.rotagozu.app.data.local.VerificationEntity
import com.rotagozu.app.data.obstacle.PhotoStore
import com.rotagozu.app.data.profile.ProfileRepository
import com.rotagozu.app.data.remote.RemoteDataSource
import com.rotagozu.app.data.remote.RemoteProfile
import com.rotagozu.app.data.remote.RemoteReport
import com.rotagozu.app.data.remote.RemoteVerification
import com.rotagozu.app.data.settings.SettingsRepository
import com.rotagozu.app.domain.model.AppUser
import com.rotagozu.app.domain.model.ObstacleCategory
import com.rotagozu.app.domain.model.ReportSource
import kotlinx.coroutines.flow.first

/**
 * Room ile uzak kaynağı eşitler. Önce bu cihazdaki değişiklikler gönderilir, sonra
 * diğerlerinin değişiklikleri alınır. Yarıda kalırsa baştan çalıştırmak güvenlidir.
 *
 * Yalnızca oturum sahibinin kayıtları gönderilir; misafir kayıtları cihazda kalır.
 */
class SyncEngine(
    private val database: AppDatabase,
    private val remote: RemoteDataSource,
    private val photoStore: PhotoStore,
    private val authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository,
    private val profileRepository: ProfileRepository,
) {
    private val dao = database.obstacleDao()
    private val accountDao = database.accountDao()

    suspend fun sync() {
        val user = authRepository.currentUser.first()
        if (user != null) {
            pushDeletions(user)
            pushReports(user)
            pushVerifications(user)
        }
        pullReports()
        pullVerifications()
        // Puan, buluttan gelen eski bildirimleri de kapsasın diye profil en son gönderilir.
        if (user != null) syncProfile(user)
    }

    private suspend fun pushDeletions(user: AppUser) {
        dao.findDeletedReports(user.uid).forEach { deleted ->
            remote.deleteImage(photoPath(user.uid, deleted.reportId))
            remote.deleteReport(deleted.reportId, user.uid)
            dao.forgetDeletedReport(deleted.reportId)
        }
    }

    private suspend fun pushReports(user: AppUser) {
        dao.findPendingReports(user.uid).forEach { report ->
            val path = photoPath(user.uid, report.id)
            val photoUrl = when {
                report.photoUrl != null -> report.photoUrl
                report.photoName != null -> remote.uploadImage(path, photoStore.file(report.photoName))
                else -> {
                    // Kullanıcı düzenlerken fotoğrafı kaldırmış olabilir. Türü belirsiz
                    // tespitler hiç düzenlenmemiştir, onlar için istek yapılmaz.
                    if (report.category != ObstacleCategory.UNCLASSIFIED) remote.deleteImage(path)
                    null
                }
            }
            remote.pushReport(report.toRemote(photoUrl))
            // Gönderim sırasında kullanıcı kaydı yeniden değiştirdiyse bekliyor olarak kalır.
            database.withTransaction {
                if (dao.findReport(report.id) == report) {
                    dao.updateReport(report.copy(photoUrl = photoUrl, pending = false))
                }
            }
        }
    }

    private suspend fun pushVerifications(user: AppUser) {
        dao.findPendingVerifications(user.uid).forEach {
            remote.pushVerification(RemoteVerification(it.pointId, it.userId, it.stillThere, it.createdAt))
            dao.upsertVerification(it.copy(pending = false))
        }
    }

    private suspend fun pullReports() {
        val changes = remote.reportChangesSince(dao.findCursor(REPORTS) ?: 0)
        database.withTransaction {
            changes.updated.forEach { applyReport(it) }
            changes.deletedIds.forEach { id ->
                val local = dao.findReport(id) ?: return@forEach
                dao.deleteReport(id)
                dao.refreshPoint(local.pointId)
                local.photoName?.let(photoStore::delete)
            }
            dao.saveCursor(SyncCursorEntity(REPORTS, changes.cursor))
        }
    }

    private suspend fun applyReport(report: RemoteReport) {
        val local = dao.findReport(report.id)
        // Bu cihazda bekleyen değişiklik ya da silme varsa yerel hâli geçerlidir.
        if (local?.pending == true || dao.isDeletedLocally(report.id)) return
        if (dao.findPoint(report.pointId) == null) {
            dao.insertPoint(ObstaclePointEntity(report.pointId, report.latitude, report.longitude))
        }
        dao.upsertReport(report.toEntity(local))
        dao.refreshPoint(report.pointId)
    }

    private suspend fun pullVerifications() {
        val changes = remote.verificationChangesSince(dao.findCursor(VERIFICATIONS) ?: 0)
        database.withTransaction {
            changes.added.forEach {
                // Noktanın bütün kayıtları silinmişse doğrulamasının da anlamı kalmaz.
                if (dao.findPoint(it.pointId) != null) {
                    dao.upsertVerification(
                        VerificationEntity(it.pointId, it.userId, it.stillThere, it.createdAt, pending = false),
                    )
                }
            }
            dao.saveCursor(SyncCursorEntity(VERIFICATIONS, changes.cursor))
        }
    }

    private suspend fun syncProfile(user: AppUser) {
        var profile = profileRepository.findOrCreate(user.uid)
        if (!profile.restoredFromCloud) {
            profile = profile.copy(restoredFromCloud = true, pending = true)
            // Kullanıcı bu hesapla başka bir cihazda çalışmışsa oradaki birikimi eklenir.
            remote.fetchProfile(user.uid)?.let { cloud ->
                profile = profile.copy(
                    avatarUrl = if (profile.avatarName == null) cloud.avatarUrl else null,
                    walkedMeters = profile.walkedMeters + cloud.walkedMeters,
                    createdAt = minOf(profile.createdAt, cloud.createdAt),
                )
                cloud.badges.forEach {
                    accountDao.insertBadge(EarnedBadgeEntity(user.uid, it, System.currentTimeMillis()))
                }
                settingsRepository.setProfile(cloud.accessibilityProfile)
            }
            accountDao.updateProfile(profile)
        }
        if (!profile.pending) return

        val avatarName = profile.avatarName
        val avatarUrl = profile.avatarUrl
            ?: avatarName?.let { remote.uploadImage("avatars/${user.uid}.jpg", photoStore.file(it)) }
        val summary = profileRepository.observe(user).first()
        remote.pushProfile(
            user.uid,
            RemoteProfile(
                name = user.displayName,
                avatarUrl = avatarUrl,
                accessibilityProfile = settingsRepository.settings.first().profile,
                points = summary.points,
                badges = summary.badges,
                walkedMeters = profile.walkedMeters,
                createdAt = profile.createdAt,
            ),
        )
        database.withTransaction {
            if (accountDao.findProfile(user.uid) == profile) {
                accountDao.updateProfile(profile.copy(avatarUrl = avatarUrl, pending = false))
            }
        }
    }

    private companion object {
        const val REPORTS = "reports"
        const val VERIFICATIONS = "verifications"

        fun photoPath(userId: String, reportId: String) = "photos/$userId/$reportId.jpg"
    }
}

private const val DAY_MILLIS = 24 * 60 * 60 * 1000L
private const val ANONYMOUS_NAME = "Bir kullanıcı"

/**
 * Sensör tespitleri art arda geldiği için ad ve saatleriyle paylaşılsaydı kullanıcının
 * izlediği yol çıkarılabilirdi. Bu yüzden adsız ve yalnızca gün bilgisiyle gönderilir.
 */
private fun ReportEntity.toRemote(photoUrl: String?): RemoteReport {
    val isSensor = source == ReportSource.SENSOR
    return RemoteReport(
        id = id,
        pointId = pointId,
        userId = userId,
        userName = if (isSensor) ANONYMOUS_NAME else userName,
        source = source,
        category = category,
        note = note,
        photoUrl = photoUrl,
        mode = mode,
        severity = severity,
        latitude = latitude,
        longitude = longitude,
        createdAt = if (isSensor) createdAt / DAY_MILLIS * DAY_MILLIS else createdAt,
    )
}

/** @param local Aynı kaydın cihazdaki hâli; buluta gönderilmeyen ayrıntılar ondan korunur. */
private fun RemoteReport.toEntity(local: ReportEntity?) = ReportEntity(
    id = id,
    pointId = pointId,
    userId = userId,
    userName = if (local != null && source == ReportSource.SENSOR) local.userName else userName,
    source = source,
    category = category,
    note = note,
    photoName = local?.photoName,
    mode = mode,
    severity = severity,
    latitude = latitude,
    longitude = longitude,
    createdAt = local?.createdAt ?: createdAt,
    photoUrl = photoUrl,
    pending = false,
)
