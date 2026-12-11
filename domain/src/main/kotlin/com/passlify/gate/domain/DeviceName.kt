package com.passlify.gate.domain

/**
 * What this phone is called in the organizer's device list ("Pixel 8", "Marko's phone") — sent on
 * redeem and shown next to every scan it makes.
 *
 * Preference order: what the operator typed on the code screen, then the phone's own user-visible
 * name (Android's device name, when the platform exposes it without a permission), then a tidied
 * `manufacturer + model`. The raw `Google sdk_gphone64_arm64` form is what we are avoiding.
 */
object DeviceName {

    const val MAX_LENGTH = 120

    fun resolve(override: String?, userVisible: String?, manufacturer: String?, model: String?): String =
        clean(override)
            // A phone nobody renamed reports its model as its name — the tidied build name reads better.
            ?: clean(userVisible)?.takeUnless { it.equals(clean(model), ignoreCase = true) }
            ?: fromBuild(manufacturer, model)

    /**
     * `samsung` + `SM-S918B` → "Samsung SM-S918B"; `Google` + `Pixel 8` → "Pixel 8" (a model that already
     * reads as a product name needs no vendor); `Google` + `Google Pixel 8` → "Google Pixel 8".
     */
    fun fromBuild(manufacturer: String?, model: String?): String {
        val vendor = clean(manufacturer)?.let(::capitalizeWords)
        val m = clean(model)
        val name = when {
            m != null && isEmulator(m) -> "Android emulator"
            m == null -> vendor
            vendor == null -> m
            m.startsWith(vendor, ignoreCase = true) -> m
            looksLikeProductName(m) -> m
            else -> "$vendor $m"
        }
        return (name ?: "Android").take(MAX_LENGTH)
    }

    private fun isEmulator(model: String): Boolean =
        model.startsWith("sdk_", ignoreCase = true) || model.startsWith("Android SDK built for", ignoreCase = true)

    /** "Pixel 8", "Redmi Note 12", "Galaxy S23" — words, a capital first letter, no SKU-like code. */
    private fun looksLikeProductName(model: String): Boolean =
        ' ' in model && model.first().isUpperCase() && '_' !in model

    private fun capitalizeWords(s: String): String =
        s.split(' ').joinToString(" ") { w -> if (w.all(Char::isLowerCase)) w.replaceFirstChar(Char::uppercaseChar) else w }

    private fun clean(s: String?): String? =
        s?.replace(Regex("\\s+"), " ")?.trim()?.takeIf(String::isNotEmpty)?.take(MAX_LENGTH)
}
