package com.hskflashcard.testutil

import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.backup.BackupManager
import com.hskflashcard.data.backup.BackupRestoreMode
import com.hskflashcard.data.model.ArtworkUnlockType
import com.hskflashcard.data.model.ColorPaletteItem
import com.hskflashcard.data.model.ColorRegion
import com.hskflashcard.data.model.ColoringArtwork
import com.hskflashcard.data.model.ColoringPlayMode
import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseLevelCatalog
import com.hskflashcard.data.model.CourseLevelInfo
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.GrammarExample
import com.hskflashcard.data.model.GrammarMistake
import com.hskflashcard.data.model.GrammarPoint
import com.hskflashcard.data.model.Lesson
import com.hskflashcard.data.model.RadicalItem
import com.hskflashcard.data.model.SentenceExercise
import com.hskflashcard.data.model.SrsRating
import com.hskflashcard.data.model.VocabWord
import com.hskflashcard.data.model.WritingBrushMode
import com.hskflashcard.data.repository.CourseRepository
import com.hskflashcard.domain.srs.SrsScheduler
import com.hskflashcard.domain.srs.StreakCalculator
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class FakeCourseRepository(
    private val coursesByLevelId: Map<String, CourseData>,
    initialProgress: CourseProgress = CourseProgress(),
    initialSelectedLevelId: String = CourseLevelCatalog.DEFAULT_LEVEL_ID,
    private val radicals: List<RadicalItem> = TestCourseFixtures.sampleRadicals,
    private val coloringArtworks: List<ColoringArtwork> = emptyList(),
    initialWritingStylusOnly: Boolean = false,
    initialWritingBrushMode: WritingBrushMode = WritingBrushMode.CALLIGRAPHY,
    initialColoringPlayMode: ColoringPlayMode = ColoringPlayMode.BY_RADICAL,
    initialColoringSoundEnabled: Boolean = true,
    private val failOnLoad: Exception? = null,
    private val todayEpochDayProvider: () -> Long = { LocalDate.now().toEpochDay() },
) : CourseRepository {

    constructor(
        courseData: CourseData,
        initialProgress: CourseProgress = CourseProgress(),
        radicals: List<RadicalItem> = TestCourseFixtures.sampleRadicals,
        coloringArtworks: List<ColoringArtwork> = emptyList(),
        initialWritingStylusOnly: Boolean = false,
        initialWritingBrushMode: WritingBrushMode = WritingBrushMode.CALLIGRAPHY,
        initialColoringPlayMode: ColoringPlayMode = ColoringPlayMode.BY_RADICAL,
        initialColoringSoundEnabled: Boolean = true,
        failOnLoad: Exception? = null,
        todayEpochDayProvider: () -> Long = { LocalDate.now().toEpochDay() },
    ) : this(
        coursesByLevelId = mapOf(CourseLevelCatalog.DEFAULT_LEVEL_ID to courseData),
        initialProgress = initialProgress,
        initialSelectedLevelId = CourseLevelCatalog.DEFAULT_LEVEL_ID,
        radicals = radicals,
        coloringArtworks = coloringArtworks,
        initialWritingStylusOnly = initialWritingStylusOnly,
        initialWritingBrushMode = initialWritingBrushMode,
        initialColoringPlayMode = initialColoringPlayMode,
        initialColoringSoundEnabled = initialColoringSoundEnabled,
        failOnLoad = failOnLoad,
        todayEpochDayProvider = todayEpochDayProvider,
    )

    private val progressState = MutableStateFlow(initialProgress)
    private val selectedLevelState = MutableStateFlow(initialSelectedLevelId)
    private val writingStylusOnlyState = MutableStateFlow(initialWritingStylusOnly)
    private val writingBrushModeState = MutableStateFlow(initialWritingBrushMode)
    private val coloringPlayModeState = MutableStateFlow(initialColoringPlayMode)
    private val coloringSoundEnabledState = MutableStateFlow(initialColoringSoundEnabled)

    var resetCount: Int = 0
        private set
    var studyActivityCount: Int = 0
        private set
    val srsReviewCalls = mutableListOf<Pair<String, SrsRating>>()
    val restoreCalls = mutableListOf<Pair<CourseProgress, BackupRestoreMode>>()

    override val selectedLevelId: Flow<String> = selectedLevelState

    override suspend fun setSelectedLevelId(levelId: String) {
        if (CourseLevelCatalog.findById(levelId) == null) return
        selectedLevelState.value = levelId
    }

    override val writingStylusOnly: Flow<Boolean> = writingStylusOnlyState

    override suspend fun setWritingStylusOnly(enabled: Boolean) {
        writingStylusOnlyState.value = enabled
    }

    override val writingBrushMode: Flow<WritingBrushMode> = writingBrushModeState

    override suspend fun setWritingBrushMode(mode: WritingBrushMode) {
        writingBrushModeState.value = mode
    }

    override val coloringPlayMode: Flow<ColoringPlayMode> = coloringPlayModeState

    override suspend fun setColoringPlayMode(mode: ColoringPlayMode) {
        coloringPlayModeState.value = mode
    }

    override val coloringSoundEnabled: Flow<Boolean> = coloringSoundEnabledState

    override suspend fun setColoringSoundEnabled(enabled: Boolean) {
        coloringSoundEnabledState.value = enabled
    }

    override suspend fun getCourseLevels(): List<CourseLevelInfo> {
        failOnLoad?.let { throw it }
        return CourseLevelCatalog.supportedLevels.map { level ->
            level.copy(isAvailable = level.id in coursesByLevelId)
        }
    }

    override suspend fun getCourse(levelId: String): CourseData? {
        failOnLoad?.let { throw it }
        return coursesByLevelId[levelId]
    }

    override suspend fun getAllAvailableCourses(): List<CourseData> {
        failOnLoad?.let { throw it }
        return CourseLevelCatalog.supportedLevels.mapNotNull { coursesByLevelId[it.id] }
    }

    override suspend fun getRadicals(): List<RadicalItem> {
        failOnLoad?.let { throw it }
        return radicals
    }

    override suspend fun getColoringArtworks(): List<ColoringArtwork> {
        failOnLoad?.let { throw it }
        return coloringArtworks
    }

    override suspend fun getLessonById(lessonId: String): Lesson? {
        failOnLoad?.let { throw it }
        for (course in getAllAvailableCourses()) {
            course.lessons.firstOrNull { it.id == lessonId }?.let { return it }
        }
        return null
    }

    override suspend fun getCourseContainingLesson(lessonId: String): CourseData? {
        failOnLoad?.let { throw it }
        return getAllAvailableCourses().firstOrNull { course ->
            course.lessons.any { it.id == lessonId }
        }
    }

    override val progress: Flow<CourseProgress> = progressState

    override suspend fun markVocabLearned(vocabId: String) {
        progressState.update { it.copy(learnedVocabIds = it.learnedVocabIds + vocabId) }
    }

    override suspend fun setGrammarUnderstood(grammarId: String, understood: Boolean) {
        progressState.update { current ->
            val updated = if (understood) {
                current.understoodGrammarIds + grammarId
            } else {
                current.understoodGrammarIds - grammarId
            }
            current.copy(understoodGrammarIds = updated)
        }
    }

    override suspend fun markExerciseCompleted(exerciseId: String) {
        progressState.update { it.copy(completedExerciseIds = it.completedExerciseIds + exerciseId) }
    }

    override suspend fun toggleStarredVocab(vocabId: String) {
        progressState.update { current ->
            val updated = if (vocabId in current.starredVocabIds) {
                current.starredVocabIds - vocabId
            } else {
                current.starredVocabIds + vocabId
            }
            current.copy(starredVocabIds = updated)
        }
    }

    override suspend fun recordQuizScore(scoreKey: String, score: Int) {
        if (score < 0 || scoreKey.isBlank()) return
        progressState.update { current ->
            val existing = current.quizBestScores[scoreKey]
            if (existing == null || score > existing) {
                current.copy(quizBestScores = current.quizBestScores + (scoreKey to score))
            } else {
                current
            }
        }
    }

    override suspend fun recordSrsReview(vocabId: String, rating: SrsRating) {
        srsReviewCalls += vocabId to rating
        val today = todayEpochDayProvider()
        progressState.update { current ->
            val nextSrs = SrsScheduler.schedule(
                currentState = current.srsStates[vocabId],
                vocabId = vocabId,
                rating = rating,
                todayEpochDay = today,
            )
            val updatedLearned = if (rating == SrsRating.GOOD || rating == SrsRating.EASY) {
                current.learnedVocabIds + vocabId
            } else {
                current.learnedVocabIds
            }
            val updatedStreak = StreakCalculator.recordActivity(current.studyStreak, today)
            current.copy(
                learnedVocabIds = updatedLearned,
                srsStates = current.srsStates + (vocabId to nextSrs),
                studyStreak = updatedStreak,
            )
        }
    }

    override suspend fun recordStudyActivity() {
        studyActivityCount += 1
        val today = todayEpochDayProvider()
        progressState.update { current ->
            current.copy(
                studyStreak = StreakCalculator.recordActivity(current.studyStreak, today),
            )
        }
    }

    override suspend fun markColoringRegionFilled(artworkId: String, regionId: String) {
        if (artworkId.isBlank() || regionId.isBlank()) return
        val today = todayEpochDayProvider()
        progressState.update { current ->
            val updatedRegions = current.coloringProgress[artworkId].orEmpty() + regionId
            current.copy(
                coloringProgress = current.coloringProgress + (artworkId to updatedRegions),
                studyStreak = StreakCalculator.recordActivity(current.studyStreak, today),
            )
        }
    }

    override suspend fun resetArtworkColoring(artworkId: String) {
        progressState.update { current ->
            current.copy(coloringProgress = current.coloringProgress - artworkId)
        }
    }

    override suspend fun restoreProgress(incoming: CourseProgress, mode: BackupRestoreMode) {
        restoreCalls += incoming to mode
        progressState.update { current ->
            when (mode) {
                BackupRestoreMode.MERGE -> BackupManager.mergeProgress(current, incoming)
                BackupRestoreMode.REPLACE -> incoming
            }
        }
    }

    override suspend fun resetProgress() {
        resetCount += 1
        progressState.value = CourseProgress()
    }
}

data class SpokenCall(
    val text: String,
    val rate: Float,
)

class FakeTtsSpeaker(
    initialStatus: TtsStatus = TtsStatus.READY,
) : TtsSpeaker {

    private val _status = MutableStateFlow(initialStatus)
    override val status: StateFlow<TtsStatus> = _status.asStateFlow()

    val spokenCalls = mutableListOf<SpokenCall>()
    var stopCount: Int = 0
        private set
    var releaseCount: Int = 0
        private set

    fun emitStatus(newStatus: TtsStatus) {
        _status.value = newStatus
    }

    override fun speakNormal(text: String) {
        spokenCalls += SpokenCall(text = text, rate = TtsSpeaker.NORMAL_SPEECH_RATE)
    }

    override fun speakSlow(text: String) {
        spokenCalls += SpokenCall(text = text, rate = TtsSpeaker.SLOW_SPEECH_RATE)
    }

    override fun stop() {
        stopCount += 1
    }

    override fun release() {
        releaseCount += 1
    }
}

object TestCourseFixtures {
    val lesson2 = Lesson(
        id = "lesson_2",
        lessonNumber = 2,
        titleHanzi = "我叫李文",
        titlePinyin = "Wǒ jiào Lǐ Wén",
        titleVi = "Tôi tên là Lý Văn",
        vocabularies = listOf(
            VocabWord(
                id = "l2_v1",
                hanzi = "我",
                hanViet = "Ngã",
                pinyin = "wǒ",
                meaningVi = "Tôi",
                exampleHanzi = "我叫李文。",
                examplePinyin = "Wǒ jiào Lǐ Wén.",
                exampleVi = "Tôi tên là Lý Văn.",
            ),
            VocabWord(
                id = "l2_v2",
                hanzi = "叫",
                hanViet = "Khiếu",
                pinyin = "jiào",
                meaningVi = "Tên là",
                exampleHanzi = "你叫什么名字？",
                examplePinyin = "Nǐ jiào shénme míngzi?",
                exampleVi = "Bạn tên là gì?",
            ),
            VocabWord(
                id = "l2_v3",
                hanzi = "名字",
                hanViet = "Danh tự",
                pinyin = "míngzi",
                meaningVi = "Tên",
                exampleHanzi = "我的名字叫李文。",
                examplePinyin = "Wǒ de míngzi jiào Lǐ Wén.",
                exampleVi = "Tên của tôi là Lý Văn.",
            ),
        ),
        grammars = listOf(
            GrammarPoint(
                id = "l2_g1",
                code = "NP 2.1",
                titleHanzi = "动词「叫」",
                titleVi = "Động từ 叫",
                formula = "S + 叫 + Tên",
                meaning = "Giới thiệu tên",
                notes = "Không thêm 吗 khi hỏi với 什么",
                commonMistakes = listOf(
                    GrammarMistake(
                        wrong = "你叫什么名字吗？",
                        right = "你叫什么名字？",
                        reason = "Đã có 什么 nên bỏ 吗",
                    ),
                ),
                examples = listOf(
                    GrammarExample("我叫李文。", "Wǒ jiào Lǐ Wén.", "Tôi tên là Lý Văn."),
                ),
            ),
            GrammarPoint(
                id = "l2_g2",
                code = "NP 2.2",
                titleHanzi = "什么",
                titleVi = "Đại từ nghi vấn 什么",
                formula = "S + V + 什么?",
                meaning = "Hỏi cái gì",
                examples = listOf(
                    GrammarExample("这是什么？", "Zhè shì shénme?", "Đây là gì?"),
                ),
            ),
        ),
        sentenceExercises = listOf(
            SentenceExercise(
                id = "l2_s1",
                correctTokens = listOf("我", "叫", "李文", "。"),
                correctSentence = "我叫李文。",
                pinyin = "Wǒ jiào Lǐ Wén.",
                meaningVi = "Tôi tên là Lý Văn.",
            ),
            SentenceExercise(
                id = "l2_s2",
                correctTokens = listOf("你", "叫", "什么", "？"),
                correctSentence = "你叫什么？",
                pinyin = "Nǐ jiào shénme?",
                meaningVi = "Bạn tên gì?",
            ),
        ),
    )

