package com.hifzpath.matching.core

import com.hifzpath.core.model.AlignmentResult
import com.hifzpath.core.model.MatchingConfig
import com.hifzpath.core.model.PhraseSnapResult
import com.hifzpath.matching.arabic.ArabicNormalizer

/**
 * Core matching engine — direct port of matching-core.js.
 *
 * Provides:
 * - [isApproximateMatch] — fuzzy Arabic word matching with Levenshtein + variations
 * - [alignAndReveal]     — DP alignment of recognized tokens to expected forms
 * - [phraseSnap]         — substring phrase matching in canonical text
 *
 * All functions are pure, stateless, and thread-safe (no shared mutable state).
 */
object MatchingEngine {

    // ═════════════════════════════════════════════════════════════
    // isApproximateMatch
    // ═════════════════════════════════════════════════════════════

    /**
     * Check if [recognizedInput] approximately matches [expectedInput].
     *
     * Handles multiple normalized variants from both inputs.
     * Applies Levenshtein similarity, short-token rules, length-diff guards.
     *
     * @param recognizedInput raw or pre-normalized recognized text
     * @param expectedInput   raw or pre-normalized expected text (or pre-computed List<String>)
     * @param config          matching thresholds
     * @return true if any variant pair meets the match criteria
     */
    fun isApproximateMatch(
        recognizedInput: Any?,
        expectedInput: Any?,
        config: MatchingConfig = MatchingConfig()
    ): Boolean {
        if (recognizedInput == null || expectedInput == null) return false

        val recForms = toNormList(recognizedInput)
        val expForms = toNormList(expectedInput)
        if (recForms.isEmpty() || expForms.isEmpty()) return false

        for (r in recForms) {
            for (e in expForms) {
                if (r.isNullOrEmpty() || e.isNullOrEmpty()) continue
                if (r == e) return true

                // Early rejection
                if (ArabicNormalizer.quickReject(r, e)) continue

                val lev = ArabicNormalizer.levenshteinDistance(r, e)
                val maxLen = maxOf(r.length, e.length).coerceAtLeast(1)
                val minLen = minOf(r.length, e.length).coerceAtLeast(1)
                val lengthDiff = maxLen - minLen

                // CRITICAL: Reject if length difference >= 3 chars
                if (lengthDiff >= 3) continue

                val sim = 1.0 - lev.toDouble() / maxLen
                if (sim >= config.similarityThreshold) return true

                // ── Short-token rules ──
                val firstCharMatch = r[0] == e[0]

                // For 2-letter words: require exact match only (no fuzzy)
                if (minLen <= 2) continue

                // Skip short-token fuzzy matching in strict mode (Muqattaat)
                if (config.strictMatch) continue

                // For 3-letter words: require BOTH first and second chars to match
                if (minLen == 3 && maxLen <= 3 && lev <= 1 && firstCharMatch) {
                    val secondCharMatch = r.length > 1 && e.length > 1 && r[1] == e[1]
                    if (secondCharMatch) return true
                }

                // For 4+ letter words: use short-token exception
                if (maxLen <= config.shortTokenLen &&
                    lev <= config.maxLevForShortToken &&
                    lengthDiff <= 1 &&
                    minLen >= 4 &&
                    firstCharMatch
                ) return true
            }
        }
        return false
    }

    // ═════════════════════════════════════════════════════════════
    // alignAndReveal (DP alignment)
    // ═════════════════════════════════════════════════════════════

