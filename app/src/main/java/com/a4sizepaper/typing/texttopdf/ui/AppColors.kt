package com.a4sizepaper.typing.texttopdf.ui

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color

@Immutable
data class AppColors(
    val bg: Color, val surface: Color, val ink: Color, val muted: Color,
    val line: Color, val accent: Color, val accentText: Color, val accentSoft: Color,
    val iconSoft: Color, val hint: Color, val margin: Color, val cardFooter: Color,
    val adBorder: Color, val adTag: Color, val shadowTint: Color, val onAccent: Color,
    val danger: Color, val paper: Color, val paperLine: Color, val paperTitle: Color, val scrim: Color,
)
// The launcher icon's own colours: white paper, black ink, one red.
val LightColors = AppColors(
    bg = Color(0xFFF5F5F7), surface = Color(0xFFFFFFFF), ink = Color(0xFF17181C), muted = Color(0xFF5F626B),
    line = Color(0xFFE5E5E9), accent = Color(0xFFC81E26), accentText = Color(0xFFB5161E), accentSoft = Color(0xFFFCEBEB),
    iconSoft = Color(0xFFEFEFF2), hint = Color(0xFF747780), margin = Color(0xFFF0B4B7), cardFooter = Color(0xFFFAFAFB),
    adBorder = Color(0xFFCDCED4), adTag = Color(0xFFEFEFF2), shadowTint = Color(0xFF23242A), onAccent = Color(0xFFFFFFFF),
    danger = Color(0xFFB5161E), paper = Color(0xFFFFFFFF), paperLine = Color(0xFFE3E4E8), paperTitle = Color(0xFFC9CAD0),
    scrim = Color(0xFF101114).copy(alpha = .45f),
)
val DarkColors = AppColors(
    bg = Color(0xFF111215), surface = Color(0xFF1B1C20), ink = Color(0xFFF0F0F2), muted = Color(0xFFA9ABB3),
    line = Color(0xFF2E3036), accent = Color(0xFFD0313A), accentText = Color(0xFFFF9C9A), accentSoft = Color(0xFF3B2022),
    iconSoft = Color(0xFF292A30), hint = Color(0xFF8D9099), margin = Color(0xFF7A4346), cardFooter = Color(0xFF17181B),
    adBorder = Color(0xFF3D3F46), adTag = Color(0xFF292A30), shadowTint = Color(0xFF000000), onAccent = Color(0xFFFFFFFF),
    danger = Color(0xFFFF8A88), paper = Color(0xFFF8F8F9), paperLine = Color(0xFFD9DADF), paperTitle = Color(0xFFB4B6BD),
    scrim = Color(0xFF000000).copy(alpha = .60f),
)
val LocalAppColors = staticCompositionLocalOf { LightColors }
object AppTheme { val colors: AppColors @Composable get() = LocalAppColors.current }

internal fun appColorScheme(darkTheme: Boolean): ColorScheme {
    val c = if (darkTheme) DarkColors else LightColors
    val base = if (darkTheme) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.accentText, onPrimary = if (darkTheme) c.bg else c.onAccent,
        primaryContainer = c.accentSoft, onPrimaryContainer = c.ink,
        background = c.bg, onBackground = c.ink, surface = c.surface, onSurface = c.ink,
        onSurfaceVariant = c.muted, surfaceVariant = c.iconSoft, outline = c.adBorder,
        outlineVariant = c.line, surfaceTint = c.surface,
        surfaceContainer = c.surface, surfaceContainerLow = c.cardFooter,
        surfaceContainerHigh = c.iconSoft, surfaceContainerHighest = c.iconSoft,
        surfaceContainerLowest = c.bg, surfaceDim = c.bg, surfaceBright = c.iconSoft,
        secondary = c.muted, onSecondary = c.bg,
        secondaryContainer = c.iconSoft, onSecondaryContainer = c.ink,
        tertiary = c.accentText, onTertiary = if (darkTheme) c.bg else c.onAccent,
        tertiaryContainer = c.accentSoft, onTertiaryContainer = c.ink,
        error = c.danger,
    )
}

@Composable
fun A4Theme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (darkTheme) DarkColors else LightColors
    val scheme = appColorScheme(darkTheme)
    val view = androidx.compose.ui.platform.LocalView.current
    if (!view.isInEditMode) SideEffect {
        var context = view.context
        while (context is android.content.ContextWrapper && context !is android.app.Activity) context = context.baseContext
        (context as? android.app.Activity)?.window?.let { window ->
            androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    CompositionLocalProvider(LocalAppColors provides c, LocalContentColor provides c.ink) {
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
    }
}

@Composable
internal fun HomeColorTheme(
    enabled: Boolean,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    if (enabled) A4Theme(darkTheme = darkTheme, content = content) else content()
}
