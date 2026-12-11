package com.passlify.gate.ui.verdict

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.ui.graphics.vector.ImageVector
import com.passlify.gate.R
import com.passlify.gate.domain.DenyReason

/**
 * Deny copy tells the operator **what to do**, never the name of the enum (`GATE_APP_SPEC.md` §6.1).
 * Shared by the full-screen verdict and the scan log so the two never word a refusal differently.
 */
data class DenyCopy(@StringRes val headline: Int, @StringRes val detail: Int, val icon: ImageVector)

fun DenyReason.copy(): DenyCopy = when (this) {
    DenyReason.ALREADY_USED -> DenyCopy(R.string.deny_already_used, R.string.deny_already_used_detail_unknown, Icons.Rounded.History)
    DenyReason.VOID -> DenyCopy(R.string.deny_void, R.string.deny_void_detail, Icons.Rounded.Block)
    DenyReason.WRONG_EVENT -> DenyCopy(R.string.deny_wrong_event, R.string.deny_wrong_event_detail, Icons.Rounded.EventBusy)
    DenyReason.BAD_SIGNATURE -> DenyCopy(R.string.deny_bad_signature, R.string.deny_bad_signature_detail, Icons.Rounded.GppBad)
    DenyReason.NOT_FOUND -> DenyCopy(R.string.deny_not_found, R.string.deny_not_found_detail, Icons.Rounded.SearchOff)
    DenyReason.OUTSIDE_VALIDITY -> DenyCopy(R.string.deny_outside_validity, R.string.deny_outside_validity_detail, Icons.Rounded.Schedule)
    DenyReason.NOT_A_TICKET -> DenyCopy(R.string.deny_not_a_ticket, R.string.deny_not_a_ticket_detail, Icons.Rounded.QrCode2)
    DenyReason.NOT_CURRENT_QR -> DenyCopy(R.string.deny_not_current_qr, R.string.deny_not_current_qr_detail, Icons.Rounded.GppBad)
}
