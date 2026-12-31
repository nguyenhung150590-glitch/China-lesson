package com.hskflashcard.ui.dictionary

import com.hskflashcard.data.model.VocabWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchNormalizerTest {

    private val niHao = VocabWord(
        id = "v1",
        hanzi = "你好",
        hanViet = "Nhĩ hảo",
        pinyin = "nǐ hǎo",
        meaningVi = "Xin chào",
        exampleHanzi = "你好！",
        examplePinyin = "Nǐ hǎo!",
        exampleVi = "Xin chào!",
    )

    private val shiEr = VocabWord(
        id = "v2",
        hanzi = "十二",
        hanViet = "Thập nhị",
        pinyin = "shí'èr",
        meaningVi = "Mười hai (số đếm)",
        exampleHanzi = "十二点。",
        examplePinyin = "Shí'èr diǎn.",
        exampleVi = "12 giờ.",
    )

    private val lvYou = VocabWord(
        id = "v3",
        hanzi = "旅游",
        hanViet = "Lữ du",
        pinyin = "lǚyóu",
        meaningVi = "Du lịch, đi chơi",
        exampleHanzi = "去旅游。",
        examplePinyin = "Qù lǚyóu.",
        exampleVi = "Đi du lịch.",
    )

    private val laoShi = VocabWord(
        id = "v4",
        hanzi = "老师",
        hanViet = null,
        pinyin = "lǎoshī",
        meaningVi = "Đứng lớp, giáo viên",
        exampleHanzi = "王老师。",
        examplePinyin = "Wáng lǎoshī.",
        exampleVi = "Thầy Vương.",
    )

    @Test
    fun normalizeStripsDiacriticsAndMapsVietnameseD() {
        assertEquals("di choi", SearchNormalizer.normalize("Đi   chơi"))
        assertEquals("dung lop", SearchNormalizer.normalize("Đứng lớp"))
        assertEquals("ni hao", SearchNormalizer.normalize("Nǐ Hǎo"))
        assertEquals("nihao", SearchNormalizer.normalizeCompact("nǐ hǎo"))
    }

    @Test
    fun matchesHanzi() {
        assertTrue(SearchNormalizer.matches(niHao, "你好"))
        assertTrue(SearchNormalizer.matches(niHao, "好"))
        assertFalse(SearchNormalizer.matches(niHao, "谢谢"))
    }

    @Test
    fun matchesTonedTonelessSpacelessAndVAliasPinyin() {
        assertTrue(SearchNormalizer.matches(niHao, "nǐ hǎo"))
        assertTrue(SearchNormalizer.matches(niHao, "ni hao"))
        assertTrue(SearchNormalizer.matches(niHao, "nihao"))
        assertTrue(SearchNormalizer.matches(niHao, "NIHAO"))
        assertTrue(SearchNormalizer.matches(shiEr, "shier"))
        assertTrue(SearchNormalizer.matches(shiEr, "shi er"))
        assertTrue(SearchNormalizer.matches(lvYou, "luyou"))
        assertTrue(SearchNormalizer.matches(lvYou, "lvyou"))
    }

    @Test
    fun matchesHanVietAndVietnameseMeaningWithOrWithoutAccents() {
        assertTrue(SearchNormalizer.matches(niHao, "Nhĩ hảo"))
        assertTrue(SearchNormalizer.matches(niHao, "nhi hao"))
        assertTrue(SearchNormalizer.matches(niHao, "xin chao"))
        assertTrue(SearchNormalizer.matches(shiEr, "so dem"))
        assertTrue(SearchNormalizer.matches(lvYou, "di choi"))
        assertTrue(SearchNormalizer.matches(laoShi, "dung lop"))
        assertTrue(SearchNormalizer.matches(laoShi, "giao vien"))
    }

    @Test
    fun blankQueryMatchesAllAndUnrelatedQueryReturnsFalse() {
        assertTrue(SearchNormalizer.matches(niHao, "   "))
        assertFalse(SearchNormalizer.matches(laoShi, "khong ton tai"))
    }
}
