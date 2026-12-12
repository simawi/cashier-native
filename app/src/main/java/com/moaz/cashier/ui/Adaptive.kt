package com.moaz.cashier.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Adaptive layout support (v1.7.0).
 *
 * The current window width class is computed once in MainActivity with
 * calculateWindowSizeClass and provided to the whole app (including the
 * account gate) through [LocalWindowWidthClass], so every screen can adapt
 * its layout without measuring the window itself.
 *
 * Breakpoints (Material 3 window size classes, based on window width):
 * - [WindowWidthSizeClass.Compact]: width < 600dp — phones in portrait.
 *   Single-column layouts and the bottom navigation bar.
 * - [WindowWidthSizeClass.Medium]: 600dp <= width < 840dp — foldables and
 *   small tablets, or a phone in landscape. Navigation rail on the start
 *   side and wider / two-column content where a screen supports it.
 * - [WindowWidthSizeClass.Expanded]: width >= 840dp — tablets and large
 *   landscape windows. Navigation rail plus multi-column content, capped
 *   at a readable maximum width (see [AdaptiveMaxWidth]).
 *
 * The width class follows the actual window size, so it also reacts to
 * split-screen / multi-window resizing and to folding or unfolding a
 * foldable device.
 */
val LocalWindowWidthClass = staticCompositionLocalOf { WindowWidthSizeClass.Compact }

/** True on Compact windows (width < 600dp): phones in portrait. */
@Composable
fun rememberIsCompact(): Boolean =
    LocalWindowWidthClass.current == WindowWidthSizeClass.Compact

/** True on Expanded windows (width >= 840dp): tablets / large landscape. */
@Composable
fun rememberIsExpanded(): Boolean =
    LocalWindowWidthClass.current == WindowWidthSizeClass.Expanded

/**
 * Centers [content] horizontally and caps its width at [maxWidth]
 * (1100dp by default), so content does not stretch edge to edge on
 * tablets and large landscape windows. On narrower windows the content
 * simply fills the available width.
 */
@Composable
fun AdaptiveMaxWidth(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 1100.dp,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth()
        ) {
            content()
        }
    }
}
