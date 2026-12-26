package com.rotagozu.app.domain.reward

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RewardCalculatorTest {

    @Test
    fun `katkisi olmayanin puani ve rozeti yoktur`() {
        assertEquals(0, RewardCalculator.points(ContributionStats()))
        assertTrue(RewardCalculator.badges(ContributionStats()).isEmpty())
    }

    @Test
    fun `puanlar kurallara gore toplanir`() {
        val stats = ContributionStats(photoReports = 2, plainReports = 1, verifications = 3, walkedMeters = 2_900.0)
        // 2×10 + 1×5 + 3×3 + 2 tam km × 5
        assertEquals(44, RewardCalculator.points(stats))
    }

    @Test
    fun `rozetler tam sinirda kazanilir`() {
        assertEquals(setOf(Badge.FIRST_REPORT), RewardCalculator.badges(ContributionStats(plainReports = 1)))
        assertTrue(Badge.VERIFIER_10 !in RewardCalculator.badges(ContributionStats(verifications = 9)))
        assertTrue(Badge.VERIFIER_10 in RewardCalculator.badges(ContributionStats(verifications = 10)))
        assertTrue(Badge.PHOTO_HUNTER !in RewardCalculator.badges(ContributionStats(plainReports = 10)))
        assertTrue(Badge.PHOTO_HUNTER in RewardCalculator.badges(ContributionStats(photoReports = 10)))
        assertTrue(Badge.WALKER_50KM in RewardCalculator.badges(ContributionStats(walkedMeters = 50_000.0)))
    }

    @Test
    fun `seviye ilerlemesi`() {
        assertEquals(Level(1, 0f, 50), RewardCalculator.level(0))
        assertEquals(Level(1, 0.98f, 1), RewardCalculator.level(49))
        assertEquals(Level(3, 0.2f, 40), RewardCalculator.level(110))
    }
}
