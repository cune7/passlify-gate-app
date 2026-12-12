package com.passlify.gate.platform.work

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.passlify.gate.scan.BackgroundSync
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.scan.SyncScheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Uploads the offline scan queue in the background (GATE-0016): runs when the device has a network,
 * even if the app is backgrounded or its process was killed, and retries with backoff until the
 * queue is empty.
 *
 * **Security model unchanged.** The request carries no input data — WorkManager's own database
 * holds only "run scan-sync when connected". The worker asks the app's [SyncEngine] singleton (the
 * same one the scanner uses) to do one pass; the queue stays in the SQLCipher event database, the
 * device token stays in the session row, and the upload goes through the same pinned OkHttp client.
 * Within one process the engine's own single-flight guard stops a worker pass and an in-process
 * sync from sending the same batch twice; across processes `clientScanId` makes a resend harmless.
 */
class ScanSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun syncEngine(): SyncEngine
    }

    override suspend fun doWork(): Result {
        val engine = EntryPointAccessors.fromApplication(applicationContext, Deps::class.java).syncEngine()
        val outcome = runCatching { engine.syncInBackground() }
            .onFailure { Log.w(TAG, "background sync pass failed", it) }
            .getOrDefault(BackgroundSync.RETRY)
        return resultFor(outcome, runAttemptCount)
    }

    companion object {
        const val UNIQUE_NAME = "passlify-scan-sync"
        private const val TAG = "ScanSyncWorker"

        /** Gives up after this many attempts; the next offline admit (or app start) schedules afresh. */
        const val MAX_ATTEMPTS = 20
        const val BACKOFF_SECONDS = 30L

        /** The decision, pure for the JVM tests. */
        fun resultFor(outcome: BackgroundSync, attempt: Int): Result = when (outcome) {
            BackgroundSync.DONE -> Result.success()
            BackgroundSync.RETRY -> if (attempt + 1 >= MAX_ATTEMPTS) Result.failure() else Result.retry()
        }

        /** Connected network only, exponential backoff from 30 s (WorkManager caps it at 5 h). */
        fun request(): OneTimeWorkRequest = OneTimeWorkRequestBuilder<ScanSyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .build()
    }
}

/** [SyncScheduler] on WorkManager: one unique request, kept while it waits for a network. */
@Singleton
class WorkManagerSyncScheduler @Inject constructor(@ApplicationContext private val context: Context) : SyncScheduler {

    override fun schedule() {
        runCatching {
            WorkManager.getInstance(context)
                .enqueueUniqueWork(ScanSyncWorker.UNIQUE_NAME, ExistingWorkPolicy.KEEP, ScanSyncWorker.request())
        }.onFailure { Log.w(TAG, "could not schedule background sync", it) }
    }

    override fun cancel() {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(ScanSyncWorker.UNIQUE_NAME) }
            .onFailure { Log.w(TAG, "could not cancel background sync", it) }
    }

    private companion object {
        const val TAG = "SyncScheduler"
    }
}
