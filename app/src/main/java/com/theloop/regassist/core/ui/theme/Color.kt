package com.theloop.regassist.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Deep indigo brand on cool neutral surfaces. Cards sit on `surface`, screens on `background`.
internal val LightColors = lightColorScheme(
    primary = Color(0xFF3949AB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDEE0FF),
    onPrimaryContainer = Color(0xFF00105C),
    secondary = Color(0xFF5B5D72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E1F9),
    onSecondaryContainer = Color(0xFF181A2C),
    background = Color(0xFFF5F6FA),
    onBackground = Color(0xFF1A1C22),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1C22),
    surfaceVariant = Color(0xFFE3E4EC),
    onSurfaceVariant = Color(0xFF46474F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F3F7),
    surfaceContainer = Color(0xFFECEDF2),
    surfaceContainerHigh = Color(0xFFE6E7EC),
    surfaceContainerHighest = Color(0xFFE1E2E7),
    outline = Color(0xFF767680),
    outlineVariant = Color(0xFFD5D6DE),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFBAC3FF),
    onPrimary = Color(0xFF0F1F8C),
    primaryContainer = Color(0xFF2A3797),
    onPrimaryContainer = Color(0xFFDEE0FF),
    secondary = Color(0xFFC4C5DD),
    onSecondary = Color(0xFF2D2F42),
    secondaryContainer = Color(0xFF434559),
    onSecondaryContainer = Color(0xFFE0E1F9),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE3E2E9),
    surface = Color(0xFF1B1C22),
    onSurface = Color(0xFFE3E2E9),
    surfaceVariant = Color(0xFF46474F),
    onSurfaceVariant = Color(0xFFC6C6D0),
    surfaceContainerLowest = Color(0xFF0D0E13),
    surfaceContainerLow = Color(0xFF1A1B21),
    surfaceContainer = Color(0xFF1E1F25),
    surfaceContainerHigh = Color(0xFF292A2F),
    surfaceContainerHighest = Color(0xFF34343A),
    outline = Color(0xFF90909A),
    outlineVariant = Color(0xFF34353C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

/** Success and warning tones, which Material 3's color scheme doesn't provide. */
@Immutable
data class StatusColors(
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

internal val LightStatusColors = StatusColors(
    successContainer = Color(0xFFD3F5DC),
    onSuccessContainer = Color(0xFF0B5129),
    warningContainer = Color(0xFFFFE9C2),
    onWarningContainer = Color(0xFF5C3B00),
)

internal val DarkStatusColors = StatusColors(
    successContainer = Color(0xFF14522E),
    onSuccessContainer = Color(0xFFB4F0C5),
    warningContainer = Color(0xFF5C4200),
    onWarningContainer = Color(0xFFFFDEA6),
)

internal val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }
