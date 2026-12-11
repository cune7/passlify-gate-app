package com.passlify.gate.domain

/**
 * A gate access code: the one-time credential an organizer hands to whoever works a door.
 *
 * 16 Crockford base32 characters (~80 bits), printed as `XXXX-XXXX-XXXX-XXXX`, and also offered as
 * a QR whose payload is `https://passlify.com/gate/XXXX-XXXX-XXXX-XXXX`. **One code binds one
 * device**: the first redeem wins and the code can never be redeemed again — not even by the same
 * phone after "close event".
 *
 * The parser is forgiving on purpose (contract: case-insensitive, dashes and spaces ignored,
 * `O`→`0`, `I`/`L`→`1`), because the code is read off a sheet of paper at a loading dock. A code
 * that is genuinely wrong still fails — we normalise ambiguity, we don't guess.
 */
@JvmInline
value class GateCode private constructor(val value: String) {

    /** `7HQZ-3K9M-2XR4-TB8V` — what the organizer printed, and what to read back over a phone. */
    fun formatted(): String = value.chunked(GROUP_SIZE).joinToString("-")

    /** Never log or display the bare code by accident; it is a credential until redeemed. */
    override fun toString(): String = "GateCode(****-****-****-${value.takeLast(GROUP_SIZE)})"

    companion object {
        const val LENGTH = 16
        private const val GROUP_SIZE = 4

        /** Crockford base32 — note the absent I, L, O, U. */
        private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

        /**
         * The path segment the QR payload carries the code under. Matching on the path rather than
         * the exact host keeps staging and future vanity domains working, and anything that is not
         * a `/gate/` URL is simply not a gate code.
         */
        private val URL_FORM = Regex("""^[a-z][a-z0-9+.-]*://[^/\s]+/gate/([^/?#\s]+)/?(?:[?#].*)?$""", RegexOption.IGNORE_CASE)

        /**
         * Pull the code out of whatever was typed or scanned — the bare code, or the QR's URL form —
         * and strip the noise. Does not validate.
         */
        fun normalize(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            val candidate = URL_FORM.matchEntire(trimmed)?.groupValues?.get(1) ?: trimmed
            return buildString(candidate.length) {
                for (c in candidate) {
                    when (c) {
                        ' ', '\t', '\n', '\r', '-', '_', '‐', '‑', '‒', '–', '—' -> Unit
                        'O', 'o' -> append('0')
                        'I', 'i', 'L', 'l' -> append('1')
                        else -> append(c.uppercaseChar())
                    }
                }
            }
        }

        /**
         * What the input field shows while someone types: normalised and grouped as they go
         * (`7hqz3k` → `7HQZ-3K`), so the field always looks like the printed sheet. A pasted QR URL
         * collapses to its code.
         */
        fun formatPartial(raw: String?): String = normalize(raw).chunked(GROUP_SIZE).joinToString("-")

        /** `null` when this can't be a gate code — never a guess. */
        fun parseOrNull(raw: String?): GateCode? =
            (validate(raw) as? GateCodeValidation.Valid)?.code

        /** Field-level feedback while the operator types, without accusing them on the third key. */
        fun validate(raw: String?): GateCodeValidation {
            val normalized = normalize(raw)
            return when {
                normalized.isEmpty() -> GateCodeValidation.Empty
                normalized.any { it !in ALPHABET } ->
                    GateCodeValidation.BadCharacters(normalized.filter { it !in ALPHABET }.toSet())
                normalized.length < LENGTH -> GateCodeValidation.TooShort(LENGTH - normalized.length)
                normalized.length > LENGTH -> GateCodeValidation.TooLong(normalized.length - LENGTH)
                else -> GateCodeValidation.Valid(GateCode(normalized))
            }
        }

        /**
         * True when a scanned QR is plausibly meant as a gate code (the URL form, or a bare string
         * that normalises to 16 valid characters). Lets the code screen's camera ignore a ticket QR
         * someone points at it by mistake instead of reporting "bad characters".
         */
        fun looksLikeGateCode(raw: String?): Boolean =
            raw != null && (URL_FORM.matches(raw.trim()) || parseOrNull(raw) != null)

        /** Passlify's own QR hosts. Builds add more (staging, a vanity domain) via [classifyScan]'s `allowedHosts`. */
        val DEFAULT_HOSTS: Set<String> = setOf("passlify.com", "www.passlify.com")

        /** A plain DNS name — no escapes, no percent-encoding, no Unicode look-alikes. */
        private val HOST_NAME = Regex("^[a-z0-9.-]+$")

        private val ANY_URL = Regex("""^([a-z][a-z0-9+.-]*)://([^/\s?#]+)(.*)$""", RegexOption.IGNORE_CASE)

        /**
         * SEC-G-07: what a QR held up to the code screen's camera is. Accepts the bare code, or the
         * `https://<host>/gate/<code>` form **only** for a host in [allowedHosts] (case-insensitive,
         * port and userinfo ignored). A `/gate/` URL on any other host — a planted poster binding the
         * phone to someone else's event — is [ScannedGateCode.ForeignHost], with the host to show.
         * Plain `http` is accepted only when [allowHttp] (debug builds, a laptop backend).
         */
        fun classifyScan(raw: String?, allowedHosts: Set<String>, allowHttp: Boolean = false): ScannedGateCode {
            val trimmed = raw?.trim().orEmpty()
            val url = ANY_URL.matchEntire(trimmed)
            if (url == null) {
                return parseOrNull(trimmed)?.let { ScannedGateCode.Code(it) } ?: ScannedGateCode.NotACode
            }
            if (!URL_FORM.matches(trimmed)) return ScannedGateCode.NotACode
            val scheme = url.groupValues[1].lowercase()
            // A browser ends the authority at a backslash (WHATWG: `\` is a path separator for http/https),
            // so `https://evil.example\@passlify.com/…` is evil.example — read it the way the person would.
            val authority = url.groupValues[2].substringBefore('\\')
            val host = authority.substringAfterLast('@').substringBefore(':').lowercase().trimEnd('.')
            val allowed = allowedHosts.map { it.trim().lowercase() }.toSet()
            val schemeOk = scheme == "https" || (allowHttp && scheme == "http")
            if (!HOST_NAME.matches(host) || host !in allowed || !schemeOk) return ScannedGateCode.ForeignHost(host)
            return parseOrNull(trimmed)?.let { ScannedGateCode.Code(it) } ?: ScannedGateCode.NotACode
        }
    }
}

/** What the code screen's camera saw ([GateCode.classifyScan]). */
sealed interface ScannedGateCode {
    data class Code(val code: GateCode) : ScannedGateCode

    /** A gate-code URL, but not on a Passlify host (or not https). Never redeemed. */
    data class ForeignHost(val host: String) : ScannedGateCode

    /** A ticket, a wifi code, anything else. */
    data object NotACode : ScannedGateCode
}

sealed interface GateCodeValidation {
    data object Empty : GateCodeValidation
    data class TooShort(val missing: Int) : GateCodeValidation
    data class TooLong(val extra: Int) : GateCodeValidation
    data class BadCharacters(val characters: Set<Char>) : GateCodeValidation
    data class Valid(val code: GateCode) : GateCodeValidation
}