    val lesson3 = Lesson(
        id = "lesson_3",
        lessonNumber = 3,
        titleHanzi = "我是中国人",
        titlePinyin = "Wǒ shì Zhōngguórén",
        titleVi = "Tôi là người Trung Quốc",
        vocabularies = listOf(
            VocabWord(
                id = "l3_v1",
                hanzi = "是",
                hanViet = "Thị",
                pinyin = "shì",
                meaningVi = "Là",
                exampleHanzi = "我是学生。",
                examplePinyin = "Wǒ shì xuésheng.",
                exampleVi = "Tôi là học sinh.",
            ),
        ),
        grammars = listOf(
            GrammarPoint(
                id = "l3_g1",
                code = "NP 3.1",
                titleHanzi = "「是」字句",
                titleVi = "Câu chữ 是",
                formula = "A + 是 + B",
                meaning = "Khẳng định",
                examples = listOf(
                    GrammarExample("我是中国人。", "Wǒ shì Zhōngguórén.", "Tôi là người Trung Quốc."),
                ),
            ),
        ),
        sentenceExercises = listOf(
            SentenceExercise(
                id = "l3_s1",
                correctTokens = listOf("我", "不是", "老师", "，", "我", "是", "学生", "。"),
                correctSentence = "我不是老师，我是学生。",
                pinyin = "Wǒ bú shì lǎoshī, wǒ shì xuésheng.",
                meaningVi = "Tôi không phải giáo viên, tôi là học sinh.",
            ),
        ),
    )

