package com.hifzpath.speech

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.hifzpath.core.model.RecognizerState
import com.hifzpath.core.model.SpeechError
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Android SpeechRecognizer wrapper — port of recognition-state-manager.js.
 *
 * Uses the device's built-in Google speech recognizer (same cloud backend
 * as the web app's Web Speech API). Always online — no offline/Vosk.
 *
 * Key features:
 * - Continuous mode via auto-restart (50ms delay on Android, mirrors web's 20ms)
 * - Dual recognizer overlap: on onEndOfSpeech, a new recognizer starts immediately
 *   while the old one finishes delivering results — minimizes the gap
 * - Rate limiter: max [MAX_RAPID_RESTARTS] restarts per [RAPID_WINDOW_MS] window
 * - Idle watchdog: auto-stop after [IDLE_TIMEOUT_MS] of no results
 * - Nuclear stop: destroy + recreate SpeechRecognizer if stuck
 * - Thread-safe: all callbacks dispatched on main thread via Handler
 */
@Singleton
class QuranSpeechRecognizer @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        private const val TAG = "QuranSpeechRecognizer"

        // ── Timing constants (derived from web app analysis) ──
        private const val RESTART_DELAY_MS = 50L       // Auto-restart delay (web: 20ms, Android needs slightly more)
        private const val RATE_LIMITED_DELAY_MS = 1000L // Delay when rate-limited
        private const val IDLE_TIMEOUT_MS = 8000L      // Watchdog: 8s with no results
        private const val START_TIMEOUT_MS = 5000L     // Max time to wait for onReadyForSpeech
        private const val STOP_TIMEOUT_MS = 2000L      // Nuclear stop if stop() doesn't respond
        private const val NETWORK_COOLDOWN_MS = 2000L  // Cooldown after network error
        private const val RETIRING_TIMEOUT_MS = 5000L  // Max wait for retiring recognizer results

        // ── Rate limiter constants ──
        private const val MAX_RAPID_RESTARTS = 8       // Max restarts within window
        private const val RAPID_WINDOW_MS = 60_000L    // 1-minute sliding window
        private const val RAPID_SESSION_THRESHOLD_MS = 1000L // Sessions < 1s count as "rapid"

        // ── Retry constants ──
        private const val MAX_START_RETRIES = 3
        private const val RETRY_DELAY_MS = 200L

        // Language
        private val LOCALE_ARABIC = Locale("ar", "SA")

        // Safety
        private const val MAX_ACCUMULATED_WORDS = 200
    }

    // ── State ──
    private var state = RecognizerState.IDLE
    private var activeRecognizer: SpeechRecognizer? = null
    private var retiringRecognizer: SpeechRecognizer? = null  // Old recognizer waiting for final results
    private var listener: SpeechListener? = null
    private val handler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    // ── Flags ──
    private var isListening = false
    private var keepAliveRequested = false
    private var userStopRequested = false
    private var isRestarting = false
    private var startRetryCount = 0
    private var useSegmentedSession = false
    private var isMutedForRestart = false
    private var wasMusicMuted = false
    private var wasSystemMuted = false
    private var wasNotificationMuted = false
    private var wasRingMuted = false

    // ── Timing ──
    private var sessionStartTime = 0L
    private var lastResultTime = 0L

    // ── Rate limiter ──
    private var rapidRestartCount = 0
    private var rapidWindowStartTime = 0L

    // ── Runnables ──
    private val idleWatchdogRunnable = Runnable { onIdleTimeout() }
    private val startTimeoutRunnable = Runnable { onStartTimeout() }
    private val nuclearStopRunnable = Runnable { nuclearStop() }
    private val delayedUnmuteRunnable = Runnable { unmuteBeep() }
    private val retiringTimeoutRunnable = Runnable { destroyRetiringRecognizer() }

    // ── Accumulated transcript (mirrors web's continuous accumulation) ──
    private val accumulatedTranscript = StringBuilder()
    private var previousFinalHash = 0
    private var sessionPrefixToStrip = ""
    private var lastRawText = ""

    // ═════════════════════════════════════════════════════════════
    // PUBLIC API
    // ═════════════════════════════════════════════════════════════

    /**
     * Set the listener for speech events.
     */
    fun setListener(listener: SpeechListener?) {
        this.listener = listener
    }

    /**
     * Start listening for Arabic speech.
     * If already listening, this is a no-op.
     */
    fun startListening() {
        handler.post {
            if (isListening && !userStopRequested) {
                Log.d(TAG, "Already listening, ignoring start")
                return@post
            }
            userStopRequested = false
            keepAliveRequested = true
            startRetryCount = 0
            accumulatedTranscript.clear()
            previousFinalHash = 0
            sessionPrefixToStrip = ""
            doStart()
        }
    }

    /**
     * Stop listening. Clears keepAlive so no auto-restart occurs.
     */
    fun stopListening() {
        handler.post {
            Log.d(TAG, "stopListening requested")
            userStopRequested = true
            keepAliveRequested = false
            doStop()
        }
    }

    /**
     * Clear the accumulated transcript. Useful when moving to a new ayah
     * without stopping the recognizer.
     */
    fun clearTranscript() {
        handler.post {
            Log.d(TAG, "clearTranscript requested")
            accumulatedTranscript.clear()
            previousFinalHash = 0
            // We also need to strip whatever the current Android SpeechRecognizer session
            // has recognized so far, so it doesn't bleed into the new ayah.
            sessionPrefixToStrip = lastRawText
        }
    }

    /**
     * Release all resources. Call in onDestroy.
     */
    fun destroy() {
        handler.post {
            Log.d(TAG, "destroy()")
            keepAliveRequested = false
            userStopRequested = true
            clearAllTimers()
            handler.removeCallbacks(delayedUnmuteRunnable)
            destroyAllRecognizers()
            // Force-unmute in case isMutedForRestart flag is stale
            isMutedForRestart = true
            unmuteBeep()
            listener = null
        }
    }

    /**
     * Current state of the recognizer.
     */
    fun currentState(): RecognizerState = state

    // ═════════════════════════════════════════════════════════════
    // INTERNAL: Start / Stop / Restart
    // ═════════════════════════════════════════════════════════════

    private fun doStart() {
        clearAllTimers()

        // Ensure active recognizer instance exists
        if (activeRecognizer == null) {
            createActiveRecognizer()
        }

        // Mute system beep for the entire listening session — covers first start,
        // auto-restarts, and stop. muteBeep() is a no-op if already muted.
        muteBeep()

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, LOCALE_ARABIC.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            // Keep speech recognition always listening (no auto-stop on silence)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 60_000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 10_000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 10_000L)

            // API 34+: Use segmented session for true continuous listening (no restart gap)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                putExtra(
                    RecognizerIntent.EXTRA_SEGMENTED_SESSION,
                    RecognizerIntent.FORMATTING_OPTIMIZE_LATENCY
                )
                useSegmentedSession = true
                Log.d(TAG, "Using segmented session (API 34+) — continuous listening")
            } else {
                useSegmentedSession = false
            }
        }

        try {
            activeRecognizer?.startListening(intent)
            isListening = true
            isRestarting = false
            sessionStartTime = System.currentTimeMillis()
            lastResultTime = sessionStartTime
            transitionState(RecognizerState.STARTING)

            // Start timeout: if onReadyForSpeech doesn't fire within 5s
            handler.postDelayed(startTimeoutRunnable, START_TIMEOUT_MS)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recognizer", e)
            unmuteBeep()
            handleStartFailure()
        }
    }

    private fun doStop() {
        clearAllTimers()
        isListening = false
        isRestarting = false
        // Clean up retiring recognizer if any
        handler.removeCallbacks(retiringTimeoutRunnable)
        destroyRetiringRecognizer()
        // Don't unmute yet — let the stop-beep play while still muted.
        // Delay unmute by 300ms so the beep is fully suppressed.

        try {
            activeRecognizer?.stopListening()
            handler.postDelayed(delayedUnmuteRunnable, 300L)
            // Safety: nuclear stop if stop doesn't respond
            handler.postDelayed(nuclearStopRunnable, STOP_TIMEOUT_MS)
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping recognizer", e)
            nuclearStop()
        }

        transitionState(RecognizerState.IDLE)
    }

    private fun scheduleRestart() {
        if (!keepAliveRequested || userStopRequested || isRestarting) return

        isRestarting = true
        val sessionDuration = System.currentTimeMillis() - sessionStartTime

        // Rate limiting (only rapid sessions < 1s count)
        val delay = if (sessionDuration < RAPID_SESSION_THRESHOLD_MS) {
            val now = System.currentTimeMillis()
            if (now - rapidWindowStartTime > RAPID_WINDOW_MS) {
                rapidRestartCount = 0
                rapidWindowStartTime = now
            }
            rapidRestartCount++

            if (rapidRestartCount > MAX_RAPID_RESTARTS) {
                Log.w(TAG, "Rate limited: $rapidRestartCount rapid restarts in window")
                if (keepAliveRequested) RATE_LIMITED_DELAY_MS else {
                    isRestarting = false
                    return // Don't restart
                }
            } else {
                RESTART_DELAY_MS
            }
        } else {
            // Normal length session → reset rapid counter, restart quickly
            rapidRestartCount = 0
            RESTART_DELAY_MS
        }

        Log.d(TAG, "Scheduling restart in ${delay}ms")
        handler.postDelayed({ doStart() }, delay)
    }

    // ═════════════════════════════════════════════════════════════
    // INTERNAL: Recognizer lifecycle
    // ═════════════════════════════════════════════════════════════

    private fun createActiveRecognizer() {
        destroyActiveRecognizer()

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            Log.e(TAG, "Speech recognition not available on this device")
            listener?.onError(SpeechError.NOT_AVAILABLE, "Speech recognition not available on this device")
            return
        }

        activeRecognizer = SpeechRecognizer.createSpeechRecognizer(context).also {
            it.setRecognitionListener(recognitionListener)
        }
        Log.d(TAG, "Created new active SpeechRecognizer instance")
    }

    private fun destroyActiveRecognizer() {
        try {
            activeRecognizer?.apply {
                setRecognitionListener(null)
                cancel()
                destroy()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error destroying active recognizer", e)
        }
        activeRecognizer = null
    }

    private fun destroyRetiringRecognizer() {
        try {
            retiringRecognizer?.apply {
                setRecognitionListener(null)
                cancel()
                destroy()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error destroying retiring recognizer", e)
        }
        retiringRecognizer = null
    }

    private fun destroyAllRecognizers() {
        destroyActiveRecognizer()
        handler.removeCallbacks(retiringTimeoutRunnable)
        destroyRetiringRecognizer()
    }

    /**
     * Nuclear stop: destroy and recreate the SpeechRecognizer.
     * Used when the recognizer is stuck and doesn't respond to stop().
     */
    private fun nuclearStop() {
        Log.w(TAG, "Nuclear stop triggered — destroying recognizers")
        clearAllTimers()
        destroyAllRecognizers()
        isListening = false
        isRestarting = false
        unmuteBeep()
        transitionState(RecognizerState.IDLE)
    }

    // ═════════════════════════════════════════════════════════════
    // INTERNAL: RecognitionListener
    // ═════════════════════════════════════════════════════════════

    private val recognitionListener = object : RecognitionListener {

        override fun onReadyForSpeech(params: Bundle?) {
            Log.d(TAG, "onReadyForSpeech")
            handler.removeCallbacks(startTimeoutRunnable)
            startRetryCount = 0
            // Keep streams muted for the entire session — unmute only on stop/destroy.
            // Unmuting here caused the start-beep to play on devices where
            // the beep fires *after* onReadyForSpeech.
            transitionState(RecognizerState.LISTENING)
            armIdleWatchdog()
        }

        override fun onBeginningOfSpeech() {
            Log.d(TAG, "onBeginningOfSpeech")
            lastResultTime = System.currentTimeMillis()
        }

        override fun onRmsChanged(rmsdB: Float) {
            // Could be used for visual feedback — volume meter
        }

        override fun onBufferReceived(buffer: ByteArray?) {
            // Not used
        }

        override fun onEndOfSpeech() {
            Log.d(TAG, "onEndOfSpeech")
            // On API < 34, the recognizer has finished recording — mic is free.
            // Start a new recognizer immediately to minimize the gap between sessions.
            // The old recognizer continues in the background to deliver final results.
            if (!useSegmentedSession && keepAliveRequested && !userStopRequested) {
                Log.d(TAG, "Overlap: retiring current recognizer, starting new one")
                // Clean up any previous retiring recognizer
                handler.removeCallbacks(retiringTimeoutRunnable)
                destroyRetiringRecognizer()
                // Move current recognizer to retiring slot (keeps its pending results)
                retiringRecognizer = activeRecognizer
                retiringRecognizer?.setRecognitionListener(retiringListener)
                activeRecognizer = null
                // Safety timeout in case results never arrive from cloud
                handler.postDelayed(retiringTimeoutRunnable, RETIRING_TIMEOUT_MS)
                // Start new recognizer immediately — no delay
                isRestarting = true
                transitionState(RecognizerState.RESTARTING)
                doStart()
            }
        }

        override fun onError(errorCode: Int) {
            Log.w(TAG, "onError: $errorCode")
            handler.removeCallbacks(startTimeoutRunnable)
            handler.removeCallbacks(nuclearStopRunnable)
            isListening = false

            when (errorCode) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    // No speech detected — silent period; auto-restart if keepAlive
                    Log.d(TAG, "No speech/timeout — will restart if keepAlive")
                    if (keepAliveRequested) {
                        scheduleRestart()
                    } else {
                        transitionState(RecognizerState.IDLE)
                        listener?.onError(SpeechError.NO_SPEECH, "No speech detected")
                    }
                }

                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                    listener?.onError(SpeechError.NETWORK, "Network error — check connection")
                    if (keepAliveRequested) {
                        // Cooldown before restart
                        isRestarting = true
                        handler.postDelayed({ doStart() }, NETWORK_COOLDOWN_MS)
                    } else {
                        transitionState(RecognizerState.IDLE)
                    }
                }

                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
                SpeechRecognizer.ERROR_AUDIO -> {
                    transitionState(RecognizerState.ERROR)
                    listener?.onError(SpeechError.PERMISSION_DENIED, "Microphone permission denied")
                }

                SpeechRecognizer.ERROR_CLIENT -> {
                    // Often means we called start while already running — just restart
                    Log.w(TAG, "ERROR_CLIENT — likely concurrent start; restarting")
                    destroyActiveRecognizer()
                    if (keepAliveRequested) scheduleRestart()
                }

                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    Log.w(TAG, "Recognizer busy — nuclear stop + restart")
                    nuclearStop()
                    if (keepAliveRequested) scheduleRestart()
                }

                SpeechRecognizer.ERROR_SERVER -> {
                    listener?.onError(SpeechError.SERVICE_ERROR, "Speech recognition service error")
                    if (keepAliveRequested) {
                        isRestarting = true
                        handler.postDelayed({ doStart() }, NETWORK_COOLDOWN_MS)
                    }
                }

                else -> {
                    listener?.onError(SpeechError.UNKNOWN, "Speech error code: $errorCode")
                    if (keepAliveRequested) scheduleRestart()
                }
            }
        }

        override fun onResults(results: Bundle?) {
            Log.d(TAG, "onResults (final)")
            handler.removeCallbacks(nuclearStopRunnable)
            isListening = false

            processResults(results, isFinal = true)

            // Auto-restart for continuous mode
            if (keepAliveRequested && !userStopRequested) {
                // Signal RESTARTING so UI doesn't flicker the mic button off
                transitionState(RecognizerState.RESTARTING)
                scheduleRestart()
            } else {
                transitionState(RecognizerState.IDLE)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            processResults(partialResults, isFinal = false)
        }

        override fun onEvent(eventType: Int, params: Bundle?) {
            // Not commonly used
        }

        // ── API 34+ Segmented Session callbacks ──
        // These are default methods on RecognitionListener (API 34+).
        // On older APIs they simply won't be called.

        override fun onSegmentResults(segmentResults: Bundle) {
            Log.d(TAG, "onSegmentResults (segmented session)")
            // Process the segment as a final result — mic stays open, no restart needed
            processResults(segmentResults, isFinal = true)
            // Re-arm idle watchdog since speech is still flowing
            armIdleWatchdog()
        }

        override fun onEndOfSegmentedSession() {
            Log.d(TAG, "onEndOfSegmentedSession")
            isListening = false
            // Segmented session ended (error, timeout, or service decision)
            if (keepAliveRequested && !userStopRequested) {
                transitionState(RecognizerState.RESTARTING)
                scheduleRestart()
            } else {
                transitionState(RecognizerState.IDLE)
            }
        }
    }

    /**
     * Listener for the retiring recognizer — only cares about delivering
     * pending final results before being destroyed. The active recognizer
     * is already listening for new speech.
     */
    private val retiringListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            // Still forward partials from the retiring session
            processResults(partialResults, isFinal = false)
        }

        override fun onResults(results: Bundle?) {
            Log.d(TAG, "Retiring recognizer delivered final results")
            handler.removeCallbacks(retiringTimeoutRunnable)
            processResults(results, isFinal = true)
            destroyRetiringRecognizer()
        }

        override fun onError(errorCode: Int) {
            Log.w(TAG, "Retiring recognizer error: $errorCode — discarding")
            handler.removeCallbacks(retiringTimeoutRunnable)
            destroyRetiringRecognizer()
        }

        override fun onSegmentResults(segmentResults: Bundle) {
            processResults(segmentResults, isFinal = true)
        }

        override fun onEndOfSegmentedSession() {
            handler.removeCallbacks(retiringTimeoutRunnable)
            destroyRetiringRecognizer()
        }
    }

    // ═════════════════════════════════════════════════════════════
    // INTERNAL: Result processing
    // ═════════════════════════════════════════════════════════════

    private fun processResults(bundle: Bundle?, isFinal: Boolean) {
        val matches = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        if (matches.isNullOrEmpty()) return

        val rawText = matches[0] ?: return
        if (rawText.isBlank()) return
        
        lastRawText = rawText

        // Strip the prefix if we cleared the transcript mid-session
        var text = rawText
        if (sessionPrefixToStrip.isNotEmpty()) {
            if (text.startsWith(sessionPrefixToStrip)) {
                text = text.substring(sessionPrefixToStrip.length).trim()
            } else {
                // If it doesn't start with the prefix (e.g. ASR corrected itself),
                // we just use the whole text. This is a rare edge case.
            }
        }

        if (text.isBlank() && !isFinal) return

        val confidence = bundle.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)?.firstOrNull() ?: 0f

        // Update timing
        lastResultTime = System.currentTimeMillis()
        armIdleWatchdog()

        if (isFinal) {
            // Reset prefix for the next session
            sessionPrefixToStrip = ""
            lastRawText = ""

            // Deduplicate — avoid re-processing same final result
            val hash = text.hashCode()
            if (hash == previousFinalHash) return
            previousFinalHash = hash

            // Append to accumulated transcript
            if (accumulatedTranscript.isNotEmpty() && text.isNotEmpty()) accumulatedTranscript.append(' ')
            accumulatedTranscript.append(text)

            // Safety limit: trim to last MAX_ACCUMULATED_WORDS words
            val words = accumulatedTranscript.toString().split(' ')
            if (words.size > MAX_ACCUMULATED_WORDS) {
                accumulatedTranscript.clear()
                accumulatedTranscript.append(words.takeLast(MAX_ACCUMULATED_WORDS).joinToString(" "))
            }

            listener?.onResult(SpeechResult(
                text = accumulatedTranscript.toString(),
                isFinal = true,
                confidence = confidence
            ))
        } else {
            // Interim: send accumulated + current interim (like web app)
            val fullText = if (accumulatedTranscript.isNotEmpty()) {
                if (text.isNotEmpty()) "${accumulatedTranscript} $text" else accumulatedTranscript.toString()
            } else {
                text
            }
            listener?.onResult(SpeechResult(
                text = fullText,
                isFinal = false,
                confidence = confidence
            ))
        }
    }

    // ═════════════════════════════════════════════════════════════
    // INTERNAL: Timers / Watchdog
    // ═════════════════════════════════════════════════════════════

    private fun armIdleWatchdog() {
        handler.removeCallbacks(idleWatchdogRunnable)
        handler.postDelayed(idleWatchdogRunnable, IDLE_TIMEOUT_MS)
    }

    private fun onIdleTimeout() {
        val timeSinceLastResult = System.currentTimeMillis() - lastResultTime
        if (timeSinceLastResult >= IDLE_TIMEOUT_MS && isListening) {
            Log.d(TAG, "Idle watchdog fired — ${timeSinceLastResult}ms since last result")
            listener?.onIdle()

            // Stop and let auto-restart handle it
            try {
                activeRecognizer?.stopListening()
            } catch (_: Exception) {}
            isListening = false

            if (keepAliveRequested) {
                scheduleRestart()
            } else {
                transitionState(RecognizerState.IDLE)
            }
        } else if (isListening) {
            // Re-arm for another check
            armIdleWatchdog()
        }
    }

    private fun onStartTimeout() {
        Log.w(TAG, "Start timeout — onReadyForSpeech never fired")
        handleStartFailure()
    }

    private fun handleStartFailure() {
        unmuteBeep()
        startRetryCount++
        if (startRetryCount <= MAX_START_RETRIES) {
            Log.d(TAG, "Retry start attempt $startRetryCount/$MAX_START_RETRIES")
            destroyActiveRecognizer()
            handler.postDelayed({ doStart() }, RETRY_DELAY_MS)
        } else {
            Log.e(TAG, "Max start retries exceeded — giving up")
            nuclearStop()
            listener?.onError(SpeechError.START_FAILED, "Could not start speech recognition after $MAX_START_RETRIES retries")
        }
    }

    private fun clearAllTimers() {
        handler.removeCallbacks(idleWatchdogRunnable)
        handler.removeCallbacks(startTimeoutRunnable)
        handler.removeCallbacks(nuclearStopRunnable)
        handler.removeCallbacks(delayedUnmuteRunnable)
    }

    private fun transitionState(newState: RecognizerState) {
        if (state != newState) {
            Log.d(TAG, "State: $state → $newState")
            state = newState
            listener?.onStateChanged(newState)
        }
    }

    // ═════════════════════════════════════════════════════════════
    // INTERNAL: Audio mute/unmute for beep suppression
    // ═════════════════════════════════════════════════════════════

    private fun muteBeep() {
        if (!isMutedForRestart) {
            try {
                // Check if streams are already muted by the user
                wasMusicMuted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    audioManager.isStreamMute(AudioManager.STREAM_MUSIC)
                } else {
                    audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
                }
                
                wasSystemMuted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    audioManager.isStreamMute(AudioManager.STREAM_SYSTEM)
                } else {
                    audioManager.getStreamVolume(AudioManager.STREAM_SYSTEM) == 0
                }
                
                wasNotificationMuted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    audioManager.isStreamMute(AudioManager.STREAM_NOTIFICATION)
                } else {
                    audioManager.getStreamVolume(AudioManager.STREAM_NOTIFICATION) == 0
                }
                
                wasRingMuted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    audioManager.isStreamMute(AudioManager.STREAM_RING)
                } else {
                    audioManager.getStreamVolume(AudioManager.STREAM_RING) == 0
                }

                // Mute streams using adjustStreamVolume to bypass DND/OEM restrictions
                if (!wasMusicMuted) {
                    audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
                }
                if (!wasSystemMuted) {
                    audioManager.adjustStreamVolume(AudioManager.STREAM_SYSTEM, AudioManager.ADJUST_MUTE, 0)
                }
                if (!wasNotificationMuted) {
                    audioManager.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_MUTE, 0)
                }
                if (!wasRingMuted) {
                    audioManager.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_MUTE, 0)
                }
                
                isMutedForRestart = true
                Log.d(TAG, "Muted audio streams for restart")
            } catch (e: SecurityException) {
                Log.w(TAG, "SecurityException muting audio streams (likely DND policy)", e)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to mute audio streams", e)
            }
        }
    }

    private fun unmuteBeep() {
        if (isMutedForRestart) {
            try {
                // Restore streams only if we were the ones who muted them
                if (!wasMusicMuted) {
                    audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
                }
                if (!wasSystemMuted) {
                    audioManager.adjustStreamVolume(AudioManager.STREAM_SYSTEM, AudioManager.ADJUST_UNMUTE, 0)
                }
                if (!wasNotificationMuted) {
                    audioManager.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_UNMUTE, 0)
                }
                if (!wasRingMuted) {
                    audioManager.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_UNMUTE, 0)
                }
                
                isMutedForRestart = false
                wasMusicMuted = false
                wasSystemMuted = false
                wasNotificationMuted = false
                wasRingMuted = false
                Log.d(TAG, "Restored audio volumes after restart")
            } catch (e: SecurityException) {
                Log.w(TAG, "SecurityException unmuting audio streams (likely DND policy)", e)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to restore audio streams", e)
            }
        }
    }
}
