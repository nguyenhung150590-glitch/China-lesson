package com.hskflashcard.ui.dictionary

import com.hskflashcard.data.model.VocabWord
import java.text.Normalizer
import java.util.Locale

object SearchNormalizer {
    private val COMBINING_MARKS_REGEX = Regex("\\p{Mn}+")
    private val WHITESPACE_RUN_REGEX = Regex("\\s+")
    private val COMPACT_STRIP_REGEX = Regex("[\\s'’\\-.,?!，。？！/()]+")
    private val UMLAUT_U_REGEX = Regex("[üǖǘǚǜÜǕǗǙǛ]")

    fun normalize(text: String): String {
        val replacedD = text
            .replace('đ', 'd')
            .replace('Đ', 'd')
        val decomposed = Normalizer.normalize(replacedD, Normalizer.Form.NFD)
        return COMBINING_MARKS_REGEX.replace(decomposed, "")
            .lowercase(Locale.ROOT)
            .replace(WHITESPACE_RUN_REGEX, " ")
            .trim()
    }

    fun normalizeCompact(text: String): String =
        normalize(text).replace(COMPACT_STRIP_REGEX, "")

    fun normalizePinyinVCompact(pinyin: String): String {
        val withV = UMLAUT_U_REGEX.replace(pinyin, "v")
        return normalizeCompact(withV)
    }

    fun matches(word: VocabWord, query: String): Boolean {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return true

        if (word.hanzi.contains(trimmedQuery, ignoreCase = true)) {
            return true
        }

        val normalizedQuery = normalize(trimmedQuery)
        val compactQuery = normalizeCompact(trimmedQuery)

        val normalizedPinyin = normalize(word.pinyin)
        val compactPinyin = normalizeCompact(word.pinyin)
        val compactPinyinV = normalizePinyinVCompact(word.pinyin)
        if (normalizedQuery.isNotEmpty() && normalizedPinyin.contains(normalizedQuery)) {
            return true
        }
        if (compactQuery.isNotEmpty() &&
            (compactPinyin.contains(compactQuery) || compactPinyinV.contains(compactQuery))
        ) {
            return true
        }

        if (normalizedQuery.isNotEmpty()) {
            val hanVietMatches = word.hanViet?.let { normalize(it).contains(normalizedQuery) } == true
            if (hanVietMatches) return true

            if (normalize(word.meaningVi).contains(normalizedQuery)) {
                return true
            }
        }

        return false
    }
}
