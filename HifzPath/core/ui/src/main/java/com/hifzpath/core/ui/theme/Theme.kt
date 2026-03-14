package com.hifzpath.core.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

// ═══════════════════════════════════════════════════════════════
// COLOR SCHEMES — mapped from web CSS light / dark variables
// ═══════════════════════════════════════════════════════════════

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryLight,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF1A5F4A),
    onPrimaryContainer = Color(0xFFC8E6D5),
    secondary = SecondaryLight,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF5C4B0F),
    onSecondaryContainer = Color(0xFFFFE9B0),
    tertiary = AccentDark,
    onTertiary = Color.Black,
    background = BackgroundDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = Color(0xFF2E3532),
    onSurfaceVariant = TextMutedDark,
    surfaceContainerLowest = Color(0xFF161917),
    surfaceContainerLow = Color(0xFF1E2220),
    surfaceContainer = SurfaceDark,
    surfaceContainerHigh = Color(0xFF2E3532),
    surfaceContainerHighest = Color(0xFF384440),
    outline = BorderDark,
    outlineVariant = Color(0xFF2A302E),
    inverseSurface = Color(0xFFE0E5E3),
    inverseOnSurface = Color(0xFF2E3532),
    inversePrimary = Primary,
    error = ErrorColorDark,
    onError = Color.Black,
    errorContainer = Color(0xFF5C1C1C),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LightColorScheme = lightColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = Color(0xFFC8E6D5),
    onPrimaryContainer = Color(0xFF0C3B24),
    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = Color(0xFFFFECB3),
    onSecondaryContainer = Color(0xFF3E3000),
    tertiary = Accent,
    onTertiary = Color.White,
    background = BackgroundLight,
    onBackground = TextPrimary,
    surface = SurfaceLight,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFFEDF2EF),
    onSurfaceVariant = TextMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF5F8F6),
    surfaceContainer = Color(0xFFEFF3F1),
    surfaceContainerHigh = Color(0xFFE8EDEB),
    surfaceContainerHighest = Color(0xFFE0E5E3),
    outline = BorderLight,
    outlineVariant = Color(0xFFD0D8D5),
    inverseSurface = Color(0xFF2E3532),
    inverseOnSurface = Color(0xFFF0F5F2),
    inversePrimary = PrimaryLight,
    error = ErrorColor,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

// ═══════════════════════════════════════════════════════════════
// SHAPES — matching web CSS border-radius values
// ═══════════════════════════════════════════════════════════════

val HifzPathShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

// ═══════════════════════════════════════════════════════════════
// THEME COMPOSABLE
// ═══════════════════════════════════════════════════════════════

@Composable
fun HifzPathTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val hifzPathColors = if (darkTheme) DarkHifzPathColors else LightHifzPathColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            @Suppress("DEPRECATION")
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalHifzPathColors provides hifzPathColors,
        LocalArabicTypography provides DefaultArabicTypography
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = HifzPathShapes,
            content = content
        )
    }
}

// ═══════════════════════════════════════════════════════════════
// CONVENIENCE ACCESSORS — use via MaterialTheme.hifzPathColors
// ═══════════════════════════════════════════════════════════════

/** Custom HifzPath color tokens (word states, borders, accents, etc.) */
val MaterialTheme.hifzPathColors: HifzPathColors
    @Composable
    @ReadOnlyComposable
    get() = LocalHifzPathColors.current

/** Arabic-specific typography styles (ayah text, word chips, etc.) */
val MaterialTheme.arabicTypography: ArabicTypography
    @Composable
    @ReadOnlyComposable
    get() = LocalArabicTypography.current
