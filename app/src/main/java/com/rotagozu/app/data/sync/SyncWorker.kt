package com.rotagozu.app.data.sync

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.rotagozu.app.RotaGozuApp
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** Senkronizasyonu internet varken arka planda çalıştırır; başarısız olursa yeniden dener. */
class SyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result = try {
        (applicationContext as RotaGozuApp).container.syncEngine.sync()
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Ağ ya da sunucu hatası: veriler Room'da "bekliyor" olarak durduğu için kaybolmaz.
        Log.w("SyncWorker", "Senkronizasyon başarısız (deneme ${runAttemptCount + 1})", e)
        if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
    }

    private companion object {
        const val MAX_ATTEMPTS = 5
    }
}

class SyncScheduler(private val context: Context) {

    /** Kısa gecikme, art arda gelen değişiklikleri tek senkronizasyonda toplar. */
    fun requestSync() {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .setInitialDelay(2, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("sync", ExistingWorkPolicy.REPLACE, request)
    }
}
