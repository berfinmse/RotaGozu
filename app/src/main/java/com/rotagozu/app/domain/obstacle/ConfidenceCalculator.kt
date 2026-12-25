package com.rotagozu.app.domain.obstacle

import com.rotagozu.app.config.ObstacleConfig
import com.rotagozu.app.domain.model.ObstacleReport
import com.rotagozu.app.domain.model.ReportSource
import com.rotagozu.app.domain.model.Verification
import kotlin.math.pow

/**
 * Bir noktanın güven skorunu (0-1) hesaplar.
 *
 * Kanıtlar bağımsız olasılıklar gibi birleştirilir: skor = 1 − ∏(1 − ağırlık).
 * Her yeni kanıt skoru artırır ama 1'i aşamaz. "Artık yok" yanıtları skoru oransal düşürür.
 */
object ConfidenceCalculator {

    fun calculate(reports: List<ObstacleReport>, verifications: List<Verification>): Double {
        // Aynı kişinin aynı türden tekrarları (ör. her gün geçtiği çukur) bir kez sayılır.
        val reportWeights = reports
            .groupBy { it.userId to it.source }
            .values.map { sameKind -> sameKind.maxOf(::weightOf) }
        val confirmations = verifications.count { it.stillThere }
        val denials = verifications.size - confirmations

        val weights = reportWeights + List(confirmations) { ObstacleConfig.CONFIRMATION_WEIGHT }
        val doubt = weights.fold(1.0) { acc, weight -> acc * (1 - weight) }
        return (1 - doubt) * ObstacleConfig.DENIAL_FACTOR.pow(denials)
    }

    private fun weightOf(report: ObstacleReport): Double = when {
        report.photoName != null -> ObstacleConfig.PHOTO_WEIGHT
        report.source == ReportSource.MANUAL -> ObstacleConfig.MANUAL_WEIGHT
        else -> ObstacleConfig.SENSOR_WEIGHT
    }
}
