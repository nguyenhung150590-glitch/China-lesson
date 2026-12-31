package com.hskflashcard.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hskflashcard.di.AppContainer
import com.hskflashcard.ui.coloring.ColoringCanvasScreen
import com.hskflashcard.ui.coloring.ColoringCanvasViewModel
import com.hskflashcard.ui.coloring.ColoringGalleryScreen
import com.hskflashcard.ui.coloring.ColoringGalleryViewModel
import com.hskflashcard.ui.dictionary.DictionaryScreen
import com.hskflashcard.ui.dictionary.DictionaryViewModel
import com.hskflashcard.ui.exercise.SentenceExerciseScreen
import com.hskflashcard.ui.exercise.SentenceExerciseViewModel
import com.hskflashcard.ui.flashcard.FlashcardScreen
import com.hskflashcard.ui.flashcard.FlashcardViewModel
import com.hskflashcard.ui.grammar.GrammarScreen
import com.hskflashcard.ui.grammar.GrammarViewModel
import com.hskflashcard.ui.home.HomeScreen
import com.hskflashcard.ui.home.HomeViewModel
import com.hskflashcard.ui.lesson.LessonDetailScreen
import com.hskflashcard.ui.lesson.LessonDetailViewModel
import com.hskflashcard.ui.quiz.QuizScreen
import com.hskflashcard.ui.quiz.QuizViewModel
import com.hskflashcard.ui.radicals.RadicalsScreen
import com.hskflashcard.ui.radicals.RadicalsViewModel
import com.hskflashcard.ui.settings.SettingsScreen
import com.hskflashcard.ui.settings.SettingsViewModel
import com.hskflashcard.ui.writing.WritingPadScreen
import com.hskflashcard.ui.writing.WritingPadViewModel
import com.hskflashcard.ui.writing.WritingTarget

