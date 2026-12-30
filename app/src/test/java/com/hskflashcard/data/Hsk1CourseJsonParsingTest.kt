package com.hskflashcard.data

import com.hskflashcard.data.local.CourseAssetDataSource
import java.io.File
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Hsk1CourseJsonParsingTest {

    private fun normalizeSentence(sentence: String): String =
        sentence
            .trim()
            .replace(Regex("\\s+"), "")
            .trimEnd('。', '？', '！', '.', '?', '!')

    @Test
    fun hsk1CourseAssetMatchesGeneralSchema() {
        val jsonFile = File("src/main/assets/hsk1_course.json")
        assertTrue("Expected asset file at ${jsonFile.absolutePath}", jsonFile.exists())

        val course = CourseAssetDataSource.parseCourse(jsonFile.readText())

        assertTrue("course.level should not be blank", course.level.isNotBlank())
        assertTrue("course.version should not be blank", course.version.isNotBlank())
        assertTrue("course.lessons should not be empty", course.lessons.isNotEmpty())

        val seenIds = mutableSetOf<String>()
        val seenLessonNumbers = mutableSetOf<Int>()

        course.lessons.forEach { lesson ->
            assertTrue("lesson id blank", lesson.id.isNotBlank())
            assertTrue("duplicate id: ${lesson.id}", seenIds.add(lesson.id))
            assertTrue("lessonNumber must be > 0 for ${lesson.id}", lesson.lessonNumber > 0)
            assertTrue(
                "duplicate lessonNumber: ${lesson.lessonNumber}",
                seenLessonNumbers.add(lesson.lessonNumber),
            )
            assertTrue("lesson titleHanzi blank for ${lesson.id}", lesson.titleHanzi.isNotBlank())
            assertTrue("lesson titlePinyin blank for ${lesson.id}", lesson.titlePinyin.isNotBlank())
            assertTrue("lesson titleVi blank for ${lesson.id}", lesson.titleVi.isNotBlank())

            lesson.vocabularies.forEach { word ->
                assertTrue("vocab id blank in ${lesson.id}", word.id.isNotBlank())
                assertTrue("duplicate id: ${word.id}", seenIds.add(word.id))
                assertTrue("hanzi blank for ${word.id}", word.hanzi.isNotBlank())
                assertTrue("pinyin blank for ${word.id}", word.pinyin.isNotBlank())
                assertTrue("meaningVi blank for ${word.id}", word.meaningVi.isNotBlank())
                assertTrue("exampleHanzi blank for ${word.id}", word.exampleHanzi.isNotBlank())
                assertTrue("examplePinyin blank for ${word.id}", word.examplePinyin.isNotBlank())
                assertTrue("exampleVi blank for ${word.id}", word.exampleVi.isNotBlank())
                if (word.hanViet != null) {
                    assertTrue(
                        "hanViet should not be blank when present for ${word.id}",
                        word.hanViet.isNotBlank(),
                    )
                }
            }

            lesson.grammars.forEach { grammar ->
                assertTrue("grammar id blank in ${lesson.id}", grammar.id.isNotBlank())
                assertTrue("duplicate id: ${grammar.id}", seenIds.add(grammar.id))
                assertTrue("code blank for ${grammar.id}", grammar.code.isNotBlank())
                assertTrue("titleHanzi blank for ${grammar.id}", grammar.titleHanzi.isNotBlank())
                assertTrue("titleVi blank for ${grammar.id}", grammar.titleVi.isNotBlank())
                assertTrue("formula blank for ${grammar.id}", grammar.formula.isNotBlank())
                assertTrue("meaning blank for ${grammar.id}", grammar.meaning.isNotBlank())

                grammar.commonMistakes.forEach { mistake ->
                    assertTrue("mistake wrong blank for ${grammar.id}", mistake.wrong.isNotBlank())
                    assertTrue("mistake right blank for ${grammar.id}", mistake.right.isNotBlank())
                    assertTrue("mistake reason blank for ${grammar.id}", mistake.reason.isNotBlank())
                }
                grammar.examples.forEach { example ->
                    assertTrue("example hanzi blank for ${grammar.id}", example.hanzi.isNotBlank())
                    assertTrue("example pinyin blank for ${grammar.id}", example.pinyin.isNotBlank())
                    assertTrue(
                        "example meaningVi blank for ${grammar.id}",
                        example.meaningVi.isNotBlank(),
                    )
                }
            }

            lesson.sentenceExercises.forEach { exercise ->
                assertTrue("exercise id blank in ${lesson.id}", exercise.id.isNotBlank())
                assertTrue("duplicate id: ${exercise.id}", seenIds.add(exercise.id))
                assertTrue(
                    "correctTokens empty for ${exercise.id}",
                    exercise.correctTokens.isNotEmpty(),
                )
                exercise.correctTokens.forEach { token ->
                    assertTrue("blank token in ${exercise.id}", token.isNotBlank())
                }
                assertTrue(
                    "correctSentence blank for ${exercise.id}",
                    exercise.correctSentence.isNotBlank(),
                )
                assertEquals(
                    "tokens mismatch correctSentence for ${exercise.id}",
                    normalizeSentence(exercise.correctSentence),
                    normalizeSentence(exercise.correctTokens.joinToString("")),
                )
                assertTrue("exercise pinyin blank for ${exercise.id}", exercise.pinyin.isNotBlank())
                assertTrue(
                    "exercise meaningVi blank for ${exercise.id}",
                    exercise.meaningVi.isNotBlank(),
                )
            }
        }
    }

    @Test
    fun parseCourseHandlesNullAndOmittedHanViet() {
        val json = """
            {
              "level": "HSK 1",
              "version": "HSK 3.0",
              "lessons": [
                {
                  "id": "lesson_test",
                  "lessonNumber": 1,
                  "titleHanzi": "你好",
                  "titlePinyin": "Nǐ hǎo",
                  "titleVi": "Xin chào",
                  "vocabularies": [
                    {
                      "id": "v1",
                      "hanzi": "吗",
                      "hanViet": null,
                      "pinyin": "ma",
                      "meaningVi": "Không?",
                      "exampleHanzi": "你是学生吗？",
                      "examplePinyin": "Nǐ shì xuésheng ma?",
                      "exampleVi": "Bạn là học sinh phải không?"
                    },
                    {
                      "id": "v2",
                      "hanzi": "呢",
                      "pinyin": "ne",
                      "meaningVi": "Còn ... thì sao?",
                      "exampleHanzi": "你呢？",
                      "examplePinyin": "Nǐ ne?",
                      "exampleVi": "Còn bạn thì sao?"
                    },
                    {
                      "id": "v3",
                      "hanzi": "我",
                      "hanViet": "Ngã",
                      "pinyin": "wǒ",
                      "meaningVi": "Tôi",
                      "exampleHanzi": "我是学生。",
                      "examplePinyin": "Wǒ shì xuésheng.",
                      "exampleVi": "Tôi là học sinh."
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val vocabularies = CourseAssetDataSource.parseCourse(json).lessons.single().vocabularies

        assertNull(vocabularies[0].hanViet)
        assertNull(vocabularies[1].hanViet)
        assertEquals("Ngã", vocabularies[2].hanViet)
    }

    @Test
    fun parseCourseSupportsNumericIdsUnknownKeysAndDefaultFields() {
        val flexibleJson = """
            {
              "level": "HSK 1",
              "version": "HSK 3.0",
              "extraCourseMeta": { "author": "teacher" },
              "lessons": [
                {
                  "id": 2,
                  "lessonNumber": 2,
                  "titleHanzi": "我叫李文",
                  "titlePinyin": "Wǒ jiào Lǐ Wén",
                  "titleVi": "Tôi tên là Lý Văn",
                  "unknownLessonFlag": true,
                  "vocabularies": [
                    {
                      "id": 101,
                      "hanzi": "你好",
                      "pinyin": "nǐ hǎo",
                      "meaningVi": "Xin chào",
                      "exampleHanzi": "你好！",
                      "examplePinyin": "Nǐ hǎo!",
                      "exampleVi": "Xin chào!",
                      "partOfSpeech": "interjection"
                    }
                  ],
                  "grammars": [
                    {
                      "id": 201,
                      "code": "NP 2.1",
                      "titleHanzi": "叫",
                      "titleVi": "Động từ 叫",
                      "formula": "S + 叫 + Name",
                      "meaning": "Giới thiệu tên"
                    }
                  ],
                  "sentenceExercises": [
                    {
                      "id": 301,
                      "correctTokens": ["我", "叫", "李文", "。"],
                      "correctSentence": "我叫李文。",
                      "pinyin": "Wǒ jiào Lǐ Wén.",
                      "meaningVi": "Tôi tên là Lý Văn.",
                      "difficulty": 1
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val course = CourseAssetDataSource.parseCourse(flexibleJson)
        val lesson = course.lessons.single()

        assertEquals("2", lesson.id)
        assertEquals("101", lesson.vocabularies.single().id)
        assertNull(lesson.vocabularies.single().hanViet)
        assertEquals("201", lesson.grammars.single().id)
        assertEquals("", lesson.grammars.single().notes)
        assertEquals("301", lesson.sentenceExercises.single().id)
    }

    @Test(expected = SerializationException::class)
    fun flexibleIdSerializerRejectsNullId() {
        val invalidJson = """
            {
              "level": "HSK 1",
              "version": "HSK 3.0",
              "lessons": [
                {
                  "id": null,
                  "lessonNumber": 1,
                  "titleHanzi": "你好",
                  "titlePinyin": "Nǐ hǎo",
                  "titleVi": "Xin chào"
                }
              ]
            }
        """.trimIndent()

        CourseAssetDataSource.parseCourse(invalidJson)
    }

    @Test(expected = SerializationException::class)
    fun flexibleIdSerializerRejectsBooleanId() {
        val invalidJson = """
            {
              "level": "HSK 1",
              "version": "HSK 3.0",
              "lessons": [
                {
                  "id": true,
                  "lessonNumber": 1,
                  "titleHanzi": "你好",
                  "titlePinyin": "Nǐ hǎo",
                  "titleVi": "Xin chào"
                }
              ]
            }
        """.trimIndent()

        CourseAssetDataSource.parseCourse(invalidJson)
    }
}