    /**
     * Align a chunk of recognized tokens to a window of expected forms using DP.
     *
     * @param recognizedChunk  list of recognized tokens (raw strings from ASR)
     * @param expectedFormsList list of expected forms — each element is either a String
     *                          (will be normalized) or List<String> (pre-normalized variants)
     * @param config            matching configuration
     * @return [AlignmentResult] with reveal indices (contiguous from 0) and consumed count
     */
    fun alignAndReveal(
        recognizedChunk: List<String>,
        expectedFormsList: List<Any>,
        config: MatchingConfig = MatchingConfig()
    ): AlignmentResult {
        val maxW = maxOf(1, minOf(10, config.maxAlignmentExpectedWindow))
        val n = recognizedChunk.size
        val m = minOf(maxW, expectedFormsList.size)
        if (n == 0 || m == 0) return AlignmentResult(revealIndices = emptyList(), consumed = 0)

        // DP table
        val gap = 1
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i * gap
        for (j in 0..m) dp[0][j] = j * gap

        for (i in 1..n) {
            for (j in 1..m) {
                val recog = recognizedChunk[i - 1]
                val expectedForms = expectedFormsList[j - 1]
                val matchCost = if (expectedForms != null) {
                    if (isApproximateMatch(recog, expectedForms, config)) 0 else 1
                } else 2

                dp[i][j] = minOf(
                    dp[i - 1][j] + gap,
                    dp[i][j - 1] + gap,
                    dp[i - 1][j - 1] + matchCost
                )
            }
        }

        // Find best endpoint
        var bestJ = 0
        var bestVal = dp[n][0]
        for (j in 1..m) {
            if (dp[n][j] < bestVal) {
                bestVal = dp[n][j]
                bestJ = j
            }
        }

        // Traceback
        var i = n; var j = bestJ
        val pairs = mutableListOf<Pair<Int, Int>>() // recogIndex → expectedIndex
        while (i > 0 && j > 0) {
            val recog = recognizedChunk[i - 1]
            val expectedForms = expectedFormsList[j - 1]
            val mc = if (expectedForms != null) {
                if (isApproximateMatch(recog, expectedForms, config)) 0 else 1
            } else 2

            val diag = dp[i - 1][j - 1] + mc
            when {
                dp[i][j] == diag -> {
                    if (mc == 0) pairs.add(0, i - 1 to j - 1)
                    i--; j--
                }
                dp[i][j] == dp[i - 1][j] + gap -> i--
                else -> j--
            }
        }

        // Build contiguous reveal indices starting from 0
        val matchedExpected = pairs.map { it.second }.toSet()
        val revealIndices = mutableListOf<Int>()
        var check = 0
        while (check in matchedExpected) {
            revealIndices.add(check)
            check++
        }

        // Compute consumed count
        var consumed = 0
        if (revealIndices.isNotEmpty()) {
            val last = revealIndices.last()
            val recogIndices = pairs.filter { it.second <= last }.map { it.first }
            consumed = if (recogIndices.isNotEmpty()) recogIndices.max() + 1 else 1
        }

        return AlignmentResult(revealIndices = revealIndices, consumed = consumed)
    }

    // ═════════════════════════════════════════════════════════════
    // phraseSnap
    // ═════════════════════════════════════════════════════════════

    /**
     * Try to match recognized tokens as a contiguous phrase within expected canonical tokens.
     * Tries progressively smaller windows from [maxW] down to [minW].
     *
     * @param recognizedNormTokens  list of normalized recognized tokens
     * @param expectedCanonicalTokens  list of canonical tokens (single normalized form each)
     * @param minW  minimum window size to try
     * @param maxW  maximum window size to try
     * @return [PhraseSnapResult] with reveal indices and consumed count
     */
    fun phraseSnap(
        recognizedNormTokens: List<String>,
        expectedCanonicalTokens: List<String>,
        minW: Int = 3,
        maxW: Int = 8
    ): PhraseSnapResult {
        val recStr = recognizedNormTokens.filter { it.isNotBlank() }.joinToString(" ").trim()
        if (recStr.isEmpty()) return PhraseSnapResult(revealIndices = emptyList(), consumed = 0)

        val maxWin = minOf(expectedCanonicalTokens.size, maxW)
        for (w in maxWin downTo maxOf(2, minW)) {
            val phrase = expectedCanonicalTokens.take(w).joinToString(" ")
            if (recStr.contains(phrase)) {
                return PhraseSnapResult(
                    revealIndices = (0 until w).toList(),
                    consumed = w
                )
            }
        }
        return PhraseSnapResult(revealIndices = emptyList(), consumed = 0)
    }

    // ═════════════════════════════════════════════════════════════
    // HELPERS
    // ═════════════════════════════════════════════════════════════

    /**
     * Coerce input to a list of normalized strings.
     * Accepts: String, List<String>, or null.
     */
    @Suppress("UNCHECKED_CAST")
    private fun toNormList(input: Any): List<String> {
        return when (input) {
            is List<*> -> {
                val list = input as? List<String> ?: return emptyList()
                list.ifEmpty { emptyList() }
            }
            is String -> ArabicNormalizer.normalize(input)
            else -> emptyList()
        }
    }
}
