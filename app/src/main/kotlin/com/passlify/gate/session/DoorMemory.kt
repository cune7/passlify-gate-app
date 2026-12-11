package com.passlify.gate.session

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The door the operator chose for an event, remembered **per event** (`GATE_APP_SPEC.md` §9.3) — so a
 * phone that closes and redeems a new code for the same event comes back to "VIP", not to the new
 * code's label.
 *
 * Deliberately kept across "close event": a door name is not attendee data, and the wipe exists for
 * the guest list. An empty string records an explicit "no door" — the operator cleared the field.
 */
@Singleton
class DoorMemory @Inject constructor(@ApplicationContext context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** `null` = never chosen for this event; `""` = chosen to be none. */
    fun get(eventId: String): String? = prefs.getString(eventId, null)

    fun set(eventId: String, gate: String?) {
        prefs.edit().putString(eventId, gate.orEmpty()).apply()
    }

    private companion object {
        const val PREFS = "gate_doors"
    }
}
