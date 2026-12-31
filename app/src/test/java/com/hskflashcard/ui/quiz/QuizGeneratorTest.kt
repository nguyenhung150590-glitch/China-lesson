package com.hskflashcard.ui.quiz

import com.hskflashcard.data.model.VocabWord
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizGeneratorTest {

    private fun word(
        id: String,
        hanzi: String,
        pinyin: String,
        meaningVi: String,
    ) = VocabWord(
        id = id,
        hanzi = hanzi,
        hanViet = null,
        pinyin = pinyin,
        meaningVi = meaningVi,
        exampleHanzi = "$hanzi。",
        examplePinyin = pinyin,
        exampleVi = meaningVi,
    )

    @Test
    fun returnsEmptyWhenPrimaryPoolHasFewerThanFourWords() {
        val small = listOf(
            word("1", "我", "wǒ", "Tôi"),
            word("2", "你", "nǐ", "Bạn"),
            word("3", "他", "tā", "Anh ấy"),
        )
        assertTrue(QuizGenerator.generateQuestions(small, small, QuizMode.LISTEN_TO_VI).isEmpty())
    }

    @Test
    fun avoidsDuplicateNormalizedMeaningsInListenAndHanziModes() {
        val kanDao = word("1", "看到", "kàndào", "Nhìn thấy")
        val kanJian = word("2", "看见", "kànjiàn", "nhin thay")
        val tingDao = word("3", "听到", "tīngdào", "Nghe thấy")
        val tingJian = word("4", "听见", "tīngjiàn", "Nghe thấy")
        val extras = listOf(
            word("5", "苹果", "píngguǒ", "Quả táo"),
            word("6", "学校", "xuéxiào", "Trường học"),
            word("7", "医院", "yīyuàn", "Bệnh viện"),
            word("8", "茶", "chá", "Trà"),
        )
        val pool = listOf(kanDao, kanJian, tingDao, tingJian) + extras

        listOf(QuizMode.LISTEN_TO_VI, QuizMode.HANZI_TO_VI).forEach { mode ->
            val questions = QuizGenerator.generateQuestions(
                primaryWords = pool,
                allCourseWords = pool,
                mode = mode,
                maxQuestions = pool.size,
                random = Random(42),
            )

            questions.forEach { q ->
                assertEquals(4, q.options.size)
                assertEquals(1, q.options.count { it.isCorrect })
                val displayKeys = q.options.map { QuizGenerator.displayKey(it.word, mode) }
                assertEquals(
                    "Duplicate displayed meanings found for ${q.targetWord.hanzi} in $mode: $displayKeys",
                    4,
                    displayKeys.toSet().size,
                )
            }
        }
    }

    @Test
    fun listenToViAvoidsHomophonePinyinWithSameTone() {
        val taHe = word("1", "他", "tā", "Anh ấy")
        val taShe = word("2", "她", "tā", "Cô ấy")
        val taIt = word("3", "它", "tā", "Nó")
        val taMenHe = word("4", "他们", "tāmen", "Bọn họ (nam)")
        val taMenShe = word("5", "她们", "tāmen", "Bọn họ (nữ)")
        val distinct = listOf(
            word("6", "老师", "lǎoshī", "Giáo viên"),
            word("7", "学生", "xuésheng", "Học sinh"),
            word("8", "中国", "Zhōngguó", "Trung Quốc"),
            word("9", "朋友", "péngyou", "Bạn bè"),
        )
        val pool = listOf(taHe, taShe, taIt, taMenHe, taMenShe) + distinct

        val questions = QuizGenerator.generateQuestions(
            primaryWords = pool,
            allCourseWords = pool,
            mode = QuizMode.LISTEN_TO_VI,
            maxQuestions = pool.size,
            random = Random(7),
        )

        questions.forEach { q ->
            val targetPinyin = QuizGenerator.pinyinWithToneKey(q.targetWord.pinyin)
            q.options.filterNot { it.isCorrect }.forEach { distractor ->
                assertNotEquals(
                    "Homophone distractor ${distractor.word.hanzi} (${distractor.word.pinyin}) picked for ${q.targetWord.hanzi}",
                    targetPinyin,
                    QuizGenerator.pinyinWithToneKey(distractor.word.pinyin),
                )
            }
        }
    }

    @Test
    fun viToHanziAvoidsDuplicateHanziAndSameMeaningAmbiguity() {
        val zhengZai = word("1", "正在", "zhèngzài", "Đang")
        val zheng = word("2", "正", "zhèng", "Đang")
        val waiGuo = word("3", "外国", "wàiguó", "Nước ngoài")
        val guoWai = word("4", "国外", "guówài", "Nước ngoài")
        val others = listOf(
            word("5", "吃饭", "chīfàn", "Ăn cơm"),
            word("6", "喝茶", "hēchá", "Uống trà"),
            word("7", "看书", "kànshū", "Đọc sách"),
        )
        val pool = listOf(zhengZai, zheng, waiGuo, guoWai) + others

        val questions = QuizGenerator.generateQuestions(
            primaryWords = pool,
            allCourseWords = pool,
            mode = QuizMode.VI_TO_HANZI,
            maxQuestions = pool.size,
            random = Random(99),
        )

        questions.forEach { q ->
            val hanziKeys = q.options.map { it.word.hanzi }
            assertEquals(4, hanziKeys.toSet().size)
            q.options.filterNot { it.isCorrect }.forEach { distractor ->
                assertNotEquals(
                    "Synonymous distractor ${distractor.word.hanzi} picked for ${q.targetWord.hanzi}",
                    q.targetWord.meaningVi,
                    distractor.word.meaningVi,
                )
            }
        }
    }

    @Test
    fun fallsBackToOtherCourseLessonsWhenPrimaryStrictPoolIsTooSmall() {
        val lessonWords = listOf(
            word("l1", "他", "tā", "Anh ấy"),
            word("l2", "她", "tā", "Cô ấy"),
            word("l3", "它", "tā", "Nó"),
            word("l4", "我", "wǒ", "Tôi"),
        )
        val outsideWords = listOf(
            word("o1", "你", "nǐ", "Bạn"),
            word("o2", "老师", "lǎoshī", "Giáo viên"),
            word("o3", "学生", "xuésheng", "Học sinh"),
        )

        val questions = QuizGenerator.generateQuestions(
            primaryWords = lessonWords,
            allCourseWords = lessonWords + outsideWords,
            mode = QuizMode.LISTEN_TO_VI,
            maxQuestions = 4,
            random = Random(1),
        )

        val taQuestion = questions.first { it.targetWord.id == "l1" }
        assertEquals(4, taQuestion.options.size)
        val distractorIds = taQuestion.options.filterNot { it.isCorrect }.map { it.word.id }.toSet()
        // At least 2 distractors must come from outside lesson because 她 and 它 share pinyin tā.
        assertTrue(distractorIds.intersect(setOf("o1", "o2", "o3")).size >= 2)
        assertFalse("l2" in distractorIds)
        assertFalse("l3" in distractorIds)
    }

    @Test
    fun degeneratePoolWithIdenticalMeaningsStillTerminatesWithFourDistinctIds() {
        val sameMeaning = listOf(
            word("1", "去", "qù", "Đi"),
            word("2", "走", "zǒu", "Đi"),
            word("3", "到", "dào", "Đi"),
            word("4", "来", "lái", "Đi"),
        )

        val questions = QuizGenerator.generateQuestions(
            primaryWords = sameMeaning,
            allCourseWords = sameMeaning,
            mode = QuizMode.HANZI_TO_VI,
            maxQuestions = 4,
            random = Random(3),
        )

        assertEquals(4, questions.size)
        questions.forEach { q ->
            assertEquals(4, q.options.map { it.word.id }.toSet().size)
        }
    }
}
