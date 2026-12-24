package com.a4sizepaper.typing.texttopdf.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * The only colours used for icons and file types. One tone means one thing everywhere: red is PDF, blue is text and
 * Word, green is tables and photos to text, orange is slides and joining, violet is drawing, slate is neutral.
 */
enum class Tone(private val light: Color, private val dark: Color) {
    RED(Color(0xFFD3262E), Color(0xFFFF8E8B)),
    ORANGE(Color(0xFFC75A0A), Color(0xFFFFB27A)),
    GREEN(Color(0xFF1B8050), Color(0xFF7FD6A4)),
    TEAL(Color(0xFF0B7F8A), Color(0xFF74D3DC)),
    BLUE(Color(0xFF2367D1), Color(0xFF90BBFF)),
    VIOLET(Color(0xFF6D4BC3), Color(0xFFC0A9FF)),
    ROSE(Color(0xFFB92C6B), Color(0xFFFF9CC4)),
    SLATE(Color(0xFF50606E), Color(0xFFAEBECB));

    val ink: Color @Composable get() = if (isDark()) dark else light

    /** Soft fill behind an icon of this tone, lit slightly from above. */
    val soft: Brush @Composable get() {
        val dim = isDark()
        val base = if (dim) dark else light
        return Brush.verticalGradient(listOf(base.copy(alpha = if (dim) .22f else .09f), base.copy(alpha = if (dim) .13f else .17f)))
    }
}

@Composable
private fun isDark() = MaterialTheme.colorScheme.background.luminance() < .5f

/** The app red with a little depth, for the few places that ask to be pressed first. */
internal val brandBrush = Brush.linearGradient(listOf(Color(0xFFDE3A40), Color(0xFFB5141D)))

@Composable
internal fun ToneTile(icon: ImageVector, tone: Tone, size: Dp = 54.dp, description: String? = null) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * .3f)).background(MaterialTheme.colorScheme.surface).background(tone.soft),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, Modifier.size(size * .46f), tint = tone.ink) }
}

/** Shrinks a little under the finger. Android's "remove animations" setting switches it off, like all of these. */
internal fun Modifier.pressScale(source: InteractionSource, to: Float = .95f) = composed {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) to else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "press")
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Clickable with the press animation. */
internal fun Modifier.pressable(onClick: () -> Unit) = composed {
    val source = remember { MutableInteractionSource() }
    pressScale(source).clickable(source, androidx.compose.foundation.LocalIndication.current, onClick = onClick)
}

/** Slides up and fades in once, later items slightly after earlier ones. Not repeated when scrolled back into view. */
internal fun Modifier.riseIn(order: Int = 0) = composed {
    var shown by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!shown) {
            shown = true
            delay(order.coerceAtMost(8) * 40L)
            progress.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
        }
    }
    graphicsLayer { alpha = progress.value; translationY = (1f - progress.value) * 18.dp.toPx() }
}

/** Eases the new content in whenever [key] changes; the first content and the [still] ones appear at once. */
internal fun Modifier.easeInOn(key: Any?, still: Boolean = false) = composed {
    val progress = remember { Animatable(1f) }
    var last by remember { mutableStateOf(key) }
    LaunchedEffect(key) {
        if (last != key) {
            last = key
            if (still) progress.snapTo(1f)
            else {
                progress.snapTo(0f)
                progress.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
            }
        }
    }
    graphicsLayer { alpha = .3f + .7f * progress.value; translationY = (1f - progress.value) * 12.dp.toPx() }
}

/** Pro is always gold on near black, in both themes. */
internal object Gold {
    val night = Color(0xFF14120E)
    val card = Color(0xFF221E17)
    val line = Color(0xFF3B3427)
    val text = Color(0xFFF8F3E8)
    val quiet = Color(0xFFB9AF9B)
    val bright = Color(0xFFFFD675)
    val onGold = Color(0xFF3D2600)
    val brush = Brush.linearGradient(listOf(Color(0xFFFFE9A8), Color(0xFFFFCB57), Color(0xFFE9A526)))
}

/** A streak of light that crosses the surface shortly after it appears, and again [every] so many milliseconds if given. */
internal fun Modifier.shineOnce(wait: Long = 900, every: Long = 0) = composed {
    val shine = remember { Animatable(0f) }
    var shone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!shone) {
            shone = true
            delay(wait)
            shine.animateTo(1f, tween(900))
        }
        while (every > 0) {
            delay(every)
            shine.snapTo(0f)
            shine.animateTo(1f, tween(900))
        }
    }
    drawWithContent {
        drawContent()
        if (shine.value > 0f && shine.value < 1f) {
            val x = (size.width + size.height * 2) * shine.value - size.height
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = .75f), Color.Transparent),
                    Offset(x - size.height * .7f, 0f), Offset(x, size.height * .5f),
                )
            )
        }
    }
}
