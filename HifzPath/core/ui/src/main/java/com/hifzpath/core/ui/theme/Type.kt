package com.hifzpath.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import com.hifzpath.core.ui.R

// ═══════════════════════════════════════════════════════════════
// FONT FAMILIES — matching web app's CSS font-family stacks
// ═══════════════════════════════════════════════════════════════

/** UI font — web: 'Readex Pro', 'Segoe UI', 'Roboto', sans-serif */
val ReadexProFamily = FontFamily(
    Font(R.font.readex_pro_regular, FontWeight.Normal),
    Font(R.font.readex_pro_medium, FontWeight.Medium),
    Font(R.font.readex_pro_semibold, FontWeight.SemiBold)
)

/** Arabic body / ayah text — web: 'Amiri', 'Noto Naskh Arabic', serif */
val AmiriFamily = FontFamily(
    Font(R.font.amiri_regular, FontWeight.Normal),
    Font(R.font.amiri_bold, FontWeight.Bold)
)

/** Uthmani script for Ayah display */
val UthmaniFamily = FontFamily(
    Font(R.font.kfgqpc_uthmani, FontWeight.Normal)
)

// ═══════════════════════════════════════════════════════════════
// MATERIAL 3 TYPOGRAPHY — mapped from web CSS type scale
// Uses ReadexPro as default UI font throughout
// ═══════════════════════════════════════════════════════════════

val Typography = Typography(
    // Display — large greeting text (web: clamp(1.3rem, 4vw, 1.8rem) 700)
    displayLarge = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp
    ),
    displayMedium = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp
    ),
    displaySmall = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp
    ),

    // Headlines
    headlineLarge = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 32.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),

    // Titles — web: 1.25rem card titles (--primary-dark)
    titleLarge = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    ),
    titleSmall = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),

    // Body — web base: 16px / 400
    bodyLarge = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    ),
    bodySmall = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),

    // Labels — web: 0.9rem 600 uppercase for section headers
    labelLarge = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    ),
    labelSmall = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
)

// ═══════════════════════════════════════════════════════════════
// ARABIC TEXT STYLES — CompositionLocal for Arabic-specific typography
// Not part of MaterialTheme because they need Amiri font + RTL
// ═══════════════════════════════════════════════════════════════

@Immutable
data class ArabicTypography(
    /** Main ayah display — web: clamp(1.8rem, 6vw, 2.6rem), line-height: 2.4 */
    val ayahText: TextStyle,
    /** Ayah text on mobile — web: 1.5rem */
    val ayahTextCompact: TextStyle,
    /** Surah/verse content in surah mode — web: clamp(1.5rem, 5vw, 2.2rem) */
    val verseContent: TextStyle,
    /** Translation text — web: clamp(1.05rem, 2.8vw, 1.2rem), line-height: 1.9 */
    val translation: TextStyle,
    /** Transliteration — web: clamp(1rem, 2.6vw, 1.15rem), line-height: 1.8 */
    val transliteration: TextStyle,
    /** Word chips in FlowRow — slightly smaller than ayah */
    val wordChip: TextStyle,
    /** Arabic body text (cards, settings) */
    val body: TextStyle
)

val DefaultArabicTypography = ArabicTypography(
    ayahText = TextStyle(
        fontFamily = AmiriFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = 56.sp,       // ~2.0× (Arabic needs more line spacing)
        textDirection = TextDirection.Rtl
    ),
    ayahTextCompact = TextStyle(
        fontFamily = AmiriFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 44.sp,
        textDirection = TextDirection.Rtl
    ),
    verseContent = TextStyle(
        fontFamily = AmiriFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        lineHeight = 48.sp,
        textDirection = TextDirection.Rtl
    ),
    translation = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 28.sp,
        textDirection = TextDirection.ContentOrRtl
    ),
    transliteration = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 24.sp,
        textDirection = TextDirection.Ltr
    ),
    wordChip = TextStyle(
        fontFamily = UthmaniFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        lineHeight = 60.sp,
        textDirection = TextDirection.Rtl
    ),
    body = TextStyle(
        fontFamily = ReadexProFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 28.sp,
        textDirection = TextDirection.ContentOrRtl
    )
)

val LocalArabicTypography = staticCompositionLocalOf { DefaultArabicTypography }
