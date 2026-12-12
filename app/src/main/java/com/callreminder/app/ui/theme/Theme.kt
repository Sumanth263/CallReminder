package com.callreminder.app.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val WarmLightColorScheme = lightColorScheme(
    primary = ForestGreen,
    onPrimary = PureWhite,
    primaryContainer = SoftSage,
    onPrimaryContainer = ForestGreen,
    secondary = SoftOlive,
    onSecondary = PrimaryInk,
    secondaryContainer = WarmSand,
    onSecondaryContainer = PrimaryInk,
    tertiary = ForestGreenPressed,
    background = WarmIvory,
    onBackground = PrimaryInk,
    surface = WarmSurface,
    onSurface = PrimaryInk,
    surfaceVariant = SoftOlive,
    onSurfaceVariant = SecondaryInk,
    outline = SubtleBorder,
    outlineVariant = SubtleBorder,
    error = MutedTerracotta,
    onError = PureWhite,
    errorContainer = WarningSand,
    onErrorContainer = MutedTerracotta
)

@Composable
fun CallReminderTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = WarmIvory.toArgb()
                window.navigationBarColor = WarmIvory.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = true
                controller.isAppearanceLightNavigationBars = true
            }
        }
    }

    MaterialTheme(
        colorScheme = WarmLightColorScheme,
        typography = Typography,
        content = content
    )
}
