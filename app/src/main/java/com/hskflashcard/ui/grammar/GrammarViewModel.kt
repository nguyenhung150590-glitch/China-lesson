package com.hskflashcard.ui.grammar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.data.repository.CourseRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GrammarViewModel(
    private val lessonId: String,
    private val courseRepository: CourseRepository,
    private val ttsSpeaker: TtsSpeaker,
) : ViewModel() {

    private val expandedIds = MutableStateFlow<Set<String>>(emptySet())

    private val _uiState = MutableStateFlow(
        GrammarUiState(
            lessonId = lessonId,
            ttsStatus = ttsSpeaker.status.value,
        ),
    )
    val uiState: StateFlow<GrammarUiState> = _uiState.asStateFlow()

    init {
        observeTtsStatus()
        loadLessonAndObserve()
    }

    private fun observeTtsStatus() {
        viewModelScope.launch {
            ttsSpeaker.status.collect { status ->
                _uiState.update { it.copy(ttsStatus = status) }
            }
        }
    }

    private fun loadLessonAndObserve() {
        viewModelScope.launch {
            try {
                val lesson = courseRepository.getLessonById(lessonId)
                if (lesson == null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isNotFound = true,
                        )
                    }
                    return@launch
                }

                expandedIds.value = lesson.grammars.firstOrNull()?.let { setOf(it.id) }.orEmpty()

                combine(
                    courseRepository.progress,
                    expandedIds,
                ) { progress, expanded ->
                    val items = lesson.grammars.map { grammar ->
                        GrammarItemUiState(
                            grammar = grammar,
                            isUnderstood = grammar.id in progress.understoodGrammarIds,
                            isExpanded = grammar.id in expanded,
                        )
                    }
                    items
                }.collect { items ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            lessonId = lesson.id,
                            lessonNumber = lesson.lessonNumber,
                            lessonTitleHanzi = lesson.titleHanzi,
                            items = items,
                            understoodCount = items.count { it.isUnderstood },
                            totalCount = items.size,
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
                        errorMessage = e.message ?: "Không thể tải ngữ pháp của bài học.",
                    )
                }
            }
        }
    }

    fun toggleExpanded(grammarId: String) {
        expandedIds.update { current ->
            if (grammarId in current) current - grammarId else current + grammarId
        }
    }

    fun toggleGrammarUnderstood(grammarId: String) {
        val current = _uiState.value.items.firstOrNull { it.grammar.id == grammarId }?.isUnderstood ?: return
        setGrammarUnderstood(grammarId, !current)
    }

    fun setGrammarUnderstood(grammarId: String, understood: Boolean) {
        val wasUnderstood = _uiState.value.items
            .firstOrNull { it.grammar.id == grammarId }
            ?.isUnderstood == true
        viewModelScope.launch {
            courseRepository.setGrammarUnderstood(grammarId, understood)
            if (understood && !wasUnderstood) {
                courseRepository.recordStudyActivity()
            }
        }
    }

    fun speakExample(hanzi: String) {
        ttsSpeaker.speakNormal(hanzi)
    }

    fun speakExampleSlow(hanzi: String) {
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
