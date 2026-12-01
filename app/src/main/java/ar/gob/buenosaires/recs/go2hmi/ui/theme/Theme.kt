package ar.gob.buenosaires.recs.go2hmi.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class HmiSemanticColors(
    val normal: Color,
    val normalContainer: Color,
    val onNormalContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val critical: Color,
    val criticalContainer: Color,
    val onCriticalContainer: Color,
    val disabledSurface: Color,
    val disabledContent: Color
)

val TacticalHmiSemanticColors = HmiSemanticColors(
    normal = SemanticNormal,
    normalContainer = SemanticNormalContainer,
    onNormalContainer = SemanticOnNormalContainer,
    warning = SemanticWarning,
    warningContainer = SemanticWarningContainer,
    onWarningContainer = SemanticOnWarningContainer,
    critical = TacticalError,
    criticalContainer = TacticalErrorContainer,
    onCriticalContainer = TacticalOnErrorContainer,
    disabledSurface = TacticalOnSurface.copy(alpha = 0.12f),
    disabledContent = TacticalOnSurface.copy(alpha = 0.38f)
)

val LightHmiSemanticColors = HmiSemanticColors(
    normal = SemanticNormal,
    normalContainer = LightSemanticNormalContainer,
    onNormalContainer = LightSemanticOnNormalContainer,
    warning = SemanticWarning,
    warningContainer = LightSemanticWarningContainer,
    onWarningContainer = LightSemanticOnWarningContainer,
    critical = LightError,
    criticalContainer = LightErrorContainer,
    onCriticalContainer = LightOnErrorContainer,
    disabledSurface = LightOnSurface.copy(alpha = 0.12f),
    disabledContent = LightOnSurface.copy(alpha = 0.38f)
)

val LocalHmiSemanticColors = staticCompositionLocalOf { TacticalHmiSemanticColors }

private val TacticalDarkColorScheme = darkColorScheme(
    primary = TacticalPrimary,
    onPrimary = TacticalOnPrimary,
    primaryContainer = TacticalPrimaryContainer,
    onPrimaryContainer = TacticalOnPrimaryContainer,
    secondary = TacticalPrimary,
    onSecondary = TacticalOnPrimary,
    secondaryContainer = TacticalSecondaryContainer,
    onSecondaryContainer = TacticalOnSecondaryContainer,
    background = TacticalBackground,
    onBackground = TacticalOnSurface,
    surface = TacticalSurface,
    onSurface = TacticalOnSurface,
    surfaceVariant = TacticalSurfaceContainer,
    onSurfaceVariant = TacticalOnSurfaceVariant,
    surfaceContainer = TacticalSurfaceContainer,
    surfaceContainerLow = TacticalSurface,
    surfaceContainerHigh = TacticalSurfaceContainerHigh,
    outline = TacticalOutline,
    outlineVariant = TacticalOutlineVariant,
    error = TacticalError,
    onError = TacticalOnError,
    errorContainer = TacticalErrorContainer,
    onErrorContainer = TacticalOnErrorContainer
)

private val TacticalLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightPrimary,
    onSecondary = LightOnPrimary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerLow = LightSurface,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer
)

/**
 * Tema Material 3 "Tactical Outdoor M3".
 * Permite cambiar entre tema claro y oscuro de manera automática.
 * dynamicColor está deshabilitado por defecto para mantener consistencia de colores tácticos.
 */
@Composable
fun Go2HmiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) {
        TacticalDarkColorScheme
    } else {
        TacticalLightColorScheme
    }

    val semanticColors = if (darkTheme) {
        TacticalHmiSemanticColors
    } else {
        LightHmiSemanticColors
    }

    CompositionLocalProvider(LocalHmiSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TacticalTypography,
            content = content
        )
    }
}
