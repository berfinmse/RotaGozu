package com.rotagozu.app.data.remote

import java.io.File

/**
 * Firebase olmadan çalışan yerel karşılık. Veriler cihazdan çıkmaz ve uygulama kapanınca
 * silinir; kalıcı kopya zaten Room'dadır. Senkronizasyon testleri de bunu kullanır.
 */
class InMemoryRemoteDataSource : RemoteDataSource {

    /** Belge ve son değişiklik sırası. Silinen kaydın belgesi null'dır. */
    private class Stored<T>(val value: T, val position: Long)

    private var clock = 0L
    private val reports = mutableMapOf<String, Stored<RemoteReport?>>()
    private val verifications = mutableMapOf<Pair<String, String>, Stored<RemoteVerification>>()
    private val profiles = mutableMapOf<String, RemoteProfile>()

    override suspend fun uploadImage(path: String, file: File): String? = null

    override suspend fun deleteImage(path: String) = Unit

    override suspend fun pushReport(report: RemoteReport) = synchronized(this) {
        reports[report.id] = Stored(report, ++clock)
    }

    override suspend fun deleteReport(reportId: String, userId: String) = synchronized(this) {
        reports[reportId] = Stored(null, ++clock)
    }

    override suspend fun pushVerification(verification: RemoteVerification): Unit = synchronized(this) {
        verifications.getOrPut(verification.pointId to verification.userId) { Stored(verification, ++clock) }
    }

    override suspend fun pushProfile(userId: String, profile: RemoteProfile) = synchronized(this) {
        profiles[userId] = profile
    }

    override suspend fun fetchProfile(userId: String): RemoteProfile? = synchronized(this) { profiles[userId] }

    override suspend fun reportChangesSince(cursor: Long): ReportChanges = synchronized(this) {
        val changed = reports.filterValues { it.position > cursor }
        ReportChanges(
            updated = changed.values.mapNotNull { it.value },
            deletedIds = changed.filterValues { it.value == null }.keys.toList(),
            cursor = clock,
        )
    }

    override suspend fun verificationChangesSince(cursor: Long): VerificationChanges = synchronized(this) {
        VerificationChanges(verifications.values.filter { it.position > cursor }.map { it.value }, clock)
    }
}
