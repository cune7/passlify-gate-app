package com.passlify.gate.api

import com.passlify.gate.api.dto.GateRedeemRequestDto
import com.passlify.gate.api.dto.GateRedeemResponseDto
import com.passlify.gate.api.dto.PageTicketScanResponseDto
import com.passlify.gate.api.dto.ProblemDto
import com.passlify.gate.api.dto.ScanBatchRequestDto
import com.passlify.gate.api.dto.ScanBatchResponseDto
import com.passlify.gate.api.dto.ScanManifestResponseDto
import com.passlify.gate.api.dto.ScanRequestDto
import com.passlify.gate.api.dto.ScanResponseDto
import com.passlify.gate.api.dto.ScannableEventSummaryDto
import com.passlify.gate.domain.AccessLoss
import com.passlify.gate.domain.GateCredential
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/**
 * The one HTTP client for `passlify-core-service`. Every method returns an [ApiResult] — it never
 * throws for a network or HTTP failure, because the callers' whole job is deciding what a failure
 * means at a door (a non-200 on `/scan` is "go offline", never "refuse").
 *
 * Authentication is whatever [credential] currently returns: the gate device token
 * (`X-Passlify-Gate-Token`), or in debug builds a pasted Keycloak JWT. Any **401** on an
 * authenticated call is reported to [onAccessLost] as well as returned — the session layer turns
 * it into the blocked "code revoked / gate closed" screen.
 */
