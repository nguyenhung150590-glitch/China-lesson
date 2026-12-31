package com.hskflashcard.domain.coloring

import com.hskflashcard.data.model.ColorPaletteItem
import com.hskflashcard.data.model.ColoringArtwork
import com.hskflashcard.data.model.ColoringPlayMode
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.RadicalItem
import com.hskflashcard.data.model.VocabWord
import com.hskflashcard.ui.dictionary.SearchNormalizer
import kotlin.random.Random

data class AssignedPaletteEntry(
    val colorNumber: Int,
    val colorHex: String,
    val primaryLabel: String,
    val secondaryLabel: String,
    val detailTitle: String,
    val detailSubtitle: String,
    val paletteTtsText: String,
    val wrongTapSuffix: String,
    val revealDetailOnlyWhenCompleted: Boolean = false,
    val radicalId: String? = null,
    val vocabId: String? = null,
)

data class AssignedRegionLabel(
    val regionId: String,
    val colorNumber: Int,
    val canvasLabel: String,
    val ttsText: String,
    val wrongTapHint: String,
)

data class ColoringPuzzleAssignment(
    val artworkId: String,
    val mode: ColoringPlayMode,
    val paletteEntries: List<AssignedPaletteEntry>,
    val regionLabels: Map<String, AssignedRegionLabel>,
)

object ColoringPuzzleAssigner {

    fun assign(
        artwork: ColoringArtwork,
        radicals: List<RadicalItem>,
        vocabPool: List<VocabWord>,
        mode: ColoringPlayMode,
        progress: CourseProgress = CourseProgress(),
        seed: Long = artwork.id.hashCode().toLong(),
    ): ColoringPuzzleAssignment = when (mode) {
        ColoringPlayMode.BY_RADICAL -> assignByRadical(artwork, radicals, seed)
        ColoringPlayMode.BY_VOCAB -> assignByVocab(artwork, vocabPool, progress, seed)
        ColoringPlayMode.RELAX_NUMBER -> assignRelaxNumber(artwork)
    }

    private fun assignByRadical(
        artwork: ColoringArtwork,
        radicals: List<RadicalItem>,
        seed: Long,
    ): ColoringPuzzleAssignment {
        val sortedPalette = artwork.palette.sortedBy { it.number }
        val selectedRadicals = selectDistinctRadicals(
            radicals = radicals,
            needed = sortedPalette.size,
            seed = seed,
        )

        val charMembershipCount = mutableMapOf<String, Int>()
        selectedRadicals.forEach { radical ->
            radical.exampleChars
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .forEach { ch ->
                    charMembershipCount[ch] = (charMembershipCount[ch] ?: 0) + 1
                }
        }

        val allSelectedRadicalGlyphs = selectedRadicals
            .map { it.radical.trim() }
            .groupingBy { it }
            .eachCount()

        val entries = mutableListOf<AssignedPaletteEntry>()
        val regionLabels = mutableMapOf<String, AssignedRegionLabel>()

        sortedPalette.forEachIndexed { index, paletteItem ->
            val radical = selectedRadicals.getOrNull(index)
            val regionsForColor = artwork.regions.filter { it.colorNumber == paletteItem.number }

            if (radical == null) {
                entries += buildRelaxNumberEntry(paletteItem)
                regionsForColor.forEach { region ->
                    regionLabels[region.id] = buildRelaxNumberRegionLabel(region.id, paletteItem)
                }
                return@forEachIndexed
            }

            val chipLabel = formatRadicalChipLabel(radical)
            val shortHanViet = radical.hanViet.substringBefore("/").trim()
            val uniqueChars = radical.exampleChars
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .filter { (charMembershipCount[it] ?: 0) == 1 }

            val fallbackChars = when {
                uniqueChars.isNotEmpty() -> uniqueChars.shuffled(Random(seed + paletteItem.number * 31L))
                (allSelectedRadicalGlyphs[radical.radical.trim()] ?: 0) == 1 &&
                    (charMembershipCount[radical.radical.trim()] ?: 0) == 0 -> listOf(radical.radical.trim())
                else -> listOf(paletteItem.number.toString())
            }

            entries += AssignedPaletteEntry(
                colorNumber = paletteItem.number,
                colorHex = paletteItem.colorHex,
                primaryLabel = chipLabel,
                secondaryLabel = shortHanViet,
                detailTitle = "${radical.nameVi} ($chipLabel) · ${radical.pinyin}",
                detailSubtitle = radical.meaningVi,
                paletteTtsText = radical.ttsText(),
                wrongTapSuffix = "thuộc bộ $chipLabel ($shortHanViet)",
                revealDetailOnlyWhenCompleted = false,
                radicalId = radical.id,
            )

            regionsForColor.forEachIndexed { rIndex, region ->
                val ch = fallbackChars[rIndex % fallbackChars.size]
                regionLabels[region.id] = AssignedRegionLabel(
                    regionId = region.id,
                    colorNumber = paletteItem.number,
                    canvasLabel = ch,
                    ttsText = ch,
                    wrongTapHint = "「$ch」thuộc bộ $chipLabel ($shortHanViet)",
                )
            }
        }

        return ColoringPuzzleAssignment(
            artworkId = artwork.id,
            mode = ColoringPlayMode.BY_RADICAL,
            paletteEntries = entries,
            regionLabels = regionLabels,
        )
    }

