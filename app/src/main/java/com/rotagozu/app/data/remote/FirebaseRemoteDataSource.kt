package com.rotagozu.app.data.remote

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.storageMetadata
import com.rotagozu.app.domain.model.AccessibilityProfile
import com.rotagozu.app.domain.model.MovementMode
import com.rotagozu.app.domain.model.ObstacleCategory
import com.rotagozu.app.domain.model.ReportSource
import com.rotagozu.app.domain.reward.Badge
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.Date

/**
 * Firestore ve Storage bağlantısı. Erişim kuralları depodaki `firestore.rules`
 * ve `storage.rules` dosyalarındadır.
 */
class FirebaseRemoteDataSource : RemoteDataSource {

    private val firestore = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()

    private val users = firestore.collection("users")
    private val reports = firestore.collection("reports")
    private val verifications = firestore.collection("verifications")

    override suspend fun uploadImage(path: String, file: File): String? = try {
        val reference = storage.reference.child(path)
        file.inputStream().use { stream ->
            reference.putStream(stream, storageMetadata { contentType = "image/jpeg" }).await()
        }
        reference.downloadUrl.await().toString()
    } catch (e: StorageException) {
        // Ağ sorunu daha sonra yeniden denenir. Storage projede açık değilse
        // bildirim fotoğrafsız paylaşılır; fotoğraf bu cihazda görünmeye devam eder.
        if (e.errorCode == StorageException.ERROR_RETRY_LIMIT_EXCEEDED) throw e
        Log.w(TAG, "Fotoğraf yüklenemedi, bildirim fotoğrafsız gönderilecek", e)
        null
    }

    override suspend fun deleteImage(path: String) {
        try {
            storage.reference.child(path).delete().await()
        } catch (e: StorageException) {
            if (e.errorCode == StorageException.ERROR_RETRY_LIMIT_EXCEEDED) throw e
            if (e.errorCode != StorageException.ERROR_OBJECT_NOT_FOUND) Log.w(TAG, "Fotoğraf silinemedi", e)
        }
    }

