package com.passlify.gate.domain

/**
 * Why a scan was refused.
 *
 * The first six mirror the backend's `ScanDenyReason` exactly and arrive over the wire.
 * [NOT_A_TICKET] is **client-only**: the scanned QR code isn't a Passlify token at all
 * (a wifi code, a poster, a supermarket barcode). The server never sees those — we reject
 * them before any network call — and the operator copy genuinely differs: "that isn't a
 * ticket" is a different conversation from "this ticket looks forged".
 */
enum class DenyReason {
    ALREADY_USED,
    VOID,
    WRONG_EVENT,
    BAD_SIGNATURE,
    NOT_FOUND,
    OUTSIDE_VALIDITY,

    /** Client-only. Not a Passlify QR token. */
    NOT_A_TICKET,

    /**
     * Client-only (SEC-G-01). The ticket is on the guest list but this QR is not its current code:
     * forged (a real ticket id with an invented signature), or replaced by a transfer / re-issue.
     * Decided offline from the manifest's `tokenHash`; online the server says [BAD_SIGNATURE].
     */
    NOT_CURRENT_QR,
    ;

    /** True when the backend can also produce this reason (i.e. it exists in `ScanDenyReason`). */
    val isServerReason: Boolean get() = this != NOT_A_TICKET && this != NOT_CURRENT_QR
}
