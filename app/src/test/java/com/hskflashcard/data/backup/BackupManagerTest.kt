package com.hskflashcard.data.backup

import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.StudyStreakState
import java.io.ByteArrayInputStream
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupManagerTest {

    @Test
    fun roundTripEncodeDecodePreservesAllSevenFieldsAndIgnoresUnknownKeys() {
        val progress = CourseProgress(
            learnedVocabIds = setOf("l1_v1", "l2_v3"),
            understoodGrammarIds = setOf("l1_g1"),
            completedExerciseIds = setOf("l2_s1", "l2_s2"),
            starredVocabIds = setOf("l2_v3"),
            quizBestScores = mapOf("lesson_1:LISTEN_TO_VI" to 8, "starred:HANZI_TO_VI" to 5),
            srsStates = mapOf(
                "l1_v1" to SrsCardState("l1_v1", intervalDays = 6, easeFactor = 2.5, repetitions = 2, nextReviewEpochDay = 20_010L),
            ),
            studyStreak = StudyStreakState(currentStreak = 4, longestStreak = 9, lastStudyEpochDay = 20_004L),
            coloringProgress = mapOf("art_01_lantern" to setOf("r1", "r2")),
        )
        val encoded = BackupManager.encode(progress, exportedAtIso = "2026-12-31T05:30:00Z")

        val decoded = BackupManager.decode(encoded)
        assertTrue(decoded is BackupParseResult.Success)
        val payload = (decoded as BackupParseResult.Success).payload
        assertEquals(BackupPayload.CURRENT_SCHEMA_VERSION, payload.schemaVersion)
        assertEquals("2026-12-31T05:30:00Z", payload.exportedAtIso)
        assertEquals(progress, payload.toCourseProgress())

        // With UTF-8 BOM and an extra unknown JSON field.
        val withExtras = "\uFEFF" + encoded.replaceFirst(
            "{",
            "{\"futureField\":\"ignored\",",
        )
        val decodedExtras = BackupManager.decode(withExtras)
        assertTrue(decodedExtras is BackupParseResult.Success)
        assertEquals(progress, (decodedExtras as BackupParseResult.Success).payload.toCourseProgress())

        // Legacy Phase 7 backup JSON without coloringProgress field must decode cleanly with empty map.
        val legacyPhase7Json = """
            {
              "schemaVersion": 1,
              "exportedAtIso": "2026-12-30T10:00:00Z",
              "learnedVocabIds": ["l1_v1"],
              "understoodGrammarIds": [],
              "completedExerciseIds": [],
              "starredVocabIds": [],
              "quizBestScores": {},
              "srsStates": {},
              "studyStreak": {"currentStreak": 2, "longestStreak": 5, "lastStudyEpochDay": 20000}
            }
        """.trimIndent()
        val legacyDecoded = BackupManager.decode(legacyPhase7Json)
        assertTrue(legacyDecoded is BackupParseResult.Success)
        assertEquals(emptyMap<String, Set<String>>(), (legacyDecoded as BackupParseResult.Success).payload.coloringProgress)
        assertEquals(setOf("l1_v1"), legacyDecoded.payload.learnedVocabIds)
    }

    @Test
    fun decodeRejectsBlankMalformedMissingRequiredAndUnsupportedSchemaVersion() {
        assertTrue(BackupManager.decode("").let { it is BackupParseResult.Error && it.message.isNotBlank() })
        assertTrue(BackupManager.decode("   \n\t ").let { it is BackupParseResult.Error && it.message.isNotBlank() })
        assertTrue(BackupManager.decode("{broken").let { it is BackupParseResult.Error && it.message.isNotBlank() })
        assertTrue(BackupManager.decode("{\"schemaVersion\":1}").let { it is BackupParseResult.Error && it.message.isNotBlank() })

        val version0 = """{"schemaVersion":0,"exportedAtIso":"2026-12-31T00:00:00Z"}"""
        val version2 = """{"schemaVersion":2,"exportedAtIso":"2026-12-31T00:00:00Z"}"""
        val err0 = BackupManager.decode(version0)
        val err2 = BackupManager.decode(version2)
        assertTrue(err0 is BackupParseResult.Error && err0.message.contains("0"))
        assertTrue(err2 is BackupParseResult.Error && err2.message.contains("2"))
    }

    @Test
    fun mergeProgressUnionsSetsTakesMaxScoresBreaksSrsTiesAndMergesStreak() {
        val current = CourseProgress(
            learnedVocabIds = setOf("a", "b"),
            understoodGrammarIds = setOf("g1"),
            completedExerciseIds = setOf("e1"),
            starredVocabIds = setOf("s1"),
            quizBestScores = mapOf("k1" to 5, "k2" to 9),
            srsStates = mapOf(
                // Lower nextReviewEpochDay -> incoming should win
                "w_day" to SrsCardState("w_day", intervalDays = 10, repetitions = 5, nextReviewEpochDay = 20_005L),
                // Same day, higher repetitions -> current should win
                "w_rep" to SrsCardState("w_rep", intervalDays = 4, repetitions = 3, nextReviewEpochDay = 20_010L),
                // Same day & repetitions, lower interval -> incoming should win
                "w_int" to SrsCardState("w_int", intervalDays = 4, repetitions = 2, nextReviewEpochDay = 20_010L),
                "only_curr" to SrsCardState("only_curr", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_001L),
            ),
            studyStreak = StudyStreakState(currentStreak = 3, longestStreak = 12, lastStudyEpochDay = 20_005L),
            coloringProgress = mapOf(
                "art_1" to setOf("r1", "r2"),
                "art_empty" to emptySet(),
            ),
        )
        val incoming = CourseProgress(
            learnedVocabIds = setOf("b", "c"),
            understoodGrammarIds = setOf("g2"),
            completedExerciseIds = setOf("e1", "e2"),
            starredVocabIds = setOf("s2"),
            quizBestScores = mapOf("k1" to 8, "k2" to 4, "k3" to 6),
            srsStates = mapOf(
                "w_day" to SrsCardState("w_day", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_006L),
                "w_rep" to SrsCardState("w_rep", intervalDays = 9, repetitions = 2, nextReviewEpochDay = 20_010L),
                "w_int" to SrsCardState("w_int", intervalDays = 7, repetitions = 2, nextReviewEpochDay = 20_010L),
                "only_inc" to SrsCardState("only_inc", intervalDays = 4, repetitions = 1, nextReviewEpochDay = 20_004L),
            ),
            studyStreak = StudyStreakState(currentStreak = 5, longestStreak = 7, lastStudyEpochDay = 20_006L),
            coloringProgress = mapOf(
                "art_1" to setOf("r2", "r3"),
                "art_2" to setOf("r9"),
            ),
        )

        val merged = BackupManager.mergeProgress(current, incoming)
        assertEquals(setOf("a", "b", "c"), merged.learnedVocabIds)
        assertEquals(setOf("g1", "g2"), merged.understoodGrammarIds)
        assertEquals(setOf("e1", "e2"), merged.completedExerciseIds)
        assertEquals(setOf("s1", "s2"), merged.starredVocabIds)
        assertEquals(mapOf("k1" to 8, "k2" to 9, "k3" to 6), merged.quizBestScores)
        assertEquals(
            mapOf(
                "art_1" to setOf("r1", "r2", "r3"),
                "art_2" to setOf("r9"),
            ),
            merged.coloringProgress,
        )

        assertEquals(20_006L, merged.srsStates["w_day"]?.nextReviewEpochDay)
        assertEquals(3, merged.srsStates["w_rep"]?.repetitions)
        assertEquals(7, merged.srsStates["w_int"]?.intervalDays)
        assertTrue("only_curr" in merged.srsStates && "only_inc" in merged.srsStates)

        // Newer lastStudyEpochDay wins currentStreak; longestStreak takes max.
        assertEquals(StudyStreakState(currentStreak = 5, longestStreak = 12, lastStudyEpochDay = 20_006L), merged.studyStreak)

        // Same day takes max(currentStreak).
        val sameDayMerged = BackupManager.mergeProgress(
            current.copy(studyStreak = StudyStreakState(currentStreak = 6, longestStreak = 6, lastStudyEpochDay = 20_006L)),
            incoming.copy(studyStreak = StudyStreakState(currentStreak = 4, longestStreak = 9, lastStudyEpochDay = 20_006L)),
        )
        assertEquals(StudyStreakState(currentStreak = 6, longestStreak = 9, lastStudyEpochDay = 20_006L), sameDayMerged.studyStreak)

        // One null lastStudyEpochDay keeps the non-null side.
        val nullMerged = BackupManager.mergeProgress(
            CourseProgress(),
            CourseProgress(studyStreak = StudyStreakState(currentStreak = 2, longestStreak = 5, lastStudyEpochDay = 20_002L)),
        )
        assertEquals(StudyStreakState(currentStreak = 2, longestStreak = 5, lastStudyEpochDay = 20_002L), nullMerged.studyStreak)
    }

    @Test
    fun fileNameAndTimestampFormattingAndStreamSizeLimitWork() {
        assertEquals("hsk_backup_2026-12-31.json", BackupManager.defaultBackupFileName(LocalDate.of(2026, 12, 31)))
        assertEquals("31/12/2026 05:30", BackupManager.formatExportedAt("2026-12-31T05:30:00Z", ZoneOffset.UTC))
        assertEquals("Không rõ", BackupManager.formatExportedAt(""))
        assertEquals("raw-date", BackupManager.formatExportedAt("raw-date"))

        val small = ByteArrayInputStream("hello".toByteArray(Charsets.UTF_8))
        assertEquals("hello", BackupFileIo.readStreamWithLimit(small, maxBytes = 5L))

        val tooLarge = ByteArrayInputStream("hello!".toByteArray(Charsets.UTF_8))
        var threw = false
        try {
            BackupFileIo.readStreamWithLimit(tooLarge, maxBytes = 5L)
        } catch (_: BackupFileTooLargeException) {
            threw = true
        }
        assertTrue(threw)
    }
}
