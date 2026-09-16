package com.passlify.gate.di

import com.passlify.gate.demo.DemoTicketManifest
import com.passlify.gate.domain.LocalVerdictResolver
import com.passlify.gate.domain.MonotonicClock
import com.passlify.gate.domain.QrTokenDecoder
import com.passlify.gate.domain.ScanGate
import com.passlify.gate.domain.ScanPipeline
import com.passlify.gate.domain.ScanRecorder
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.platform.AndroidMonotonicClock
import com.passlify.gate.ui.scanner.ScanSession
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
     * ⚠️ **GATE-T1 wiring.** P2 swaps both bindings to the Room-backed, SQLCipher-encrypted
     * manifest. Nothing above these interfaces changes when it does — that is the point of
     * binding them here rather than reaching for the concrete type.
     */
    @Binds
    @Singleton
    abstract fun ticketManifest(impl: DemoTicketManifest): TicketManifest

    @Binds
    @Singleton
    abstract fun scanRecorder(impl: DemoTicketManifest): ScanRecorder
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
     * P0 stub — a fixed demo event so the pipeline is exercisable with no backend.
     * P0c replaces this with the event resolved from the operator's code (DEP-032).
     */
    @Provides
    @Singleton
    fun scanSession(): ScanSession = ScanSession(
        eventId = DemoTicketManifest.DEMO_EVENT_ID,
        eventName = "Demo event (no backend)",
        gate = "Main",
    )
}
