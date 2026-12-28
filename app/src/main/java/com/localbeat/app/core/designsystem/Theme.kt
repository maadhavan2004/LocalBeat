package com.localbeat.app.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val PureBlackColorScheme = darkColorScheme(
    primary = AccentWhite,
    onPrimary = OnAccentBlack,
    primaryContainer = SurfaceElevated,
    onPrimaryContainer = TextPrimary,
    secondary = TextSecondary,
    onSecondary = OnAccentBlack,
    secondaryContainer = SurfaceCard,
    onSecondaryContainer = TextPrimary,
    tertiary = AccentWhite,
    onTertiary = OnAccentBlack,
    background = PureBlack,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    error = DangerRed,
    onError = OnAccentBlack
)

private val StandardDarkColorScheme = PureBlackColorScheme.copy(
    background = StandardDarkBg,
    surface = ColorTokens.StandardDarkSurface,
    surfaceVariant = ColorTokens.StandardDarkElevated
)

private object ColorTokens {
    val StandardDarkSurface = androidx.compose.ui.graphics.Color(0xFF18181B)
    val StandardDarkElevated = androidx.compose.ui.graphics.Color(0xFF222226)
}

@Composable
fun LocalBeatTheme(
    pureBlack: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (pureBlack) PureBlackColorScheme else StandardDarkColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = LocalBeatTypography,
        content = content
    )
}
