package com.hskflashcard.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hskflashcard.audio.ChineseTtsHelper
import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.data.local.CourseAssetDataSource
import com.hskflashcard.data.local.ProgressDataStore
import com.hskflashcard.data.local.progressPreferencesDataStore
import com.hskflashcard.data.repository.CourseRepository
import com.hskflashcard.data.repository.DefaultCourseRepository
import com.hskflashcard.ui.exercise.SentenceExerciseViewModel
import com.hskflashcard.ui.flashcard.FlashcardViewModel
import com.hskflashcard.ui.grammar.GrammarViewModel
import com.hskflashcard.ui.home.HomeViewModel
import com.hskflashcard.ui.lesson.LessonDetailViewModel

interface AppContainer {
    val courseRepository: CourseRepository
    val ttsSpeaker: TtsSpeaker

    fun homeViewModelFactory(): ViewModelProvider.Factory

    fun lessonDetailViewModelFactory(lessonId: String): ViewModelProvider.Factory

    fun flashcardViewModelFactory(lessonId: String): ViewModelProvider.Factory

    fun grammarViewModelFactory(lessonId: String): ViewModelProvider.Factory

    fun sentenceExerciseViewModelFactory(lessonId: String): ViewModelProvider.Factory
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    override val courseRepository: CourseRepository by lazy {
        DefaultCourseRepository(
            courseDataSource = CourseAssetDataSource(appContext),
            progressStorage = ProgressDataStore(appContext.progressPreferencesDataStore),
        )
    }

    override val ttsSpeaker: TtsSpeaker by lazy {
        ChineseTtsHelper(appContext)
    }

    override fun homeViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            HomeViewModel(courseRepository = courseRepository)
        }
    }

    override fun lessonDetailViewModelFactory(lessonId: String): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                LessonDetailViewModel(
                    lessonId = lessonId,
                    courseRepository = courseRepository,
                )
            }
        }

    override fun flashcardViewModelFactory(lessonId: String): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                FlashcardViewModel(
                    lessonId = lessonId,
                    courseRepository = courseRepository,
                    ttsSpeaker = ttsSpeaker,
                )
            }
        }

    override fun grammarViewModelFactory(lessonId: String): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                GrammarViewModel(
                    lessonId = lessonId,
                    courseRepository = courseRepository,
                    ttsSpeaker = ttsSpeaker,
                )
            }
        }

    override fun sentenceExerciseViewModelFactory(lessonId: String): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                SentenceExerciseViewModel(
                    lessonId = lessonId,
                    courseRepository = courseRepository,
                    ttsSpeaker = ttsSpeaker,
                )
            }
        }
}
