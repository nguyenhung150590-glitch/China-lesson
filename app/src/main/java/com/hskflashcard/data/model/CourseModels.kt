package com.hskflashcard.data.model

import kotlinx.serialization.Serializable

@Serializable
data class CourseData(
    val level: String,
    val version: String,
    val lessons: List<Lesson> = emptyList(),
)

@Serializable
data class Lesson(
    @Serializable(with = FlexibleIdSerializer::class)
    val id: String,
    val lessonNumber: Int,
    val titleHanzi: String,
    val titlePinyin: String,
    val titleVi: String,
    val vocabularies: List<VocabWord> = emptyList(),
    val grammars: List<GrammarPoint> = emptyList(),
    val sentenceExercises: List<SentenceExercise> = emptyList(),
)

@Serializable
data class VocabWord(
    @Serializable(with = FlexibleIdSerializer::class)
    val id: String,
    val hanzi: String,
    val hanViet: String? = null,
    val pinyin: String,
    val meaningVi: String,
    val exampleHanzi: String,
    val examplePinyin: String,
    val exampleVi: String,
    val strokeCount: Int? = null,
)

@Serializable
data class GrammarPoint(
    @Serializable(with = FlexibleIdSerializer::class)
    val id: String,
    val code: String,
    val titleHanzi: String,
    val titleVi: String,
    val formula: String,
    val meaning: String,
    val notes: String = "",
    val commonMistakes: List<GrammarMistake> = emptyList(),
    val examples: List<GrammarExample> = emptyList(),
)

@Serializable
data class GrammarMistake(
    val wrong: String,
    val right: String,
    val reason: String,
)

@Serializable
data class GrammarExample(
    val hanzi: String,
    val pinyin: String,
    val meaningVi: String,
)

@Serializable
data class SentenceExercise(
    @Serializable(with = FlexibleIdSerializer::class)
    val id: String,
    val correctTokens: List<String>,
    val correctSentence: String,
    val pinyin: String,
    val meaningVi: String,
)
