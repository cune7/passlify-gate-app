package com.passlify.gate.di

import android.os.Handler
import android.os.Looper
import com.passlify.gate.BuildConfig
import com.passlify.gate.api.ApiPinning
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.config.DeviceIdentity
import com.passlify.gate.config.ServerConfig
import com.passlify.gate.domain.LocalVerdictResolver
import com.passlify.gate.domain.MonotonicClock
import com.passlify.gate.domain.QrTokenDecoder
import com.passlify.gate.domain.ScanGate
import com.passlify.gate.domain.ScanPipeline
import com.passlify.gate.domain.ScanRecorder
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.platform.AndroidMonotonicClock
import com.passlify.gate.platform.work.WorkManagerSyncScheduler
import com.passlify.gate.scan.SyncScheduler
import com.passlify.gate.session.SessionStore
import com.passlify.gate.ui.DemoControls
import dagger.Binds
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Duration
import javax.inject.Singleton
import okhttp3.CertificatePinner
import okhttp3.OkHttpClient

@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindings {
    @Binds
    @Singleton
    abstract fun monotonicClock(impl: AndroidMonotonicClock): MonotonicClock

    /** Background upload of the offline queue (GATE-0016). */
    @Binds
    @Singleton
    abstract fun syncScheduler(impl: WorkManagerSyncScheduler): SyncScheduler
}

/**
 * What every build shares. The backend seams (manifest, scan server, journal, access, …) are bound in
 * `BackendModule`, which exists twice: `src/release` binds them straight to the live classes and
 * [DemoControls.None]; `src/debug` can pick the in-memory demo night instead. The demo backend, the
 * debug-JWT path, the launch-hook extras and the Server settings are in `src/debug` only, so none of
 * it is compiled into a release APK (SEC-G-04).
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun okHttp(config: ServerConfig): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(Duration.ofSeconds(5))
        .readTimeout(Duration.ofSeconds(30))
        // Safe for the reads and the idempotent batch (clientScanId). The non-idempotent POSTs — /scan,
        // /gate/redeem, /gate/close — opt out per call (GateApiClient, CR-76 / RV2-F09).
        .retryOnConnectionFailure(true)
        .apply { pinner(config)?.let(::certificatePinner) }
        .build()

    /**
     * SEC-G-05: release builds pin the API host to the root CAs production can be issued from, until
     * [BuildConfig.API_PINS_EXPIRE] (see [ApiPinning]). Debug builds point at a LAN laptop: no pins.
     */
    private fun pinner(config: ServerConfig): CertificatePinner? {
        val configured = ApiPinning.parsePins(BuildConfig.API_PINS)
        val pins = configured.ifEmpty { if (BuildConfig.DEBUG) emptyList() else ApiPinning.DEFAULT_PINS }
        return ApiPinning.pinner(config.baseUrl, pins, ApiPinning.parseDate(BuildConfig.API_PINS_EXPIRE))
    }

    /**
     * The session's client: authenticates with whatever credential the open session holds, and turns
     * any 401 into the blocked "code revoked / gate closed" state. `Lazy` because the session store
     * itself depends (through the wiper) on things that use this client.
     */
    @Provides
    @Singleton
    fun gateApi(http: OkHttpClient, config: ServerConfig, identity: DeviceIdentity, session: Lazy<SessionStore>): GateApiClient {
        val main = Handler(Looper.getMainLooper())
        return GateApiClient(
            http = http,
            baseUrl = { config.baseUrl },
            credential = { session.get().credential },
            // Read per request: a rename on the code screen applies at once (CR-88).
            userAgent = { identity.userAgent },
            onAccessLost = { reason -> main.post { session.get().accessLost(reason) } },
        )
    }

    @Provides
    @Singleton
    fun qrTokenDecoder(): QrTokenDecoder = QrTokenDecoder()

    @Provides
    @Singleton
    fun localVerdictResolver(
        decoder: QrTokenDecoder,
        manifest: TicketManifest,
    ): LocalVerdictResolver = LocalVerdictResolver(decoder, manifest)

    /**
     * Unscoped on purpose: [ScanGate] and [ScanPipeline] hold mutable per-scan-loop state and
     * are documented as single-pipeline. A singleton shared by two scanners would silently
     * interleave them.
     */
    @Provides
    fun scanGate(clock: MonotonicClock): ScanGate = ScanGate(clock)

    @Provides
    fun scanPipeline(
        gate: ScanGate,
        resolver: LocalVerdictResolver,
        recorder: ScanRecorder,
    ): ScanPipeline = ScanPipeline(gate, resolver, recorder)
}
