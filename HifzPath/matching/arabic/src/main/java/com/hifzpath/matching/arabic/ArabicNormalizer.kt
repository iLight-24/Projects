@file:Suppress("SpellCheckingInspection")

package com.hifzpath.matching.arabic

/**
 * Complete Arabic text normalizer for Quran recitation matching.
 * Port of normalize() from matching-core.js — single most critical function
 * for mapping ASR (speech recognizer) output to Quranic text.
 *
 * Pipeline (13 steps):
 *  1. Eastern → Western numerals
 *  2. Pure-numeric → Arabic word forms (1→واحد, 10→عشرا, etc.)
 *  3. Arabic word → digit reverse lookup
 *  4. Dagger alef (ٰ) marker insertion
 *  5. Remove small waw/ya
 *  6. Remove tashkeel & Quranic marks
 *  7. Normalize alef forms → ا
 *  8. Alef maksura → ي, ta marbuta → ه, hamza carriers → ء
 *  9. Remove tatweel & zero-width chars
 * 10. Re-join conjunction prefixes (و , ف , ب , ل , ك , س )
 * 11. Collapse whitespace
 * 12. Dagger alef / alef maksura+dagger variant generation
 * 13. Dictionary lookups → hamza adjacency → article variation
 *
 * Returns: List<String> — all normalized variants (1–6 forms).
 */
object ArabicNormalizer {

    // Private Use Area marker for dagger alef position tracking
    private const val DAGGER_ALEF_MARKER = '\uE000'
    private const val DAGGER_ALEF = '\u0670'

