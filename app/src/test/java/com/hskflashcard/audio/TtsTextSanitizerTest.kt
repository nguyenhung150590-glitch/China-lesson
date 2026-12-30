package com.hskflashcard.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class TtsTextSanitizerTest {

    @Test
    fun removesExtraSpacesBetweenChineseCharactersAndPreservesPunctuation() {
        val raw = "  你 好 ，  我 叫   李 文 ！  "
        assertEquals("你好，我叫李文！", ChineseTtsHelper.sanitizeTtsText(raw))
    }

    @Test
    fun preservesSingleSpaceForLatinWordsWhileCollapsingRuns() {
        val raw = "  HSK   1   你好  "
        assertEquals("HSK 1 你好", ChineseTtsHelper.sanitizeTtsText(raw))
    }

    @Test
    fun preservesChineseAndAsciiPunctuation() {
        val raw = "我 不是 老师 ， 我 是 学生 。"
        assertEquals("我不是老师，我是学生。", ChineseTtsHelper.sanitizeTtsText(raw))
        assertEquals("你好, 世界?", ChineseTtsHelper.sanitizeTtsText("  你好,   世界?  "))
    }

    @Test
    fun blankTextReturnsEmptyString() {
        assertEquals("", ChineseTtsHelper.sanitizeTtsText("   \t\n  "))
    }
}
