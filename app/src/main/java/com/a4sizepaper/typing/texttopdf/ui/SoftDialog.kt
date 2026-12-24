package com.a4sizepaper.typing.texttopdf.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.a4sizepaper.typing.texttopdf.R

/** The card every dialog of the app sits on: compact, fades in and out, no bounce, a light dim behind it. */
@Composable
internal fun SoftDialogCard(onDismiss: () -> Unit, properties: DialogProperties = DialogProperties(), content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismiss, DialogProperties(properties.dismissOnBackPress, properties.dismissOnClickOutside, usePlatformDefaultWidth = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setWindowAnimations(R.style.SoftDialogWindow)
            window?.setDimAmount(.34f)
        }
        val shown = remember { Animatable(0f) }
        LaunchedEffect(Unit) { shown.animateTo(1f, tween(220, easing = LinearOutSlowInEasing)) }
        Surface(
            shape = RoundedCornerShape(28.dp), color = AppTheme.colors.surface, contentColor = AppTheme.colors.ink,
            modifier = Modifier.imePadding().padding(horizontal = 32.dp, vertical = 16.dp).widthIn(max = 380.dp).fillMaxWidth()
                .graphicsLayer { alpha = shown.value; translationY = (1f - shown.value) * 8.dp.toPx() },
        ) { Column(Modifier.heightIn(max = 540.dp).padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 18.dp), content = content) }
    }
}

/** Title, a few words, and at most two buttons. */
@Composable
internal fun SoftDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) = SoftDialogCard(onDismissRequest, properties) {
    val c = AppTheme.colors
    if (title != null) ProvideTextStyle(MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), title)
    if (text != null) Column(Modifier.weight(1f, fill = false).padding(top = if (title != null) 8.dp else 0.dp)) {
        CompositionLocalProvider(LocalContentColor provides c.muted) { ProvideTextStyle(MaterialTheme.typography.bodyMedium, text) }
    }
    SoftDialogButtons {
        dismissButton?.invoke()
        confirmButton()
    }
}

@Composable
internal fun SoftDialogButtons(content: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(8.dp, Alignment.End), Alignment.CenterVertically,
) { content() }

/** The answer that does something: lightly tinted, never a heavy block. */
@Composable
internal fun DialogConfirm(onClick: () -> Unit, enabled: Boolean = true, tint: Color = AppTheme.colors.accentText, content: @Composable () -> Unit) =
    TextButton(
        onClick, enabled = enabled, shape = androidx.compose.foundation.shape.CircleShape, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        colors = ButtonDefaults.textButtonColors(
            containerColor = tint.copy(alpha = .1f), contentColor = tint, disabledContainerColor = AppTheme.colors.line.copy(alpha = .4f),
        ),
    ) { ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), content) }

@Composable
internal fun DialogCancel(onClick: () -> Unit, content: @Composable () -> Unit) =
    TextButton(
        onClick, shape = androidx.compose.foundation.shape.CircleShape, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = AppTheme.colors.muted),
    ) { content() }
