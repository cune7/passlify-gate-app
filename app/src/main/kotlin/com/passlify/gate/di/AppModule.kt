package com.passlify.gate.di

import com.passlify.gate.BuildConfig
import com.passlify.gate.demo.DemoAuthenticator
import com.passlify.gate.demo.DemoConnectivity
import com.passlify.gate.demo.DemoDirector
import com.passlify.gate.demo.DemoEventResolver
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
import com.passlify.gate.platform.AndroidMonotonicClock
import com.passlify.gate.scan.ScanJournal
import com.passlify.gate.scan.ScanServer
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.session.Authenticator
import com.passlify.gate.session.Connectivity
import com.passlify.gate.session.EventResolver
import com.passlify.gate.session.LocalDataWiper
import com.passlify.gate.ui.DemoControls
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindings {

    @Binds
    @Singleton
    abstract fun monotonicClock(impl: AndroidMonotonicClock): MonotonicClock

    /*
     * ⚠️ **Demo wiring.** Every binding below points at `demo/`, and each is replaced by a real
     * implementation behind the same interface — nothing above these interfaces changes when
     * they do, which is the point of binding them here rather than reaching for concrete types:
     *
     *   TicketManifest / ScanRecorder → Room + SQLCipher manifest (P2, DEP-026)
     *   ScanJournal / SyncEngine      → Room scan_queue + POST /scan/batch (P3, DEP-027)
     *   ScanServer                    → Retrofit POST /scan (P0)
     *   EventResolver                 → Retrofit by-code lookup (P0c, DEP-032)
     *   Authenticator                 → AppAuth / Keycloak passlify-gate (P0, DEP-031)
     *   Connectivity                  → ConnectivityManager
     */

    @Binds
    @Singleton
    abstract fun ticketManifest(impl: DemoTicketManifest): TicketManifest

    @Binds
    @Singleton
    abstract fun scanRecorder(impl: DemoTicketManifest): ScanRecorder

    @Binds
    @Singleton
    abstract fun scanJournal(impl: DemoScanJournal): ScanJournal

    @Binds
    @Singleton
    abstract fun syncEngine(impl: DemoScanJournal): SyncEngine

    @Binds
    @Singleton
    abstract fun scanServer(impl: DemoScanServer): ScanServer

    @Binds
    @Singleton
    abstract fun eventResolver(impl: DemoEventResolver): EventResolver

    @Binds
    @Singleton
    abstract fun authenticator(impl: DemoAuthenticator): Authenticator

    @Binds
    @Singleton
    abstract fun connectivity(impl: DemoConnectivity): Connectivity
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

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

    /**
     * Deleting the event's local data on the way out — manifest, roster, and the scan log.
     * P2 replaces this with a Room transaction over the manifest, roster and acknowledged queue
     * rows. Wired now so "close event" is already a real wipe rather than a retrofit.
     */
    @Provides
    @Singleton
    fun localDataWiper(world: DemoWorld): LocalDataWiper = LocalDataWiper { world.reset() }

    /** [DemoControls.None] in release builds, so the demo controls cannot ship. */
    @Provides
    @Singleton
    fun demoControls(director: Provider<DemoDirector>): DemoControls =
        if (BuildConfig.DEBUG) director.get() else DemoControls.None
}
