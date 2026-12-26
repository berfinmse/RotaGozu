package com.rotagozu.app.domain.reward

import com.rotagozu.app.config.RewardConfig

/** Puan ve rozetlerin hesaplandığı katkı özeti. */
data class ContributionStats(
    val photoReports: Int = 0,
    val plainReports: Int = 0,
    val verifications: Int = 0,
    val walkedMeters: Double = 0.0,
) {
    val reports: Int get() = photoReports + plainReports
}

enum class Badge(val label: String, val description: String, val isEarned: (ContributionStats) -> Boolean) {
    FIRST_REPORT("İlk Bildirim", "İlk engelini bildir", { it.reports >= 1 }),
    FIRST_KM("İlk Kilometre", "Kayıt açıkken 1 km yürü", { it.walkedMeters >= 1_000 }),
    VERIFIER_10("10 Doğrulama", "10 noktayı doğrula", { it.verifications >= 10 }),
    PHOTO_HUNTER("Fotoğraf Avcısı", "10 fotoğraflı bildirim ekle", { it.photoReports >= 10 }),
    WALKER_50KM("50 km Yürüdü", "Kayıt açıkken toplam 50 km yürü", { it.walkedMeters >= 50_000 }),
}

/** @property progress Sonraki seviyeye ilerleme, 0-1. */
data class Level(val number: Int, val progress: Float, val pointsToNext: Int)

/**
 * Puanlar olay olay biriktirilmez, güncel katkılardan yeniden hesaplanır. Böylece bir
 * bildirimi ekleyip silerek puan kazanılamaz ve aynı katkı iki kez sayılmaz.
 */
object RewardCalculator {

    fun points(stats: ContributionStats): Int =
        stats.photoReports * RewardConfig.PHOTO_REPORT_POINTS +
            stats.plainReports * RewardConfig.PLAIN_REPORT_POINTS +
            stats.verifications * RewardConfig.VERIFICATION_POINTS +
            (stats.walkedMeters / 1_000).toInt() * RewardConfig.WALKED_KM_POINTS

    fun badges(stats: ContributionStats): Set<Badge> = Badge.entries.filter { it.isEarned(stats) }.toSet()

    fun level(points: Int): Level {
        val inLevel = points % RewardConfig.POINTS_PER_LEVEL
        return Level(
            number = points / RewardConfig.POINTS_PER_LEVEL + 1,
            progress = inLevel.toFloat() / RewardConfig.POINTS_PER_LEVEL,
            pointsToNext = RewardConfig.POINTS_PER_LEVEL - inLevel,
        )
    }
}
