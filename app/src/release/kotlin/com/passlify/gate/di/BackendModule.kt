package com.passlify.gate.di

import com.passlify.gate.domain.ScanRecorder
import com.passlify.gate.domain.TicketManifest
import com.passlify.gate.live.AndroidConnectivity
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
 * **Release builds.** Every backend seam bound to the live backend, and no debug tooling at all
 * ([DemoControls.None]). The demo night, the debug-JWT path, the launch-hook extras and the Server
 * settings are compiled only into debug builds (`src/debug`) — SEC-G-04.
 */
@Module
@InstallIn(SingletonComponent::class)
object BackendModule {

    @Provides @Singleton fun ticketManifest(live: LiveTicketManifest): TicketManifest = live
    @Provides @Singleton fun manifestSync(live: LiveTicketManifest): ManifestSync = live
    @Provides @Singleton fun scanRecorder(live: LiveScanStore): ScanRecorder = live
    @Provides @Singleton fun scanJournal(live: LiveScanStore): ScanJournal = live
    @Provides @Singleton fun syncEngine(live: LiveScanStore): SyncEngine = live
    @Provides @Singleton fun scanServer(live: LiveScanServer): ScanServer = live
    @Provides @Singleton fun gateAccess(live: LiveGateAccess): GateAccess = live
    @Provides @Singleton fun scanHistory(live: LiveScanHistory): ScanHistory = live
    @Provides @Singleton fun connectivity(live: AndroidConnectivity): Connectivity = live

    /** Providers: the session store that calls this is upstream of both. */
    @Provides
    @Singleton
    fun localDataWiper(manifest: Provider<LiveTicketManifest>, scans: Provider<LiveScanStore>): LocalDataWiper = LocalDataWiper {
        scans.get().wipe()
        manifest.get().wipe()
    }

    @Provides @Singleton fun demoControls(): DemoControls = DemoControls.None
}
