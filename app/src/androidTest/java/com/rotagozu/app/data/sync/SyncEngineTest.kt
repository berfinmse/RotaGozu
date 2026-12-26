package com.rotagozu.app.data.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rotagozu.app.data.auth.AuthRepository
import com.rotagozu.app.data.local.AppDatabase
import com.rotagozu.app.data.obstacle.ObstacleRepository
import com.rotagozu.app.data.obstacle.PhotoStore
import com.rotagozu.app.data.obstacle.ReportDraft
import com.rotagozu.app.data.profile.ProfileRepository
import com.rotagozu.app.data.remote.InMemoryRemoteDataSource
import com.rotagozu.app.data.settings.SettingsRepository
import com.rotagozu.app.domain.model.AppUser
import com.rotagozu.app.domain.model.DetectedAnomaly
import com.rotagozu.app.domain.model.GuestUser
import com.rotagozu.app.domain.model.LocationSample
import com.rotagozu.app.domain.model.MovementMode
import com.rotagozu.app.domain.model.ObstacleCategory
import com.rotagozu.app.domain.reward.Badge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Aynı uzak kaynağa bağlı iki telefonu taklit eder. */
@RunWith(AndroidJUnit4::class)
class SyncEngineTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val remote = InMemoryRemoteDataSource()
    private val ayse = AppUser("ayse", "Ayşe", "")
    private val can = AppUser("can", "Can", "")

    private inner class Phone(user: AppUser?) {
        val session = MutableStateFlow(user)
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        private val photoStore = PhotoStore(context)
        private val settings = SettingsRepository(context)
        val obstacles = ObstacleRepository(database, photoStore)
        private val auth = FakeAuth(session)
        val profiles = ProfileRepository(database, auth, settings, photoStore)
        private val engine = SyncEngine(database, remote, photoStore, auth, settings, profiles)

        fun sync() = runBlocking { engine.sync() }
        fun points() = runBlocking { obstacles.obstacles.first() }
        fun reports() = points().flatMap { it.reports }
    }

    private val phoneA = Phone(ayse)
    private val phoneB = Phone(can)

    @After
    fun close() = listOf(phoneA, phoneB).forEach { it.database.close() }

    private fun Phone.report(user: AppUser, note: String = "not") = runBlocking {
        obstacles.addReport(ReportDraft(ObstacleCategory.STAIRS, note, null), 41.0, 29.0, user)
    }

    @Test
    fun bildirimVeDogrulamaDigerTelefonaUlasir() = runBlocking {
        phoneA.report(ayse)
        phoneA.sync()
        phoneB.sync()
        val received = phoneB.points().single()
        assertEquals("Ayşe", received.reports.single().userName)

        phoneB.obstacles.verify(received.id, stillThere = true, can.uid)
        phoneB.sync()
        phoneA.sync()
        assertEquals("can", phoneA.points().single().verifications.single().userId)
    }

    @Test
    fun duzenlemeVeSilmeYansir() = runBlocking {
        phoneA.report(ayse, "eski")
        phoneA.sync()
        phoneB.sync()

        val id = phoneA.reports().single().id
        phoneA.obstacles.updateReport(id, ReportDraft(ObstacleCategory.POTHOLE, "yeni", null), ayse.uid)
        phoneA.sync()
        phoneB.sync()
        assertEquals("yeni", phoneB.reports().single().note)

        phoneA.obstacles.deleteReport(id, ayse.uid)
        phoneA.sync()
        phoneB.sync()
        assertTrue(phoneB.points().isEmpty())
        assertTrue(phoneA.points().isEmpty())
    }

    @Test
    fun misafirKayitlariGonderilmez() {
        phoneA.session.value = null
        phoneA.report(GuestUser)
        phoneA.sync()
        phoneB.sync()
        assertTrue(phoneB.points().isEmpty())
        assertEquals(1, phoneA.reports().size)
    }

    @Test
    fun sensorTespitiAdsizVeSaatsizPaylasilir() = runBlocking {
        val time = 1_800_000_123_456L
        val sample = LocationSample(41.0, 29.0, 5f, null, null, 0)
        phoneA.obstacles.addDetection(DetectedAnomaly(time, MovementMode.WALKING, 10f, sample), ayse)
        phoneA.sync()
        phoneB.sync()

        val shared = phoneB.reports().single()
        assertFalse(shared.userName.contains("Ayşe"))
        assertEquals(0L, shared.createdAt % (24 * 60 * 60 * 1000L))
        // Kendi telefonunda ayrıntı korunur.
        assertEquals(time, phoneA.reports().single().createdAt)
    }

    @Test
    fun profilYeniTelefondaGeriGelir() = runBlocking {
        phoneA.report(ayse)
        phoneA.profiles.addWalkedMeters(ayse.uid, 2_000.0)
        phoneA.profiles.awardBadges(ayse.uid, phoneA.profiles.observe(ayse).first().stats)
        phoneA.sync()

        phoneB.session.value = ayse
        phoneB.sync()
        phoneB.sync()
        val restored = phoneB.profiles.observe(ayse).first()
        assertEquals(2_000.0, restored.stats.walkedMeters, 0.0)
        assertEquals(setOf(Badge.FIRST_REPORT, Badge.FIRST_KM), restored.badges)
        assertEquals(phoneA.profiles.observe(ayse).first().points, restored.points)
    }

    private class FakeAuth(override val currentUser: MutableStateFlow<AppUser?>) : AuthRepository {
        override val isLocalDemo = true
        override suspend fun signIn(email: String, password: String) = Unit
        override suspend fun register(name: String, email: String, password: String) = Unit
        override suspend fun signInWithGoogle(activityContext: Context) = Unit
        override suspend fun updateDisplayName(name: String) = Unit
        override suspend fun signOut() = Unit
    }
}
