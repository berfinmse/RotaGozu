package com.rotagozu.app.data.profile

import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.local.AppDatabase
import com.rotagozu.app.data.local.EarnedBadgeEntity
import com.rotagozu.app.data.local.ProfileEntity
import com.rotagozu.app.data.obstacle.PhotoStore
import com.rotagozu.app.data.settings.SettingsRepository
import com.rotagozu.app.domain.model.AccessibilityProfile
import com.rotagozu.app.domain.model.AppUser
import com.rotagozu.app.domain.model.ReportSource
import com.rotagozu.app.domain.reward.Badge
import com.rotagozu.app.domain.reward.ContributionStats
import com.rotagozu.app.domain.reward.RewardCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Kullanıcının profil, puan ve rozet özeti. */
data class ProfileSummary(
    val avatarName: String?,
    val avatarUrl: String?,
    val points: Int,
    val badges: Set<Badge>,
    val stats: ContributionStats,
)

class ProfileRepository(
    database: AppDatabase,
    private val authRepository: AuthRepository,
    private val settingsRepository: SettingsRepository,
    private val photoStore: PhotoStore,
    private val onLocalChange: () -> Unit = {},
) {
    private val dao = database.accountDao()
    private val obstacleDao = database.obstacleDao()

    fun observe(user: AppUser): Flow<ProfileSummary> = combine(
        dao.observeProfile(user.uid),
        dao.observeBadges(user.uid),
        obstacleDao.observeReportsOf(user.uid),
        obstacleDao.observeVerificationCount(user.uid),
    ) { profile, badges, reports, verifications ->
        // Türü sonradan belirtilen sensör tespitleri de fotoğraf eklendiyse bildirim sayılır.
        val photoReports = reports.count { it.photoName != null || it.photoUrl != null }
        val plainReports = reports.count {
            it.source == ReportSource.MANUAL && it.photoName == null && it.photoUrl == null
        }
        val stats = ContributionStats(photoReports, plainReports, verifications, profile?.walkedMeters ?: 0.0)
        ProfileSummary(
            avatarName = profile?.avatarName,
            avatarUrl = profile?.avatarUrl,
            points = RewardCalculator.points(stats),
            badges = badges.map { it.badge }.toSet(),
            stats = stats,
        )
    }

    suspend fun findOrCreate(userId: String): ProfileEntity {
        dao.insertProfileIfMissing(ProfileEntity(userId, createdAt = System.currentTimeMillis()))
        return checkNotNull(dao.findProfile(userId))
    }

    suspend fun rename(user: AppUser, name: String) {
        authRepository.updateDisplayName(name)
        obstacleDao.renameReporter(user.uid, name)
        markChanged(user.uid)
    }

    suspend fun setAvatar(userId: String, photoName: String) {
        val old = findOrCreate(userId)
        dao.updateProfile(old.copy(avatarName = photoName, avatarUrl = null, pending = true))
        old.avatarName?.let(photoStore::delete)
        onLocalChange()
    }

    suspend fun setAccessibilityProfile(user: AppUser?, profile: AccessibilityProfile) {
        settingsRepository.setProfile(profile)
        if (user != null) markChanged(user.uid)
    }

    suspend fun addWalkedMeters(userId: String, meters: Double) {
        findOrCreate(userId)
        dao.addWalkedMeters(userId, meters)
        onLocalChange()
    }

    /** Hak edilmiş ama henüz verilmemiş rozetleri kaydeder ve yeni kazanılanları döndürür. */
    suspend fun awardBadges(userId: String, stats: ContributionStats): List<Badge> {
        val now = System.currentTimeMillis()
        return RewardCalculator.badges(stats).filter { dao.insertBadge(EarnedBadgeEntity(userId, it, now)) != -1L }
    }

    /** Puan ya da rozet değiştiğinde bulut belgesinin yenilenmesini ister. */
    suspend fun markChanged(userId: String) {
        findOrCreate(userId)
        dao.markProfilePending(userId)
        onLocalChange()
    }
}
