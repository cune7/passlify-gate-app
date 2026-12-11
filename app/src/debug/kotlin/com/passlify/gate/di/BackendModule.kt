package com.passlify.gate.di

import com.passlify.gate.config.BackendMode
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
import com.passlify.gate.domain.ScanRecorder
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.live.AndroidConnectivity
import com.passlify.gate.live.LiveDebugControls
import com.passlify.gate.live.LiveGateAccess
import com.passlify.gate.live.LiveScanHistory
import com.passlify.gate.live.LiveScanServer
import com.passlify.gate.live.LiveScanStore
import com.passlify.gate.live.LiveTicketManifest
import com.passlify.gate.scan.ManifestSync
import com.passlify.gate.scan.ScanHistory
import com.passlify.gate.scan.ScanJournal
import com.passlify.gate.scan.ScanServer
import com.passlify.gate.scan.SyncEngine
import com.passlify.gate.session.Connectivity
import com.passlify.gate.session.GateAccess
import com.passlify.gate.session.LocalDataWiper
import com.passlify.gate.ui.DemoControls
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton

/**
 * ⚠️ **Debug builds only** (`src/debug`). Every backend seam bound to the **live** backend or — chosen
 * in the hidden Server settings — the in-memory **demo** night under `demo/`. Providers, not
 * instances, so the side not chosen is never constructed. The release build has its own
 * `BackendModule` that knows nothing of the demo.
 */
@Module
@InstallIn(SingletonComponent::class)
object BackendModule {

    private fun <T> pick(config: ServerConfig, live: Provider<out T>, demo: Provider<out T>): T =
        if (config.mode == BackendMode.DEMO) demo.get() else live.get()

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

    /** Deleting the event's local data on the way out — the guest list, the scan log and queue. */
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

    @Provides
    @Singleton
    fun demoControls(c: ServerConfig, director: Provider<DemoDirector>, live: Provider<LiveDebugControls>): DemoControls =
        if (c.mode == BackendMode.DEMO) director.get() else live.get()
}
