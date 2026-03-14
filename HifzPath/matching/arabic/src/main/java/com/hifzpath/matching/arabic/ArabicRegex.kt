package com.hifzpath.matching.arabic

/**
 * Pre-compiled regex patterns for Arabic text normalization.
 * Compiled once, reused across all normalize() calls.
 * Direct port from arabic-variations.js REGEX_PATTERNS.
 */
object ArabicRegex {
    /** Tashkeel and Quranic marks removal */
    val TASHKEEL = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0653-\\u0655\\u06D6-\\u06DC\\u06DF-\\u06E4\\u06E7-\\u06ED]")

    /** Alef forms normalization (أإآٱٲٳٵ → ا) */
    val ALEF_FORMS = Regex("[أإآٱٲٳٵ]")

    /** Small waw */
    val SMALL_WAW = Regex("\\u06E5")

    /** Small ya */
    val SMALL_YA = Regex("\\u06E6")

    /** Tatweel (kashida) */
    val TATWEEL = Regex("ـ")

    /** Zero-width characters */
    val ZERO_WIDTH = Regex("[\\u200B-\\u200D\\uFEFF]")

    /** Whitespace normalization */
    val WHITESPACE = Regex("\\s+")

    /** Dagger alef */
    val DAGGER_ALEF = Regex("\\u0670")

    /** Alef maksura + dagger alef combination */
    val ALEF_MAKSURA_DAGGER = Regex("\\u0649\\u0670")

    /** Eastern Arabic numerals (٠-٩) */
    val EASTERN_NUMERALS = Regex("[٠-٩]")

    /** Numeric string check */
    val NUMERIC_STRING = Regex("^\\d+$")

    /** Alef Maksura normalization */
    val ALEF_MAKSURA = Regex("[ى]")

    /** Ta Marbuta normalization */
    val TA_MARBUTA = Regex("ة")

    /** Hamza on carriers normalization */
    val HAMZA_CARRIERS = Regex("[ؤئ]")

    // Prefix joining patterns (when Speech API separates them)
    // _START = beginning of text, _MID = after a space mid-text
    val PREFIX_WAW_START = Regex("^و (\\S)")
    val PREFIX_WAW_MID = Regex(" و (\\S)")
    val PREFIX_FA_START = Regex("^ف (\\S)")
    val PREFIX_FA_MID = Regex(" ف (\\S)")
    val PREFIX_BA_START = Regex("^ب (\\S)")
    val PREFIX_BA_MID = Regex(" ب (\\S)")
    val PREFIX_LAM_START = Regex("^ل (\\S)")
    val PREFIX_LAM_MID = Regex(" ل (\\S)")
    val PREFIX_KAF_START = Regex("^ك (\\S)")
    val PREFIX_KAF_MID = Regex(" ك (\\S)")
    val PREFIX_SEEN_START = Regex("^س (\\S)")
    val PREFIX_SEEN_MID = Regex(" س (\\S)")
}
