package com.passlify.gate.demo

import com.passlify.gate.session.Authenticator
import com.passlify.gate.session.Operator
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ⚠️ **DEMO ONLY — replaced by AppAuth against the `passlify-gate` Keycloak client (DEP-031).**
 *
 * Signs in as a fixed door operator after a believable pause, so the loading state is real.
 */
@Singleton
class DemoAuthenticator @Inject constructor() : Authenticator {
    private val _operator = MutableStateFlow<Operator?>(null)
    override val operator: StateFlow<Operator?> = _operator.asStateFlow()

    override suspend fun signIn(): Result<Operator> {
        delay(700)
        return Result.success(OPERATOR.also { _operator.value = it })
    }

    /** Instant sign-in for the launch hook. */
    fun signInNow() {
        _operator.value = OPERATOR
    }

    override fun signOut() {
        _operator.value = null
    }

    companion object {
        val OPERATOR = Operator(name = "Jovana Marković", organization = "Pulse Events")
    }
}
