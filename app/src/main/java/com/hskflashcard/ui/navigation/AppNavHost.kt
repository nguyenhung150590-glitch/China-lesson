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
import com.hskflashcard.ui.settings.SettingsScreen
import com.hskflashcard.ui.settings.SettingsViewModel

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
