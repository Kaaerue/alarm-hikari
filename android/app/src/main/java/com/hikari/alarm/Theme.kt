package com.hikari.alarm

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Palet: indigo malam dengan aksen merah muda (sakura) dan kartu hero biru tua. */
@Immutable
class HikariPalette(
    val bg: Color,
    val surface: Color,
    val fg: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val accentFg: Color,
    val accentSoft: Color,
    val danger: Color,
    val heroA: Color,
    val heroB: Color,
    val heroFg: Color,
    val heroMuted: Color,
)

val LightPalette = HikariPalette(
    bg = Color(0xFFF2F4FA),
    surface = Color(0xFFFFFFFF),
    fg = Color(0xFF1A1F3D),
    muted = Color(0xFF5C6486),
    line = Color(0xFFD5DAEA),
    accent = Color(0xFFE8386F),
    accentFg = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFFCE3EB),
    danger = Color(0xFFC62F3F),
    heroA = Color(0xFF1A1F3D),
    heroB = Color(0xFF353C7A),
    heroFg = Color(0xFFF4F5FF),
    heroMuted = Color(0xFFB4BBE6),
)

val DarkPalette = HikariPalette(
    bg = Color(0xFF101330),
    surface = Color(0xFF181C40),
    fg = Color(0xFFEEF0FF),
    muted = Color(0xFF9AA3CF),
    line = Color(0xFF2C3262),
    accent = Color(0xFFFF7AA2),
    accentFg = Color(0xFF1A0A12),
    accentSoft = Color(0xFF3A1C33),
    danger = Color(0xFFFF8A94),
    heroA = Color(0xFF232A66),
    heroB = Color(0xFF3F4696),
    heroFg = Color(0xFFF4F5FF),
    heroMuted = Color(0xFFB4BBE6),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

object Hikari {
    val c: HikariPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalPalette.current
}

/** 0 = ikuti sistem, 1 = terang, 2 = gelap. */
@Composable
fun resolveDark(mode: Int): Boolean = when (mode) {
    1 -> false
    2 -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun HikariTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.accent, onPrimary = p.accentFg,
            primaryContainer = p.accentSoft, onPrimaryContainer = p.fg,
            secondaryContainer = p.accentSoft, onSecondaryContainer = p.fg,
            background = p.bg, onBackground = p.fg,
            surface = p.surface, onSurface = p.fg,
            surfaceVariant = p.bg, onSurfaceVariant = p.muted,
            surfaceContainerHighest = p.bg,
            outline = p.line, outlineVariant = p.line,
        )
    } else {
        lightColorScheme(
            primary = p.accent, onPrimary = p.accentFg,
            primaryContainer = p.accentSoft, onPrimaryContainer = p.fg,
            secondaryContainer = p.accentSoft, onSecondaryContainer = p.fg,
            background = p.bg, onBackground = p.fg,
            surface = p.surface, onSurface = p.fg,
            surfaceVariant = p.bg, onSurfaceVariant = p.muted,
            surfaceContainerHighest = p.bg,
            outline = p.line, outlineVariant = p.line,
        )
    }
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
