package com.rotagozu.app.data.obstacle

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rotagozu.app.data.local.AppDatabase
import com.rotagozu.app.domain.model.AppUser
import com.rotagozu.app.domain.model.DetectedAnomaly
import com.rotagozu.app.domain.model.LocationSample
import com.rotagozu.app.domain.model.MovementMode
import com.rotagozu.app.domain.model.ObstacleCategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Room sorguları gerçek SQLite istediği için cihazda, bellekteki bir veritabanıyla çalışır. */
@RunWith(AndroidJUnit4::class)
class ObstacleRepositoryTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val photoStore = PhotoStore(context)
    private val repository = ObstacleRepository(database, photoStore)

    private val ayse = AppUser("ayse", "Ayşe", "")
    private val ali = AppUser("ali", "Ali", "")

    @After
    fun close() = database.close()

    private suspend fun obstacles() = repository.obstacles.first()

    private suspend fun report(latitude: Double, user: AppUser, photoName: String? = null) =
        repository.addReport(ReportDraft(ObstacleCategory.POTHOLE, "", photoName), latitude, 29.0, user)

    private suspend fun detect(latitude: Double, severity: Float, mode: MovementMode = MovementMode.WALKING) =
        repository.addDetection(
            DetectedAnomaly(1_000, mode, severity, LocationSample(latitude, 29.0, 5f, null, null, 0)), ayse,
        )

    @Test
    fun yakinKayitlarBirlesirUzakOlanAyriKalir() = runBlocking {
        report(41.0, ayse)
        report(41.00008, ali) // yaklaşık 9 m
        report(41.001, ali) // yaklaşık 110 m
        val sizes = obstacles().map { it.reports.size }.sorted()
        assertEquals(listOf(1, 2), sizes)
        assertEquals(41.00004, obstacles().single { it.reports.size == 2 }.latitude, 1e-9)
    }

    @Test
    fun ayniKullaniciIkinciKezDogrulayamaz() = runBlocking {
        report(41.0, ayse)
        val id = obstacles().single().id
        repository.verify(id, stillThere = true, userId = ali.uid)
        repository.verify(id, stillThere = false, userId = ali.uid)
        assertEquals(listOf(true), obstacles().single().verifications.map { it.stillThere })
    }

    @Test
    fun yalnizcaSahibiSilebilirVeFotografiDaSilinir() = runBlocking {
        val photo = photoStore.newName()
        photoStore.file(photo).writeText("foto")
        report(41.0, ayse, photo)
        val reportId = obstacles().single().reports.single().id

        repository.deleteReport(reportId, ali.uid)
        assertEquals(1, obstacles().size)
        assertTrue(photoStore.file(photo).exists())

        repository.deleteReport(reportId, ayse.uid)
        assertTrue(obstacles().isEmpty())
        assertFalse(photoStore.file(photo).exists())
    }

    @Test
    fun yalnizcaSahibiDuzenleyebilir() = runBlocking {
        report(41.0, ayse)
        val id = obstacles().single().reports.single().id
        val draft = ReportDraft(ObstacleCategory.STAIRS, "not", null)
        repository.updateReport(id, draft, ali.uid)
        assertEquals(ObstacleCategory.POTHOLE, obstacles().single().category)
        repository.updateReport(id, draft, ayse.uid)
        assertEquals(ObstacleCategory.STAIRS, obstacles().single().category)
    }

    @Test
    fun soruYalnizcaTuruBelirsizYuruyusTespitleriIcinSorulur() = runBlocking {
        detect(41.0, 0.2f)
        detect(41.01, 0.9f)
        detect(41.02, 1f, MovementMode.DRIVING)
        detect(41.03, 1f)
        report(41.03, ali) // türü belirtildi, artık sorulmaz

        val latitudes = repository.pointsToAskAbout(0).map { id -> obstacles().single { it.id == id }.latitude }
        assertEquals(listOf(41.01, 41.0), latitudes)
        assertTrue(repository.pointsToAskAbout(2_000).isEmpty())
    }
}
