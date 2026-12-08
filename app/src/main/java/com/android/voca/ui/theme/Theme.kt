package com.android.voca.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = VocaPrimaryLight,
    onPrimary = VocaOnPrimaryLight,
    primaryContainer = VocaPrimaryContainerLight,
    onPrimaryContainer = VocaOnPrimaryContainerLight,
    secondary = VocaSecondaryLight,
    onSecondary = VocaOnSecondaryLight,
    secondaryContainer = VocaSecondaryContainerLight,
    onSecondaryContainer = VocaOnSecondaryContainerLight,
    tertiary = VocaTertiaryLight,
    onTertiary = VocaOnTertiaryLight,
    tertiaryContainer = VocaTertiaryContainerLight,
    onTertiaryContainer = VocaOnTertiaryContainerLight,
    background = VocaBackgroundLight,
    onBackground = VocaOnBackgroundLight,
    surface = VocaSurfaceLight,
    onSurface = VocaOnSurfaceLight,
    surfaceVariant = VocaSurfaceVariantLight,
    onSurfaceVariant = VocaOnSurfaceVariantLight,
    surfaceContainerLow = VocaSurfaceLight,
    surfaceContainer = VocaSurfaceVariantLight,
    outline = VocaOutlineLight,
    outlineVariant = VocaOutlineVariantLight,
    error = VocaErrorLight,
    onError = VocaOnErrorLight,
    errorContainer = VocaErrorContainerLight,
    onErrorContainer = VocaOnErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = VocaPrimaryDark,
    onPrimary = VocaOnPrimaryDark,
    primaryContainer = VocaPrimaryContainerDark,
    onPrimaryContainer = VocaOnPrimaryContainerDark,
    secondary = VocaSecondaryDark,
    onSecondary = VocaOnSecondaryDark,
    secondaryContainer = VocaSecondaryContainerDark,
    onSecondaryContainer = VocaOnSecondaryContainerDark,
    tertiary = VocaTertiaryDark,
    onTertiary = VocaOnTertiaryDark,
    tertiaryContainer = VocaTertiaryContainerDark,
    onTertiaryContainer = VocaOnTertiaryContainerDark,
    background = VocaBackgroundDark,
    onBackground = VocaOnBackgroundDark,
    surface = VocaSurfaceDark,
    onSurface = VocaOnSurfaceDark,
    surfaceVariant = VocaSurfaceVariantDark,
    onSurfaceVariant = VocaOnSurfaceVariantDark,
    surfaceContainerLow = VocaSurfaceDark,
    surfaceContainer = VocaSurfaceVariantDark,
    outline = VocaOutlineDark,
    outlineVariant = VocaOutlineVariantDark,
    error = VocaErrorDark,
    onError = VocaOnErrorDark,
    errorContainer = VocaErrorContainerDark,
    onErrorContainer = VocaOnErrorContainerDark
)

@Composable
fun VocaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VocaTypography,
        content = content
    )
}
