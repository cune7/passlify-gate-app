package com.passlify.gate.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.passlify.gate.R

/** The tight dark lockup (mark + wordmark), from `shared/brand/logo/passlify-logo-dark-tight.svg`. */
@Composable
fun PasslifyLogo(height: Dp = 28.dp, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.ic_passlify_logo),
        contentDescription = "Passlify",
        modifier = modifier.height(height).width(height * LOGO_ASPECT),
    )
}

/** The Orchid ticket mark with its speed lines. */
@Composable
fun PasslifyMark(height: Dp = 24.dp, white: Boolean = false, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(if (white) R.drawable.ic_passlify_mark_white else R.drawable.ic_passlify_mark),
        contentDescription = null,
        modifier = modifier.height(height).width(height * MARK_ASPECT),
    )
}

private const val LOGO_ASPECT = 632f / 142f
private const val MARK_ASPECT = 316.6f / 148.2f
