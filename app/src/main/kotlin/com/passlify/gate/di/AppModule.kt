package com.passlify.gate.di

import android.os.Handler
import android.os.Looper
import com.passlify.gate.BuildConfig
import com.passlify.gate.api.GateApiClient
import com.passlify.gate.config.BackendMode
import com.passlify.gate.config.DeviceIdentity
import com.passlify.gate.config.ServerConfig
import com.passlify.gate.demo.DemoConnectivity
import com.passlify.gate.demo.DemoDirector
import com.passlify.gate.demo.DemoGateAccess
import com.passlify.gate.demo.DemoManifestSync
import com.passlify.gate.demo.DemoScanHistory
import com.passlify.gate.demo.DemoScanJournal
import com.passlify.gate.demo.DemoScanServer
import com.passlify.gate.demo.DemoTicketManifest
import com.passlify.gate.demo.DemoWorld
import com.passlify.gate.domain.LocalVerdictResolver
import com.passlify.gate.domain.MonotonicClock
import com.passlify.gate.domain.QrTokenDecoder
import com.passlify.gate.domain.ScanGate
import com.passlify.gate.domain.ScanPipeline
import com.passlify.gate.domain.ScanRecorder
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.live.AndroidConnectivity
import com.passlify.gate.live.LiveDebugControls
import com.passlify.gate.live.LiveGateAccess
import com.passlify.gate.live.LiveScanHistory
import com.passlify.gate.live.LiveScanServer
import com.passlify.gate.live.LiveScanStore
import com.passlify.gate.live.LiveTicketManifest
import com.passlify.gate.platform.AndroidMonotonicClock
import com.passlify.gate.scan.ManifestSync
import com.passlify.gate.scan.ScanHistory
import com.passlify.gate.scan.ScanJournal
import com.passlify.gate.scan.ScanServer
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.session.Connectivity
import com.passlify.gate.session.GateAccess
import com.passlify.gate.session.LocalDataWiper
import com.passlify.gate.session.SessionStore
import com.passlify.gate.ui.DemoControls
import dagger.Binds
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Duration
import javax.inject.Provider
import javax.inject.Singleton
import okhttp3.OkHttpClient

@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindings {
    @Binds
    @Singleton
    abstract fun monotonicClock(impl: AndroidMonotonicClock): MonotonicClock
}

/**
 * Every seam the app has, bound to the **live** backend or — debug builds only, chosen in the
 * hidden Server settings — the in-memory **demo** night under `demo/`.
 *
 * Release builds are always live: [ServerConfig.mode] can't be anything else there, and the demo
 * controls resolve to [DemoControls.None]. Nothing above these interfaces knows which side it got.
 * Providers, not instances, so the side not chosen is never constructed.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    private fun <T> pick(config: ServerConfig, live: Provider<out T>, demo: Provider<out T>): T =
        if (config.mode == BackendMode.DEMO) demo.get() else live.get()

    @Provides
    @Singleton
    fun okHttp(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(Duration.ofSeconds(5))
        .readTimeout(Duration.ofSeconds(30))
        .retryOnConnectionFailure(true)
        .build()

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
            userAgent = identity.userAgent,
            onAccessLost = { reason -> main.post { session.get().accessLost(reason) } },
        )
    }

    @Provides @Singleton
    fun ticketManifest(c: ServerConfig, live: Provider<LiveTicketManifest>, demo: Provider<DemoTicketManifest>): TicketManifest = pick(c, live, demo)

    @Provides @Singleton
    fun manifestSync(c: ServerConfig, live: Provider<LiveTicketManifest>, demo: Provider<DemoManifestSync>): ManifestSync = pick(c, live, demo)

    @Provides @Singleton
    fun scanRecorder(c: ServerConfig, live: Provider<LiveScanStore>, demo: Provider<DemoTicketManifest>): ScanRecorder = pick(c, live, demo)

    @Provides @Singleton
    fun scanJournal(c: ServerConfig, live: Provider<LiveScanStore>, demo: Provider<DemoScanJournal>): ScanJournal = pick(c, live, demo)

    @Provides @Singleton
    fun syncEngine(c: ServerConfig, live: Provider<LiveScanStore>, demo: Provider<DemoScanJournal>): SyncEngine = pick(c, live, demo)

    @Provides @Singleton
    fun scanServer(c: ServerConfig, live: Provider<LiveScanServer>, demo: Provider<DemoScanServer>): ScanServer = pick(c, live, demo)

    @Provides @Singleton
    fun gateAccess(c: ServerConfig, live: Provider<LiveGateAccess>, demo: Provider<DemoGateAccess>): GateAccess = pick(c, live, demo)

    @Provides @Singleton
    fun scanHistory(c: ServerConfig, live: Provider<LiveScanHistory>, demo: Provider<DemoScanHistory>): ScanHistory = pick(c, live, demo)

    @Provides @Singleton
    fun connectivity(c: ServerConfig, live: Provider<AndroidConnectivity>, demo: Provider<DemoConnectivity>): Connectivity = pick(c, live, demo)

    /**
     * Deleting the event's local data on the way out — manifest (the guest list), the scan log and
     * queue. Providers, because the session store that calls this is upstream of both.
     */
    @Provides
    @Singleton
    fun localDataWiper(
        c: ServerConfig,
        manifest: Provider<LiveTicketManifest>,
        scans: Provider<LiveScanStore>,
        world: Provider<DemoWorld>,
    ): LocalDataWiper = LocalDataWiper {
        if (c.mode == BackendMode.DEMO) {
            world.get().reset()
        } else {
            scans.get().wipe()
            manifest.get().wipe()
        }
    }

    /** [DemoControls.None] in release builds, so no debug tooling can ship. */
    @Provides
    @Singleton
    fun demoControls(c: ServerConfig, director: Provider<DemoDirector>, live: Provider<LiveDebugControls>): DemoControls = when {
        !BuildConfig.DEBUG -> DemoControls.None
        c.mode == BackendMode.DEMO -> director.get()
        else -> live.get()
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
