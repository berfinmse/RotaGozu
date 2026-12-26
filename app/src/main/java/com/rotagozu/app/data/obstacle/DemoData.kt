package com.rotagozu.app.data.obstacle

import com.rotagozu.app.data.local.AppDatabase
import com.rotagozu.app.domain.model.AppUser
import com.rotagozu.app.domain.model.ObstacleCategory

/**
 * Firebase olmadan sunum yapabilmek için kurgusal kullanıcıların bildirimlerini ekler.
 * Adlarında "(demo)" yazar ve buluta hiçbir zaman gönderilmezler.
 */
class DemoData(database: AppDatabase, private val repository: ObstacleRepository) {

    private val dao = database.obstacleDao()

    private class Sample(val north: Double, val east: Double, val category: ObstacleCategory, val note: String)

    suspend fun addAround(latitude: Double, longitude: Double) = SAMPLES.forEachIndexed { index, sample ->
        add(latitude + sample.north, longitude + sample.east, sample.category, sample.note, USERS[index % USERS.size])
    }

    suspend fun add(
        latitude: Double,
        longitude: Double,
        category: ObstacleCategory,
        note: String = "Örnek kayıt",
        user: AppUser = USERS.first(),
    ) = repository.addReport(ReportDraft(category, note, photoName = null), latitude, longitude, user)

    suspend fun removeAll() = USERS.forEach { user ->
        dao.findPendingReports(user.uid).forEach {
            repository.deleteReport(it.id, user.uid)
            dao.forgetDeletedReport(it.id)
        }
    }

    private companion object {
        val USERS = listOf("Ayşe", "Mehmet", "Zeynep").mapIndexed { i, name -> AppUser("demo:$i", "$name (demo)", "") }

        // Uzaklıklar derece cinsindendir; 0.001 derece enlem yaklaşık 110 m'dir.
        val SAMPLES = listOf(
            Sample(0.0012, 0.0008, ObstacleCategory.STAIRS, "Yanında rampa yok"),
            Sample(-0.0009, 0.0015, ObstacleCategory.POTHOLE, "Yağmurda su doluyor"),
            Sample(0.0021, -0.0011, ObstacleCategory.BROKEN_SIDEWALK, "Kaldırım taşları oynak"),
            Sample(-0.0018, -0.0014, ObstacleCategory.SPEED_BUMP, "Boyası silinmiş kasis"),
            Sample(0.0004, -0.0022, ObstacleCategory.NO_RAMP, "Karşıya geçişte rampa yok"),
        )
    }
}
