package com.flowfolio.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * A light tick under the finger when a choice changes: a switch, a segment, a chip, a tab. Call it from the tap, not
 * from the value, so a setting that loads or is changed elsewhere stays silent. It follows the phone's own touch
 * feedback setting, and Press feel (Settings → Glass and effects) turns it off with the rest.
 */
@Composable
fun rememberTick(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    val on = LocalPressFeel.current
    return remember(haptics, on) { { if (on) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) } }
}
