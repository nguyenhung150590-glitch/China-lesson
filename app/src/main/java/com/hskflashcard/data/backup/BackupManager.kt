package com.hskflashcard.data.backup

import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.StudyStreakState
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object BackupManager {
    const val MIN_SUPPORTED_SCHEMA_VERSION = 1
    const val MAX_SUPPORTED_SCHEMA_VERSION = 1
    const val MAX_BACKUP_FILE_BYTES = 5L * 1024L * 1024L

    private val backupJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val displayFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

    fun defaultBackupFileName(date: LocalDate = LocalDate.now()): String =
        "hsk_backup_$date.json"

    fun encode(payload: BackupPayload): String = backupJson.encodeToString(payload)

    fun encode(
        progress: CourseProgress,
        exportedAtIso: String = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString(),
    ): String = encode(BackupPayload.fromCourseProgress(progress, exportedAtIso))

    fun decode(rawJson: String): BackupParseResult {
        val cleaned = rawJson.removePrefix("\uFEFF")
        if (cleaned.isBlank()) {
            return BackupParseResult.Error("Tệp sao lưu trống.")
        }

        val payload = try {
            backupJson.decodeFromString<BackupPayload>(cleaned)
        } catch (_: Exception) {
            return BackupParseResult.Error("Tệp không đúng định dạng sao lưu JSON hợp lệ.")
        }

        if (payload.schemaVersion !in MIN_SUPPORTED_SCHEMA_VERSION..MAX_SUPPORTED_SCHEMA_VERSION) {
            return BackupParseResult.Error(
                "Phiên bản sao lưu (${payload.schemaVersion}) không được hỗ trợ.",
            )
        }

        return BackupParseResult.Success(payload)
    }

    fun mergeProgress(
        current: CourseProgress,
        incoming: CourseProgress,
    ): CourseProgress {
        val mergedQuizScores = buildMap {
            val allKeys = current.quizBestScores.keys + incoming.quizBestScores.keys
            for (key in allKeys) {
                val a = current.quizBestScores[key]
                val b = incoming.quizBestScores[key]
                put(
                    key,
                    when {
                        a != null && b != null -> max(a, b)
                        a != null -> a
                        else -> b!!
                    },
                )
            }
        }

        val mergedSrsStates = buildMap {
            val allKeys = current.srsStates.keys + incoming.srsStates.keys
            for (key in allKeys) {
                val a = current.srsStates[key]
                val b = incoming.srsStates[key]
                put(
                    key,
                    when {
                        a != null && b != null -> choosePreferredSrs(a, b)
                        a != null -> a
                        else -> b!!
                    },
                )
            }
        }

        val mergedColoringProgress = buildMap {
            val allArtworkIds = current.coloringProgress.keys + incoming.coloringProgress.keys
            for (artworkId in allArtworkIds) {
                val union = current.coloringProgress[artworkId].orEmpty() +
                    incoming.coloringProgress[artworkId].orEmpty()
                if (union.isNotEmpty()) {
                    put(artworkId, union)
                }
            }
        }

        return CourseProgress(
            learnedVocabIds = current.learnedVocabIds + incoming.learnedVocabIds,
            understoodGrammarIds = current.understoodGrammarIds + incoming.understoodGrammarIds,
            completedExerciseIds = current.completedExerciseIds + incoming.completedExerciseIds,
            starredVocabIds = current.starredVocabIds + incoming.starredVocabIds,
            quizBestScores = mergedQuizScores,
            srsStates = mergedSrsStates,
            studyStreak = mergeStreak(current.studyStreak, incoming.studyStreak),
            coloringProgress = mergedColoringProgress,
        )
    }

    private fun choosePreferredSrs(a: SrsCardState, b: SrsCardState): SrsCardState = when {
        b.nextReviewEpochDay != a.nextReviewEpochDay ->
            if (b.nextReviewEpochDay > a.nextReviewEpochDay) b else a

        b.repetitions != a.repetitions ->
            if (b.repetitions > a.repetitions) b else a

        b.intervalDays != a.intervalDays ->
            if (b.intervalDays > a.intervalDays) b else a

        else -> a
    }

    private fun mergeStreak(a: StudyStreakState, b: StudyStreakState): StudyStreakState {
        val longest = max(a.longestStreak, b.longestStreak)
        val aLast = a.lastStudyEpochDay
        val bLast = b.lastStudyEpochDay

        val (current, last) = when {
            aLast == null && bLast == null -> max(a.currentStreak, b.currentStreak) to null
            aLast != null && bLast == null -> a.currentStreak to aLast
            aLast == null && bLast != null -> b.currentStreak to bLast
            aLast != null && bLast != null && aLast > bLast -> a.currentStreak to aLast
            aLast != null && bLast != null && bLast > aLast -> b.currentStreak to bLast
            else -> max(a.currentStreak, b.currentStreak) to aLast
        }

        return StudyStreakState(
            currentStreak = current,
            longestStreak = longest,
            lastStudyEpochDay = last,
        )
    }

    fun formatExportedAt(
        exportedAtIso: String,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        if (exportedAtIso.isBlank()) return "Không rõ"
        val zonedDateTime = try {
            Instant.parse(exportedAtIso).atZone(zoneId)
        } catch (_: Exception) {
            try {
                OffsetDateTime.parse(exportedAtIso).atZoneSameInstant(zoneId)
            } catch (_: Exception) {
                return exportedAtIso
            }
        }
        return zonedDateTime.format(displayFormatter)
    }
}