@Composable
fun AppNavHost(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route,
        modifier = modifier,
    ) {
        composable(route = Screen.Home.route) {
            val viewModel: HomeViewModel = viewModel(
                factory = appContainer.homeViewModelFactory(),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            HomeScreen(
                uiState = uiState,
                onSelectLevel = viewModel::selectLevel,
                onLessonClick = { lessonId ->
                    navController.navigate(Screen.LessonDetail.createRoute(lessonId))
                },
                onOpenDictionary = {
                    navController.navigate(Screen.Dictionary.route)
                },
                onOpenSettings = {
                    navController.navigate(Screen.Settings.route)
                },
                onOpenDueFlashcards = {
                    navController.navigate(Screen.DueFlashcard.route)
                },
                onOpenStarredFlashcards = {
                    navController.navigate(Screen.StarredFlashcard.route)
                },
                onOpenRadicals = {
                    navController.navigate(Screen.Radicals.route)
                },
                onOpenColoringGallery = {
                    navController.navigate(Screen.ColoringGallery.route)
                },
                onRefreshDate = viewModel::refreshDate,
            )
        }

        composable(route = Screen.Settings.route) {
            val viewModel: SettingsViewModel = viewModel(
                factory = appContainer.settingsViewModelFactory(),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            SettingsScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onSuggestedBackupFileName = viewModel::suggestedBackupFileName,
                onExportBackup = viewModel::exportBackup,
                onImportBackup = viewModel::importBackup,
                onConfirmRestore = viewModel::confirmRestore,
                onDismissRestorePreview = viewModel::dismissRestorePreview,
                onResetProgress = viewModel::resetProgress,
                onSnackbarShown = viewModel::onSnackbarShown,
            )
        }

        composable(route = Screen.Radicals.route) {
            val viewModel: RadicalsViewModel = viewModel(
                factory = appContainer.radicalsViewModelFactory(),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            RadicalsScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onQueryChange = viewModel::onQueryChange,
                onClearQuery = viewModel::clearQuery,
                onStrokeCountFilterChange = viewModel::onStrokeCountFilterChange,
                onSpeakRadicalNormal = viewModel::speakRadicalNormal,
                onSpeakRadicalSlow = viewModel::speakRadicalSlow,
                onSpeakTextNormal = viewModel::speakTextNormal,
                onPracticeWriting = { item ->
                    navController.navigate(
                        Screen.WritingPad.createRoute(
                            WritingTarget(
                                hanzi = item.practiceHanzi(),
                                pinyin = item.pinyin,
                                hanViet = item.hanViet,
                                meaningVi = "${item.nameVi} — ${item.meaningVi}",
                                strokeCount = item.strokeCount,
                                ttsText = item.ttsText(),
                            ),
                        ),
                    )
                },
            )
        }

        composable(route = Screen.ColoringGallery.route) {
            val viewModel: ColoringGalleryViewModel = viewModel(
                factory = appContainer.coloringGalleryViewModelFactory(),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            ColoringGalleryScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onOpenArtwork = { artworkId ->
                    navController.navigate(Screen.ColoringCanvas.createRoute(artworkId))
                },
                onRefreshDate = viewModel::refreshDate,
            )
        }

        composable(
            route = Screen.ColoringCanvas.route,
            arguments = listOf(navArgument(Screen.ARG_ARTWORK_ID) { type = NavType.StringType }),
        ) { backStackEntry ->
            val artworkId = backStackEntry.arguments?.getString(Screen.ARG_ARTWORK_ID).orEmpty()
            val viewModel: ColoringCanvasViewModel = viewModel(
                key = "coloring_$artworkId",
                factory = appContainer.coloringCanvasViewModelFactory(artworkId),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            ColoringCanvasScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onSelectPlayMode = viewModel::selectPlayMode,
                onToggleSound = viewModel::toggleSoundEnabled,
                onToggleHighlightActive = viewModel::toggleHighlightActiveRegions,
                onToggleGlideFill = viewModel::toggleGlideFill,
                onSelectColor = viewModel::selectColor,
                onRegionInteracted = viewModel::onRegionInteracted,
                onRequestHint = viewModel::requestHint,
                onClearHintTarget = viewModel::clearHintTarget,
                onDismissWrongTapPill = viewModel::dismissWrongTapPill,
                onSpeakNormal = viewModel::speakTextNormal,
                onSpeakSlow = viewModel::speakTextSlow,
                onResetArtwork = viewModel::resetArtwork,
            )
        }

        composable(
            route = Screen.WritingPad.route,
            arguments = listOf(
                navArgument(Screen.ARG_HANZI) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(Screen.ARG_PINYIN) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(Screen.ARG_HAN_VIET) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(Screen.ARG_MEANING_VI) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
                navArgument(Screen.ARG_STROKE_COUNT) {
                    type = NavType.IntType
                    defaultValue = -1
                },
                navArgument(Screen.ARG_TTS_TEXT) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { backStackEntry ->
            val args = backStackEntry.arguments
            val hanzi = args?.getString(Screen.ARG_HANZI).orEmpty()
            val pinyin = args?.getString(Screen.ARG_PINYIN).orEmpty()
            val hanViet = args?.getString(Screen.ARG_HAN_VIET)?.takeIf { it.isNotBlank() }
            val meaningVi = args?.getString(Screen.ARG_MEANING_VI).orEmpty()
            val strokeCount = args?.getInt(Screen.ARG_STROKE_COUNT, -1)?.takeIf { it > 0 }
            val ttsText = args?.getString(Screen.ARG_TTS_TEXT)?.takeIf { it.isNotBlank() } ?: hanzi

            val target = WritingTarget(
                hanzi = hanzi,
                pinyin = pinyin,
                hanViet = hanViet,
                meaningVi = meaningVi,
                strokeCount = strokeCount,
                ttsText = ttsText,
            )
            val viewModel: WritingPadViewModel = viewModel(
                key = "writing_${backStackEntry.id}",
                factory = appContainer.writingPadViewModelFactory(target),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            WritingPadScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onSelectCharacter = viewModel::selectCharacter,
                onStrokeCommitted = viewModel::commitStroke,
                onEraseAt = viewModel::eraseAt,
                onUndo = viewModel::undo,
                onClear = viewModel::clearCurrentCharacter,
                onToggleGuide = viewModel::toggleGuide,
                onToggleBrushMode = viewModel::toggleBrushMode,
                onSetStylusOnlyMode = viewModel::setStylusOnlyMode,
                onSetInkColor = viewModel::setInkColor,
                onStylusDetected = viewModel::onStylusDetected,
                onAcceptStylusOnlySuggestion = viewModel::acceptStylusOnlySuggestion,
                onDismissStylusOnlySuggestion = viewModel::dismissStylusOnlySuggestion,
                onSpeakNormal = viewModel::speakWordNormal,
                onSpeakSlow = viewModel::speakWordSlow,
            )
        }

        composable(route = Screen.Dictionary.route) {
            val viewModel: DictionaryViewModel = viewModel(
                factory = appContainer.dictionaryViewModelFactory(),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            DictionaryScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onQueryChange = viewModel::onQueryChange,
                onClearQuery = viewModel::clearQuery,
                onFilterChange = viewModel::onFilterChange,
                onLevelFilterChange = viewModel::onLevelFilterChange,
                onToggleStarred = viewModel::toggleStarred,
                onSpeakNormal = viewModel::speakNormal,
                onSpeakSlow = viewModel::speakSlow,
                onOpenStarredFlashcards = {
                    navController.navigate(Screen.StarredFlashcard.route)
                },
                onOpenStarredQuiz = {
                    navController.navigate(Screen.StarredQuiz.route)
                },
            )
        }

        composable(route = Screen.StarredFlashcard.route) {
            val viewModel: FlashcardViewModel = viewModel(
                key = "flashcard_starred",
                factory = appContainer.starredFlashcardViewModelFactory(),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            FlashcardScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onToggleFlip = viewModel::toggleFlip,
                onToggleStar = viewModel::toggleCurrentCardStar,
                onRateCard = viewModel::onRateCard,
                onStartReviewAll = viewModel::startReviewAll,
                onSpeakWordNormal = viewModel::speakCurrentWordNormal,
                onSpeakWordSlow = viewModel::speakCurrentWordSlow,
                onSpeakExample = viewModel::speakCurrentExample,
                onOpenWriting = { word ->
                    navController.navigate(
                        Screen.WritingPad.createRoute(
                            WritingTarget(
                                hanzi = word.hanzi,
                                pinyin = word.pinyin,
                                hanViet = word.hanViet,
                                meaningVi = word.meaningVi,
                                strokeCount = word.strokeCount,
                                ttsText = word.hanzi,
                            ),
                        ),
                    )
                },
                onSetWritingStylusOnly = viewModel::setWritingStylusOnly,
                onToggleWritingBrushMode = viewModel::toggleWritingBrushMode,
            )
        }

        composable(route = Screen.DueFlashcard.route) {
            val viewModel: FlashcardViewModel = viewModel(
                key = "flashcard_due",
                factory = appContainer.dueFlashcardViewModelFactory(),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            FlashcardScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onToggleFlip = viewModel::toggleFlip,
                onToggleStar = viewModel::toggleCurrentCardStar,
                onRateCard = viewModel::onRateCard,
                onStartReviewAll = viewModel::startReviewAll,
                onSpeakWordNormal = viewModel::speakCurrentWordNormal,
                onSpeakWordSlow = viewModel::speakCurrentWordSlow,
                onSpeakExample = viewModel::speakCurrentExample,
                onOpenWriting = { word ->
                    navController.navigate(
                        Screen.WritingPad.createRoute(
                            WritingTarget(
                                hanzi = word.hanzi,
                                pinyin = word.pinyin,
                                hanViet = word.hanViet,
                                meaningVi = word.meaningVi,
                                strokeCount = word.strokeCount,
                                ttsText = word.hanzi,
                            ),
                        ),
                    )
                },
                onSetWritingStylusOnly = viewModel::setWritingStylusOnly,
                onToggleWritingBrushMode = viewModel::toggleWritingBrushMode,
            )
        }

        composable(route = Screen.StarredQuiz.route) {
            val viewModel: QuizViewModel = viewModel(
                key = "quiz_starred",
                factory = appContainer.starredQuizViewModelFactory(),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            QuizScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onSelectMode = viewModel::selectMode,
                onSelectOption = viewModel::selectOption,
                onNextQuestion = viewModel::nextQuestion,
                onRestartQuiz = viewModel::restartQuiz,
                onSpeakCurrentNormal = viewModel::speakCurrentWordNormal,
                onSpeakCurrentSlow = viewModel::speakCurrentWordSlow,
                onSpeakWordNormal = viewModel::speakWordNormal,
                onSpeakWordSlow = viewModel::speakWordSlow,
            )
        }

        composable(
            route = Screen.LessonDetail.route,
            arguments = listOf(navArgument(Screen.ARG_LESSON_ID) { type = NavType.StringType }),
        ) { backStackEntry ->
            val lessonId = backStackEntry.arguments?.getString(Screen.ARG_LESSON_ID).orEmpty()
            val viewModel: LessonDetailViewModel = viewModel(
                key = "lesson_detail_$lessonId",
                factory = appContainer.lessonDetailViewModelFactory(lessonId),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LessonDetailScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onOpenFlashcards = {
                    navController.navigate(Screen.Flashcard.createRoute(lessonId))
                },
                onOpenGrammar = {
                    navController.navigate(Screen.Grammar.createRoute(lessonId))
                },
                onOpenExercises = {
                    navController.navigate(Screen.SentenceExercise.createRoute(lessonId))
                },
                onOpenQuiz = {
                    navController.navigate(Screen.LessonQuiz.createRoute(lessonId))
                },
            )
        }

        composable(
            route = Screen.Flashcard.route,
            arguments = listOf(navArgument(Screen.ARG_LESSON_ID) { type = NavType.StringType }),
        ) { backStackEntry ->
            val lessonId = backStackEntry.arguments?.getString(Screen.ARG_LESSON_ID).orEmpty()
            val viewModel: FlashcardViewModel = viewModel(
                key = "flashcard_$lessonId",
                factory = appContainer.flashcardViewModelFactory(lessonId),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            FlashcardScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onToggleFlip = viewModel::toggleFlip,
                onToggleStar = viewModel::toggleCurrentCardStar,
                onRateCard = viewModel::onRateCard,
                onStartReviewAll = viewModel::startReviewAll,
                onSpeakWordNormal = viewModel::speakCurrentWordNormal,
                onSpeakWordSlow = viewModel::speakCurrentWordSlow,
                onSpeakExample = viewModel::speakCurrentExample,
                onOpenWriting = { word ->
                    navController.navigate(
                        Screen.WritingPad.createRoute(
                            WritingTarget(
                                hanzi = word.hanzi,
                                pinyin = word.pinyin,
                                hanViet = word.hanViet,
                                meaningVi = word.meaningVi,
                                strokeCount = word.strokeCount,
                                ttsText = word.hanzi,
                            ),
                        ),
                    )
                },
                onSetWritingStylusOnly = viewModel::setWritingStylusOnly,
                onToggleWritingBrushMode = viewModel::toggleWritingBrushMode,
            )
        }

        composable(
            route = Screen.Grammar.route,
            arguments = listOf(navArgument(Screen.ARG_LESSON_ID) { type = NavType.StringType }),
        ) { backStackEntry ->
            val lessonId = backStackEntry.arguments?.getString(Screen.ARG_LESSON_ID).orEmpty()
            val viewModel: GrammarViewModel = viewModel(
                key = "grammar_$lessonId",
                factory = appContainer.grammarViewModelFactory(lessonId),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            GrammarScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onToggleExpanded = viewModel::toggleExpanded,
                onToggleUnderstood = viewModel::toggleGrammarUnderstood,
                onSpeakExample = viewModel::speakExample,
                onSpeakExampleSlow = viewModel::speakExampleSlow,
            )
        }

        composable(
            route = Screen.SentenceExercise.route,
            arguments = listOf(navArgument(Screen.ARG_LESSON_ID) { type = NavType.StringType }),
        ) { backStackEntry ->
            val lessonId = backStackEntry.arguments?.getString(Screen.ARG_LESSON_ID).orEmpty()
            val viewModel: SentenceExerciseViewModel = viewModel(
                key = "exercise_$lessonId",
                factory = appContainer.sentenceExerciseViewModelFactory(lessonId),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            SentenceExerciseScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onSelectToken = viewModel::selectToken,
                onDeselectToken = viewModel::deselectToken,
                onCheckAnswer = viewModel::checkAnswer,
                onRetry = viewModel::retryCurrentExercise,
                onRevealAnswer = viewModel::revealAnswer,
                onNextExercise = viewModel::nextExercise,
                onRestartSession = viewModel::restartSession,
                onSpeakCorrectSentence = viewModel::speakCorrectSentence,
                onSpeakCorrectSentenceSlow = viewModel::speakCorrectSentenceSlow,
            )
        }

        composable(
            route = Screen.LessonQuiz.route,
            arguments = listOf(navArgument(Screen.ARG_LESSON_ID) { type = NavType.StringType }),
        ) { backStackEntry ->
            val lessonId = backStackEntry.arguments?.getString(Screen.ARG_LESSON_ID).orEmpty()
            val viewModel: QuizViewModel = viewModel(
                key = "quiz_$lessonId",
                factory = appContainer.lessonQuizViewModelFactory(lessonId),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            QuizScreen(
                uiState = uiState,
                onBackClick = { navController.popBackStack() },
                onSelectMode = viewModel::selectMode,
                onSelectOption = viewModel::selectOption,
                onNextQuestion = viewModel::nextQuestion,
                onRestartQuiz = viewModel::restartQuiz,
                onSpeakCurrentNormal = viewModel::speakCurrentWordNormal,
                onSpeakCurrentSlow = viewModel::speakCurrentWordSlow,
                onSpeakWordNormal = viewModel::speakWordNormal,
                onSpeakWordSlow = viewModel::speakWordSlow,
            )
        }
    }
}
