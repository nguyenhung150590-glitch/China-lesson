package com.hskflashcard.ui.dictionary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.data.model.VocabWord
import com.hskflashcard.data.repository.CourseRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class DictionaryViewModel(
    private val courseRepository: CourseRepository,
    private val ttsSpeaker: TtsSpeaker,
) : ViewModel() {

    private data class IndexedEntry(
        val word: VocabWord,
        val levelId: String,
        val levelTitle: String,
        val lessonId: String,
        val lessonNumber: Int,
        val lessonTitleHanzi: String,
        val normalizedPinyin: String,
        val compactPinyin: String,
        val compactPinyinV: String,
        val normalizedHanViet: String?,
        val normalizedMeaningVi: String,
    ) {
        fun matchesQuery(
            rawTrimmed: String,
            normalizedQuery: String,
            compactQuery: String,
        ): Boolean {
            if (rawTrimmed.isEmpty()) return true
            if (word.hanzi.contains(rawTrimmed, ignoreCase = true)) return true
            if (normalizedQuery.isNotEmpty() && normalizedPinyin.contains(normalizedQuery)) {
                return true
            }
            if (compactQuery.isNotEmpty() &&
                (compactPinyin.contains(compactQuery) || compactPinyinV.contains(compactQuery))
            ) {
                return true
            }
            if (normalizedQuery.isNotEmpty()) {
                if (normalizedHanViet?.contains(normalizedQuery) == true) return true
                if (normalizedMeaningVi.contains(normalizedQuery)) return true
            }
            return false
        }
    }

    private data class FilterSnapshot(
        val items: List<DictionaryWordItem>,
        val starredCount: Int,
        val query: String,
        val filter: DictionaryFilter,
        val selectedLevelFilterId: String?,
    )

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(DictionaryFilter.ALL)
    private val levelFilterFlow = MutableStateFlow<String?>(null)

    private val _uiState = MutableStateFlow(
        DictionaryUiState(ttsStatus = ttsSpeaker.status.value),
    )
    val uiState: StateFlow<DictionaryUiState> = _uiState.asStateFlow()

    init {
        observeTtsStatus()
        loadCourseAndObserve()
    }

    private fun observeTtsStatus() {
        viewModelScope.launch {
            ttsSpeaker.status.collect { status ->
                _uiState.update { it.copy(ttsStatus = status) }
            }
        }
    }

    private fun loadCourseAndObserve() {
        viewModelScope.launch {
            try {
                val availableLevels = courseRepository.getCourseLevels().filter { it.isAvailable }
                val loadedPairs = availableLevels.mapNotNull { level ->
                    courseRepository.getCourse(level.id)?.let { course -> level to course }
                }
                val loadedLevels = loadedPairs.map { it.first }
                val indexedEntries = loadedPairs.flatMap { (level, course) ->
                    course.lessons
                        .sortedBy { it.lessonNumber }
                        .flatMap { lesson ->
                            lesson.vocabularies.map { word ->
                                IndexedEntry(
                                    word = word,
                                    levelId = level.id,
                                    levelTitle = level.title,
                                    lessonId = lesson.id,
                                    lessonNumber = lesson.lessonNumber,
                                    lessonTitleHanzi = lesson.titleHanzi,
                                    normalizedPinyin = SearchNormalizer.normalize(word.pinyin),
                                    compactPinyin = SearchNormalizer.normalizeCompact(word.pinyin),
                                    compactPinyinV = SearchNormalizer.normalizePinyinVCompact(word.pinyin),
                                    normalizedHanViet = word.hanViet?.let(SearchNormalizer::normalize),
                                    normalizedMeaningVi = SearchNormalizer.normalize(word.meaningVi),
                                )
                            }
                        }
                }

                combine(
                    courseRepository.progress,
                    queryFlow,
                    filterFlow,
                    levelFilterFlow,
                ) { progress, query, filter, selectedLevelFilterId ->
                    val rawTrimmed = query.trim()
                    val normalizedQuery = SearchNormalizer.normalize(rawTrimmed)
                    val compactQuery = SearchNormalizer.normalizeCompact(rawTrimmed)

                    val starredCount = indexedEntries.count { it.word.id in progress.starredVocabIds }
                    val items = indexedEntries.mapNotNull { entry ->
                        val isStarred = entry.word.id in progress.starredVocabIds
                        if (filter == DictionaryFilter.STARRED_ONLY && !isStarred) {
                            return@mapNotNull null
                        }
                        if (selectedLevelFilterId != null && entry.levelId != selectedLevelFilterId) {
                            return@mapNotNull null
                        }
                        if (!entry.matchesQuery(rawTrimmed, normalizedQuery, compactQuery)) {
                            return@mapNotNull null
                        }
                        DictionaryWordItem(
                            word = entry.word,
                            levelId = entry.levelId,
                            levelTitle = entry.levelTitle,
                            lessonId = entry.lessonId,
                            lessonNumber = entry.lessonNumber,
                            lessonTitleHanzi = entry.lessonTitleHanzi,
                            isLearned = entry.word.id in progress.learnedVocabIds,
                            isStarred = isStarred,
                        )
                    }

                    FilterSnapshot(
                        items = items,
                        starredCount = starredCount,
                        query = query,
                        filter = filter,
                        selectedLevelFilterId = selectedLevelFilterId,
                    )
                }.collect { snapshot ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            query = snapshot.query,
                            filter = snapshot.filter,
                            availableLevels = loadedLevels,
                            selectedLevelFilterId = snapshot.selectedLevelFilterId,
                            items = snapshot.items,
                            totalWordsCount = indexedEntries.size,
                            starredCount = snapshot.starredCount,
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
                        errorMessage = e.message ?: "Không thể tải danh sách từ điển.",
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

    fun onFilterChange(newFilter: DictionaryFilter) {
        filterFlow.value = newFilter
    }

    fun onLevelFilterChange(levelId: String?) {
        levelFilterFlow.value = levelId
    }

    fun toggleStarred(vocabId: String) {
        viewModelScope.launch {
            courseRepository.toggleStarredVocab(vocabId)
        }
    }

    fun speakNormal(hanzi: String) {
        ttsSpeaker.speakNormal(hanzi)
    }

    fun speakSlow(hanzi: String) {
        ttsSpeaker.speakSlow(hanzi)
    }

    fun stopAudio() {
        ttsSpeaker.stop()
    }

    override fun onCleared() {
        ttsSpeaker.stop()
        super.onCleared()
    }
}
