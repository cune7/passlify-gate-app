package com.passlify.gate.demo

import com.passlify.gate.scan.ManifestState
import com.passlify.gate.scan.ManifestSync
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** ⚠️ DEMO ONLY. The demo night's manifest is always "downloaded". */
@Singleton
class DemoManifestSync @Inject constructor(private val world: DemoWorld) : ManifestSync {
    private val _state = MutableStateFlow<ManifestState>(ready())
    override val state: StateFlow<ManifestState> = _state

    init {
        world.onReset { _state.value = ready() }
    }

    override fun refresh() {
        _state.value = ready()
    }

    private fun ready() = ManifestState.Ready(version = 1, entries = world.data.entries.size, at = Instant.now())
}