    /**
     * Normalize Arabic text and return all matching variants.
     *
     * @param text raw Arabic text (from ASR or Quran DB)
     * @return list of normalized variant strings (never empty unless input blank)
     */
    fun normalize(text: String?): List<String> {
        if (text.isNullOrBlank()) return emptyList()

        val originalText = text.trim()

        // ── Step 1: Eastern → Western numerals ──
        val westernText = normalizeEasternNumerals(originalText)

        // ── Step 2: Pure-numeric → Arabic word forms ──
        if (ArabicRegex.NUMERIC_STRING.matches(westernText)) {
            val arabicWords = ArabicVariations.DIGIT_TO_ARABIC_WORDS[westernText]
            if (!arabicWords.isNullOrEmpty()) {
                return arabicWords.toList() // defensive copy
            }
            // No mapping found — fall through to regular normalization
        }

        // ── Step 3: Arabic word → digit reverse lookup ──
        val reverseDigit = ArabicVariations.ARABIC_WORD_TO_DIGIT[originalText]
        if (reverseDigit != null) {
            val result = mutableListOf(originalText)
            reverseDigit.forEach { v ->
                if (v !in result) result.add(v)
            }
            return result
        }

        // ── Step 4: Dagger alef handling (root cause fix) ──
        // Special case: ى (alef maksura) + ٰ (dagger alef)
        val hasAlefMaksuraDaggerAlef = ArabicRegex.ALEF_MAKSURA_DAGGER.containsMatchIn(text)
        val hasDaggerAlef = DAGGER_ALEF in text

        var t = text
        if (hasDaggerAlef) {
            t = t.replace(ArabicRegex.DAGGER_ALEF, DAGGER_ALEF_MARKER.toString())
        }

        // ── Step 5: Remove small waw / small ya ──
        t = t.replace(ArabicRegex.SMALL_WAW, "").replace(ArabicRegex.SMALL_YA, "")

        // ── Step 6: Remove tashkeel & Quranic marks ──
        t = t.replace(ArabicRegex.TASHKEEL, "")

        // ── Step 7: Normalize alef forms → ا ──
        t = t.replace(ArabicRegex.ALEF_FORMS, "ا")

        // ── Step 8: Alef maksura → ي, ta marbuta → ه, hamza carriers → ء ──
        t = t.replace(ArabicRegex.ALEF_MAKSURA, "ي")
            .replace(ArabicRegex.TA_MARBUTA, "ه")
            .replace(ArabicRegex.HAMZA_CARRIERS, "ء")

        // ── Step 9: Remove tatweel & zero-width ──
        t = t.replace(ArabicRegex.TATWEEL, "").replace(ArabicRegex.ZERO_WIDTH, "")

        // ── Step 10: Re-join conjunction prefixes ──
        // Speech API sometimes separates them: "و الله" → "والله"
        t = t.replace(ArabicRegex.PREFIX_WAW_START, "و$1")
        t = t.replace(ArabicRegex.PREFIX_WAW_MID, " و$1")
        t = t.replace(ArabicRegex.PREFIX_FA_START, "ف$1")
        t = t.replace(ArabicRegex.PREFIX_FA_MID, " ف$1")
        t = t.replace(ArabicRegex.PREFIX_BA_START, "ب$1")
        t = t.replace(ArabicRegex.PREFIX_BA_MID, " ب$1")
        t = t.replace(ArabicRegex.PREFIX_LAM_START, "ل$1")
        t = t.replace(ArabicRegex.PREFIX_LAM_MID, " ل$1")
        t = t.replace(ArabicRegex.PREFIX_KAF_START, "ك$1")
        t = t.replace(ArabicRegex.PREFIX_KAF_MID, " ك$1")
        t = t.replace(ArabicRegex.PREFIX_SEEN_START, "س$1")
        t = t.replace(ArabicRegex.PREFIX_SEEN_MID, " س$1")

        // ── Step 11: Collapse whitespace ──
        val normalizedResult = t.replace(ArabicRegex.WHITESPACE, " ").trim()

        // ── Step 12: Dagger alef variant generation ──
        val markerStr = DAGGER_ALEF_MARKER.toString()

        // Special: ىٰ (alef maksura + dagger alef) → يا / ا variants
        if (hasAlefMaksuraDaggerAlef && "ي$DAGGER_ALEF_MARKER" in normalizedResult) {
            val pattern = Regex("ي${Regex.escape(markerStr)}")
            val variantWithYaAlef = normalizedResult.replace(pattern, "يا")
            val variantJustAlef = normalizedResult.replace(pattern, "ا")
            val variants = mutableListOf(variantWithYaAlef, variantJustAlef)
            if (variantWithYaAlef.startsWith("ءا")) variants.add(variantWithYaAlef.substring(1))
            if (variantJustAlef.startsWith("ءا")) variants.add(variantJustAlef.substring(1))
            return variants
        }
        // Standard dagger alef handling
        if (hasDaggerAlef && markerStr in normalizedResult) {
            val pattern = Regex(Regex.escape(markerStr))
            val variantWithAlef = normalizedResult.replace(pattern, "ا")
            val variantWithoutAlef = normalizedResult.replace(pattern, "")
            val variants = mutableListOf(variantWithAlef, variantWithoutAlef)
            if (variantWithAlef.startsWith("ءا")) variants.add(variantWithAlef.substring(1))
            if (variantWithoutAlef.startsWith("ءا")) variants.add(variantWithoutAlef.substring(1))
            return variants
        }

        // ── Step 13: Dictionary lookups (priority order) ──
        ArabicVariations.DAGGER_ALEF_VARIATIONS[normalizedResult]?.let { return it }
        ArabicVariations.HAMZA_VARIATIONS[normalizedResult]?.let { return it }
        ArabicVariations.VOCATIVE_VARIATIONS[normalizedResult]?.let { return it }
        ArabicVariations.SPECIAL_WORD_VARIATIONS[normalizedResult]?.let { return it }
        ArabicVariations.PRAYER_WORD_VARIATIONS[normalizedResult]?.let { return it }
        ArabicVariations.MUQATTAAT_VARIATIONS[normalizedResult]?.let { return it }

        // ── Hamza adjacency variants ──
        val set = linkedSetOf(normalizedResult)
        try {
            // اء ↔ ء alternation
            if ("اء" in normalizedResult) {
                set.add(normalizedResult.replace("اء", "ء"))
            }
            if ("ء" in normalizedResult) {
                set.add(normalizedResult.replace("ء", "اء"))
            }
            // Initial ءا pattern: ASR often drops hamza (ءاتى→اتى, ءامن→امن)
            if (normalizedResult.startsWith("ءا")) {
                set.add(normalizedResult.substring(1)) // Remove initial ء, keep ا
            }
            // Reverse: spoken "اتى" should match expected "ءاتى"
            if (normalizedResult.startsWith("ا") && !normalizedResult.startsWith("ال")) {
                set.add("ء$normalizedResult") // Add initial ء
            }
            // Full hamza removal: شيئا→شيا, بريئا→بريا
            if ("ء" in normalizedResult) {
                set.add(normalizedResult.replace("ء", ""))
            }
            // Reverse: add hamza before final alif if word ends with يا
            if (normalizedResult.endsWith("يا") && "ء" !in normalizedResult) {
                val withHamza = normalizedResult.dropLast(2) + "يءا"
                set.add(withHamza)
            }
        } catch (_: Exception) {
            // Defensive — never crash normalizer
        }

        // ── Article (ال) variation ──
        try {
            if (normalizedResult.startsWith("ال") && normalizedResult.length > 4) {
                // "المسد" → also match "مسد"
                set.add(normalizedResult.substring(2))
            } else if (!normalizedResult.startsWith("ال") &&
                normalizedResult.length >= 4 &&
                !normalizedResult.startsWith("ء") &&
                !normalizedResult.startsWith("يا")
            ) {
                // "مسد" → also match "المسد"
                set.add("ال$normalizedResult")
            }
        } catch (_: Exception) {
            // Defensive
        }

        return set.toList()
    }

