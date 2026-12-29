package com.theloop.regassist.core.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically

/** One short, shared set of transitions, so every screen moves the same way. */
object Motion {
    const val DURATION_MS = 250

    /** Moving to a new screen or step: forward slides in from the right, back ([forward] false) from the left. */
    fun enter(forward: Boolean = true): EnterTransition {
        val direction = if (forward) 1 else -1
        return slideInHorizontally(tween(DURATION_MS)) { direction * it / 4 } + fadeIn(tween(DURATION_MS))
    }

    fun exit(forward: Boolean = true): ExitTransition {
        val direction = if (forward) 1 else -1
        return slideOutHorizontally(tween(DURATION_MS)) { -direction * it / 4 } + fadeOut(tween(DURATION_MS / 2))
    }

    /** A layer opening over the current screen, such as the scanner, rising slightly into place. */
    val overlayEnter: EnterTransition = slideInVertically(tween(DURATION_MS)) { it / 8 } + fadeIn(tween(DURATION_MS))

    val overlayExit: ExitTransition = slideOutVertically(tween(DURATION_MS)) { it / 8 } + fadeOut(tween(DURATION_MS))
}