class GateApiClient(
    private val http: OkHttpClient,
    private val baseUrl: () -> String,
    private val credential: () -> GateCredential?,
    private val userAgent: String,
    private val onAccessLost: (AccessLoss) -> Unit = {},
) {

    suspend fun redeem(body: GateRedeemRequestDto): ApiResult<GateRedeemResponseDto> =
        post("gate/redeem", body, authenticated = false, timeout = REDEEM_TIMEOUT)

    /** Ends this device's session server-side: the token is revoked, the code stays used. */
    suspend fun close(): ApiResult<Unit> = postNoContent("gate/close", timeout = REDEEM_TIMEOUT)

    /** Debug JWT path only. */
    suspend fun eventByCode(code: String): ApiResult<ScannableEventSummaryDto> =
        get(url("events/by-code/$code"), timeout = REDEEM_TIMEOUT)

    suspend fun manifest(eventId: String, since: Long? = null): ApiResult<ScanManifestResponseDto> =
        get(url("events/$eventId/scan-manifest") { if (since != null) addQueryParameter("since", since.toString()) }, MANIFEST_TIMEOUT)

    /**
     * The online verdict, bounded by [SCAN_TIMEOUT] (2.5 s, GATE_APP_SPEC.md §4). Past it the scan
     * falls back to the manifest — an amber provisional admit, or "can't verify" for a ticket the
     * manifest doesn't hold yet. Short enough that nobody waits at the door; long enough that a warm
     * request on a congested venue network (and a cold TLS handshake after the connection idled out)
     * still gets the authoritative answer instead of a needless offline verdict.
     */
    suspend fun scan(body: ScanRequestDto): ApiResult<ScanResponseDto> = post("scan", body, timeout = SCAN_TIMEOUT)

    suspend fun batch(body: ScanBatchRequestDto): ApiResult<ScanBatchResponseDto> = post("scan/batch", body, timeout = SYNC_TIMEOUT)

    suspend fun scans(eventId: String, page: Int = 0, size: Int = 50, gate: String? = null): ApiResult<PageTicketScanResponseDto> =
        get(
            url("events/$eventId/scans") {
                addQueryParameter("page", page.toString())
                addQueryParameter("size", size.toString())
                addQueryParameter("sort", "scannedAt,desc")
                if (!gate.isNullOrBlank()) addQueryParameter("gate", gate)
            },
            SYNC_TIMEOUT,
        )

    // --- plumbing --------------------------------------------------------------------------------

    private fun url(path: String, query: HttpUrl.Builder.() -> Unit = {}): HttpUrl =
        "${baseUrl().trimEnd('/')}/api/v1/$path".toHttpUrl().newBuilder().apply(query).build()

    private suspend inline fun <reified T> get(url: HttpUrl, timeout: Duration): ApiResult<T> =
        execute(Request.Builder().url(url).get(), serializer(), authenticated = true, timeout)

    private suspend inline fun <reified B, reified T> post(
        path: String,
        body: B,
        authenticated: Boolean = true,
        timeout: Duration,
    ): ApiResult<T> {
        val encoded = JSON.encodeToString(serializer<B>(), body).toRequestBody(JSON_MEDIA)
        return execute(Request.Builder().url(url(path)).post(encoded), serializer(), authenticated, timeout)
    }

    private suspend fun postNoContent(path: String, timeout: Duration): ApiResult<Unit> =
        execute(Request.Builder().url(url(path)).post(EMPTY_BODY), null, authenticated = true, timeout)

    private suspend fun <T> execute(
        builder: Request.Builder,
        deserializer: KSerializer<T>?,
        authenticated: Boolean,
        timeout: Duration,
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        try {
            // SEC-G-02: every header value is ASCII by construction — the User-Agent is folded here
            // (defence in depth: the caller already folds it), tokens are ASCII by contract.
            builder.header("Accept", "application/json").header("User-Agent", HeaderValues.ascii(userAgent))
            if (authenticated) {
                when (val c = credential()) {
                    is GateCredential.DeviceToken -> builder.header(GATE_TOKEN_HEADER, c.token)
                    is GateCredential.DebugJwt -> builder.header("Authorization", "Bearer ${c.token}")
                    GateCredential.Demo, null -> Unit
                }
            }
            val call = http.newBuilder().callTimeout(timeout).build().newCall(builder.build())
            call.execute().use { response -> read(response, deserializer, authenticated) }
        } catch (e: IOException) {
            ApiResult.NetworkError(e)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // A request OkHttp refused to build or send (a bad header value, a malformed URL) must
            // never crash the door — it is a transport failure like any other.
            ApiResult.NetworkError(IOException("Request rejected before sending: ${e.javaClass.simpleName}", e))
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> read(response: Response, deserializer: KSerializer<T>?, authenticated: Boolean): ApiResult<T> {
        val serverDate = response.header("Date")?.let(::parseHttpDate)
        val text = response.body.string()
        if (!response.isSuccessful) {
            val problem = parseProblem(text)
            if (authenticated) GateErrors.accessLoss(response.code, problem)?.let(onAccessLost)
            return ApiResult.HttpError(response.code, problem)
        }
        if (deserializer == null) return ApiResult.Ok(Unit as T, serverDate)
        return try {
            ApiResult.Ok(JSON.decodeFromString(deserializer, text), serverDate)
        } catch (e: Exception) {
            ApiResult.DecodeError(e)
        }
    }

    companion object {
        const val GATE_TOKEN_HEADER = "X-Passlify-Gate-Token"

        internal val SCAN_TIMEOUT: Duration = Duration.ofMillis(2_500)
        private val REDEEM_TIMEOUT: Duration = Duration.ofSeconds(15)
        private val SYNC_TIMEOUT: Duration = Duration.ofSeconds(30)
        private val MANIFEST_TIMEOUT: Duration = Duration.ofSeconds(90)

        private val JSON_MEDIA = "application/json".toMediaType()
        private val EMPTY_BODY: RequestBody = ByteArray(0).toRequestBody(null)

        /** Lenient on input (a new response field must not stop the door); the drift test is strict. */
        val JSON = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            encodeDefaults = true
            coerceInputValues = true
        }

        fun parseProblem(text: String?): ProblemDto? =
            text?.takeIf { it.isNotBlank() }?.let { runCatching { JSON.decodeFromString(ProblemDto.serializer(), it) }.getOrNull() }

        internal fun parseHttpDate(value: String): Instant? =
            runCatching { ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant() }.getOrNull()
    }
}

sealed interface ApiResult<out T> {
    /** [serverDate] is the response's `Date` header — the clock-offset reference for batch sync. */
    data class Ok<T>(val value: T, val serverDate: Instant? = null) : ApiResult<T>

    /** The server answered with a non-2xx. */
    data class HttpError(val status: Int, val problem: ProblemDto?) : ApiResult<Nothing>

    /** No route, timeout, TLS failure — the server was never heard from. */
    data class NetworkError(val cause: IOException) : ApiResult<Nothing>

    /** A 2xx we couldn't read. A contract break, not a network blip. */
    data class DecodeError(val cause: Throwable) : ApiResult<Nothing>
}
