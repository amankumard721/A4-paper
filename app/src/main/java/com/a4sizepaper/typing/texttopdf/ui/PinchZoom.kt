package com.a4sizepaper.typing.texttopdf.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Two fingers make everything inside larger or smaller. The content is laid out again at the new size, so text stays
 * sharp and long lists still draw only what is on screen.
 */
@Composable
internal fun PinchZoom(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    val density = LocalDensity.current
    Box(modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var pinching = false
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } > 1) {
                    pinching = true
                    zoom = (zoom * event.calculateZoom()).coerceIn(.5f, 3f)
                }
                // Neither scrolling nor a tap on a cell may come out of a pinch.
                if (pinching) event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }) {
        CompositionLocalProvider(LocalDensity provides Density(density.density * zoom, density.fontScale), content = content)
        val percent = (zoom * 100).roundToInt()
        if (percent != 100) Surface(
            onClick = { zoom = 1f }, shape = CircleShape, shadowElevation = 3.dp,
            color = AppTheme.colors.ink, contentColor = AppTheme.colors.bg,
            modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp),
        ) { Text("$percent%", Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge) }
    }
}
