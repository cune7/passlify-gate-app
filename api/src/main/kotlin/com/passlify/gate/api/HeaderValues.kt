package com.passlify.gate.api

import java.text.Normalizer

/**
 * HTTP header values must be printable ASCII — OkHttp throws `IllegalArgumentException` on anything
 * else (SEC-G-02: a phone called "Miloš telefon" crashed every call). Free text only ever reaches a
 * header through here; JSON bodies keep the real name.
 */
object HeaderValues {

    /** Letters NFD can't take apart (đ, ß, ø…), spelled the way a Serbian/European reader would. */
    private val SPELLED = mapOf(
        'đ' to "dj", 'Đ' to "Dj", 'ß' to "ss", 'ø' to "o", 'Ø' to "O", 'æ' to "ae", 'Æ' to "AE",
        'œ' to "oe", 'Œ' to "OE", 'ł' to "l", 'Ł' to "L", 'þ' to "th", 'Þ' to "Th", 'ı' to "i",
        '‘' to "'", '’' to "'", '“' to "\"", '”' to "\"", '–' to "-", '—' to "-", '…' to "...",
    )

    /** Cyrillic (Serbian first), so "Милош" reads "Milos" rather than "?????". */
    private val CYRILLIC = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'ђ' to "dj", 'е' to "e", 'ж' to "z",
        'з' to "z", 'и' to "i", 'ј' to "j", 'к' to "k", 'л' to "l", 'љ' to "lj", 'м' to "m", 'н' to "n",
        'њ' to "nj", 'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'ћ' to "c", 'у' to "u",
        'ф' to "f", 'х' to "h", 'ц' to "c", 'ч' to "c", 'џ' to "dz", 'ш' to "s",
        'й' to "j", 'ы' to "y", 'э' to "e", 'ю' to "ju", 'я' to "ja", 'ё' to "e", 'щ' to "sc", 'ъ' to "", 'ь' to "",
    )

    /**
     * Transliterates to printable ASCII: `Miloš Đurđević` → `Milos Djurdjevic`. Anything still
     * outside 0x20..0x7E (emoji, CJK, control characters) becomes `?`. Never throws.
     */
    fun ascii(value: String): String {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            val spelled = SPELLED[ch]
                ?: CYRILLIC[ch]
                ?: CYRILLIC[ch.lowercaseChar()]?.replaceFirstChar(Char::uppercaseChar)
            if (spelled != null) sb.append(spelled) else sb.append(ch)
        }
        val stripped = Normalizer.normalize(sb, Normalizer.Form.NFD).replace(COMBINING, "")
        return buildString(stripped.length) {
            var i = 0
            while (i < stripped.length) {
                val cp = stripped.codePointAt(i)
                append(if (cp in 0x20..0x7E) cp.toChar() else '?')
                i += Character.charCount(cp)
            }
        }
    }

    /** `PasslifyGate/0.4.0 (Android 15; Milos telefon)` — every part ASCII-folded, the name bounded. */
    fun userAgent(appVersion: String, androidRelease: String, deviceName: String): String =
        "PasslifyGate/${ascii(appVersion)} (Android ${ascii(androidRelease)}; ${ascii(deviceName).replace(PARENS, "").take(MAX_NAME)})"

    private val COMBINING = Regex("\\p{Mn}+")
    private val PARENS = Regex("[()]")
    private const val MAX_NAME = 60
}
