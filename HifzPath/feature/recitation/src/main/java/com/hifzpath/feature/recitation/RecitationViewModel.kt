package com.hifzpath.feature.recitation

import android.content.Context
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.hifzpath.core.data.repository.ProgressRepository
import com.hifzpath.core.data.repository.QuranRepository
import com.hifzpath.core.data.repository.UserRepository
import com.hifzpath.core.model.AlignmentResult
import com.hifzpath.core.model.MatchingConfig
import com.hifzpath.core.model.RecognizerState
import com.hifzpath.core.model.SpeechError
import com.hifzpath.core.model.WordState
import com.hifzpath.core.network.FirebaseDbService
import com.hifzpath.gamification.PointsEngine
import com.hifzpath.gamification.PointsManager
import com.hifzpath.gamification.TopBarStateProvider
import com.hifzpath.matching.arabic.ArabicNormalizer
import com.hifzpath.matching.core.MatchingEngine
import com.hifzpath.speech.QuranSpeechRecognizer
import com.hifzpath.speech.SpeechListener
import com.hifzpath.speech.SpeechResult
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject

/**
 * ViewModel for the Recitation screen — the heart of the app.
 *
 * Responsibilities:
 * - Load ayah text and prepare normalized word forms
 * - Bridge between SpeechRecognizer → MatchingEngine → UI state
 * - Track revealed words, manage word states, detect completion
 * - Award points, handle reveal/skip, navigate between ayahs
 */
