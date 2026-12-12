package com.passlify.gate.platform.work

import androidx.work.BackoffPolicy
import androidx.work.ListenableWorker.Result
import androidx.work.NetworkType
import com.passlify.gate.scan.BackgroundSync
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.scan.SyncState
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** GATE-0016: what the background worker asks of WorkManager. */
class ScanSyncWorkerTest {

    @Test
    fun `an emptied queue ends the work`() {
        ScanSyncWorker.resultFor(BackgroundSync.DONE, attempt = 0) shouldBe Result.success()
    }

    @Test
    fun `anything still queued is retried with backoff, up to the attempt cap`() {
        ScanSyncWorker.resultFor(BackgroundSync.RETRY, attempt = 0) shouldBe Result.retry()
        ScanSyncWorker.resultFor(BackgroundSync.RETRY, attempt = ScanSyncWorker.MAX_ATTEMPTS - 2) shouldBe Result.retry()
        // Gives up quietly; the queue is still in the database and the next admit or start reschedules.
        ScanSyncWorker.resultFor(BackgroundSync.RETRY, attempt = ScanSyncWorker.MAX_ATTEMPTS - 1) shouldBe Result.failure()
    }

    @Test
    fun `the request waits for a network, carries no data and backs off exponentially from 30 s`() {
        val spec = ScanSyncWorker.request().workSpec
        spec.constraints.requiredNetworkType shouldBe NetworkType.CONNECTED
        spec.input.keyValueMap shouldBe emptyMap() // no token, no QR, nothing of the queue in WorkManager's database
        spec.backoffPolicy shouldBe BackoffPolicy.EXPONENTIAL
        spec.backoffDelayDuration shouldBe 30_000L
    }

    @Test
    fun `an engine with nothing durable to upload (the demo night) is done by default`() = runTest {
        val demo = object : SyncEngine {
            override val state = MutableStateFlow(SyncState(pending = 3))
            override fun syncNow() = Unit
        }
        demo.syncInBackground() shouldBe BackgroundSync.DONE
    }
}
