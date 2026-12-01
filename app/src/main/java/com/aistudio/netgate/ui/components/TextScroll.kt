package com.aistudio.netgate.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Scrolls a single-line text sideways (marquee) only when it is wider than its space, so long
 * titles / descriptions are fully readable instead of being cropped with "...".
 * Use on Text with maxLines = 1.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.autoMarquee(): Modifier = this.basicMarquee(
    iterations = Int.MAX_VALUE,
    repeatDelayMillis = 1500,
    initialDelayMillis = 1200,
    velocity = 36.dp
)
