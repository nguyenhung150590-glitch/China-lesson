package com.hskflashcard.ui.navigation

import android.net.Uri
import com.hskflashcard.ui.writing.WritingTarget

sealed class Screen(val route: String) {
    data object Home : Screen("home")

    data object Dictionary : Screen("dictionary")

    data object Settings : Screen("settings")

    data object Radicals : Screen("radicals")

    data object ColoringGallery : Screen("coloring")

    data object ColoringCanvas : Screen("coloring/{$ARG_ARTWORK_ID}") {
        fun createRoute(artworkId: String): String = "coloring/${Uri.encode(artworkId)}"
    }

    data object WritingPad : Screen(
        "writing?$ARG_HANZI={$ARG_HANZI}" +
            "&$ARG_PINYIN={$ARG_PINYIN}" +
            "&$ARG_HAN_VIET={$ARG_HAN_VIET}" +
            "&$ARG_MEANING_VI={$ARG_MEANING_VI}" +
            "&$ARG_STROKE_COUNT={$ARG_STROKE_COUNT}" +
            "&$ARG_TTS_TEXT={$ARG_TTS_TEXT}",
    ) {
        fun createRoute(target: WritingTarget): String {
            val hanzi = Uri.encode(target.hanzi)
            val pinyin = Uri.encode(target.pinyin)
            val hanViet = Uri.encode(target.hanViet.orEmpty())
            val meaningVi = Uri.encode(target.meaningVi)
            val strokeCount = target.strokeCount?.takeIf { it > 0 } ?: -1
            val ttsText = Uri.encode(target.ttsText.ifBlank { target.hanzi })
            return "writing?$ARG_HANZI=$hanzi" +
                "&$ARG_PINYIN=$pinyin" +
                "&$ARG_HAN_VIET=$hanViet" +
                "&$ARG_MEANING_VI=$meaningVi" +
                "&$ARG_STROKE_COUNT=$strokeCount" +
                "&$ARG_TTS_TEXT=$ttsText"
        }
    }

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
        const val ARG_ARTWORK_ID = "artworkId"
        const val ARG_HANZI = "hanzi"
        const val ARG_PINYIN = "pinyin"
        const val ARG_HAN_VIET = "hanViet"
        const val ARG_MEANING_VI = "meaningVi"
        const val ARG_STROKE_COUNT = "strokeCount"
        const val ARG_TTS_TEXT = "ttsText"
    }
}