@HiltViewModel
class RecitationViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val savedStateHandle: SavedStateHandle,
    private val quranRepository: QuranRepository,
    private val progressRepository: ProgressRepository,
    private val speechRecognizer: QuranSpeechRecognizer,
    private val pointsEngine: PointsEngine,
    private val pointsManager: PointsManager,
    private val firebaseDb: FirebaseDbService,
    private val userRepository: UserRepository,
    val topBarStateProvider: TopBarStateProvider
) : ViewModel() {

    companion object {
        private const val TAG = "RecitationVM"
    }

    private val exoPlayer by lazy { ExoPlayer.Builder(context).build() }

    private val _uiState = MutableStateFlow(RecitationUiState())
    val uiState: StateFlow<RecitationUiState> = _uiState.asStateFlow()

    // ── Internal matching state ──
    private val processingMutex = Mutex()
    private var normalizedExpectedForms: List<List<String>> = emptyList()
    private var lastMatchedRecogIndex = 0
    private var debugPrevTranscriptWordCount = 0
    private var consecutiveNoMatch = 0
    private var currentThresholdIndex = 0
    private val adaptiveThresholds = doubleArrayOf(0.78, 0.73, 0.68, 0.63, 0.60)

    // ═════════════════════════════════════════════════════════════
    // SPEECH LISTENER
    // ═════════════════════════════════════════════════════════════

    private val speechListener = object : SpeechListener {
        override fun onResult(result: SpeechResult) {
            processTranscript(result.text)
        }

        override fun onStateChanged(state: RecognizerState) {
            when (state) {
                RecognizerState.LISTENING -> _uiState.update { it.copy(isListening = true) }
                RecognizerState.RESTARTING -> { /* Keep isListening = true — mic is restarting, not stopped */ }
                RecognizerState.IDLE -> _uiState.update { it.copy(isListening = false) }
                else -> { /* no-op for STARTING, PROCESSING, etc. */ }
            }
        }

        override fun onError(error: SpeechError, message: String) {
            Log.w(TAG, "Speech error: $error — $message")
            when (error) {
                SpeechError.PERMISSION_DENIED ->
                    _uiState.update { it.copy(errorMessage = message, isListening = false) }
                SpeechError.NOT_AVAILABLE ->
                    _uiState.update { it.copy(errorMessage = message, isListening = false) }
                SpeechError.START_FAILED ->
                    _uiState.update { it.copy(errorMessage = message, isListening = false) }
                SpeechError.NETWORK ->
                    _uiState.update { it.copy(errorMessage = message) }
                else -> { /* transient errors — auto-restart handles recovery */ }
            }
        }

        override fun onIdle() {
            // Idle watchdog fired — we could show a hint
            Log.d(TAG, "Speech idle timeout")
        }
    }

    init {
        speechRecognizer.setListener(speechListener)
        loadSurahList()
        viewModelScope.launch { pointsManager.initialize() }
        topBarStateProvider.initialize()
        observeGlobalCounter()
        observeLifetimePoints()
        observeCurrentUser()
    }

    private fun observeGlobalCounter() {
        viewModelScope.launch {
            firebaseDb.observeGlobalCounter().collect { snapshot ->
                val count = snapshot.getValue(Long::class.java) ?: 0L
                _uiState.update { it.copy(globalAyahCount = count) }
            }
        }
    }

    private fun observeLifetimePoints() {
        viewModelScope.launch {
            pointsManager.lifetimePoints.collect { pts ->
                _uiState.update { it.copy(lifetimePoints = pts) }
            }
        }
    }

    private fun observeCurrentUser() {
        viewModelScope.launch {
            userRepository.observeCurrentUser().collect { user ->
                val initial = user?.displayName?.firstOrNull()?.toString()
                    ?: if (user != null) "G" else "?"
                _uiState.update { it.copy(profileInitial = initial) }
                // Refresh lifetime points when user changes (sign in/out)
                pointsManager.refreshLifetimePoints()
            }
        }
    }

    private fun loadSurahList() {
        viewModelScope.launch {
            try {
                quranRepository.ensureDataPopulated()
                val surahs = quranRepository.getAllSurahsSync()
                _uiState.update { it.copy(surahList = surahs) }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load surah list", e)
            }
        }
    }

    // ═════════════════════════════════════════════════════════════
    // PUBLIC ACTIONS
    // ═════════════════════════════════════════════════════════════

    /**
     * Play the audio for the current ayah using Sheikh Saad Al Ghamidi's recitation.
     */
    fun playAudio() {
        val state = _uiState.value
        val surah = String.format(Locale.US, "%03d", state.surahNumber)
        val ayah = String.format(Locale.US, "%03d", state.ayahNumber)
        val url = "https://everyayah.com/data/Ghamadi_40kbps/$surah$ayah.mp3"

        exoPlayer.stop()
        exoPlayer.setMediaItem(MediaItem.fromUri(url))
        exoPlayer.prepare()
        exoPlayer.play()
    }

    /**
     * Load a specific ayah for recitation.
     */
    fun loadAyah(surahNumber: Int, ayahNumber: Int) {
        viewModelScope.launch {
            try {
                exoPlayer.stop()
                quranRepository.ensureDataPopulated()
                val ayah = quranRepository.getAyah(surahNumber, ayahNumber)
                if (ayah == null) {
                    _uiState.update { it.copy(errorMessage = "Ayah not found") }
                    return@launch
                }

                val surah = quranRepository.getSurah(surahNumber)
                val ayahCount = quranRepository.getSurahAyahCount(surahNumber)

                // Build normalized forms for each word
                val rawWords = ayah.text.trim().split("\\s+".toRegex())
                val wordStates = rawWords.mapIndexed { idx, word ->
                    val forms = ArabicNormalizer.normalize(word)
                    val isHidden = _uiState.value.isTextHidden
                    WordUiState(
                        index = idx,
                        displayText = word,
                        normalizedForms = forms,
                        state = when {
                            isHidden -> WordState.HIDDEN
                            idx == 0 -> WordState.ACTIVE
                            else -> WordState.PENDING
                        }
                    )
                }
                normalizedExpectedForms = wordStates.map { it.normalizedForms }

                // Reset matching state
                lastMatchedRecogIndex = 0
                debugPrevTranscriptWordCount = 0
                consecutiveNoMatch = 0
                currentThresholdIndex = 0

                val wasListening = _uiState.value.isListening
                if (wasListening) {
                    speechRecognizer.clearTranscript()
                }

                _uiState.update {
                    it.copy(
                        surahNumber = surahNumber,
                        ayahNumber = ayahNumber,
                        surahName = surah?.englishName ?: "Surah $surahNumber",
                        surahNameArabic = surah?.name ?: "",
                        ayahCount = ayahCount,
                        sessionId = it.sessionId + 1,
                        targetAyahText = ayah.text,
                        words = wordStates,
                        nextWordIndex = 0,
                        isComplete = false,
                        attemptCount = 0,
                        startTime = null,
                        totalPoints = 0,
                        wordsMatched = 0,
                        wordsMatchedHidden = 0,
                        wordsAttempted = 0,
                        wordsSkipped = 0,
                        progress = 0f,
                        recognizedText = "",
                        errorMessage = null,
                        isListening = wasListening,
                        consecutiveNoMatch = 0,
                        currentThreshold = adaptiveThresholds[0]
                    )
                }
                Log.d(TAG, "Loaded ${surah?.englishName} $surahNumber:$ayahNumber — ${rawWords.size} words")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load ayah", e)
                _uiState.update { it.copy(errorMessage = "Failed to load ayah: ${e.message}") }
            }
        }
    }

    /**
     * Start or resume listening.
     */
    fun startListening() {
        if (_uiState.value.isComplete) return
        _uiState.update {
            it.copy(
                isListening = true,
                isPaused = false,
                startTime = it.startTime ?: System.currentTimeMillis(),
                errorMessage = null
            )
        }
        speechRecognizer.startListening()
    }

    /**
     * Stop listening (user pressed stop).
     */
    fun stopListening() {
        speechRecognizer.stopListening()
        _uiState.update { it.copy(isListening = false) }
    }

    /**
     * Reveal the current word (skip button).
     * No points awarded for revealed words.
     */
    fun revealCurrentWord() {
        val state = _uiState.value
        if (state.isComplete) return
        val idx = state.nextWordIndex
        if (idx >= state.words.size) return

        _uiState.update {
            val updated = it.words.toMutableList()
            updated[idx] = updated[idx].copy(state = WordState.REVEALED)
            val newNextIdx = idx + 1
            if (newNextIdx < updated.size && !it.isTextHidden) {
                updated[newNextIdx] = updated[newNextIdx].copy(state = WordState.ACTIVE)
            }
            val progress = updated.count { w -> w.state != WordState.PENDING && w.state != WordState.HIDDEN && w.state != WordState.ACTIVE } / updated.size.toFloat()
            val complete = updated.all { w -> w.state != WordState.PENDING && w.state != WordState.HIDDEN && w.state != WordState.ACTIVE }
            it.copy(
                words = updated,
                nextWordIndex = newNextIdx,
                wordsSkipped = it.wordsSkipped + 1,
                progress = progress,
                isComplete = complete
            )
        }

        if (_uiState.value.isComplete) onAyahComplete()
    }

    /** Load the last saved position from preferences (used when entering from bottom nav). */
    fun loadFromSavedPosition() {
        viewModelScope.launch {
            val prefs = userRepository.getPreferences()
            loadAyah(prefs.selectedSurah, prefs.startAyah)
        }
    }

    /** Persist the current surah/ayah position so the Home screen shows the correct "Continue from". */
    private suspend fun saveCurrentPosition(surahNumber: Int, ayahNumber: Int) {
        userRepository.updatePreferences { prefs ->
            prefs.copy(selectedSurah = surahNumber, startAyah = ayahNumber)
        }
    }

    /**
     * Navigate to the next ayah.
     */
    fun nextAyah() {
        viewModelScope.launch {
            val s = _uiState.value
            val ayahs = quranRepository.getAyahsBySurahSync(s.surahNumber)
            val currentIdx = ayahs.indexOfFirst { it.ayahNumber == s.ayahNumber }
            if (currentIdx >= 0 && currentIdx < ayahs.size - 1) {
                // Next ayah in same surah
                val next = ayahs[currentIdx + 1]
                saveCurrentPosition(s.surahNumber, next.ayahNumber)
                loadAyah(s.surahNumber, next.ayahNumber)
            } else {
                // First ayah of next surah
                val nextSurah = s.surahNumber + 1
                if (nextSurah <= 114) {
                    saveCurrentPosition(nextSurah, 1)
                    loadAyah(nextSurah, 1)
                } else {
                    stopListening()
                }
            }
        }
    }

    /**
     * Navigate to the previous ayah.
     */
    fun previousAyah() {
        viewModelScope.launch {
            val s = _uiState.value
            val ayahs = quranRepository.getAyahsBySurahSync(s.surahNumber)
            val currentIdx = ayahs.indexOfFirst { it.ayahNumber == s.ayahNumber }
            if (currentIdx > 0) {
                // Previous ayah in same surah
                val prev = ayahs[currentIdx - 1]
                saveCurrentPosition(s.surahNumber, prev.ayahNumber)
                loadAyah(s.surahNumber, prev.ayahNumber)
            } else {
                // Last ayah of previous surah
                val prevSurah = s.surahNumber - 1
                if (prevSurah >= 1) {
                    val prevSurahAyahs = quranRepository.getAyahsBySurahSync(prevSurah)
                    val lastAyah = prevSurahAyahs.lastOrNull()
                    if (lastAyah != null) {
                        saveCurrentPosition(prevSurah, lastAyah.ayahNumber)
                        loadAyah(prevSurah, lastAyah.ayahNumber)
                    }
                }
            }
        }
    }

    /**
     * Toggle the hidden text state.
     */
    fun toggleTextHidden() {
        _uiState.update { state ->
            val newHiddenState = !state.isTextHidden
            val updatedWords = state.words.mapIndexed { idx, word ->
                when {
                    // Hide: PENDING and ACTIVE words become HIDDEN
                    newHiddenState && (word.state == WordState.PENDING || word.state == WordState.ACTIVE) ->
                        word.copy(state = WordState.HIDDEN)
                    // Show: HIDDEN words become PENDING, except the next word to recite becomes ACTIVE
                    !newHiddenState && word.state == WordState.HIDDEN ->
                        if (idx == state.nextWordIndex) word.copy(state = WordState.ACTIVE)
                        else word.copy(state = WordState.PENDING)
                    else -> word
                }
            }
            state.copy(isTextHidden = newHiddenState, words = updatedWords)
        }
    }

    fun increaseFontSize() {
        _uiState.update { it.copy(fontSizeSp = (it.fontSizeSp + 4f).coerceAtMost(60f)) }
    }

    fun decreaseFontSize() {
        _uiState.update { it.copy(fontSizeSp = (it.fontSizeSp - 4f).coerceAtLeast(20f)) }
    }

    /**
     * Clear error message.
     */
    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        speechRecognizer.stopListening()
        speechRecognizer.setListener(null)
        exoPlayer.release()
        // Flush any pending leaderboard data before ViewModel is destroyed.
        // Use NonCancellable so the coroutine completes even though viewModelScope is being cancelled.
        viewModelScope.launch(kotlinx.coroutines.NonCancellable) {
            pointsManager.flushLeaderboard()
        }
    }

    // ═════════════════════════════════════════════════════════════
    // MATCHING LOGIC (port of matching-worker.js handleTranscript)
    // ═════════════════════════════════════════════════════════════

    private fun tryMatchYaAyyuha(recognizedWords: List<String>, currentRecogIndex: Int, expectedForms: List<String>, normalizedRecogCache: Map<String, List<String>>): Pair<Boolean, Int> {
        val isExpectedYaAyyuha = expectedForms.any { it == "ياايها" || it == "يايها" || it == "يا ايها" }
        if (!isExpectedYaAyyuha) return false to 0

        val currentRecogWord = recognizedWords.getOrNull(currentRecogIndex) ?: return false to 0
        val normCurrentRecog = normalizedRecogCache[currentRecogWord] ?: ArabicNormalizer.normalize(currentRecogWord)
        val isCurrentRecogYa = normCurrentRecog.contains("يا")
        if (!isCurrentRecogYa) return false to 0

        val nextRecogWord = recognizedWords.getOrNull(currentRecogIndex + 1) ?: return false to 0
        val normNextRecog = normalizedRecogCache[nextRecogWord] ?: ArabicNormalizer.normalize(nextRecogWord)
        val isNextRecogAyyuha = normNextRecog.contains("ايها")

        if (isNextRecogAyyuha) return true to 2
        return false to 0
    }

    private fun tryMatchYaAbati(recognizedWords: List<String>, currentRecogIndex: Int, expectedForms: List<String>, normalizedRecogCache: Map<String, List<String>>): Pair<Boolean, Int> {
        val isExpectedYaAbat = expectedForms.any { it == "ياابت" || it == "ياابتي" || it == "يا ابت" || it == "يا ابتي" }
        if (!isExpectedYaAbat) return false to 0

        val currentRecogWord = recognizedWords.getOrNull(currentRecogIndex) ?: return false to 0
        val normCurrentRecog = normalizedRecogCache[currentRecogWord] ?: ArabicNormalizer.normalize(currentRecogWord)
        val isCurrentRecogYa = normCurrentRecog.contains("يا")
        if (!isCurrentRecogYa) return false to 0

        val nextRecogWord = recognizedWords.getOrNull(currentRecogIndex + 1) ?: return false to 0
        val normNextRecog = normalizedRecogCache[nextRecogWord] ?: ArabicNormalizer.normalize(nextRecogWord)
        val isNextRecogAbati = normNextRecog.any { it == "ابت" || it == "ابتي" || it == "ابتى" }

        if (isNextRecogAbati) return true to 2
        return false to 0
    }

    private fun tryMatchYaBunayya(recognizedWords: List<String>, currentRecogIndex: Int, expectedForms: List<String>, normalizedRecogCache: Map<String, List<String>>): Pair<Boolean, Int> {
        val isExpectedYaBunayya = expectedForms.any { it == "يابني" || it == "يابنى" || it == "يا بني" || it == "يا بنى" }
        if (!isExpectedYaBunayya) return false to 0

        val currentRecogWord = recognizedWords.getOrNull(currentRecogIndex) ?: return false to 0
        val normCurrentRecog = normalizedRecogCache[currentRecogWord] ?: ArabicNormalizer.normalize(currentRecogWord)
        val isCurrentRecogYa = normCurrentRecog.contains("يا")
        if (!isCurrentRecogYa) return false to 0

        val nextRecogWord = recognizedWords.getOrNull(currentRecogIndex + 1) ?: return false to 0
        val normNextRecog = normalizedRecogCache[nextRecogWord] ?: ArabicNormalizer.normalize(nextRecogWord)
        val isNextRecogBunayya = normNextRecog.any { it == "بني" || it == "بنى" || it == "بنيي" }

        if (isNextRecogBunayya) return true to 2
        return false to 0
    }

    private fun tryMatchVocativeProphet(recognizedWords: List<String>, currentRecogIndex: Int, expectedForms: List<String>, normalizedRecogCache: Map<String, List<String>>): Pair<Boolean, Int> {
        val vocativeProphets = mapOf(
            "ياعيسى" to listOf("عيسى", "عيسي"),
            "ياعيسيا" to listOf("عيسى", "عيسي", "عيسيا"),
            "ياموسى" to listOf("موسى", "موسي"),
            "يامريم" to listOf("مريم"),
            "ياادم" to listOf("ادم", "آدم"),
            "يانوح" to listOf("نوح"),
            "ياابراهيم" to listOf("ابراهيم", "إبراهيم"),
            "يايحيى" to listOf("يحيى", "يحيي"),
            "يازكريا" to listOf("زكريا")
        )

        var matchingNameParts: List<String>? = null
        for ((joinedForm, nameParts) in vocativeProphets) {
            if (expectedForms.any { it == joinedForm || it.contains(joinedForm) || joinedForm.contains(it) }) {
                matchingNameParts = nameParts
                break
            }
        }

        if (matchingNameParts == null) return false to 0

        val currentRecogWord = recognizedWords.getOrNull(currentRecogIndex) ?: return false to 0
        val normCurrentRecog = normalizedRecogCache[currentRecogWord] ?: ArabicNormalizer.normalize(currentRecogWord)
        val isCurrentRecogYa = normCurrentRecog.contains("يا")
        if (!isCurrentRecogYa) return false to 0

        val nextRecogWord = recognizedWords.getOrNull(currentRecogIndex + 1) ?: return false to 0
        val normNextRecog = normalizedRecogCache[nextRecogWord] ?: ArabicNormalizer.normalize(nextRecogWord)

        val isNextRecogProphetName = normNextRecog.any { f -> matchingNameParts.any { p -> f == p || f.contains(p) || p.contains(f) } }

        if (isNextRecogProphetName) return true to 2
        return false to 0
    }

    private val COMPOUND_NUMBER_MAP = mapOf(
        "11" to listOf(listOf("احد", "عشر"), listOf("احدى", "عشره"), listOf("احدي", "عشره")),
        "12" to listOf(listOf("اثنا", "عشر"), listOf("اثني", "عشر"), listOf("اثنتا", "عشره"), listOf("اثنتي", "عشره")),
        "19" to listOf(listOf("تسعه", "عشر"), listOf("تسعة", "عشر"))
    )

    private fun tryMatchCompoundNumber(recognizedWords: List<String>, currentRecogIndex: Int, expectedForms: List<String>, nextExpectedForms: List<String>?): Triple<Boolean, Int, Int> {
        val currentRecogWord = recognizedWords.getOrNull(currentRecogIndex) ?: return Triple(false, 0, 0)
        val rawWord = currentRecogWord.trim()
        
        val westernDigit = rawWord.replace(Regex("[٠-٩]")) { matchResult ->
            val eastern = "٠١٢٣٤٥٦٧٨٩"
            val idx = eastern.indexOf(matchResult.value)
            if (idx >= 0) idx.toString() else matchResult.value
        }

        val compoundPairs = COMPOUND_NUMBER_MAP[westernDigit] ?: return Triple(false, 0, 0)
        if (nextExpectedForms == null) return Triple(false, 0, 0)

        for (pair in compoundPairs) {
            val firstPart = pair[0]
            val secondPart = pair[1]

            val firstMatches = expectedForms.any { it == firstPart || it.contains(firstPart) }
            val secondMatches = nextExpectedForms.any { it == secondPart || it.contains(secondPart) }

            if (firstMatches && secondMatches) {
                return Triple(true, 1, 2)
            }
        }

        return Triple(false, 0, 0)
    }

    private fun tryPrefixRecovery(recognizedWords: List<String>, expectedForms: List<String>): Boolean {
        if (expectedForms.isEmpty() || recognizedWords.isEmpty()) return false

        for (recogWord in recognizedWords) {
            val recogForms = ArabicNormalizer.normalize(recogWord)
            for (r in recogForms) {
                if (r.length < 3) continue
                for (e in expectedForms) {
                    if (e.length <= r.length) continue
                    if (e.startsWith(r)) {
                        if (r.length >= e.length * 0.5) {
                            return true
                        }
                    }
                }
            }
        }
        return false
    }

    private fun tryLookaheadRecovery(recognizedWords: List<String>, stuckAtIndex: Int): Int {
        if (recognizedWords.isEmpty()) return 0
        val maxLookahead = 3
        val recogToCheck = recognizedWords.take(minOf(3, recognizedWords.size))

        for (skip in 1..maxLookahead) {
            val futureIdx = stuckAtIndex + skip
            if (futureIdx >= normalizedExpectedForms.size) break
            val futureExpected = normalizedExpectedForms[futureIdx]
            if (futureExpected.isEmpty()) continue

            for (recogWord in recogToCheck) {
                val match = MatchingEngine.isApproximateMatch(recogWord, futureExpected, MatchingConfig(similarityThreshold = 0.78))
                if (match) {
                    return skip
                }
            }
        }
        return 0
    }

    private fun processTranscript(transcript: String) {
        val state = _uiState.value
        if (state.isComplete || state.words.isEmpty()) return

        _uiState.update { it.copy(recognizedText = transcript) }

        val recognizedWords = transcript.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
        if (recognizedWords.isEmpty() || normalizedExpectedForms.isEmpty()) return

        // Offload heavy matching computation to a background thread
        // Use mutex to serialize processing so concurrent speech results don't race
        viewModelScope.launch(Dispatchers.Default) {
            processingMutex.withLock {
                val currentState = _uiState.value
                if (currentState.isComplete || currentState.words.isEmpty()) return@withLock
                processTranscriptInternal(recognizedWords, currentState)
            }
        }
    }

    private suspend fun processTranscriptInternal(recognizedWords: List<String>, state: RecitationUiState) {
        // Pre-compute normalized forms for all recognized words to avoid redundant work
        val normalizedRecogCache = HashMap<String, List<String>>(recognizedWords.size)
        for (word in recognizedWords) {
            if (word !in normalizedRecogCache) {
                normalizedRecogCache[word] = ArabicNormalizer.normalize(word)
            }
        }

        val prevWordCount = debugPrevTranscriptWordCount
        debugPrevTranscriptWordCount = recognizedWords.size

        if (lastMatchedRecogIndex >= recognizedWords.size) {
            val isSameLength = recognizedWords.size == prevWordCount
            if (isSameLength && prevWordCount > 0) {
                return // Stale transcript
            }
            lastMatchedRecogIndex = 0
        }

        var currentRecogIndex = lastMatchedRecogIndex
        var nextWordIndex = state.nextWordIndex
        var wordsMatched = 0
        val revealIndices = mutableListOf<Int>()

        while (currentRecogIndex < recognizedWords.size && nextWordIndex < normalizedExpectedForms.size) {
            val expectedForms = normalizedExpectedForms[nextWordIndex]
            val currentRecogWord = recognizedWords[currentRecogIndex]

            val yaRes = tryMatchYaAyyuha(recognizedWords, currentRecogIndex, expectedForms, normalizedRecogCache)
            if (yaRes.first) {
                revealIndices.add(nextWordIndex)
                nextWordIndex++
                currentRecogIndex += yaRes.second
                lastMatchedRecogIndex = currentRecogIndex
                wordsMatched++
                continue
            }

            val yaAbatRes = tryMatchYaAbati(recognizedWords, currentRecogIndex, expectedForms, normalizedRecogCache)
            if (yaAbatRes.first) {
                revealIndices.add(nextWordIndex)
                nextWordIndex++
                currentRecogIndex += yaAbatRes.second
                lastMatchedRecogIndex = currentRecogIndex
                wordsMatched++
                continue
            }

            val yaBunayyaRes = tryMatchYaBunayya(recognizedWords, currentRecogIndex, expectedForms, normalizedRecogCache)
            if (yaBunayyaRes.first) {
                revealIndices.add(nextWordIndex)
                nextWordIndex++
                currentRecogIndex += yaBunayyaRes.second
                lastMatchedRecogIndex = currentRecogIndex
                wordsMatched++
                continue
            }

            val voProphetRes = tryMatchVocativeProphet(recognizedWords, currentRecogIndex, expectedForms, normalizedRecogCache)
            if (voProphetRes.first) {
                revealIndices.add(nextWordIndex)
                nextWordIndex++
                currentRecogIndex += voProphetRes.second
                lastMatchedRecogIndex = currentRecogIndex
                wordsMatched++
                continue
            }

            if (nextWordIndex + 1 < normalizedExpectedForms.size) {
                val nextExpectedForms = normalizedExpectedForms[nextWordIndex + 1]
                val compoundRes = tryMatchCompoundNumber(recognizedWords, currentRecogIndex, expectedForms, nextExpectedForms)
                if (compoundRes.first) {
                    revealIndices.add(nextWordIndex)
                    revealIndices.add(nextWordIndex + 1)
                    nextWordIndex += compoundRes.third
                    currentRecogIndex += compoundRes.second
                    lastMatchedRecogIndex = currentRecogIndex
                    wordsMatched += compoundRes.third
                    continue
                }
            }

            var disallow = false
            try {
                val expCanon = expectedForms.firstOrNull() ?: ""
                val recCanonForms = normalizedRecogCache[currentRecogWord] ?: ArabicNormalizer.normalize(currentRecogWord)
                val recCanon = recCanonForms.firstOrNull() ?: ""
                val clitics = listOf("و", "ف", "ب", "ل", "ك")
                if (expCanon.startsWith("و")) {
                    if (!recCanon.startsWith("و")) disallow = true
                } else {
                    val matchClitic = clitics.find { expCanon.startsWith(it) }
                    if (matchClitic != null && !recCanon.startsWith(matchClitic)) disallow = true
                }
            } catch (_: Exception) {}

            val ok = !disallow && MatchingEngine.isApproximateMatch(currentRecogWord, expectedForms, MatchingConfig(similarityThreshold = adaptiveThresholds[currentThresholdIndex]))

            if (ok) {
                revealIndices.add(nextWordIndex)
                nextWordIndex++
                currentRecogIndex++
                lastMatchedRecogIndex = currentRecogIndex
                wordsMatched++
            } else {
                currentRecogIndex++
            }
        }

        if (wordsMatched > 0) {
            consecutiveNoMatch = 0
            currentThresholdIndex = 0
        } else {
            consecutiveNoMatch++
            if (consecutiveNoMatch >= 5 && currentThresholdIndex < adaptiveThresholds.size - 1) {
                currentThresholdIndex++
            }
        }

        if (wordsMatched == 0 && consecutiveNoMatch >= 5) {
            if (consecutiveNoMatch in 6..9) {
                val expectedForms = normalizedExpectedForms.getOrNull(state.nextWordIndex)
                if (expectedForms != null && tryPrefixRecovery(recognizedWords, expectedForms)) {
                    revealIndices.add(state.nextWordIndex)
                    nextWordIndex = state.nextWordIndex + 1
                    wordsMatched++
                    consecutiveNoMatch = 0
                    currentThresholdIndex = 0
                }
            }
            if (consecutiveNoMatch >= 10 && state.nextWordIndex + 1 < normalizedExpectedForms.size) {
                val skip = tryLookaheadRecovery(recognizedWords, state.nextWordIndex)
                if (skip > 0) {
                    for (i in 0 until skip) {
                        revealIndices.add(state.nextWordIndex + i)
                    }
                    nextWordIndex = state.nextWordIndex + skip
                    wordsMatched += skip
                    consecutiveNoMatch = 0
                    currentThresholdIndex = 0
                }
            }
        }

        if (revealIndices.isNotEmpty()) {
            withContext(Dispatchers.Main) {
            _uiState.update { st ->
                val updated = st.words.toMutableList()
                for (idx in revealIndices) {
                    if (idx < updated.size) {
                        val points = calculateWordPoints(updated[idx].normalizedForms.firstOrNull() ?: updated[idx].displayText)
                        updated[idx] = updated[idx].copy(
                            state = WordState.CORRECT,
                            pointsAwarded = points
                        )
                    }
                }

                var newNext = (revealIndices.maxOrNull() ?: -1) + 1
                while (newNext < updated.size && updated[newNext].state == WordState.CORRECT) {
                    newNext++
                }

                if (newNext < updated.size && (updated[newNext].state == WordState.PENDING || updated[newNext].state == WordState.HIDDEN)) {
                    if (!st.isTextHidden) {
                        updated[newNext] = updated[newNext].copy(state = WordState.ACTIVE)
                    }
                }

                val progress = updated.count { w -> w.state != WordState.PENDING && w.state != WordState.HIDDEN && w.state != WordState.ACTIVE } / updated.size.toFloat()
                val totalPts = updated.sumOf { it.pointsAwarded }
                val complete = updated.all { w -> w.state != WordState.PENDING && w.state != WordState.HIDDEN && w.state != WordState.ACTIVE }

                // Track words matched while text was hidden (for memorization anti-exploit)
                val hiddenDelta = if (st.isTextHidden) wordsMatched else 0

                st.copy(
                    words = updated,
                    nextWordIndex = newNext,
                    progress = progress,
                    wordsMatched = st.wordsMatched + wordsMatched,
                    wordsMatchedHidden = st.wordsMatchedHidden + hiddenDelta,
                    wordsAttempted = st.wordsAttempted + recognizedWords.size,
                    totalPoints = totalPts,
                    isComplete = complete,
                    consecutiveNoMatch = consecutiveNoMatch,
                    currentThreshold = adaptiveThresholds[currentThresholdIndex]
                )
            }

            if (_uiState.value.isComplete) {
                onAyahComplete()
            }
            } // end withContext(Dispatchers.Main)
        } else {
            withContext(Dispatchers.Main) {
            _uiState.update { it.copy(
                consecutiveNoMatch = consecutiveNoMatch,
                currentThreshold = adaptiveThresholds[currentThresholdIndex]
            ) }
            } // end withContext(Dispatchers.Main)
        }
    }

    // ═════════════════════════════════════════════════════════════
    // POINTS CALCULATION
    // ═════════════════════════════════════════════════════════════

    /**
     * Calculate points for a word using the gamification engine.
     * Now includes streak multiplier and time-of-day bonus.
     */
    private fun calculateWordPoints(word: String): Int {
        return pointsManager.awardWordPoints(word)
    }

    // ═════════════════════════════════════════════════════════════
    // COMPLETION
    // ═════════════════════════════════════════════════════════════

    private fun onAyahComplete() {
        Log.d(TAG, "Ayah complete: ${_uiState.value.surahNumber}:${_uiState.value.ayahNumber}")

        // Snapshot state before transitioning so the background save uses correct data
        val st = _uiState.value
        val durationMs = System.currentTimeMillis() - (st.startTime ?: System.currentTimeMillis())
        val isPerfect = st.wordsSkipped == 0 && st.wordsMatched == st.words.size
        val wordPointsSum = st.totalPoints

        // Fire-and-forget: save progress & award points in the background
        viewModelScope.launch(kotlinx.coroutines.NonCancellable) {
            try {
                val ayahCount = quranRepository.getSurahAyahCount(st.surahNumber)
                val isLastAyah = st.ayahNumber == ayahCount

                progressRepository.markAyahCompleted(
                    surahNumber = st.surahNumber,
                    ayahNumber = st.ayahNumber,
                    accuracy = if (st.wordsAttempted > 0) {
                        st.wordsMatched.toFloat() / st.wordsAttempted
                    } else 1f,
                    timeMs = durationMs,
                    mistakes = st.wordsAttempted - st.wordsMatched,
                    hintsUsed = st.wordsSkipped > 0,
                    hiddenWordRatio = if (st.words.isNotEmpty()) {
                        st.wordsMatchedHidden.toFloat() / st.words.size
                    } else 0f
                )

                val pointsResult = pointsManager.onAyahComplete(
                    wordPointsSum = wordPointsSum,
                    isPerfect = isPerfect,
                    durationMs = durationMs,
                    isLastAyah = isLastAyah,
                    totalWordsInAyah = st.words.size,
                    timeMs = durationMs
                )

                if (pointsResult?.didLevelUp == true) {
                    Log.d(TAG, "LEVEL UP! ${pointsResult.levelBefore} \u2192 ${pointsResult.levelAfter}")
                }

                topBarStateProvider.onAyahCompleted()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save progress", e)
            }
        }

        // Transition to next ayah immediately (brief 150ms flash for visual feedback)
        viewModelScope.launch {
            kotlinx.coroutines.delay(150)
            nextAyah()
        }
    }
}