    // Intentionally ordered [lesson3, lesson2] to verify sorting by lessonNumber in HomeViewModel.
    val sampleCourse = CourseData(
        level = "HSK 1",
        version = "HSK 3.0",
        lessons = listOf(lesson3, lesson2),
    )

    val hsk2Lesson1 = Lesson(
        id = "hsk2_l01",
        lessonNumber = 1,
        titleHanzi = "九月去北京",
        titlePinyin = "Jiǔyuè qù Běijīng",
        titleVi = "Tháng chín đi Bắc Kinh",
        vocabularies = listOf(
            VocabWord("hsk2_l1_v1", "旅游", "Lữ du", "lǚyóu", "Du lịch", "我去北京旅游。", "Wǒ qù Běijīng lǚyóu.", "Tôi đi Bắc Kinh du lịch."),
            VocabWord("hsk2_l1_v2", "觉得", "Giác đắc", "juéde", "Cảm thấy", "我觉得很好。", "Wǒ juéde hěn hǎo.", "Tôi cảm thấy rất tốt."),
            VocabWord("hsk2_l1_v3", "最", "Tối", "zuì", "Nhất", "我最喜欢中国菜。", "Wǒ zuì xǐhuan Zhōngguócài.", "Tôi thích món Trung Quốc nhất."),
            VocabWord("hsk2_l1_v4", "为什么", "Vi thập ma", "wèishénme", "Tại sao", "你为什么不来？", "Nǐ wèishénme bù lái?", "Tại sao bạn không đến?"),
        ),
    )

