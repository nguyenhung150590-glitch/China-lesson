package com.hskflashcard.ui.navigation

import android.net.Uri

sealed class Screen(val route: String) {
    data object Home : Screen("home")

    data object Dictionary : Screen("dictionary")

    data object Settings : Screen("settings")

    data object StarredFlashcard : Screen("flashcard/starred")

    data object DueFlashcard : Screen("flashcard/due")

    data object StarredQuiz : Screen("quiz/starred")

    data object LessonDetail : Screen("lesson/{$ARG_LESSON_ID}") {
        fun createRoute(lessonId: String): String = "lesson/${Uri.encode(lessonId)}"
    }

    data object Flashcard : Screen("lesson/{$ARG_LESSON_ID}/flashcard") {
        fun createRoute(lessonId: String): String = "lesson/${Uri.encode(lessonId)}/flashcard"
    }

    data object Grammar : Screen("lesson/{$ARG_LESSON_ID}/grammar") {
        fun createRoute(lessonId: String): String = "lesson/${Uri.encode(lessonId)}/grammar"
    }

    data object SentenceExercise : Screen("lesson/{$ARG_LESSON_ID}/exercise") {
        fun createRoute(lessonId: String): String = "lesson/${Uri.encode(lessonId)}/exercise"
    }

    data object LessonQuiz : Screen("lesson/{$ARG_LESSON_ID}/quiz") {
        fun createRoute(lessonId: String): String = "lesson/${Uri.encode(lessonId)}/quiz"
    }

    companion object {
        const val ARG_LESSON_ID = "lessonId"
    }
}
