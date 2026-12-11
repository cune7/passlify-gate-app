package com.passlify.gate.demo

import android.content.Intent
import com.passlify.gate.R
import com.passlify.gate.domain.RosterQuery
import com.passlify.gate.session.SessionStore
import com.passlify.gate.ui.ActivityTab
import com.passlify.gate.ui.DemoControls
import com.passlify.gate.ui.DemoScanOption
import com.passlify.gate.ui.DemoScanOption.Tone
import com.passlify.gate.ui.Detour
import com.passlify.gate.ui.GateNavigator
import com.passlify.gate.ui.InjectedScan
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ⚠️ **DEMO ONLY (debug builds).** The scanner's demo panel, and a launch hook that drops the app
 * straight into any screen or verdict — for an emulator with no camera, and for screenshots:
 *
 * ```
 * adb shell am start -n com.passlify.gate.debug/com.passlify.gate.MainActivity \
 *     --es demo_screen scanner --es demo_verdict used --ez demo_online true
 * ```
 *
 * `demo_screen`: signin · code · setup · scanner · roster · activity · sync · close
 * `demo_verdict`: allowed · provisional · used · void · wrong_event · forged · unknown · not_yet ·
 * not_a_ticket · cant_verify · failed  (shown held open)
 * `demo_online`: true/false · `demo_roster`: all/in/out · `demo_tier`: a tier name ·
 * `demo_panel`: true · `demo_reset`: true (a fresh night)
 */
@Singleton
class DemoDirector @Inject constructor(
    private val world: DemoWorld,
    private val auth: DemoAuthenticator,
    private val resolver: DemoEventResolver,
    private val session: SessionStore,
    private val navigator: GateNavigator,
    private val connectivity: DemoConnectivity,
    private val manifest: DemoTicketManifest,
) : DemoControls {

    override val enabled = true
    override val online: StateFlow<Boolean> = connectivity.online
    override fun setOnline(online: Boolean) = connectivity.set(online)
    override val panelOpen = MutableStateFlow(false)
    override val injected = MutableStateFlow<InjectedScan?>(null)
    override val prefillCode = MutableStateFlow<String?>(null)
    override val demoCode: String = DemoEventResolver.DEMO_CODE
    override val demoOperator: String = DemoAuthenticator.OPERATOR.name

    override val scanOptions: List<DemoScanOption> = listOf(
        DemoScanOption(R.string.demo_scan_valid, Tone.ADMIT) { token(pick { notArrived }) },
        DemoScanOption(R.string.demo_scan_vip, Tone.ADMIT) { token(pick { notArrivedVip }) },
        DemoScanOption(R.string.demo_scan_used, Tone.REFUSE) { token(usedElsewhere()) },
        DemoScanOption(R.string.demo_scan_refunded, Tone.REFUSE) { token(world.data.voided.random()) },
        DemoScanOption(R.string.demo_scan_wrong_event, Tone.REFUSE) {
            world.data.token(world.data.notArrived.random(), eventId = DemoDataset.OTHER_EVENT_ID)
        },
        DemoScanOption(R.string.demo_scan_not_yet, Tone.REFUSE) { token(world.data.afterparty.random()) },
        DemoScanOption(R.string.demo_scan_unknown, Tone.PROBLEM) { world.data.token("neon-unknown-${(1000..9999).random()}") },
        DemoScanOption(R.string.demo_scan_forged, Tone.PROBLEM) {
            world.data.token("neon-forged-${(1000..9999).random()}", signature = "tampered")
        },
        DemoScanOption(R.string.demo_scan_not_a_ticket, Tone.PROBLEM) { "WIFI:S:HalaCiklon-Crew;T:WPA;P:neon2026;;" },
    )

    private fun token(id: String) = world.data.token(id)

    /** Each tap is a new person; a ticket the demo already admitted would read as "already used". */
    private fun pick(list: DemoDataset.() -> MutableList<String>): String {
        val ids = world.data.list()
        val id = ids.firstOrNull { manifest.lookup(it)?.isUsed == false } ?: ids.random()
        ids.remove(id)
        return id
    }

    private fun usedElsewhere(): String =
        manifest.all().filter { it.isUsed && it.usedGate != null && it.usedGate != DemoDataset.HOME_GATE }
            .maxByOrNull { it.usedAt!! }!!.id

    fun handle(intent: Intent?) {
        val extras = intent?.extras ?: return
        val screen = extras.getString("demo_screen") ?: return

        if (extras.getBoolean("demo_reset", false)) world.reset()
        if (extras.containsKey("demo_online")) connectivity.set(extras.getBoolean("demo_online"))
        panelOpen.value = extras.getBoolean("demo_panel", false)
        navigator.reset()
        injected.value = null
        prefillCode.value = null

        when (screen) {
            "signin" -> {
                auth.signOut()
                session.close()
                return
            }
            "code" -> {
                auth.signInNow()
                session.close()
                prefillCode.value = extras.getString("demo_code") ?: DemoEventResolver.DEMO_CODE
                return
            }
        }

        auth.signInNow()
        session.open(resolver.event())
        if (screen == "setup") return
        session.setGate(DemoDataset.HOME_GATE)
        session.startScanning()

        when (screen) {
            "roster" -> {
                navigator.rosterQuery.value = rosterQuery(extras.getString("demo_roster"), extras.getString("demo_tier"))
                navigator.detour.value = Detour.ROSTER
            }
            "activity" -> navigator.detour.value = Detour.ACTIVITY
            "sync" -> {
                navigator.activityTab.value = ActivityTab.SYNC
                navigator.detour.value = Detour.ACTIVITY
            }
            "close" -> navigator.closing.value = true
        }

        extras.getString("demo_verdict")?.let(::injectVerdict)
    }

    private fun rosterQuery(filter: String?, tier: String?): RosterQuery {
        val tierId = tier?.let { name -> world.data.tiers.firstOrNull { it.name.equals(name, ignoreCase = true) }?.id }
        return RosterQuery(
            ticketTypeId = tierId,
            onlyArrived = filter == "in",
            onlyNotArrived = filter == "out",
        )
    }

    private fun injectVerdict(name: String) {
        val byLabel = scanOptions.associateBy { it.label }
        val raw = when (name) {
            "allowed", "provisional" -> byLabel.getValue(R.string.demo_scan_valid).produce()
            "vip" -> byLabel.getValue(R.string.demo_scan_vip).produce()
            "used" -> byLabel.getValue(R.string.demo_scan_used).produce()
            "void" -> byLabel.getValue(R.string.demo_scan_refunded).produce()
            "wrong_event" -> byLabel.getValue(R.string.demo_scan_wrong_event).produce()
            "not_yet" -> byLabel.getValue(R.string.demo_scan_not_yet).produce()
            "unknown", "cant_verify" -> byLabel.getValue(R.string.demo_scan_unknown).produce()
            "forged" -> byLabel.getValue(R.string.demo_scan_forged).produce()
            "not_a_ticket" -> byLabel.getValue(R.string.demo_scan_not_a_ticket).produce()
            "failed" -> {
                manifest.failNextRecord = true
                byLabel.getValue(R.string.demo_scan_valid).produce()
            }
            else -> return
        }
        when (name) {
            "allowed", "forged", "unknown" -> connectivity.set(true)
            "provisional", "cant_verify", "failed" -> connectivity.set(false)
        }
        injected.value = InjectedScan(raw, hold = true)
    }
}
