package com.hskflashcard.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hskflashcard.audio.ChineseTtsHelper
import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.data.local.ColoringAssetDataSource
import com.hskflashcard.data.local.CourseAssetDataSource
import com.hskflashcard.data.local.ProgressDataStore
import com.hskflashcard.data.local.RadicalAssetDataSource
import com.hskflashcard.data.local.progressPreferencesDataStore
import com.hskflashcard.data.repository.CourseRepository
import com.hskflashcard.data.repository.DefaultCourseRepository
import com.hskflashcard.ui.coloring.ColoringCanvasViewModel
import com.hskflashcard.ui.coloring.ColoringGalleryViewModel
import com.hskflashcard.ui.dictionary.DictionaryViewModel
import com.hskflashcard.ui.exercise.SentenceExerciseViewModel
import com.hskflashcard.ui.flashcard.FlashcardDeckSource
import com.hskflashcard.ui.flashcard.FlashcardViewModel
import com.hskflashcard.ui.grammar.GrammarViewModel
import com.hskflashcard.ui.home.HomeViewModel
import com.hskflashcard.ui.lesson.LessonDetailViewModel
import com.hskflashcard.ui.quiz.QuizScope
import com.hskflashcard.ui.quiz.QuizViewModel
import com.hskflashcard.ui.radicals.RadicalsViewModel
import com.hskflashcard.ui.settings.SettingsViewModel
import com.hskflashcard.ui.writing.WritingPadViewModel
import com.hskflashcard.ui.writing.WritingTarget
import com.hskflashcard.widget.FlashcardWidgetUpdater

interface AppContainer {
    val courseRepository: CourseRepository
    val ttsSpeaker: TtsSpeaker

    fun homeViewModelFactory(): ViewModelProvider.Factory

    fun dictionaryViewModelFactory(): ViewModelProvider.Factory

    fun settingsViewModelFactory(): ViewModelProvider.Factory

    fun radicalsViewModelFactory(): ViewModelProvider.Factory

    fun coloringGalleryViewModelFactory(): ViewModelProvider.Factory

    fun coloringCanvasViewModelFactory(artworkId: String): ViewModelProvider.Factory

    fun writingPadViewModelFactory(target: WritingTarget): ViewModelProvider.Factory

    fun lessonDetailViewModelFactory(lessonId: String): ViewModelProvider.Factory

    fun flashcardViewModelFactory(lessonId: String): ViewModelProvider.Factory

    fun starredFlashcardViewModelFactory(): ViewModelProvider.Factory

    fun dueFlashcardViewModelFactory(): ViewModelProvider.Factory

    fun grammarViewModelFactory(lessonId: String): ViewModelProvider.Factory

    fun sentenceExerciseViewModelFactory(lessonId: String): ViewModelProvider.Factory

    fun lessonQuizViewModelFactory(lessonId: String): ViewModelProvider.Factory

    fun starredQuizViewModelFactory(): ViewModelProvider.Factory
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    override val courseRepository: CourseRepository by lazy {
        DefaultCourseRepository(
            courseDataSource = CourseAssetDataSource(appContext),
            progressStorage = ProgressDataStore(appContext.progressPreferencesDataStore),
            radicalDataSource = RadicalAssetDataSource(appContext),
            coloringDataSource = ColoringAssetDataSource(appContext),
            onProgressDataChanged = { FlashcardWidgetUpdater.requestUpdate(appContext) },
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

    override fun dictionaryViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            DictionaryViewModel(
                courseRepository = courseRepository,
                ttsSpeaker = ttsSpeaker,
            )
        }
    }

    override fun settingsViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            SettingsViewModel(
                courseRepository = courseRepository,
                ttsSpeaker = ttsSpeaker,
            )
        }
    }

    override fun radicalsViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            RadicalsViewModel(
                courseRepository = courseRepository,
                ttsSpeaker = ttsSpeaker,
            )
        }
    }

    override fun coloringGalleryViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            ColoringGalleryViewModel(courseRepository = courseRepository)
        }
    }

    override fun coloringCanvasViewModelFactory(artworkId: String): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                ColoringCanvasViewModel(
                    artworkId = artworkId,
                    courseRepository = courseRepository,
                    ttsSpeaker = ttsSpeaker,
                )
            }
        }

    override fun writingPadViewModelFactory(target: WritingTarget): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                WritingPadViewModel(
                    target = target,
                    courseRepository = courseRepository,
                    ttsSpeaker = ttsSpeaker,
                )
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
                    deckSource = FlashcardDeckSource.Lesson(lessonId),
                    courseRepository = courseRepository,
                    ttsSpeaker = ttsSpeaker,
                )
            }
        }

    override fun starredFlashcardViewModelFactory(): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                FlashcardViewModel(
                    deckSource = FlashcardDeckSource.Starred,
                    courseRepository = courseRepository,
                    ttsSpeaker = ttsSpeaker,
                )
            }
        }

    override fun dueFlashcardViewModelFactory(): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                FlashcardViewModel(
                    deckSource = FlashcardDeckSource.Due,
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

    override fun lessonQuizViewModelFactory(lessonId: String): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                QuizViewModel(
                    scope = QuizScope.Lesson(lessonId),
                    courseRepository = courseRepository,
                    ttsSpeaker = ttsSpeaker,
                )
            }
        }

    override fun starredQuizViewModelFactory(): ViewModelProvider.Factory =
        viewModelFactory {
            initializer {
                QuizViewModel(
                    scope = QuizScope.Starred,
                    courseRepository = courseRepository,
                    ttsSpeaker = ttsSpeaker,
                )
            }
        }
}
