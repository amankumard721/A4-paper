package com.a4sizepaper.typing.texttopdf.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Moves through a row of filters by dragging the list below it sideways, like turning pages. [area] takes the finger;
 * [content] goes on what should follow it, so headers above the list stay where they are.
 */
internal class SwipeSteps(val area: Modifier, val content: Modifier)

@Composable
internal fun rememberSwipeSteps(index: Int, count: Int, onIndex: (Int) -> Unit): SwipeSteps {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val now by rememberUpdatedState(index)
    val last by rememberUpdatedState(count - 1)
    val change by rememberUpdatedState(onIndex)
    return remember {
        SwipeSteps(
            Modifier.pointerInput(Unit) {
                var moved = 0f
                fun settle() { scope.launch { offset.animateTo(0f, spring(.85f, 500f)) } }
                detectHorizontalDragGestures(
                    onDragStart = { moved = 0f },
                    onDragCancel = { settle() },
                    onDragEnd = {
                        val step = if (moved < 0) 1 else -1
                        val next = now + step
                        if (kotlin.math.abs(moved) > 48.dp.toPx() && next in 0..last) {
                            change(next)
                            scope.launch {
                                offset.snapTo(step * size.width * .3f)
                                offset.animateTo(0f, spring(.85f, 500f))
                            }
                        } else settle()
                    },
                ) { input, amount ->
                    input.consume()
                    moved += amount
                    // Past the first or last filter the list gives way only a little.
                    val open = (now + if (moved < 0) 1 else -1) in 0..last
                    scope.launch { offset.snapTo(moved * if (open) .7f else .15f) }
                }
            },
            Modifier.graphicsLayer {
                translationX = offset.value
                alpha = 1f - (kotlin.math.abs(offset.value) / size.width.coerceAtLeast(1f)).coerceIn(0f, .6f)
            },
        )
    }
}

/** Scrolls a chip into sight when it becomes the chosen one, but not when it is first drawn. */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.showWhenChosen(chosen: Boolean) = composed {
    val requester = remember { BringIntoViewRequester() }
    var before by remember { mutableStateOf(chosen) }
    LaunchedEffect(chosen) {
        if (chosen && !before) requester.bringIntoView()
        before = chosen
    }
    bringIntoViewRequester(requester)
}
