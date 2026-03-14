package com.hifzpath.feature.mushaf

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hifzpath.core.data.repository.MushafRepository
import com.hifzpath.core.data.repository.ProgressRepository
import com.hifzpath.core.data.repository.QuranRepository
import com.hifzpath.core.model.MatchingConfig
import com.hifzpath.core.model.MushafLine
import com.hifzpath.core.model.RecognizerState
import com.hifzpath.core.model.SpeechError
import com.hifzpath.core.model.SurahInfo
import com.hifzpath.core.model.WordState
import com.hifzpath.gamification.PointsEngine
import com.hifzpath.gamification.PointsManager
import com.hifzpath.gamification.TopBarStateProvider
import com.hifzpath.matching.arabic.ArabicNormalizer
import com.hifzpath.matching.core.MatchingEngine
import com.hifzpath.speech.QuranSpeechRecognizer
import com.hifzpath.speech.SpeechListener
import com.hifzpath.speech.SpeechResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject

private const val TAG = "MushafVM"

@HiltViewModel
class MushafViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val mushafRepository: MushafRepository,
    private val progressRepository: ProgressRepository,
    private val quranRepository: QuranRepository,
    private val speechRecognizer: QuranSpeechRecognizer,
    private val pointsEngine: PointsEngine,
    private val pointsManager: PointsManager,
    val topBarStateProvider: TopBarStateProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(MushafUiState())
    val uiState: StateFlow<MushafUiState> = _uiState.asStateFlow()

    private val _surahList = MutableStateFlow<List<SurahInfo>>(emptyList())
    val surahList: StateFlow<List<SurahInfo>> = _surahList.asStateFlow()

    /** Cache of pre-rendered page data for instant adjacent-page display in the pager. */
    private val _pageDisplayCache = MutableStateFlow<Map<Int, PageDisplayData>>(emptyMap())
    val pageDisplayCache: StateFlow<Map<Int, PageDisplayData>> = _pageDisplayCache.asStateFlow()

    // ── Matching state ──
    private var normalizedExpectedForms: List<List<String>> = emptyList()
    private val adaptiveThresholds = doubleArrayOf(0.78, 0.73, 0.68, 0.63, 0.60)
    private var currentThresholdIndex = 0
    private var consecutiveNoMatch = 0
    private var lastMatchedRecogIndex = 0
    private var debugPrevTranscriptWordCount = 0
    private val processingMutex = Mutex()

    // ── Page tracking ──
    private var autoAdvanceJob: Job? = null
    private var pageStartTime: Long = 0L
    private var completedAyahsOnPage = mutableSetOf<Pair<Int, Int>>() // (surah, ayah) — already awarded
    private var newlyCompletedAyahs = mutableListOf<Pair<Int, Int>>() // freshly completed this transcript
    private var hiddenWordsPerAyah = mutableMapOf<Pair<Int, Int>, Int>() // (surah, ayah) → words matched while hidden

    // ── Speech listener ──
    private val speechListener = object : SpeechListener {
        override fun onResult(result: SpeechResult) {
            processTranscript(result.text)
        }

        override fun onStateChanged(state: RecognizerState) {
            when (state) {
                RecognizerState.LISTENING -> _uiState.update { it.copy(isListening = true) }
                RecognizerState.RESTARTING -> { /* Keep isListening = true during restart */ }
                RecognizerState.IDLE -> _uiState.update { it.copy(isListening = false) }
                else -> {}
            }
        }

        override fun onError(error: SpeechError, message: String) {
            Log.w(TAG, "Speech error: $error — $message")
            if (error == SpeechError.NO_SPEECH || error == SpeechError.NO_MATCH) return
            _uiState.update { it.copy(error = message, isListening = false) }
        }

        override fun onIdle() {
            // Idle watchdog fired — stop if still listening
            if (_uiState.value.isListening) {
                stopListening()
            }
        }
    }

    init {
        speechRecognizer.setListener(speechListener)
        val pageArg = savedStateHandle.get<String>("page")?.toIntOrNull()
        val surahArg = savedStateHandle.get<Int>("surahNumber")
        val ayahArg = savedStateHandle.get<Int>("ayahNumber")
        val hideArg = savedStateHandle.get<Boolean>("hideMode") ?: false
        viewModelScope.launch {
            pointsManager.initialize()
            val totalPages = mushafRepository.getPageCount()
            _uiState.update { it.copy(totalPages = totalPages) }
            // Resolve initial page: prefer surah/ayah lookup, fall back to page arg, then 1
            val initialPage = if (surahArg != null && ayahArg != null) {
                mushafRepository.getPageForAyah(surahArg, ayahArg) ?: pageArg ?: 1
            } else {
                pageArg ?: 1
            }
            loadPageInternal(initialPage.coerceIn(1, totalPages), showLoading = true)
            // If launched with specific surah/ayah, highlight that ayah (ready to recite)
            if (surahArg != null && ayahArg != null) {
                highlightAyahInternal(surahArg, ayahArg)
            }
            // If launched in hide mode (memorization review), enable it after page/ayah are ready
            if (hideArg && !_uiState.value.isHideMode) {
                toggleHideMode()
            }
        }
        // Load surah list for navigation dialogs
        viewModelScope.launch {
            _surahList.value = quranRepository.getAllSurahsSync()
        }
        topBarStateProvider.initialize()
    }

    // ═══════════════════════════════════════════════════════
    // PAGE LOADING
    // ═══════════════════════════════════════════════════════

    fun loadPage(pageNumber: Int) {
        viewModelScope.launch {
            loadPageInternal(pageNumber)
        }
    }

    private suspend fun loadPageInternal(pageNumber: Int, showLoading: Boolean = false) {
        if (showLoading) {
            _uiState.update { it.copy(isLoading = true, error = null) }
        }

        val page = mushafRepository.getPage(pageNumber)
        if (page == null) {
            _uiState.update { it.copy(isLoading = false, error = "Page not found") }
            return
        }

        // Heavy work on background thread: flatten words + normalize
        val (flatWords, normalized) = withContext(Dispatchers.Default) {
            val words = mutableListOf<WordUiModel>()
            for (line in page.lines) {
                if (line is MushafLine.AyahLine) {
                    for (word in line.words) {
                        words.add(
                            WordUiModel(
                                text = word.text,
                                location = word.location,
                                surahNumber = word.surahNumber,
                                ayahNumber = word.ayahNumber,
                                wordIndex = word.wordIndex,
                                isEndOfAyah = word.isEndOfAyah,
                                state = WordState.PENDING,
                                qcfText = word.qcfText
                            )
                        )
                    }
                }
            }

            // Mark first word as ACTIVE
            if (words.isNotEmpty()) {
                words[0] = words[0].copy(state = WordState.ACTIVE)
            }

            val isHide = _uiState.value.isHideMode
            if (isHide) {
                for (i in words.indices) {
                    if (words[i].state == WordState.PENDING) {
                        words[i] = words[i].copy(state = WordState.HIDDEN)
                    }
                }
            }

            val norms = words.map { word -> ArabicNormalizer.normalize(word.text) }
            words to norms
        }

        normalizedExpectedForms = normalized

        // Reset matching state
        currentThresholdIndex = 0
        consecutiveNoMatch = 0
        lastMatchedRecogIndex = 0
        debugPrevTranscriptWordCount = 0
        pageStartTime = System.currentTimeMillis()
        completedAyahsOnPage.clear()
        hiddenWordsPerAyah.clear()
        autoAdvanceJob?.cancel()

        _uiState.update {
            it.copy(
                page = page,
                pageNumber = pageNumber,
                surahName = page.surahName,
                surahNameArabic = page.surahNameArabic,
                juzNumber = page.juzNumber,
                hizbNumber = page.hizbNumber,
                wordStates = flatWords,
                nextWordIndex = 0,
                progress = 0f,
                isComplete = false,
                recognizedText = "",
                consecutiveNoMatch = 0,
                currentThreshold = adaptiveThresholds[0],
                isLoading = false,
                error = null
            )
        }

        // Preload adjacent pages into display cache for instant pager rendering
        viewModelScope.launch(Dispatchers.IO) {
            val total = _uiState.value.totalPages
            val cache = _pageDisplayCache.value.toMutableMap()
            // Put current page in cache
            cache[pageNumber] = PageDisplayData(page, flatWords)
            // Preload previous page
            if (pageNumber > 1) {
                preparePageDisplayData(pageNumber - 1)?.let { cache[pageNumber - 1] = it }
            }
            // Preload next page
            if (pageNumber < total) {
                preparePageDisplayData(pageNumber + 1)?.let { cache[pageNumber + 1] = it }
            }
            // Trim cache to keep only nearby pages (±3)
            val keepRange = (pageNumber - 3)..(pageNumber + 3)
            _pageDisplayCache.value = cache.filterKeys { it in keepRange }
        }
    }

    /** Build read-only display data for a page (for pager cache). */
    private suspend fun preparePageDisplayData(pageNumber: Int): PageDisplayData? {
        val page = mushafRepository.getPage(pageNumber) ?: return null
        val words = withContext(Dispatchers.Default) {
            val list = mutableListOf<WordUiModel>()
            for (line in page.lines) {
                if (line is MushafLine.AyahLine) {
                    for (word in line.words) {
                        list.add(
                            WordUiModel(
                                text = word.text,
                                location = word.location,
                                surahNumber = word.surahNumber,
                                ayahNumber = word.ayahNumber,
                                wordIndex = word.wordIndex,
                                isEndOfAyah = word.isEndOfAyah,
                                state = WordState.PENDING,
                                qcfText = word.qcfText
                            )
                        )
                    }
                }
            }
            list
        }
        return PageDisplayData(page, words)
    }

    // ═══════════════════════════════════════════════════════
    // PAGE NAVIGATION
    // ═══════════════════════════════════════════════════════

    fun nextPage() {
        val current = _uiState.value.pageNumber
        val total = _uiState.value.totalPages
        if (current < total) {
            stopListening()
            loadPage(current + 1)
        }
    }

    fun previousPage() {
        val current = _uiState.value.pageNumber
        if (current > 1) {
            stopListening()
            loadPage(current - 1)
        }
    }

    fun goToPage(pageNumber: Int) {
        val total = _uiState.value.totalPages
        val target = pageNumber.coerceIn(1, total)
        stopListening()
        loadPage(target)
    }

    /** Jump to the first page of a surah and highlight its first ayah. */
    fun jumpToSurah(surahNumber: Int) {
        viewModelScope.launch {
            // Use word-level lookup to find the actual page containing ayah 1,
            // because getSurahPages() queries mushaf_pages.surahNumber which only
            // stores the PRIMARY surah per page and misses surahs starting mid-page.
            val targetPage = mushafRepository.getPageForAyah(surahNumber, 1) ?: return@launch
            stopListening()

            // Always reload to ensure fresh word states and matching state
            loadPageInternal(targetPage)

            // Highlight the first ayah of the target surah
            // This handles pages with multiple surahs (e.g., page 604 has 112, 113, 114)
            highlightAyahInternal(surahNumber, 1)
        }
    }

    /**
     * Jump to a specific ayah and mark all preceding words on that page as CORRECT.
     * This allows the user to start reciting from that ayah.
     */
    fun jumpToAyah(surahNumber: Int, ayahNumber: Int) {
        viewModelScope.launch {
            val targetPage = mushafRepository.getPageForAyah(surahNumber, ayahNumber) ?: return@launch
            stopListening()

            // Always reload to ensure fresh word states and matching state
            loadPageInternal(targetPage)

            highlightAyahInternal(surahNumber, ayahNumber)
        }
    }

    /**
     * Highlight a specific ayah by marking all preceding words as CORRECT
     * and the first word of the target ayah as ACTIVE.
     * Must be called AFTER the page containing the ayah has been loaded.
     */
    private fun highlightAyahInternal(surahNumber: Int, ayahNumber: Int) {
        _uiState.update { state ->
            val updated = state.wordStates.toMutableList()
            var foundAyahStart = false
            var newNextIndex = 0

            for (i in updated.indices) {
                val word = updated[i]
                if (word.surahNumber == surahNumber && word.ayahNumber == ayahNumber && !foundAyahStart) {
                    foundAyahStart = true
                    newNextIndex = i
                }
                if (!foundAyahStart) {
                    updated[i] = word.copy(state = WordState.CORRECT)
                } else if (i > newNextIndex) {
                    // Reset words after target ayah start to their proper state
                    if (updated[i].state == WordState.ACTIVE) {
                        updated[i] = updated[i].copy(
                            state = if (state.isHideMode) WordState.HIDDEN else WordState.PENDING
                        )
                    }
                }
            }

            // Guard: if target ayah was not found on this page, return state unchanged
            // to avoid marking all words as CORRECT (which causes premature auto-advance)
            if (!foundAyahStart) {
                Log.w(TAG, "highlightAyahInternal: ayah $surahNumber:$ayahNumber not found on page")
                return@update state
            }

            if (newNextIndex < updated.size) {
                updated[newNextIndex] = updated[newNextIndex].copy(state = WordState.ACTIVE)
            }

            val progress = if (updated.isNotEmpty()) {
                updated.count { it.state == WordState.CORRECT } / updated.size.toFloat()
            } else 0f

            state.copy(
                wordStates = updated,
                nextWordIndex = newNextIndex,
                progress = progress,
                isComplete = false
            )
        }

        // Reset matching state to start fresh from the new position
        lastMatchedRecogIndex = 0
        consecutiveNoMatch = 0
        currentThresholdIndex = 0
    }

    // ═══════════════════════════════════════════════════════
    // HIDE MODE (Memorization)
    // ═══════════════════════════════════════════════════════

    fun toggleHideMode() {
        val newHideMode = !_uiState.value.isHideMode
        _uiState.update { state ->
            val updated = state.wordStates.toMutableList()
            for (i in updated.indices) {
                val word = updated[i]
                if (newHideMode) {
                    if (word.state == WordState.PENDING) {
                        updated[i] = word.copy(state = WordState.HIDDEN)
                    }
                } else {
                    if (word.state == WordState.HIDDEN) {
                        updated[i] = word.copy(state = WordState.PENDING)
                    }
                }
            }
            state.copy(wordStates = updated, isHideMode = newHideMode)
        }
    }

    // ═══════════════════════════════════════════════════════
    // SKIP WORD / VERSE
    // ═══════════════════════════════════════════════════════

    fun skipWord() {
        _uiState.update { state ->
            val nextIdx = state.nextWordIndex
            if (nextIdx >= state.wordStates.size || state.isComplete) return@update state

            val updated = state.wordStates.toMutableList()
            updated[nextIdx] = updated[nextIdx].copy(state = WordState.REVEALED)

            var newNext = nextIdx + 1
            while (newNext < updated.size && updated[newNext].state == WordState.CORRECT) {
                newNext++
            }
            if (newNext < updated.size && (updated[newNext].state == WordState.PENDING || updated[newNext].state == WordState.HIDDEN)) {
                updated[newNext] = updated[newNext].copy(state = WordState.ACTIVE)
            }

            val progress = updated.count { it.state == WordState.CORRECT || it.state == WordState.REVEALED } / updated.size.toFloat()
            val complete = updated.none { it.state == WordState.PENDING || it.state == WordState.ACTIVE || it.state == WordState.HIDDEN }

            state.copy(
                wordStates = updated,
                nextWordIndex = newNext,
                progress = progress,
                isComplete = complete
            )
        }
        lastMatchedRecogIndex = 0
        consecutiveNoMatch = 0
        currentThresholdIndex = 0
    }

    fun skipVerse() {
        _uiState.update { state ->
            val nextIdx = state.nextWordIndex
            if (nextIdx >= state.wordStates.size || state.isComplete) return@update state

            val currentWord = state.wordStates[nextIdx]
            val currentSurah = currentWord.surahNumber
            val currentAyah = currentWord.ayahNumber

            val updated = state.wordStates.toMutableList()
            for (i in nextIdx until updated.size) {
                val w = updated[i]
                if (w.surahNumber == currentSurah && w.ayahNumber == currentAyah && w.state != WordState.CORRECT) {
                    updated[i] = w.copy(state = WordState.REVEALED)
                }
            }

            var newNext = nextIdx
            while (newNext < updated.size && updated[newNext].state != WordState.PENDING && updated[newNext].state != WordState.HIDDEN) {
                newNext++
            }
            if (newNext < updated.size) {
                updated[newNext] = updated[newNext].copy(state = WordState.ACTIVE)
            }

            val progress = updated.count { it.state == WordState.CORRECT || it.state == WordState.REVEALED } / updated.size.toFloat()
            val complete = updated.none { it.state == WordState.PENDING || it.state == WordState.ACTIVE || it.state == WordState.HIDDEN }

            state.copy(
                wordStates = updated,
                nextWordIndex = newNext,
                progress = progress,
                isComplete = complete
            )
        }
        lastMatchedRecogIndex = 0
        consecutiveNoMatch = 0
        currentThresholdIndex = 0
    }

    // ═══════════════════════════════════════════════════════
    // SPEECH RECOGNITION
    // ═══════════════════════════════════════════════════════

    fun startListening() {
        if (_uiState.value.isComplete) return
        speechRecognizer.startListening()
        _uiState.update { it.copy(isListening = true) }
    }

    fun stopListening() {
        speechRecognizer.stopListening()
        _uiState.update { it.copy(isListening = false) }
    }

    fun toggleListening() {
        if (_uiState.value.isListening) stopListening() else startListening()
    }

    // ═══════════════════════════════════════════════════════
    // TRANSCRIPT PROCESSING
    // ═══════════════════════════════════════════════════════

    private fun processTranscript(transcript: String) {
        val state = _uiState.value
        if (state.isComplete || state.wordStates.isEmpty()) return

        _uiState.update { it.copy(recognizedText = transcript) }

        val recognizedWords = transcript.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
        if (recognizedWords.isEmpty() || normalizedExpectedForms.isEmpty()) return

        viewModelScope.launch(Dispatchers.Default) {
            processingMutex.withLock {
                val currentState = _uiState.value
                if (currentState.isComplete || currentState.wordStates.isEmpty()) return@withLock
                processTranscriptInternal(recognizedWords, currentState)
            }
        }
    }

    private suspend fun processTranscriptInternal(
        recognizedWords: List<String>,
        state: MushafUiState
    ) {
        // Pre-compute normalized forms for recognized words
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
            if (isSameLength && prevWordCount > 0) return
            lastMatchedRecogIndex = 0
        }

        var currentRecogIndex = lastMatchedRecogIndex
        var nextWordIndex = state.nextWordIndex
        var wordsMatched = 0
        val revealIndices = mutableListOf<Int>()

        while (currentRecogIndex < recognizedWords.size && nextWordIndex < normalizedExpectedForms.size) {
            val expectedForms = normalizedExpectedForms[nextWordIndex]
            val currentRecogWord = recognizedWords[currentRecogIndex]

            // Clitic preservation check
            var disallow = false
            try {
                val expCanon = expectedForms.firstOrNull() ?: ""
                val recCanonForms = normalizedRecogCache[currentRecogWord]
                    ?: ArabicNormalizer.normalize(currentRecogWord)
                val recCanon = recCanonForms.firstOrNull() ?: ""
                val clitics = listOf("و", "ف", "ب", "ل", "ك")
                if (expCanon.startsWith("و")) {
                    if (!recCanon.startsWith("و")) disallow = true
                } else {
                    val matchClitic = clitics.find { expCanon.startsWith(it) }
                    if (matchClitic != null && !recCanon.startsWith(matchClitic)) disallow = true
                }
            } catch (_: Exception) {}

            val ok = !disallow && MatchingEngine.isApproximateMatch(
                currentRecogWord,
                expectedForms,
                MatchingConfig(similarityThreshold = adaptiveThresholds[currentThresholdIndex])
            )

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

        // Adaptive threshold adjustment
        if (wordsMatched > 0) {
            consecutiveNoMatch = 0
            currentThresholdIndex = 0
        } else {
            consecutiveNoMatch++
            if (consecutiveNoMatch >= 5 && currentThresholdIndex < adaptiveThresholds.size - 1) {
                currentThresholdIndex++
            }
        }

        // Prefix recovery for stuck state
        if (wordsMatched == 0 && consecutiveNoMatch in 6..9) {
            val expectedForms = normalizedExpectedForms.getOrNull(state.nextWordIndex)
            if (expectedForms != null) {
                for (w in recognizedWords) {
                    val recForms = normalizedRecogCache[w] ?: ArabicNormalizer.normalize(w)
                    if (recForms.any { rec -> expectedForms.any { exp -> exp.startsWith(rec) || rec.startsWith(exp) } }) {
                        revealIndices.add(state.nextWordIndex)
                        nextWordIndex = state.nextWordIndex + 1
                        wordsMatched++
                        consecutiveNoMatch = 0
                        currentThresholdIndex = 0
                        break
                    }
                }
            }
        }

        if (revealIndices.isNotEmpty()) {
            withContext(Dispatchers.Main) {
                _uiState.update { st ->
                    val updated = st.wordStates.toMutableList()
                    for (idx in revealIndices) {
                        if (idx < updated.size) {
                            val normalizedMatchWord = normalizedExpectedForms.getOrNull(idx)?.firstOrNull() ?: updated[idx].text
                            val points = pointsManager.awardWordPoints(normalizedMatchWord)
                            updated[idx] = updated[idx].copy(
                                state = WordState.CORRECT,
                                pointsAwarded = points
                            )

                            // Track words matched while hidden (for memorization anti-exploit)
                            if (st.isHideMode) {
                                val key = updated[idx].surahNumber to updated[idx].ayahNumber
                                hiddenWordsPerAyah[key] = (hiddenWordsPerAyah[key] ?: 0) + 1
                            }

                            // Track completed ayahs for cross-ayah progress
                            if (updated[idx].isEndOfAyah) {
                                val key = updated[idx].surahNumber to updated[idx].ayahNumber
                                if (key !in completedAyahsOnPage) {
                                    completedAyahsOnPage.add(key)
                                    newlyCompletedAyahs.add(key)
                                }
                            }
                        }
                    }

                    // Advance to next pending/active/hidden word
                    var newNext = (revealIndices.maxOrNull() ?: -1) + 1
                    while (newNext < updated.size && updated[newNext].state == WordState.CORRECT) {
                        newNext++
                    }
                    if (newNext < updated.size && (updated[newNext].state == WordState.PENDING || updated[newNext].state == WordState.HIDDEN)) {
                        updated[newNext] = updated[newNext].copy(state = WordState.ACTIVE)
                    }

                    val progress = updated.count { it.state == WordState.CORRECT } / updated.size.toFloat()
                    val complete = updated.all { it.state == WordState.CORRECT || it.state == WordState.REVEALED }

                    st.copy(
                        wordStates = updated,
                        nextWordIndex = newNext,
                        progress = progress,
                        isComplete = complete,
                        consecutiveNoMatch = consecutiveNoMatch,
                        currentThreshold = adaptiveThresholds[currentThresholdIndex]
                    )
                }

                if (_uiState.value.isComplete) {
                    onPageComplete()
                }

                // Mark completed ayahs progressively (only newly completed ones)
                val toAward = newlyCompletedAyahs.toList()
                newlyCompletedAyahs.clear()
                for ((surah, ayah) in toAward) {
                    markAyahComplete(surah, ayah)
                }
            }
        } else {
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        consecutiveNoMatch = consecutiveNoMatch,
                        currentThreshold = adaptiveThresholds[currentThresholdIndex]
                    )
                }
            }
        }
    }

    // ═══════════════════════════════════════════════════════
    // COMPLETION & PROGRESS
    // ═══════════════════════════════════════════════════════

    private suspend fun markAyahComplete(surahNumber: Int, ayahNumber: Int) {
        try {
            val ayahWords = _uiState.value.wordStates
                .filter { it.surahNumber == surahNumber && it.ayahNumber == ayahNumber }
            val wordPointsSum = ayahWords.sumOf { it.pointsAwarded }
            val totalWords = ayahWords.size
            val durationMs = System.currentTimeMillis() - pageStartTime

            val key = surahNumber to ayahNumber
            val hiddenCount = hiddenWordsPerAyah[key] ?: 0
            val ratio = if (totalWords > 0) hiddenCount.toFloat() / totalWords else 0f

            progressRepository.markAyahCompleted(
                surahNumber = surahNumber,
                ayahNumber = ayahNumber,
                accuracy = 1f,
                timeMs = durationMs,
                mistakes = 0,
                hintsUsed = false,
                hiddenWordRatio = ratio
            )

            val pointsResult = pointsManager.onAyahComplete(
                wordPointsSum = wordPointsSum,
                isPerfect = true,
                durationMs = durationMs,
                isLastAyah = false,
                totalWordsInAyah = totalWords,
                timeMs = durationMs
            )

            if (pointsResult?.didLevelUp == true) {
                Log.d(TAG, "LEVEL UP! ${pointsResult.levelBefore} → ${pointsResult.levelAfter}")
            }

            topBarStateProvider.onAyahCompleted()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to mark ayah complete: $surahNumber:$ayahNumber", e)
        }
    }

    private fun onPageComplete() {
        stopListening()

        // Auto-advance to next page after delay
        autoAdvanceJob = viewModelScope.launch {
            delay(2000)
            val current = _uiState.value.pageNumber
            val total = _uiState.value.totalPages
            if (current < total) {
                loadPage(current + 1)
            }
        }
    }

    // ═══════════════════════════════════════════════════════
    // DISPLAY CONTROLS
    // ═══════════════════════════════════════════════════════

    fun increaseFontSize() {
        _uiState.update { it.copy(fontSizeSp = (it.fontSizeSp + 2f).coerceAtMost(42f)) }
    }

    fun decreaseFontSize() {
        _uiState.update { it.copy(fontSizeSp = (it.fontSizeSp - 2f).coerceAtLeast(18f)) }
    }

    fun resetPage() {
        stopListening()
        loadPage(_uiState.value.pageNumber)
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }

    override fun onCleared() {
        super.onCleared()
        speechRecognizer.stopListening()
        autoAdvanceJob?.cancel()
        // Flush any pending leaderboard data before ViewModel is destroyed
        viewModelScope.launch(kotlinx.coroutines.NonCancellable) {
            pointsManager.flushLeaderboard()
        }
    }
}