    val sampleHsk2Course = CourseData(
        level = "HSK 2",
        version = "HSK 3.0",
        lessons = listOf(hsk2Lesson1),
    )

    val sampleRadicals = listOf(
        RadicalItem(
            id = "rad_01",
            radical = "亻",
            variant = "人",
            pinyin = "rén",
            hanViet = "Nhân",
            nameVi = "Bộ Nhân đứng",
            strokeCount = 2,
            meaningVi = "Người, liên quan đến con người",
            exampleChars = listOf("你", "他", "们"),
        ),
        RadicalItem(
            id = "rad_03",
            radical = "女",
            variant = null,
            pinyin = "nǚ",
            hanViet = "Nữ",
            nameVi = "Bộ Nữ",
            strokeCount = 3,
            meaningVi = "Phụ nữ, nữ giới",
            exampleChars = listOf("好", "妈"),
        ),
        RadicalItem(
            id = "rad_05",
            radical = "心",
            variant = "忄",
            pinyin = "xīn",
            hanViet = "Tâm",
            nameVi = "Bộ Tâm",
            strokeCount = 4,
            meaningVi = "Trái tim, tâm trạng",
            exampleChars = listOf("想", "忙"),
        ),
        RadicalItem(
            id = "rad_10",
            radical = "水",
            variant = "氵",
            pinyin = "shuǐ",
            hanViet = "Thủy",
            nameVi = "Bộ Thủy",
            strokeCount = 4,
            meaningVi = "Nước, chất lỏng",
            exampleChars = listOf("汉", "洗"),
        ),
    )

    private val samplePalette = listOf(
        ColorPaletteItem(1, "#D93829", "红", "hóng", "Đỏ"),
        ColorPaletteItem(2, "#4A90B8", "蓝", "lán", "Xanh"),
    )

    private val sampleRegions = listOf(
        ColorRegion("r1", 1, "M 0 0 L 500 0 L 500 500 L 0 500 Z", 250f, 250f),
        ColorRegion("r2", 1, "M 500 0 L 1000 0 L 1000 500 L 500 500 Z", 750f, 250f),
        ColorRegion("r3", 2, "M 0 500 L 500 500 L 500 1000 L 0 1000 Z", 250f, 750f),
        ColorRegion("r4", 2, "M 500 500 L 1000 500 L 1000 1000 L 500 1000 Z", 750f, 750f),
    )

    val sampleColoringArtworks = listOf(
        ColoringArtwork(
            id = "art_free",
            titleHanzi = "红灯笼",
            titlePinyin = "Hóng dēnglong",
            titleVi = "Đèn lồng đỏ",
            unlockType = ArtworkUnlockType.FREE,
            unlockThreshold = 0,
            palette = samplePalette,
            regions = sampleRegions,
        ),
        ColoringArtwork(
            id = "art_lesson_1",
            titleHanzi = "中国茶",
            titlePinyin = "Zhōngguó chá",
            titleVi = "Ấm trà",
            unlockType = ArtworkUnlockType.COMPLETED_LESSONS,
            unlockThreshold = 1,
            palette = samplePalette,
            regions = sampleRegions,
        ),
        ColoringArtwork(
            id = "art_streak_3",
            titleHanzi = "古亭",
            titlePinyin = "Gǔtíng",
            titleVi = "Đình cổ",
            unlockType = ArtworkUnlockType.STREAK_DAYS,
            unlockThreshold = 3,
            palette = samplePalette,
            regions = sampleRegions,
        ),
    )
}