    // ═════════════════════════════════════════════════════════════
    // UTILITY FUNCTIONS
    // ═════════════════════════════════════════════════════════════

    /**
     * Convert Eastern Arabic numerals (٠١٢٣٤٥٦٧٨٩) to Western (0123456789).
     */
    fun normalizeEasternNumerals(text: String): String {
        if (!ArabicRegex.EASTERN_NUMERALS.containsMatchIn(text)) return text
        val sb = StringBuilder(text.length)
        for (ch in text) {
            sb.append(ArabicVariations.EASTERN_TO_WESTERN_DIGITS[ch] ?: ch)
        }
        return sb.toString()
    }

    /**
     * Levenshtein edit distance between two strings.
     * Allocates fresh arrays each call (thread-safe for coroutines).
     */
    fun levenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        val al = a.length
        val bl = b.length
        if (al == 0) return bl
        if (bl == 0) return al

        var v0 = IntArray(bl + 1) { it }
        var v1 = IntArray(bl + 1)

        for (i in 0 until al) {
            v1[0] = i + 1
            for (j in 0 until bl) {
                val cost = if (a[i] == b[j]) 0 else 1
                v1[j + 1] = minOf(v1[j] + 1, v0[j + 1] + 1, v0[j] + cost)
            }
            val temp = v0; v0 = v1; v1 = temp
        }
        return v0[bl]
    }

    /**
     * Similarity score (0.0–1.0) based on Levenshtein distance.
     */
    fun similarity(a: String, b: String): Double {
        if (a == b) return 1.0
        val maxLen = maxOf(a.length, b.length)
        if (maxLen == 0) return 1.0
        return 1.0 - levenshteinDistance(a, b).toDouble() / maxLen
    }

    /**
     * Fast rejection check before expensive Levenshtein calculation.
     * Returns `true` if match is impossible (saves ~50% of Levenshtein calls).
     *
     * Criteria:
     * - Length difference > 50% of max → impossible for similarity >= 0.78
     * - First character mismatch (unless one has article ال)
     */
    fun quickReject(recogForm: String?, expectedForm: String?): Boolean {
        if (recogForm.isNullOrEmpty() || expectedForm.isNullOrEmpty()) return true

        val rLen = recogForm.length
        val eLen = expectedForm.length
        val maxLen = maxOf(rLen, eLen)
        val lenDiff = kotlin.math.abs(rLen - eLen)

        // Length difference > 50% → no match possible at similarity >= 0.78
        if (lenDiff.toDouble() / maxLen > 0.5) return true

        // First character mismatch (with article exception)
        val rFirst = recogForm[0]
        val eFirst = expectedForm[0]
        if (rFirst != eFirst) {
            val rHasArticle = rLen > 2 && recogForm.startsWith("ال")
            val eHasArticle = eLen > 2 && expectedForm.startsWith("ال")
            if (!rHasArticle && !eHasArticle) return true
        }

        return false // Can't reject — need full check
    }
}
