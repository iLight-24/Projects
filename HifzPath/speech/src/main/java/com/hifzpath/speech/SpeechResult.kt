package com.hifzpath.speech

import com.hifzpath.core.model.RecognizerState
import com.hifzpath.core.model.SpeechError

/**
 * Result from the speech recognizer — mirrors the web app's onresult event handling.
 *
 * @property text the accumulated transcript (final + interim)
 * @property isFinal whether this batch includes at least one final result
 * @property confidence recognizer confidence (0.0–1.0)
 */
data class SpeechResult(
    val text: String,
    val isFinal: Boolean,
    val confidence: Float = 0f
)

/**
 * Callback interface for speech recognition events.
 */
interface SpeechListener {
    /** Called with partial or final speech results */
    fun onResult(result: SpeechResult)

    /** Called when recognizer state changes */
    fun onStateChanged(state: RecognizerState)

    /** Called when an error occurs */
    fun onError(error: SpeechError, message: String)

    /** Called when recognizer becomes idle (watchdog timeout) */
    fun onIdle()
}
