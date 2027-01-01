package com.hskflashcard.data

import com.hskflashcard.data.local.CourseAssetDataSource
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Hsk3CourseJsonParsingTest {

    private fun normalizeSentence(sentence: String): String =
        sentence
            .trim()
            .replace(Regex("[\\s，。？！、,.?!；：;:“”\"'（）()—…·]"), "")

    private fun collectCourseIds(jsonFile: File): Set<String> {
        val course = CourseAssetDataSource.parseCourse(jsonFile.readText())
        val ids = mutableSetOf<String>()
        course.lessons.forEach { lesson ->
            ids += lesson.id
            lesson.vocabularies.forEach { ids += it.id }
            lesson.grammars.forEach { ids += it.id }
            lesson.sentenceExercises.forEach { ids += it.id }
        }
        return ids
    }

    @Test
    fun hsk3CourseAssetMatchesGeneralSchema() {
        val jsonFile = File("src/main/assets/hsk3_course.json")
        assertTrue("Expected asset file at ${jsonFile.absolutePath}", jsonFile.exists())

        val course = CourseAssetDataSource.parseCourse(jsonFile.readText())

        assertEquals("HSK 3", course.level)
        assertTrue("course.version should not be blank", course.version.isNotBlank())
        assertTrue("Expected at least 18 lessons, got ${course.lessons.size}", course.lessons.size >= 18)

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
    fun hsk3IdsDoNotCollideWithHsk1OrHsk2Ids() {
        val hsk1File = File("src/main/assets/hsk1_course.json")
        val hsk2File = File("src/main/assets/hsk2_course.json")
        val hsk3File = File("src/main/assets/hsk3_course.json")
        assertTrue("Expected asset file at ${hsk1File.absolutePath}", hsk1File.exists())
        assertTrue("Expected asset file at ${hsk2File.absolutePath}", hsk2File.exists())
        assertTrue("Expected asset file at ${hsk3File.absolutePath}", hsk3File.exists())

        val hsk1Ids = collectCourseIds(hsk1File)
        val hsk2Ids = collectCourseIds(hsk2File)
        val hsk3Ids = collectCourseIds(hsk3File)

        val hsk1Collisions = hsk3Ids.intersect(hsk1Ids)
        val hsk2Collisions = hsk3Ids.intersect(hsk2Ids)

        assertTrue(
            "Found duplicate IDs across HSK 1 and HSK 3: $hsk1Collisions",
            hsk1Collisions.isEmpty(),
        )
        assertTrue(
            "Found duplicate IDs across HSK 2 and HSK 3: $hsk2Collisions",
            hsk2Collisions.isEmpty(),
        )
    }
}
