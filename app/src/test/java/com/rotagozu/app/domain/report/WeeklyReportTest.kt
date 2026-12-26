package com.rotagozu.app.domain.report

import com.rotagozu.app.domain.model.RideSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class WeeklyReportTest {

    private val zone = ZoneId.of("Europe/Istanbul")
    private val today = LocalDate.of(2026, 12, 26)

    private fun session(daysAgo: Long, walked: Double = 0.0, driven: Double = 0.0, brakes: Int = 0) = RideSession(
        startedAt = today.minusDays(daysAgo).atTime(12, 0).atZone(zone).toInstant().toEpochMilli(),
        durationMillis = 60_000, walkedMeters = walked, drivenMeters = driven,
        detectionCount = 1, harshBrakes = brakes, harshTurns = 0,
    )

    private fun report(vararg sessions: RideSession) =
        WeeklyReportCalculator.calculate(sessions.toList(), emptyList(), today, zone)

    @Test
    fun `yalnizca son yedi gun sayilir ve gunlere dagitilir`() {
        val report = report(session(0, walked = 100.0), session(6, walked = 50.0), session(7, walked = 999.0))
        assertEquals(150.0, report.totalMeters, 0.0)
        assertEquals(2, report.detectionCount)
        assertEquals(7, report.days.size)
        assertEquals(today, report.days.last().date)
        assertEquals(50.0, report.days.first().meters, 0.0)
    }

    @Test
    fun `surus yoksa surus skoru yoktur`() {
        assertNull(report(session(0, walked = 100.0)).drivingScore)
    }

    @Test
    fun `surus skoru mesafeye oranlanir ve sinirlar icinde kalir`() {
        assertEquals(100, report(session(0, driven = 10_000.0)).drivingScore)
        assertEquals(90, WeeklyReportCalculator.drivingScore(10_000.0, brakes = 2, turns = 0))
        assertEquals(98, WeeklyReportCalculator.drivingScore(50_000.0, brakes = 2, turns = 0))
        assertEquals(0, WeeklyReportCalculator.drivingScore(1_000.0, brakes = 100, turns = 0))
    }
}
