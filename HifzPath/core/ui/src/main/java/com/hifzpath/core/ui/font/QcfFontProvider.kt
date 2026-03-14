package com.hifzpath.core.ui.font

import android.content.Context
import android.graphics.Typeface
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily

/**
 * Provides QPC V2 (Quran Printing Complex) page-specific fonts.
 *
 * Each Mushaf page (1–604) has its own dedicated font file where each word
 * is a pre-rendered, perfectly justified glyph. This produces an exact
 * visual match to the printed Madinah Mushaf with Kashida stretching
 * baked into the font glyphs themselves.
 *
 * Font files are stored in `assets/fonts/qpc/` as `QCF2{NNN}.ttf`
 * (zero-padded page number, e.g. QCF2001.ttf … QCF2604.ttf).
 */
object QcfFontProvider {

    /** LRU cache: keeps recently used page FontFamily objects in memory (max 5 pages). */
    private val fontFamilyCache = LruCache<Int, FontFamily>(5)

    /**
     * Returns a Compose [FontFamily] for the given Mushaf page number.
     * Loads from assets on first access, then serves from cache.
     */
    fun getFontFamily(context: Context, pageNumber: Int): FontFamily? {
        fontFamilyCache.get(pageNumber)?.let { return it }
        return try {
            val paddedPage = pageNumber.toString().padStart(3, '0')
            val assetPath = "fonts/qpc/QCF2$paddedPage.ttf"
            val typeface = Typeface.createFromAsset(context.assets, assetPath)
            val fontFamily = FontFamily(typeface)
            fontFamilyCache.put(pageNumber, fontFamily)
            fontFamily
        } catch (e: Exception) {
            null // Font not available — caller should fall back to standard font
        }
    }
}

/**
 * Composable helper to get a QCF [FontFamily] for a given page,
 * remembered across recompositions.
 */
@Composable
fun rememberQcfFontFamily(pageNumber: Int): FontFamily? {
    val context = LocalContext.current
    return remember(pageNumber) {
        QcfFontProvider.getFontFamily(context, pageNumber)
    }
}
