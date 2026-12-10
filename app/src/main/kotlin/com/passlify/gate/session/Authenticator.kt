package com.passlify.gate.session

import kotlinx.coroutines.flow.StateFlow

/** The person working the door, as the identity provider knows them. */
data class Operator(
    val name: String,
    val organization: String? = null,
)

/**
 * Sign-in, once per shift (`GATE_APP_SPEC.md` §9.1, §10).
 *
 * An interface because the real implementation is AppAuth against the `passlify-gate` Keycloak
 * client, which does not exist yet (**DEP-031**). Closing an event never signs out.
 */
interface Authenticator {
    val operator: StateFlow<Operator?>
    suspend fun signIn(): Result<Operator>
    fun signOut()
}
