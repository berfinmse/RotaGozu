package com.rotagozu.app.domain.report

import com.rotagozu.app.config.DrivingConfig
import com.rotagozu.app.domain.model.ObstacleCategory
import com.rotagozu.app.domain.model.ObstacleReport
import com.rotagozu.app.domain.model.RideSession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.roundToInt

data class DailyDistance(val date: LocalDate, val meters: Double)

/** Bugün dahil son yedi günün özeti. */
data class WeeklyReport(
    val days: List<DailyDistance>,
    val walkedMeters: Double,
    val drivenMeters: Double,
    val detectionCount: Int,
    /** Türü belirtilmiş kaydı yoksa null. */
    val topCategory: ObstacleCategory?,
    val harshBrakes: Int,
    val harshTurns: Int,
    /** 0-100; bu hafta sürüş yoksa null. */
    val drivingScore: Int?,
) {
    val totalMeters: Double get() = walkedMeters + drivenMeters
}

object WeeklyReportCalculator {

    private const val DAYS = 7L

    fun calculate(
        sessions: List<RideSession>,
        ownReports: List<ObstacleReport>,
        today: LocalDate,
        zone: ZoneId,
    ): WeeklyReport {
        fun dateOf(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val days = (DAYS - 1 downTo 0).map { today.minusDays(it) }
        val week = sessions.filter { dateOf(it.startedAt) in days }
        val byDay = week.groupBy { dateOf(it.startedAt) }

        val driven = week.sumOf { it.drivenMeters }
        val brakes = week.sumOf { it.harshBrakes }
        val turns = week.sumOf { it.harshTurns }
        return WeeklyReport(
            days = days.map { day -> DailyDistance(day, byDay[day].orEmpty().sumOf { it.distanceMeters }) },
            walkedMeters = week.sumOf { it.walkedMeters },
            drivenMeters = driven,
            detectionCount = week.sumOf { it.detectionCount },
            topCategory = ownReports
                .filter { it.category != ObstacleCategory.UNCLASSIFIED && dateOf(it.createdAt) in days }
                .groupingBy { it.category }.eachCount()
                .maxByOrNull { it.value }?.key,
            harshBrakes = brakes,
            harshTurns = turns,
            drivingScore = if (driven > 0) drivingScore(driven, brakes, turns) else null,
        )
    }

    /** Uzun yol yapan cezalandırılmasın diye olaylar 10 km başına oranlanır. */
    fun drivingScore(drivenMeters: Double, brakes: Int, turns: Int): Int {
        val tensOfKm = max(drivenMeters / 1_000, DrivingConfig.MIN_SCORED_KM) / 10
        val penalty = (brakes * DrivingConfig.BRAKE_PENALTY + turns * DrivingConfig.TURN_PENALTY) / tensOfKm
        return (100 - penalty).roundToInt().coerceIn(0, 100)
    }
}
