package com.hskflashcard.data

import com.hskflashcard.data.local.CourseAssetDataSource
import com.hskflashcard.data.local.RadicalAssetDataSource
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadicalsJsonParsingTest {

    @Test
    fun radicalsAssetMatchesGeneralSchema() {
        val jsonFile = File("src/main/assets/radicals.json")
        assertTrue("Expected asset file at ${jsonFile.absolutePath}", jsonFile.exists())

        val radicals = RadicalAssetDataSource.parseRadicals(jsonFile.readText())
        assertTrue("radicals list should not be empty", radicals.isNotEmpty())

        val seenIds = mutableSetOf<String>()
        radicals.forEach { item ->
            assertTrue("radical id blank", item.id.isNotBlank())
            assertTrue("duplicate radical id: ${item.id}", seenIds.add(item.id))
            assertTrue("radical blank for ${item.id}", item.radical.isNotBlank())
            if (item.variant != null) {
                assertTrue("variant blank when present for ${item.id}", item.variant.isNotBlank())
            }
            assertTrue("pinyin blank for ${item.id}", item.pinyin.isNotBlank())
            assertTrue("hanViet blank for ${item.id}", item.hanViet.isNotBlank())
            assertTrue("nameVi blank for ${item.id}", item.nameVi.isNotBlank())
            assertTrue("strokeCount must be > 0 for ${item.id}", item.strokeCount > 0)
            assertTrue("meaningVi blank for ${item.id}", item.meaningVi.isNotBlank())
            item.exampleChars.forEach { ch ->
                assertTrue("blank example char in ${item.id}", ch.isNotBlank())
            }
        }
    }

    @Test
    fun parseRadicalsSupportsWrappedObjectNumericIdsAndUnknownKeys() {
        val wrappedJson = """
            {
              "version": "1.0",
              "radicals": [
                {
                  "id": 1,
                  "radical": "亻",
                  "variant": "人",
                  "pinyin": "rén",
                  "hanViet": "Nhân",
                  "nameVi": "Bộ Nhân đứng",
                  "strokeCount": 2,
                  "meaningVi": "Người",
                  "extra": true
                },
                {
                  "id": "rad_口",
                  "radical": "口",
                  "pinyin": "kǒu",
                  "hanViet": "Khẩu",
                  "nameVi": "Bộ Khẩu",
                  "strokeCount": 3,
                  "meaningVi": "Miệng"
                }
              ]
            }
        """.trimIndent()

        val radicals = RadicalAssetDataSource.parseRadicals(wrappedJson)
        assertEquals(2, radicals.size)
        assertEquals("1", radicals[0].id)
        assertEquals("亻人", radicals[0].practiceHanzi())
        assertEquals("人", radicals[0].ttsText())
        assertNull(radicals[1].variant)
        assertTrue(radicals[1].exampleChars.isEmpty())
        assertEquals("口", radicals[1].practiceHanzi())
        assertEquals("口", radicals[1].ttsText())
    }

    @Test
    fun vocabWordStrokeCountIsOptionalAndBackwardCompatible() {
        val json = """
            {
              "level": "HSK 1",
              "version": "HSK 3.0",
              "lessons": [
                {
                  "id": "l1",
                  "lessonNumber": 1,
                  "titleHanzi": "你好",
                  "titlePinyin": "Nǐ hǎo",
                  "titleVi": "Xin chào",
                  "vocabularies": [
                    {
                      "id": "v1",
                      "hanzi": "你",
                      "pinyin": "nǐ",
                      "meaningVi": "Bạn",
                      "exampleHanzi": "你好！",
                      "examplePinyin": "Nǐ hǎo!",
                      "exampleVi": "Xin chào!"
                    },
                    {
                      "id": "v2",
                      "hanzi": "好",
                      "pinyin": "hǎo",
                      "meaningVi": "Tốt",
                      "exampleHanzi": "很好。",
                      "examplePinyin": "Hěn hǎo.",
                      "exampleVi": "Rất tốt.",
                      "strokeCount": 6
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val words = CourseAssetDataSource.parseCourse(json).lessons.single().vocabularies
        assertNull(words[0].strokeCount)
        assertEquals(6, words[1].strokeCount)
    }

    @Test
    fun parseRadicalsReturnsEmptyListOnBlankInput() {
        assertTrue(RadicalAssetDataSource.parseRadicals("   ").isEmpty())
    }
}
