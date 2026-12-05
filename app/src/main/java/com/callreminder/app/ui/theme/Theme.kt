package com.callreminder.app.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = AccentPurple,
    onPrimary = Color.White,
    primaryContainer = AccentPurpleContainer,
    onPrimaryContainer = AccentLavenderLight,
    secondary = AccentLavender,
    onSecondary = Color.Black,
    secondaryContainer = DarkCardElevated,
    onSecondaryContainer = TextPrimaryWhite,
    tertiary = AccentLavender,
    background = DeepNavyBlack,
    onBackground = TextPrimaryWhite,
    surface = DarkCardSurface,
    onSurface = TextPrimaryWhite,
    surfaceVariant = DarkCardElevated,
    onSurfaceVariant = TextSecondaryMuted,
    outline = SubtleCardBorder,
    outlineVariant = SubtleCardBorderLight,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorRedContainer,
    onErrorContainer = ErrorRed
)

@Composable
fun CallReminderTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = DarkColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = DeepNavyBlack.toArgb()
                window.navigationBarColor = DeepNavyBlack.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
