package com.hifzpath.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ═══════════════════════════════════════════════════════════════
// PRIMARY — hsl(150, 50%, 45%) from web CSS --primary-color-light
// ═══════════════════════════════════════════════════════════════
val Primary = Color(0xFF3AB576)              // --primary-color-light
val PrimaryDark = Color(0xFF28845A)          // --primary-dark-light  hsl(150,55%,35%)
val PrimaryLight = Color(0xFF5DC299)         // --primary-color-dark  hsl(150,45%,55%)  (used in dark theme)
val PrimaryDarkOnDark = Color(0xFF75CCA5)    // --primary-dark-dark   hsl(150,50%,65%)
val OnPrimary = Color.White

// ═══════════════════════════════════════════════════════════════
// SECONDARY — Gold accent  hsl(45, 65%, 55%)
// ═══════════════════════════════════════════════════════════════
val Secondary = Color(0xFFD4AF37)            // --secondary-color-light
val SecondaryLight = Color(0xFFE1C468)       // --secondary-color-dark hsl(45,55%,65%)
val SecondaryDark = Color(0xFFB8960F)        // darker gold for containers
val OnSecondary = Color.Black

// ═══════════════════════════════════════════════════════════════
// ACCENT — hsl(150, 40%, 60%)
// ═══════════════════════════════════════════════════════════════
val Accent = Color(0xFF70C2A0)               // --accent-color-light
val AccentDark = Color(0xFF80C4A4)           // --accent-color-dark hsl(150,35%,65%)

// ═══════════════════════════════════════════════════════════════
// BACKGROUNDS & SURFACES — web CSS variables
// ═══════════════════════════════════════════════════════════════
val BackgroundLight = Color(0xFFF7F9F9)      // --bg-color-light
val BackgroundDark = Color(0xFF1A1D1C)       // --bg-color-dark (olive-green, NOT navy)
val SurfaceLight = Color(0xFFFFFFFF)         // --card-bg-light
val SurfaceDark = Color(0xFF252A28)          // --card-bg-dark (olive-green)

// ═══════════════════════════════════════════════════════════════
// TEXT — web CSS variables
// ═══════════════════════════════════════════════════════════════
val TextPrimary = Color(0xFF333333)          // --text-color-light
val TextPrimaryDark = Color(0xFFE8F0EC)      // --text-color-dark
val TextMuted = Color(0xFF666666)            // --muted-text-light
val TextMutedDark = Color(0xFFA0B0A8)        // --muted-text-dark

// ═══════════════════════════════════════════════════════════════
// BORDERS & SHADOWS
// ═══════════════════════════════════════════════════════════════
val BorderLight = Color(0xFFE0E5E8)          // --border-color-light
val BorderDark = Color(0xFF353D3A)           // --border-color-dark
val ShadowLight = Color(0x1A283C32)          // rgba(40,60,50,0.1)
val ShadowDark = Color(0x4D000000)           // rgba(0,0,0,0.3)

// ═══════════════════════════════════════════════════════════════
// SEMANTIC COLORS
// ═══════════════════════════════════════════════════════════════
val ErrorColor = Color(0xFFDC3545)           // web error red
val ErrorColorDark = Color(0xFFE57373)       // lighter red for dark mode
val SuccessColor = Color(0xFF28A745)         // web success green
val WarningColor = Color(0xFFF59E0B)         // web warning amber
val InfoColor = Color(0xFF4A90E2)            // web info blue

// ═══════════════════════════════════════════════════════════════
// WORD STATE COLORS — matching web app CSS exactly
// ═══════════════════════════════════════════════════════════════
val WordCorrect = Color(0xFF3AB576)          // var(--primary-color) green
val WordWrong = Color(0xFFDC3545)            // error red
val WordMissing = Color(0xFFFF9800)          // orange
val WordRevealed = Color(0xFF3AB576)         // green with glow (same as primary, NOT purple)
val WordPending = Color(0xFFF0F0F0)          // --pending-bg-light
val WordPendingDark = Color(0xFF353D3A)      // dark mode pending
val WordActive = Color(0xFF3AB576)           // current word = primary green
val WordHidden = Color(0xFFBDBDBD)           // greyed out
val HighlightBg = Color(0x143AB576)          // hsla(150,50%,45%,0.08)

// ═══════════════════════════════════════════════════════════════
// GAMIFICATION / LEADERBOARD — web CSS gradients
// ═══════════════════════════════════════════════════════════════
val GoldFirst = Color(0xFFFFD700)            // leaderboard 1st
val GoldSecond = Color(0xFFFFA500)           // gradient end
val SilverFirst = Color(0xFFC0C0C0)          // leaderboard 2nd
val SilverSecond = Color(0xFFA9A9A9)
val BronzeFirst = Color(0xFFCD7F32)          // leaderboard 3rd
val BronzeSecond = Color(0xFFB4700A)
val DiamondTier = Color(0xFFB9F2FF)

