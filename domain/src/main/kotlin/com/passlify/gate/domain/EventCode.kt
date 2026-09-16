package com.passlify.gate.domain

/**
 * An event's public identifier, as an operator types it.
 *
 * The backend mints these as 26-character ULIDs in Crockford base32 (`PublicIdGenerator`),
 * an alphabet that deliberately omits **I, L, O and U** to avoid ambiguity. This parser
 * finishes the job Crockford started: an operator reading a code off a printed sheet at a
 * loading dock, one-handed, in the dark, will type `O` for zero and `l` for one, and will
 * paste it with spaces or dashes in it.
 *
 * Every one of those should open the event, not show a validation error. A code that is
 * genuinely wrong still fails — we normalise ambiguity, we don't guess.
 */
@JvmInline
value class EventCode private constructor(val value: String) {

    override fun toString(): String = value

    /** `7HQZ3K9M2X-R4TB8VNW6P-DJ0YAC` — easier to read back over a phone than 26 unbroken chars. */
    fun formatted(): String = value.chunked(GROUP_SIZE).joinToString("-")

    companion object {
        const val LENGTH = 26
        private const val GROUP_SIZE = 10

        /** Crockford base32 — note the absent I, L, O, U. */
        private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

        /**
         * Strip the noise and resolve the ambiguous glyphs Crockford excluded.
         *
         * `U` is deliberately **not** remapped: Crockford leaves it out to avoid accidental
         * obscenities, and there is no sensible character to fold it into. A `U` means the
         * operator misread something, and saying so beats opening the wrong event.
         */
        fun normalize(raw: String?): String {
            if (raw == null) return ""
            return buildString(raw.length) {
                for (c in raw) {
                    when (c) {
                        ' ', '\t', '\n', '\r', '-', '_' -> Unit // separators people add
                        'O', 'o' -> append('0')
                        'I', 'i', 'L', 'l' -> append('1')
                        else -> append(c.uppercaseChar())
                    }
                }
            }
        }

        /** `null` when this can't be an event code — never a guess. */
        fun parseOrNull(raw: String?): EventCode? {
            val normalized = normalize(raw)
            if (normalized.length != LENGTH) return null
            if (normalized.any { it !in ALPHABET }) return null
            return EventCode(normalized)
        }

        /** Why the field should show a hint, without claiming the code is wrong while typing. */
        fun validate(raw: String?): CodeValidation {
            val normalized = normalize(raw)
            return when {
                normalized.isEmpty() -> CodeValidation.Empty
                normalized.length < LENGTH -> CodeValidation.TooShort(LENGTH - normalized.length)
                normalized.length > LENGTH -> CodeValidation.TooLong(normalized.length - LENGTH)
                normalized.any { it !in ALPHABET } ->
                    CodeValidation.BadCharacters(normalized.filter { it !in ALPHABET }.toSet())
                else -> CodeValidation.Valid(EventCode(normalized))
            }
        }
    }
}

/** Field-level feedback while the operator types. */
sealed interface CodeValidation {
    data object Empty : CodeValidation
    data class TooShort(val missing: Int) : CodeValidation
    data class TooLong(val extra: Int) : CodeValidation
    data class BadCharacters(val characters: Set<Char>) : CodeValidation
    data class Valid(val code: EventCode) : CodeValidation
}
