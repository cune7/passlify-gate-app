package com.passlify.gate.live

import com.passlify.gate.api.GateApiClient
import com.passlify.gate.config.DeviceIdentity
import com.passlify.gate.config.ServerConfig
import com.passlify.gate.domain.GateCredential
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.OkHttpClient

/** Clients sharing one connection pool, for the calls made outside the open session's credential. */
@Singleton
class GateApiFactory @Inject constructor(
    private val http: OkHttpClient,
    private val config: ServerConfig,
    private val identity: DeviceIdentity,
) {
    fun anonymous(): GateApiClient = withCredential(null)

    fun withCredential(credential: GateCredential?): GateApiClient =
        GateApiClient(http, { config.baseUrl }, { credential }, { identity.userAgent })
}
