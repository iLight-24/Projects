package com.hifzpath.feature.azkar

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import com.hifzpath.gamification.TopBarStateProvider
import javax.inject.Inject

/**
 * Parsed azkar entry from the DB table export format.
 * azkar.json rows: [category, zekr, description, count, reference, search]
 */
data class ParsedZikr(
    val category: String,
    val text: String,
    val description: String,
    val count: Int,
    val reference: String
)

data class ZikrUiState(
    val id: Int,
    val text: String,
    val category: String,
    val repeat: Int,
    val currentCount: Int = 0,
    val isComplete: Boolean = false
)

data class AzkarUiState(
    val azkar: List<ZikrUiState> = emptyList(),
    val totalCompleted: Int = 0,
    val isLoading: Boolean = true
)

@HiltViewModel
class AzkarViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val topBarStateProvider: TopBarStateProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(AzkarUiState())
    val uiState: StateFlow<AzkarUiState> = _uiState.asStateFlow()

    init {
        topBarStateProvider.initialize()
        loadAzkar()
    }

    private fun loadAzkar() {
        viewModelScope.launch {
            try {
                val jsonText = context.assets.open("azkar.json")
                    .bufferedReader()
                    .use { it.readText() }
                val jsonParser = Json { ignoreUnknownKeys = true }
                val rootObject = jsonParser.parseToJsonElement(jsonText).jsonObject
                val rows = rootObject["rows"]?.jsonArray ?: JsonArray(emptyList())

                // Each row: [category, zekr, description, count, reference, search]
                val items = rows.mapIndexed { idx, row ->
                    val arr = row.jsonArray
                    val category = arr.getOrNull(0)?.jsonPrimitive?.content ?: ""
                    val text = arr.getOrNull(1)?.jsonPrimitive?.content ?: ""
                    val count = try {
                        arr.getOrNull(3)?.jsonPrimitive?.int ?: 1
                    } catch (_: Exception) { 1 }

                    ZikrUiState(
                        id = idx + 1,
                        text = text,
                        category = category,
                        repeat = count.coerceAtLeast(1)
                    )
                }
                _uiState.value = AzkarUiState(azkar = items, isLoading = false)
            } catch (e: Exception) {
                // Fallback: provide basic morning/evening azkar
                _uiState.value = AzkarUiState(
                    azkar = getDefaultAzkar(),
                    isLoading = false
                )
            }
        }
    }

    fun incrementZikr(id: Int) {
        _uiState.update { state ->
            val updated = state.azkar.map { zikr ->
                if (zikr.id == id && !zikr.isComplete) {
                    val newCount = zikr.currentCount + 1
                    zikr.copy(
                        currentCount = newCount,
                        isComplete = newCount >= zikr.repeat
                    )
                } else zikr
            }
            state.copy(
                azkar = updated,
                totalCompleted = updated.count { it.isComplete }
            )
        }
    }

    private fun getDefaultAzkar(): List<ZikrUiState> = listOf(
        ZikrUiState(1, "سبحان الله", "تسبيح", 33),
        ZikrUiState(2, "الحمد لله", "تحميد", 33),
        ZikrUiState(3, "الله أكبر", "تكبير", 34),
        ZikrUiState(4, "لا إله إلا الله وحده لا شريك له", "تهليل", 10),
        ZikrUiState(5, "أستغفر الله", "استغفار", 100),
        ZikrUiState(6, "اللهم صل على محمد", "صلاة على النبي", 10)
    )
}
