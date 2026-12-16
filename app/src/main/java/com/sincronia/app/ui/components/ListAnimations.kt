package com.sincronia.app.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Sprint 5: a list item that fades in when it appears, fades out when it leaves and slides to its new
 * place when the list changes (a task completed, a habit added or deleted).
 */
@Composable
fun LazyItemScope.AnimatedItem(content: @Composable () -> Unit) {
    Box(Modifier.animateItem()) { content() }
}

/** Sprint 5: how long a week or a month takes to slide in. */
const val SLIDE_MS = 320

/**
 * Sprint 5: the content slides sideways, like turning a page: forward (next week or month) comes in
 * from the right, backward from the left. The size change (a month with more weeks) animates too.
 */
fun slideSideways(forward: Boolean): ContentTransform {
    val enter = slideInHorizontally(tween(SLIDE_MS)) { if (forward) it else -it } + fadeIn(tween(SLIDE_MS))
    val exit = slideOutHorizontally(tween(SLIDE_MS)) { if (forward) -it else it } + fadeOut(tween(SLIDE_MS))
    return enter togetherWith exit // the default SizeTransform clips and animates the new height
}