    private fun selectDistinctRadicals(
        radicals: List<RadicalItem>,
        needed: Int,
        seed: Long,
    ): List<RadicalItem> {
        if (needed <= 0) return emptyList()
        val eligible = radicals
            .distinctBy { it.id }
            .filter { item -> item.exampleChars.any { it.isNotBlank() } }
            .shuffled(Random(seed))

        if (eligible.isEmpty()) return emptyList()

        val selected = mutableListOf<RadicalItem>()
        val selectedIds = mutableSetOf<String>()
        val usedChars = mutableSetOf<String>()

        // Pass 1: pick radicals whose exampleChars sets are completely disjoint.
        for (candidate in eligible) {
            if (selected.size >= needed) break
            val chars = candidate.exampleChars.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
            if (chars.none { it in usedChars }) {
                selected += candidate
                selectedIds += candidate.id
                usedChars += chars
            }
        }

        // Pass 2: allow minor overlap only if every radical in the resulting set keeps >= 1 unique char.
        if (selected.size < needed) {
            for (candidate in eligible) {
                if (selected.size >= needed) break
                if (candidate.id in selectedIds) continue
                val trial = selected + candidate
                if (allRadicalsKeepUniqueChar(trial)) {
                    selected += candidate
                    selectedIds += candidate.id
                }
            }
        }

        // Pass 3: fill remaining slots from any unused radicals so palette size stays complete.
        if (selected.size < needed) {
            for (candidate in eligible) {
                if (selected.size >= needed) break
                if (candidate.id in selectedIds) continue
                selected += candidate
                selectedIds += candidate.id
            }
        }

        return selected
    }

    private fun allRadicalsKeepUniqueChar(radicals: List<RadicalItem>): Boolean {
        val counts = mutableMapOf<String, Int>()
        val perRadical = radicals.map { radical ->
            radical.exampleChars.map { it.trim() }.filter { it.isNotEmpty() }.distinct().also { chars ->
                chars.forEach { ch -> counts[ch] = (counts[ch] ?: 0) + 1 }
            }
        }
        return perRadical.all { chars -> chars.any { ch -> (counts[ch] ?: 0) == 1 } }
    }