    override suspend fun pushReport(report: RemoteReport) {
        reports.document(report.id).set(
            mapOf(
                "pointId" to report.pointId,
                "userId" to report.userId,
                "userName" to report.userName,
                "source" to report.source.name,
                "category" to report.category.name,
                "note" to report.note,
                "photoUrl" to report.photoUrl,
                "mode" to report.mode?.name,
                "severity" to report.severity,
                "latitude" to report.latitude,
                "longitude" to report.longitude,
                "createdAt" to report.createdAt,
                DELETED to false,
                UPDATED_AT to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    override suspend fun deleteReport(reportId: String, userId: String) {
        // set() bütün alanların yerine geçer; konum, not ve ad buluttan silinmiş olur.
        reports.document(reportId).set(
            mapOf("userId" to userId, DELETED to true, UPDATED_AT to FieldValue.serverTimestamp()),
        ).await()
    }

    override suspend fun pushVerification(verification: RemoteVerification) {
        try {
            verifications.document("${verification.pointId}_${verification.userId}").set(
                mapOf(
                    "pointId" to verification.pointId,
                    "userId" to verification.userId,
                    "stillThere" to verification.stillThere,
                    "createdAt" to verification.createdAt,
                    UPDATED_AT to FieldValue.serverTimestamp(),
                ),
            ).await()
        } catch (e: FirebaseFirestoreException) {
            // Kurallar var olan yanıtı değiştirmeyi reddeder: kullanıcı başka cihazdan yanıtlamış.
            if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
            Log.i(TAG, "Bu nokta daha önce yanıtlanmış")
        }
    }

    override suspend fun pushProfile(userId: String, profile: RemoteProfile) {
        users.document(userId).set(
            mapOf(
                "name" to profile.name,
                "avatarUrl" to profile.avatarUrl,
                "accessibilityProfile" to profile.accessibilityProfile.name,
                "points" to profile.points,
                "badges" to profile.badges.map { it.name },
                "walkedMeters" to profile.walkedMeters,
                "createdAt" to profile.createdAt,
            ),
        ).await()
    }

    override suspend fun fetchProfile(userId: String): RemoteProfile? {
        val document = users.document(userId).get(Source.SERVER).await()
        if (!document.exists()) return null
        val badges = (document.get("badges") as? List<*>).orEmpty()
        return RemoteProfile(
            name = document.getString("name").orEmpty(),
            avatarUrl = document.getString("avatarUrl"),
            accessibilityProfile = document.enum<AccessibilityProfile>("accessibilityProfile")
                ?: AccessibilityProfile.PEDESTRIAN,
            points = document.getLong("points")?.toInt() ?: 0,
            badges = Badge.entries.filter { it.name in badges }.toSet(),
            walkedMeters = document.getDouble("walkedMeters") ?: 0.0,
            createdAt = document.getLong("createdAt") ?: System.currentTimeMillis(),
        )
    }

    override suspend fun reportChangesSince(cursor: Long): ReportChanges {
        val documents = changesSince(reports, cursor)
        val (deleted, alive) = documents.partition { it.getBoolean(DELETED) == true }
        return ReportChanges(alive.mapNotNull { it.toReport() }, deleted.map { it.id }, newCursor(documents, cursor))
    }

    override suspend fun verificationChangesSince(cursor: Long): VerificationChanges {
        val documents = changesSince(verifications, cursor)
        return VerificationChanges(documents.mapNotNull { it.toVerification() }, newCursor(documents, cursor))
    }

    private suspend fun changesSince(collection: Query, cursor: Long): List<DocumentSnapshot> {
        // Aynı anda yazılan belgeler sıra dışı görünebildiğinden küçük bir pay bırakılır;
        // aynı belgeyi iki kez almak zararsızdır.
        val since = Timestamp(Date((cursor - OVERLAP_MILLIS).coerceAtLeast(0)))
        val query = collection.whereGreaterThan(UPDATED_AT, since).orderBy(UPDATED_AT).limit(PAGE_SIZE)
        val result = mutableListOf<DocumentSnapshot>()
        var page = query.get(Source.SERVER).await().documents
        result += page
        while (page.size >= PAGE_SIZE) {
            page = query.startAfter(page.last()).get(Source.SERVER).await().documents
            result += page
        }
        return result
    }

    private fun newCursor(documents: List<DocumentSnapshot>, old: Long): Long =
        documents.lastOrNull()?.getTimestamp(UPDATED_AT)?.toDate()?.time ?: old

    /** Eksik ya da tanınmayan alanı olan belgeler (ör. daha yeni bir sürümün yazdığı) atlanır. */
    private fun DocumentSnapshot.toReport(): RemoteReport? {
        return RemoteReport(
            id = id,
            pointId = getString("pointId") ?: return null,
            userId = getString("userId") ?: return null,
            userName = getString("userName").orEmpty(),
            source = enum<ReportSource>("source") ?: return null,
            category = enum<ObstacleCategory>("category") ?: return null,
            note = getString("note").orEmpty(),
            photoUrl = getString("photoUrl"),
            mode = enum<MovementMode>("mode"),
            severity = getDouble("severity")?.toFloat(),
            latitude = getDouble("latitude") ?: return null,
            longitude = getDouble("longitude") ?: return null,
            createdAt = getLong("createdAt") ?: return null,
        )
    }

    private fun DocumentSnapshot.toVerification(): RemoteVerification? {
        return RemoteVerification(
            pointId = getString("pointId") ?: return null,
            userId = getString("userId") ?: return null,
            stillThere = getBoolean("stillThere") ?: return null,
            createdAt = getLong("createdAt") ?: return null,
        )
    }

    private inline fun <reified T : Enum<T>> DocumentSnapshot.enum(field: String): T? =
        getString(field)?.let { name -> enumValues<T>().find { it.name == name } }

    private companion object {
        const val TAG = "FirebaseRemote"
        const val DELETED = "deleted"
        const val UPDATED_AT = "updatedAt"
        const val PAGE_SIZE = 300L
        const val OVERLAP_MILLIS = 60_000L
    }
}
