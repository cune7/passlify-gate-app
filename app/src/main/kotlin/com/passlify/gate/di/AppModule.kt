package com.passlify.gate.di

import com.passlify.gate.BuildConfig
import com.passlify.gate.demo.DemoEventResolver
import com.passlify.gate.demo.DemoTicketManifest
import com.passlify.gate.domain.LocalVerdictResolver
import com.passlify.gate.domain.MonotonicClock
import com.passlify.gate.domain.QrTokenDecoder
import com.passlify.gate.domain.ScanGate
import com.passlify.gate.domain.ScanPipeline
import com.passlify.gate.domain.ScanRecorder
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.platform.AndroidMonotonicClock
import com.passlify.gate.session.EventResolver
import com.passlify.gate.session.LocalDataWiper
import com.passlify.gate.ui.DemoTokenSource
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppBindings {

    @Binds
    @Singleton
    abstract fun monotonicClock(impl: AndroidMonotonicClock): MonotonicClock

    /**
     * ⚠️ **GATE-T1 wiring.** P2 swaps the manifest bindings to the Room-backed,
     * SQLCipher-encrypted implementation and P0c swaps [EventResolver] to a Retrofit one
     * (DEP-032). Nothing above these interfaces changes when they do — that is the point of
     * binding them here rather than reaching for the concrete types.
     */
    @Binds
    @Singleton
    abstract fun ticketManifest(impl: DemoTicketManifest): TicketManifest

    @Binds
    @Singleton
    abstract fun scanRecorder(impl: DemoTicketManifest): ScanRecorder

    @Binds
    @Singleton
    abstract fun eventResolver(impl: DemoEventResolver): EventResolver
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
     * Deleting the event's local data on the way out.
     *
     * P2 replaces this with a Room transaction over the manifest, roster and acknowledged
     * queue rows. The interface exists now so "close event" is already wired to a real wipe
     * rather than being retrofitted later — by which time something will already be leaking.
     */
    @Provides
    @Singleton
    fun localDataWiper(manifest: DemoTicketManifest): LocalDataWiper =
        LocalDataWiper { manifest.reset() }

    /** Empty in release builds, so the demo controls cannot ship. */
    @Provides
    @Singleton
    fun demoTokenSource(manifest: DemoTicketManifest): DemoTokenSource =
        DemoTokenSource { if (BuildConfig.DEBUG) manifest.demoTokens else emptyList() }
}
