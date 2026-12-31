package com.hskflashcard.ui.radicals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.data.model.RadicalItem
import com.hskflashcard.data.repository.CourseRepository
import com.hskflashcard.ui.dictionary.SearchNormalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RadicalsViewModel(
    private val courseRepository: CourseRepository,
    private val ttsSpeaker: TtsSpeaker,
) : ViewModel() {

    private data class IndexedRadical(
        val item: RadicalItem,
        val normalizedPinyin: String,
        val compactPinyin: String,
        val compactPinyinV: String,
        val normalizedHanViet: String,
        val normalizedNameVi: String,
        val normalizedMeaningVi: String,
    ) {
        fun matchesQuery(
            rawTrimmed: String,
            normalizedQuery: String,
            compactQuery: String,
        ): Boolean {
            if (rawTrimmed.isEmpty()) return true
            if (item.radical.contains(rawTrimmed)) return true
            if (item.variant?.contains(rawTrimmed) == true) return true
            if (item.exampleChars.any { it.contains(rawTrimmed) }) return true
            if (normalizedQuery.isNotEmpty()) {
                if (normalizedPinyin.contains(normalizedQuery)) return true
                if (normalizedHanViet.contains(normalizedQuery)) return true
                if (normalizedNameVi.contains(normalizedQuery)) return true
                if (normalizedMeaningVi.contains(normalizedQuery)) return true
            }
            if (compactQuery.isNotEmpty() &&
                (compactPinyin.contains(compactQuery) || compactPinyinV.contains(compactQuery))
            ) {
                return true
            }
            return false
        }
    }

    private data class FilterSnapshot(
        val items: List<RadicalItem>,
        val query: String,
        val selectedStrokeCount: Int?,
    )

    private val queryFlow = MutableStateFlow("")
    private val strokeCountFilterFlow = MutableStateFlow<Int?>(null)

    private val _uiState = MutableStateFlow(
        RadicalsUiState(ttsStatus = ttsSpeaker.status.value),
    )
    val uiState: StateFlow<RadicalsUiState> = _uiState.asStateFlow()

    init {
        observeTtsStatus()
        loadRadicalsAndObserve()
    }

    private fun observeTtsStatus() {
        viewModelScope.launch {
            ttsSpeaker.status.collect { status ->
                _uiState.update { it.copy(ttsStatus = status) }
            }
        }
    }

    private fun loadRadicalsAndObserve() {
        viewModelScope.launch {
            try {
                val radicals = courseRepository.getRadicals()
                val strokeCounts = radicals.map { it.strokeCount }.distinct().sorted()
                val indexed = radicals.map { item ->
                    IndexedRadical(
                        item = item,
                        normalizedPinyin = SearchNormalizer.normalize(item.pinyin),
                        compactPinyin = SearchNormalizer.normalizeCompact(item.pinyin),
                        compactPinyinV = SearchNormalizer.normalizePinyinVCompact(item.pinyin),
                        normalizedHanViet = SearchNormalizer.normalize(item.hanViet),
                        normalizedNameVi = SearchNormalizer.normalize(item.nameVi),
                        normalizedMeaningVi = SearchNormalizer.normalize(item.meaningVi),
                    )
                }

                combine(queryFlow, strokeCountFilterFlow) { query, selectedStrokeCount ->
                    val rawTrimmed = query.trim()
                    val normalizedQuery = SearchNormalizer.normalize(rawTrimmed)
                    val compactQuery = SearchNormalizer.normalizeCompact(rawTrimmed)

                    val filtered = indexed.mapNotNull { entry ->
                        if (selectedStrokeCount != null && entry.item.strokeCount != selectedStrokeCount) {
                            return@mapNotNull null
                        }
                        if (!entry.matchesQuery(rawTrimmed, normalizedQuery, compactQuery)) {
                            return@mapNotNull null
                        }
                        entry.item
                    }

                    FilterSnapshot(
                        items = filtered,
                        query = query,
                        selectedStrokeCount = selectedStrokeCount,
                    )
                }.collect { snapshot ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            query = snapshot.query,
                            selectedStrokeCount = snapshot.selectedStrokeCount,
                            availableStrokeCounts = strokeCounts,
                            items = snapshot.items,
                            totalCount = radicals.size,
                            errorMessage = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Không thể tải danh sách bộ thủ.",
                    )
                }
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        queryFlow.value = newQuery
    }

    fun clearQuery() {
        queryFlow.value = ""
    }

    fun onStrokeCountFilterChange(strokeCount: Int?) {
        strokeCountFilterFlow.value = strokeCount
    }

    fun speakRadicalNormal(item: RadicalItem) {
        ttsSpeaker.speakNormal(item.ttsText())
    }

    fun speakRadicalSlow(item: RadicalItem) {
        ttsSpeaker.speakSlow(item.ttsText())
    }

    fun speakTextNormal(text: String) {
        if (text.isNotBlank()) {
            ttsSpeaker.speakNormal(text)
        }
    }

    override fun onCleared() {
        ttsSpeaker.stop()
        super.onCleared()
    }
}
