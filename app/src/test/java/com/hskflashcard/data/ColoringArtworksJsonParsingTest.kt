package com.hskflashcard.data

import com.hskflashcard.data.local.ColoringAssetDataSource
import com.hskflashcard.data.local.RadicalAssetDataSource
import com.hskflashcard.data.model.ArtworkUnlockType
import com.hskflashcard.data.model.ColoringPlayMode
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.RadicalItem
import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.VocabWord
import com.hskflashcard.domain.coloring.ColoringPuzzleAssigner
import java.io.File
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ColoringArtworksJsonParsingTest {

    private val validHexRegex = Regex("^#[0-9A-Fa-f]{6}$")
    private val validSvgStartRegex = Regex("^\\s*[Mm]\\s+-?\\d")

    @Test
    fun realColoringArtworksAssetIsValidAndUnambiguousWithReal60Radicals() {
        val artworksFile = File("src/main/assets/coloring_artworks.json")
        val radicalsFile = File("src/main/assets/radicals.json")
        assertTrue("Expected ${artworksFile.absolutePath}", artworksFile.exists())
        assertTrue("Expected ${radicalsFile.absolutePath}", radicalsFile.exists())

        val artworks = ColoringAssetDataSource.parseArtworks(artworksFile.readText())
        val radicals = RadicalAssetDataSource.parseRadicals(radicalsFile.readText())

        assertEquals(6, artworks.size)
        assertEquals(
            listOf(
                "art_01_lantern",
                "art_02_tea",
                "art_03_lotus",
                "art_04_panda",
                "art_05_mountain",
                "art_06_pagoda",
            ),
            artworks.map { it.id },
        )
        assertEquals(ArtworkUnlockType.FREE, artworks[0].unlockType)
        assertEquals(ArtworkUnlockType.COMPLETED_LESSONS, artworks[1].unlockType)
        assertEquals(1, artworks[1].unlockThreshold)
        assertEquals(ArtworkUnlockType.COMPLETED_LESSONS, artworks[2].unlockType)
        assertEquals(2, artworks[2].unlockThreshold)
        assertEquals(ArtworkUnlockType.COMPLETED_LESSONS, artworks[3].unlockType)
        assertEquals(3, artworks[3].unlockThreshold)
        assertEquals(ArtworkUnlockType.COMPLETED_LESSONS, artworks[4].unlockType)
        assertEquals(5, artworks[4].unlockThreshold)
        assertEquals(ArtworkUnlockType.STREAK_DAYS, artworks[5].unlockType)
        assertEquals(3, artworks[5].unlockThreshold)

        val seenArtworkIds = mutableSetOf<String>()
        val radicalsById = radicals.associateBy { it.id }

        artworks.forEach { artwork ->
            assertTrue("Duplicate artwork id ${artwork.id}", seenArtworkIds.add(artwork.id))
            assertTrue("Blank titleHanzi in ${artwork.id}", artwork.titleHanzi.isNotBlank())
            assertTrue("Blank titlePinyin in ${artwork.id}", artwork.titlePinyin.isNotBlank())
            assertTrue("Blank titleVi in ${artwork.id}", artwork.titleVi.isNotBlank())
            assertTrue("Palette size out of 6..8 in ${artwork.id}", artwork.palette.size in 6..8)
            assertTrue("Region count out of 20..32 in ${artwork.id}", artwork.regions.size in 20..32)

            val paletteNumbers = artwork.palette.map { it.number }.toSet()
            assertEquals("Duplicate palette numbers in ${artwork.id}", artwork.palette.size, paletteNumbers.size)
            artwork.palette.forEach { item ->
                assertTrue("Invalid hex ${item.colorHex} in ${artwork.id}", validHexRegex.matches(item.colorHex))
                assertTrue("Blank color hanzi in ${artwork.id}", item.hanzi.isNotBlank())
                assertTrue("Blank color pinyin in ${artwork.id}", item.pinyin.isNotBlank())
                assertTrue("Blank color meaningVi in ${artwork.id}", item.meaningVi.isNotBlank())
            }

            val seenRegionIds = mutableSetOf<String>()
            val usedColors = mutableSetOf<Int>()
            artwork.regions.forEach { region ->
                assertTrue("Duplicate region id ${region.id} in ${artwork.id}", seenRegionIds.add(region.id))
                assertTrue("Unknown colorNumber ${region.colorNumber} in ${region.id}", region.colorNumber in paletteNumbers)
                assertTrue("Blank or invalid pathData in ${region.id}", validSvgStartRegex.containsMatchIn(region.pathData))
                assertTrue("labelX out of viewBox in ${region.id}", region.labelX in 0f..artwork.viewBoxWidth)
                assertTrue("labelY out of viewBox in ${region.id}", region.labelY in 0f..artwork.viewBoxHeight)
                usedColors += region.colorNumber
            }
            assertEquals("Unused palette colors in ${artwork.id}", paletteNumbers, usedColors)

            for (i in artwork.regions.indices) {
                for (j in i + 1 until artwork.regions.size) {
                    val a = artwork.regions[i]
                    val b = artwork.regions[j]
                    val dist = hypot((a.labelX - b.labelX).toDouble(), (a.labelY - b.labelY).toDouble())
                    assertTrue(
                        "Labels too close in ${artwork.id}: ${a.id} & ${b.id} ($dist)",
                        dist >= 45.0,
                    )
                }
            }

            // Crucial ambiguity check across all 60 real radicals!
            val assignment = ColoringPuzzleAssigner.assign(
                artwork = artwork,
                radicals = radicals,
                vocabPool = emptyList(),
                mode = ColoringPlayMode.BY_RADICAL,
            )
            assertEquals(artwork.palette.size, assignment.paletteEntries.size)
            val chosenRadicalsByColor = assignment.paletteEntries.associate { entry ->
                val rad = radicalsById[entry.radicalId]
                assertTrue("Missing radical assignment for color ${entry.colorNumber} in ${artwork.id}", rad != null)
                entry.colorNumber to rad!!
            }
            assertEquals(
                "Duplicate radicals selected in ${artwork.id}",
                artwork.palette.size,
                chosenRadicalsByColor.values.map { it.id }.toSet().size,
            )

            artwork.regions.forEach { region ->
                val assignedLabel = assignment.regionLabels[region.id]?.canvasLabel.orEmpty()
                assertTrue("Blank canvas label for ${region.id}", assignedLabel.isNotBlank())
                chosenRadicalsByColor.forEach { (otherColor, otherRadical) ->
                    if (otherColor != region.colorNumber) {
                        assertFalse(
                            "Ambiguous char '$assignedLabel' in ${artwork.id} region ${region.id} also appears in radical ${otherRadical.radical} (color $otherColor)",
                            assignedLabel in otherRadical.exampleChars,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun byRadicalExcludesSharedCharacterWhenOverlappingRadicalsAreBothChosen() {
        val artworks = ColoringAssetDataSource.parseArtworks(
            File("src/main/assets/coloring_artworks.json").readText(),
        )
        val tinyArtwork = artworks.first().copy(
            palette = artworks.first().palette.take(2),
            regions = listOf(
                artworks.first().regions[0].copy(id = "r1", colorNumber = 1),
                artworks.first().regions[1].copy(id = "r2", colorNumber = 1),
                artworks.first().regions[2].copy(id = "r3", colorNumber = 2),
                artworks.first().regions[3].copy(id = "r4", colorNumber = 2),
            ),
        )
        val overlappingRadicals = listOf(
            RadicalItem("rad_sun", "日", null, "rì", "Nhật", "Bộ Nhật", 4, "Mặt trời", listOf("明", "早", "晴")),
            RadicalItem("rad_moon", "月", null, "yuè", "Nguyệt", "Bộ Nguyệt", 4, "Mặt trăng", listOf("明", "朋", "期")),
        )

        val assignment = ColoringPuzzleAssigner.assign(
            artwork = tinyArtwork,
            radicals = overlappingRadicals,
            vocabPool = emptyList(),
            mode = ColoringPlayMode.BY_RADICAL,
            seed = 7L,
        )

        val assignedLabels = assignment.regionLabels.values.map { it.canvasLabel }.toSet()
        assertFalse("Shared char '明' must never be assigned", "明" in assignedLabels)
        assertTrue(assignedLabels.all { it in setOf("早", "晴", "朋", "期") })
    }

    @Test
    fun byVocabPrioritizesStarredAndSrsDeduplicatesAndRelaxNumberUsesNumbers() {
        val artwork = ColoringAssetDataSource.parseArtworks(
            File("src/main/assets/coloring_artworks.json").readText(),
        ).first().let { base ->
            base.copy(
                palette = base.palette.take(3),
                regions = listOf(
                    base.regions[0].copy(id = "r1", colorNumber = 1),
                    base.regions[1].copy(id = "r2", colorNumber = 2),
                    base.regions[2].copy(id = "r3", colorNumber = 3),
                ),
            )
        }
        val words = listOf(
            VocabWord("w_star", "猫", "Miêu", "māo", "Con mèo", "猫。", "Māo.", "Mèo."),
            VocabWord("w_dup_meaning", "猫咪", "Miêu mễ", "māomī", "con mèo", "猫咪。", "Māomī.", "Mèo."),
            VocabWord("w_srs", "狗", "Cẩu", "gǒu", "Con chó", "狗。", "Gǒu.", "Chó."),
            VocabWord("w_learned", "茶", "Trà", "chá", "Trà", "茶。", "Chá.", "Trà."),
            VocabWord("w_extra", "水", "Thủy", "shuǐ", "Nước", "水。", "Shuǐ.", "Nước."),
        )
        val progress = CourseProgress(
            starredVocabIds = setOf("w_star", "w_dup_meaning"),
            srsStates = mapOf("w_srs" to SrsCardState("w_srs", 1, 2.5, 1, 20_000L)),
            learnedVocabIds = setOf("w_learned"),
        )

        val vocabAssignment = ColoringPuzzleAssigner.assign(
            artwork = artwork,
            radicals = emptyList(),
            vocabPool = words,
            mode = ColoringPlayMode.BY_VOCAB,
            progress = progress,
            seed = 42L,
        )
        assertEquals(setOf("w_star", "w_srs", "w_learned"), vocabAssignment.paletteEntries.map { it.vocabId }.toSet())
        assertTrue(vocabAssignment.paletteEntries.all { it.revealDetailOnlyWhenCompleted })

        val numberAssignment = ColoringPuzzleAssigner.assign(
            artwork = artwork,
            radicals = emptyList(),
            vocabPool = words,
            mode = ColoringPlayMode.RELAX_NUMBER,
        )
        assertEquals(listOf("1", "2", "3"), numberAssignment.paletteEntries.map { it.primaryLabel })
        assertEquals("1", numberAssignment.regionLabels["r1"]?.canvasLabel)
        assertEquals("2", numberAssignment.regionLabels["r2"]?.canvasLabel)
        assertEquals("3", numberAssignment.regionLabels["r3"]?.canvasLabel)
    }

    @Test
    fun parseArtworksSupportsWrappedObjectAndBlankInput() {
        assertTrue(ColoringAssetDataSource.parseArtworks("  \n ").isEmpty())
        val wrapped = """
            {
              "version": "1.0",
              "artworks": [
                {
                  "id": "a1",
                  "titleHanzi": "红",
                  "titlePinyin": "hóng",
                  "titleVi": "Đỏ",
                  "unlockType": "FREE",
                  "palette": [
                    { "number": 1, "colorHex": "#FF0000", "hanzi": "红", "pinyin": "hóng", "meaningVi": "Đỏ" }
                  ],
                  "regions": [
                    { "id": "r1", "colorNumber": 1, "pathData": "M 0 0 L 100 0 L 100 100 L 0 100 Z", "labelX": 50, "labelY": 50 }
                  ]
                }
              ]
            }
        """.trimIndent()
        val parsed = ColoringAssetDataSource.parseArtworks(wrapped)
        assertEquals(1, parsed.size)
        assertEquals("a1", parsed[0].id)
    }
}
