package com.rotagozu.app.domain.obstacle

import com.rotagozu.app.config.ObstacleConfig
import com.rotagozu.app.domain.model.MovementMode
import com.rotagozu.app.domain.model.Obstacle
import com.rotagozu.app.domain.model.ObstacleCategory
import com.rotagozu.app.domain.model.ObstacleReport
import com.rotagozu.app.domain.model.ReportSource
import com.rotagozu.app.domain.model.Verification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObstacleRulesTest {

    private fun report(
        user: String = "ayse",
        source: ReportSource = ReportSource.MANUAL,
        category: ObstacleCategory = ObstacleCategory.POTHOLE,
        photo: Boolean = false,
        mode: MovementMode? = null,
        createdAt: Long = 0,
    ) = ObstacleReport(
        "r", "p", user, user, source, category, "", if (photo) "f.jpg" else null, null, mode, null, 41.0, 29.0, createdAt,
    )

    private fun sensor(user: String, mode: MovementMode = MovementMode.WALKING) =
        report(user, ReportSource.SENSOR, ObstacleCategory.UNCLASSIFIED, mode = mode)

    private fun score(reports: List<ObstacleReport>, vararg answers: Boolean) =
        ConfidenceCalculator.calculate(reports, answers.mapIndexed { i, it -> Verification("u$i", it) })

    private fun obstacle(reports: List<ObstacleReport>, verifications: List<Verification> = emptyList()) = Obstacle(
        "p", 41.0, 29.0, categoryOf(reports), ConfidenceCalculator.calculate(reports, verifications),
        reports, verifications,
    )

    @Test
    fun `fotograf sensor tespitinden daha guvenilirdir`() {
        assertTrue(score(listOf(report(photo = true))) > score(listOf(report())))
        assertTrue(score(listOf(report())) > score(listOf(sensor("ayse"))))
    }

    @Test
    fun `ayni kisinin tekrar tespitleri skoru artirmaz farkli kisininki artirir`() {
        val single = score(listOf(sensor("ayse")))
        assertEquals(single, score(List(5) { sensor("ayse") }), 1e-9)
        assertTrue(score(listOf(sensor("ayse"), sensor("ali"))) > single)
    }

    @Test
    fun `tek kisi noktayi dogrulanmis yapamaz ikinci kisinin onayi yapar`() {
        val own = listOf(sensor("ayse"), report(photo = true))
        assertTrue(score(own) < ObstacleConfig.VERIFIED_THRESHOLD)
        assertTrue(score(listOf(report(photo = true)), true) >= ObstacleConfig.VERIFIED_THRESHOLD)
    }

    @Test
    fun `artik yok yaniti skoru dusurur ve skor sinirlar icinde kalir`() {
        val reports = List(30) { report("u$it", photo = true) }
        assertTrue(score(reports, true, true) <= 1.0)
        assertTrue(score(listOf(report()), false) < score(listOf(report())))
        assertEquals(0.0, score(emptyList()), 0.0)
    }

    @Test
    fun `tur cogunluga gore belirlenir turu belirsiz tespit oy sayilmaz`() {
        val reports = listOf(
            sensor("a"), sensor("b"), sensor("c"),
            report("d", category = ObstacleCategory.STAIRS),
        )
        assertEquals(ObstacleCategory.STAIRS, categoryOf(reports))
        assertEquals(ObstacleCategory.UNCLASSIFIED, categoryOf(listOf(sensor("a"))))
    }

    @Test
    fun `esitlikte en yeni bildirimin turu secilir`() {
        val old = report("a", category = ObstacleCategory.STAIRS, createdAt = 1)
        val new = report("b", category = ObstacleCategory.POTHOLE, createdAt = 2)
        assertEquals(ObstacleCategory.POTHOLE, categoryOf(listOf(old, new)))
    }

    @Test
    fun `filtreler`() {
        val driving = obstacle(listOf(sensor("ayse", MovementMode.DRIVING)))
        assertTrue(driving.matches(ObstacleFilter.DRIVING, "x"))
        assertFalse(driving.matches(ObstacleFilter.WALKING, "x"))
        assertTrue(driving.matches(ObstacleFilter.MINE, "ayse"))
        assertFalse(driving.matches(ObstacleFilter.MINE, "ali"))
        assertFalse(driving.matches(ObstacleFilter.VERIFIED, "ayse"))
    }

    @Test
    fun `dogrulama hakki`() {
        val point = obstacle(listOf(report("ayse"), sensor("veli")), listOf(Verification("ali", true)))
        assertEquals(VerificationStatus.OWN_REPORT, point.verificationStatusFor("ayse"))
        assertEquals(VerificationStatus.ALREADY_ANSWERED, point.verificationStatusFor("ali"))
        assertEquals(VerificationStatus.ALLOWED, point.verificationStatusFor("veli"))
    }

    @Test
    fun `yalnizca yaricaptaki en yakin nokta secilir`() {
        // 0.0001 derece enlem yaklaşık 11 metredir.
        val points = listOf(41.0001 to 29.0, 41.00005 to 29.0, 41.01 to 29.0)
        assertEquals(points[1], nearestWithinMergeRadius(41.0, 29.0, points) { it })
        assertNull(nearestWithinMergeRadius(41.005, 29.0, points) { it })
    }
}
