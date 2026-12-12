package com.passlify.gate.platform.crash

import io.sentry.Breadcrumb
import io.sentry.SentryEvent

/**
 * Removes personal data and secrets from every crash report before it leaves the phone — the same
 * rules as core's `SentryScrubber` and the UIs' `sentry-scrub.ts` (OBSERVABILITY.md §2), plus the
 * gate app's own: the phone holds the event's guest list (attendee names, QR tokens, the device
 * token), and names cannot be recognised by a pattern.
 *
 * - The user, the request and every breadcrumb are dropped (breadcrumbs are also switched off).
 * - Every kept string (message, exception values, tags, extras) goes through [scrub]: e-mails, JWTs
 *   and ticket QR tokens, bearer credentials, credential query parameters, gate access codes, phone
 *   numbers and long random tokens (the `pgd_…` device token); UUIDs are kept.
 * - **Gate rule:** an exception value that still looks like data (JSON, quotes, `key=value` lists —
 *   a decode error quoting the manifest, a data-class `toString` with a name in it) is replaced as a
 *   whole. The exception type and the stack trace say where it broke; that is what a crash report is
 *   for.
 */
object CrashScrubber {

    const val FILTERED = "[Filtered]"

    private val PARAM = Regex(
        "([?&#;](?:t|code|state|session_state|session_code|key|token|access_token|id_token|id_token_hint|refresh_token)=)[^&#\\s\"'<>]*",
        RegexOption.IGNORE_CASE,
    )
    private val JWT_OR_QR = Regex("\\beyJ[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]{5,}(?:\\.[A-Za-z0-9_-]*)?")
    private val BEARER = Regex("\\b(Bearer|Basic)\\s+[A-Za-z0-9._~+/=-]+", RegexOption.IGNORE_CASE)
    private val EMAIL = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val GATE_CODE = Regex("(?<![A-Za-z0-9-])[0-9A-Z]{4}-[0-9A-Z]{4}-[0-9A-Z]{4}-[0-9A-Z]{4}(?![A-Za-z0-9-])", RegexOption.IGNORE_CASE)
    /** The same code as typed or read from a `/gate/<code>` QR without dashes (upper case, at least one digit). */
    private val GATE_CODE_PLAIN = Regex("(?<![A-Za-z0-9-])(?=[A-Z]*[0-9])[0-9A-Z]{16}(?![A-Za-z0-9-])")
    private val PHONE_INTL = Regex("(?<![\\w+])(?:\\+|00)\\d{2,3}[ ./-]?\\(?\\d{1,3}\\)?(?:[ ./-]?\\d{2,4}){2,4}(?!\\w)")
    private val PHONE_LOCAL = Regex("(?<![\\w-])06\\d[ /-]?\\d{3}[ -]?\\d{3,4}(?![\\w-])")
    private val LONG_TOKEN = Regex("[A-Za-z0-9_-]{32,}")
    private val UUID_SHAPE = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    private val DEVICE_TOKEN = Regex("\\bpgd_[A-Za-z0-9_-]+")
    private val DATA_LIKE = Regex("[{}\"]|\\w+=\\S")

    /** `beforeSend`. */
    fun scrubEvent(event: SentryEvent?): SentryEvent? {
        if (event == null) return null
        event.user = null
        event.request = null
        event.breadcrumbs = null
        event.serverName = null
        event.contexts.device?.name = null
        event.message?.let { m ->
            m.formatted = m.formatted?.let(::scrubValue)
            m.message = m.message?.let(::scrubValue)
            m.params = m.params?.map { FILTERED }
        }
        event.exceptions?.forEach { e -> e.value = e.value?.let(::scrubValue) }
        event.tags?.let { tags -> event.tags = tags.mapValuesTo(LinkedHashMap()) { (_, v) -> scrub(v) } }
        event.extras?.keys?.toList()?.forEach { k -> event.setExtra(k, (event.getExtra(k) as? String)?.let(::scrubValue) ?: FILTERED) }
        return event
    }

    /** `beforeBreadcrumb`: none are kept (they are also off in the options). */
    @Suppress("UNUSED_PARAMETER")
    fun dropBreadcrumb(crumb: Breadcrumb?): Breadcrumb? = null

    /** A message or exception value: scrubbed, and replaced whole if it still carries data. */
    fun scrubValue(s: String): String {
        val out = scrub(s)
        return if (DATA_LIKE.containsMatchIn(out)) FILTERED else out
    }

    /** The shared pattern rules (core `SentryScrubber.scrub` + the gate device token). */
    fun scrub(s: String): String {
        if (s.isEmpty()) return s
        var out = PARAM.replace(s) { it.groupValues[1] + FILTERED }
        out = JWT_OR_QR.replace(out, FILTERED)
        out = BEARER.replace(out) { it.groupValues[1] + " " + FILTERED }
        out = DEVICE_TOKEN.replace(out, FILTERED)
        out = EMAIL.replace(out, FILTERED)
        out = GATE_CODE.replace(out, FILTERED)
        out = GATE_CODE_PLAIN.replace(out, FILTERED)
        out = PHONE_INTL.replace(out, FILTERED)
        out = PHONE_LOCAL.replace(out, FILTERED)
        return LONG_TOKEN.replace(out) { if (UUID_SHAPE.matches(it.value)) it.value else FILTERED }
    }
}
