package com.hskflashcard.ui.quiz

import com.hskflashcard.data.model.VocabWord
import com.hskflashcard.ui.dictionary.SearchNormalizer
import java.util.Locale
import kotlin.random.Random

object QuizGenerator {
    const val MIN_WORDS_FOR_QUIZ = 4
    const val OPTIONS_PER_QUESTION = 4
    const val DEFAULT_MAX_QUESTIONS = 10

    private val WHITESPACE_REGEX = Regex("\\s+")

    fun generateQuestions(
        primaryWords: List<VocabWord>,
        allCourseWords: List<VocabWord>,
        mode: QuizMode,
        maxQuestions: Int = DEFAULT_MAX_QUESTIONS,
        random: Random = Random.Default,
    ): List<QuizQuestion> {
        val uniquePrimary = primaryWords.distinctBy { it.id }
        if (uniquePrimary.size < MIN_WORDS_FOR_QUIZ || maxQuestions <= 0) {
            return emptyList()
        }

        val primaryIds = uniquePrimary.map { it.id }.toSet()
        val outsideCourseWords = allCourseWords
            .distinctBy { it.id }
            .filterNot { it.id in primaryIds }

        val questionCount = minOf(uniquePrimary.size, maxQuestions)
        val targets = uniquePrimary.shuffled(random).take(questionCount)

        return targets.map { target ->
            val distractors = pickDistractors(
                target = target,
                primaryPool = uniquePrimary,
                fallbackPool = outsideCourseWords,
                mode = mode,
                needed = OPTIONS_PER_QUESTION - 1,
                random = random,
            )
            val options = (listOf(QuizOption(target, isCorrect = true)) +
                distractors.map { QuizOption(it, isCorrect = false) })
                .shuffled(random)

            QuizQuestion(
                targetWord = target,
                mode = mode,
                options = options,
            )
        }
    }

    private fun pickDistractors(
        target: VocabWord,
        primaryPool: List<VocabWord>,
        fallbackPool: List<VocabWord>,
        mode: QuizMode,
        needed: Int,
        random: Random,
    ): List<VocabWord> {
        val shuffledPrimary = primaryPool.filterNot { it.id == target.id }.shuffled(random)
        val shuffledFallback = fallbackPool.filterNot { it.id == target.id }.shuffled(random)
        val orderedCandidates = shuffledPrimary + shuffledFallback

        val targetDisplayKey = displayKey(target, mode)
        val targetMeaningKey = SearchNormalizer.normalize(target.meaningVi)
        val targetPinyinKey = pinyinWithToneKey(target.pinyin)

        val chosen = mutableListOf<VocabWord>()
        val usedIds = mutableSetOf(target.id)
        val usedDisplayKeys = mutableSetOf(targetDisplayKey)

        // Pass 1: Strict — distinct displayed text, no homophone pinyin in LISTEN_TO_VI,
        // and no synonymous meaningVi in VI_TO_HANZI (e.g., 看到/看见, 听到/听见).
        for (candidate in orderedCandidates) {
            if (chosen.size >= needed) break
            if (candidate.id in usedIds) continue

            val candidateDisplay = displayKey(candidate, mode)
            if (candidateDisplay in usedDisplayKeys) continue

            if (mode == QuizMode.LISTEN_TO_VI &&
                pinyinWithToneKey(candidate.pinyin) == targetPinyinKey
            ) {
                continue
            }

            if (mode == QuizMode.VI_TO_HANZI &&
                SearchNormalizer.normalize(candidate.meaningVi) == targetMeaningKey
            ) {
                continue
            }

            chosen += candidate
            usedIds += candidate.id
            usedDisplayKeys += candidateDisplay
        }

        // Pass 2: Relaxed — distinct displayed text only.
        if (chosen.size < needed) {
            for (candidate in orderedCandidates) {
                if (chosen.size >= needed) break
                if (candidate.id in usedIds) continue

                val candidateDisplay = displayKey(candidate, mode)
                if (candidateDisplay in usedDisplayKeys) continue

                chosen += candidate
                usedIds += candidate.id
                usedDisplayKeys += candidateDisplay
            }
        }

        // Pass 3: Safe fallback — any unused word ID so tiny degenerate pools never loop forever.
        if (chosen.size < needed) {
            for (candidate in orderedCandidates) {
                if (chosen.size >= needed) break
                if (candidate.id in usedIds) continue

                chosen += candidate
                usedIds += candidate.id
            }
        }

        return chosen
    }

    internal fun displayKey(word: VocabWord, mode: QuizMode): String = when (mode) {
        QuizMode.LISTEN_TO_VI,
        QuizMode.HANZI_TO_VI,
        -> SearchNormalizer.normalize(word.meaningVi)

        QuizMode.VI_TO_HANZI -> word.hanzi.trim()
    }

    internal fun pinyinWithToneKey(pinyin: String): String =
        pinyin.trim().lowercase(Locale.ROOT).replace(WHITESPACE_REGEX, "")
}