    private fun assignByVocab(
        artwork: ColoringArtwork,
        vocabPool: List<VocabWord>,
        progress: CourseProgress,
        seed: Long,
    ): ColoringPuzzleAssignment {
        val sortedPalette = artwork.palette.sortedBy { it.number }
        val cleanPool = vocabPool
            .distinctBy { it.id }
            .filter { it.hanzi.isNotBlank() && it.meaningVi.isNotBlank() }

        val starred = cleanPool.filter { it.id in progress.starredVocabIds }.shuffled(Random(seed + 1L))
        val srsTracked = cleanPool
            .filter { it.id !in progress.starredVocabIds && it.id in progress.srsStates }
            .shuffled(Random(seed + 2L))
        val learned = cleanPool
            .filter {
                it.id !in progress.starredVocabIds &&
                    it.id !in progress.srsStates &&
                    it.id in progress.learnedVocabIds
            }
            .shuffled(Random(seed + 3L))
        val remaining = cleanPool
            .filter {
                it.id !in progress.starredVocabIds &&
                    it.id !in progress.srsStates &&
                    it.id !in progress.learnedVocabIds
            }
            .shuffled(Random(seed + 4L))

        val orderedCandidates = starred + srsTracked + learned + remaining
        val selectedWords = mutableListOf<VocabWord>()
        val usedHanzi = mutableSetOf<String>()
        val usedMeanings = mutableSetOf<String>()

        for (word in orderedCandidates) {
            if (selectedWords.size >= sortedPalette.size) break
            val hanziKey = word.hanzi.trim()
            val meaningKey = SearchNormalizer.normalize(word.meaningVi)
            if (hanziKey in usedHanzi || meaningKey in usedMeanings) continue
            selectedWords += word
            usedHanzi += hanziKey
            usedMeanings += meaningKey
        }

        val entries = mutableListOf<AssignedPaletteEntry>()
        val regionLabels = mutableMapOf<String, AssignedRegionLabel>()

        sortedPalette.forEachIndexed { index, paletteItem ->
            val word = selectedWords.getOrNull(index)
            val regionsForColor = artwork.regions.filter { it.colorNumber == paletteItem.number }

            if (word == null) {
                entries += buildRelaxNumberEntry(paletteItem)
                regionsForColor.forEach { region ->
                    regionLabels[region.id] = buildRelaxNumberRegionLabel(region.id, paletteItem)
                }
                return@forEachIndexed
            }

            entries += AssignedPaletteEntry(
                colorNumber = paletteItem.number,
                colorHex = paletteItem.colorHex,
                primaryLabel = conciseMeaning(word.meaningVi),
                secondaryLabel = "",
                detailTitle = "${word.hanzi} · ${word.pinyin}",
                detailSubtitle = word.meaningVi,
                paletteTtsText = word.hanzi,
                wrongTapSuffix = "= ${word.meaningVi}",
                revealDetailOnlyWhenCompleted = true,
                vocabId = word.id,
            )

            regionsForColor.forEach { region ->
                regionLabels[region.id] = AssignedRegionLabel(
                    regionId = region.id,
                    colorNumber = paletteItem.number,
                    canvasLabel = word.hanzi.trim(),
                    ttsText = word.hanzi.trim(),
                    wrongTapHint = "「${word.hanzi.trim()}」= ${word.meaningVi}",
                )
            }
        }

        return ColoringPuzzleAssignment(
            artworkId = artwork.id,
            mode = ColoringPlayMode.BY_VOCAB,
            paletteEntries = entries,
            regionLabels = regionLabels,
        )
    }

    private fun assignRelaxNumber(artwork: ColoringArtwork): ColoringPuzzleAssignment {
        val sortedPalette = artwork.palette.sortedBy { it.number }
        val paletteByNumber = sortedPalette.associateBy { it.number }
        val entries = sortedPalette.map(::buildRelaxNumberEntry)
        val regionLabels = artwork.regions.associate { region ->
            val item = paletteByNumber[region.colorNumber]
            val label = if (item != null) {
                buildRelaxNumberRegionLabel(region.id, item)
            } else {
                AssignedRegionLabel(
                    regionId = region.id,
                    colorNumber = region.colorNumber,
                    canvasLabel = region.colorNumber.toString(),
                    ttsText = "",
                    wrongTapHint = "Ô này thuộc màu số ${region.colorNumber}",
                )
            }
            region.id to label
        }

        return ColoringPuzzleAssignment(
            artworkId = artwork.id,
            mode = ColoringPlayMode.RELAX_NUMBER,
            paletteEntries = entries,
            regionLabels = regionLabels,
        )
    }

    private fun buildRelaxNumberEntry(item: ColorPaletteItem): AssignedPaletteEntry =
        AssignedPaletteEntry(
            colorNumber = item.number,
            colorHex = item.colorHex,
            primaryLabel = item.number.toString(),
            secondaryLabel = "${item.hanzi} · ${item.pinyin}",
            detailTitle = "${item.number}. ${item.hanzi} · ${item.pinyin}",
            detailSubtitle = item.meaningVi,
            paletteTtsText = item.hanzi,
            wrongTapSuffix = "thuộc màu số ${item.number} (${item.hanzi})",
            revealDetailOnlyWhenCompleted = false,
        )

    private fun buildRelaxNumberRegionLabel(
        regionId: String,
        item: ColorPaletteItem,
    ): AssignedRegionLabel = AssignedRegionLabel(
        regionId = regionId,
        colorNumber = item.number,
        canvasLabel = item.number.toString(),
        ttsText = item.hanzi,
        wrongTapHint = "Ô này thuộc màu số ${item.number} (${item.hanzi} · ${item.meaningVi})",
    )

    internal fun formatRadicalChipLabel(radical: RadicalItem): String {
        val primary = radical.radical.trim()
        val rawVariant = radical.variant?.trim().orEmpty()
        if (rawVariant.isEmpty()) return primary
        val shortVariant = rawVariant.substringBefore("/").trim()
        return if (shortVariant.isEmpty() || shortVariant == primary) {
            primary
        } else {
            "$primary/$shortVariant"
        }
    }

    internal fun conciseMeaning(meaningVi: String): String {
        val cleaned = meaningVi
            .substringBefore(";")
            .substringBefore(",")
            .trim()
        return if (cleaned.length <= 16) cleaned else cleaned.take(15).trimEnd() + "…"
    }
}