// Points button
val PointsGreen1 = Color(0xF24CAF50)        // rgba(76,175,80,0.95)
val PointsGreen2 = Color(0xF2388E3C)        // rgba(56,142,60,0.95)

// Multiplier badge
val MultiplierOrange1 = Color(0xFFFF6B35)
val MultiplierOrange2 = Color(0xFFFF9F1C)

// Support / help floats
val SupportPink = Color(0xFFFF6B6B)
val HelpBlue = Color(0xFF4A90E2)

// ═══════════════════════════════════════════════════════════════
// MUSHAF PAGE — warm parchment for light, dark olive-green for dark
// ═══════════════════════════════════════════════════════════════
val MushafBackgroundLight = Color(0xFFFDF6EC)    // warm cream/parchment — evokes printed Mushaf
val MushafSurfaceLight = Color(0xFFF8F1E4)       // slightly deeper cream for dialogs / panels
val MushafHeaderBgLight = Color(0xFFF0E8D8)      // warm tan for top/bottom bars & surah headers
val MushafBackgroundDark = Color(0xFF1A1D1C)     // BackgroundDark
val MushafSurfaceDark = Color(0xFF252A28)        // SurfaceDark
val MushafHeaderBgDark = Color(0xFF1E2421)       // dark olive header

// ═══════════════════════════════════════════════════════════════
// GRADIENT BRUSHES — reusable across all composables
// ═══════════════════════════════════════════════════════════════
val PrimaryGradient = Brush.linearGradient(
    colors = listOf(Primary, PrimaryDark),
    start = Offset(0f, 0f),
    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
)

val GoldGradient = Brush.linearGradient(
    colors = listOf(GoldFirst, GoldSecond),
    start = Offset(0f, 0f),
    end = Offset(Float.POSITIVE_INFINITY, 0f)
)

val RecordingGradient = Brush.linearGradient(
    colors = listOf(Color(0xFFDC3545), Color(0xFFFF6B6B))
)

val ProfileHeaderGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF1A5F4A), Color(0xFF2D8A6E), Color(0xFF3A9D74)),
    start = Offset(0f, 0f),
    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
)

val PointsGradient = Brush.linearGradient(
    colors = listOf(PointsGreen1, PointsGreen2),
    start = Offset(0f, 0f),
    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
)

val ProgressGradient = Brush.horizontalGradient(
    colors = listOf(Accent, Primary)
)

val CompletedGradient = Brush.horizontalGradient(
    colors = listOf(GoldFirst, Color(0xFFFFA000))
)

// ═══════════════════════════════════════════════════════════════
// CUSTOM COLOR TOKENS — CompositionLocal for non-Material slots
// ═══════════════════════════════════════════════════════════════
@Immutable
data class HifzPathColors(
    val border: Color,
    val textMuted: Color,
    val wordCorrect: Color,
    val wordWrong: Color,
    val wordMissing: Color,
    val wordRevealed: Color,
    val wordPending: Color,
    val wordActive: Color,
    val wordHidden: Color,
    val highlightBg: Color,
    val accent: Color,
    val shadow: Color,
    // Mushaf page-specific colors
    val mushafBackground: Color,
    val mushafSurface: Color,
    val mushafHeaderBg: Color,
    val mushafOnSurface: Color
)

val LightHifzPathColors = HifzPathColors(
    border = BorderLight,
    textMuted = TextMuted,
    wordCorrect = WordCorrect,
    wordWrong = WordWrong,
    wordMissing = WordMissing,
    wordRevealed = WordRevealed,
    wordPending = WordPending,
    wordActive = WordActive,
    wordHidden = WordHidden,
    highlightBg = HighlightBg,
    accent = Accent,
    shadow = ShadowLight,
    mushafBackground = MushafBackgroundLight,
    mushafSurface = MushafSurfaceLight,
    mushafHeaderBg = MushafHeaderBgLight,
    mushafOnSurface = Color(0xFF2C1810)          // warm dark brown — easier on eyes than pure black
)

val DarkHifzPathColors = HifzPathColors(
    border = BorderDark,
    textMuted = TextMutedDark,
    wordCorrect = PrimaryLight,
    wordWrong = ErrorColorDark,
    wordMissing = Color(0xFFFFB74D),
    wordRevealed = PrimaryLight,
    wordPending = WordPendingDark,
    wordActive = PrimaryLight,
    wordHidden = Color(0xFF78909C),
    highlightBg = Color(0x145DC299),
    accent = AccentDark,
    shadow = ShadowDark,
    mushafBackground = MushafBackgroundDark,
    mushafSurface = MushafSurfaceDark,
    mushafHeaderBg = MushafHeaderBgDark,
    mushafOnSurface = TextPrimaryDark               // #E8F0EC — existing dark text
)

val LocalHifzPathColors = staticCompositionLocalOf { LightHifzPathColors }
