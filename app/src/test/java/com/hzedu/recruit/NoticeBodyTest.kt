package com.hzedu.recruit

import com.hzedu.recruit.data.NoticeBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoticeBodyTest {
    @Test
    fun shortNoticeStaysWhole() {
        val text = "报名已结束。"
        assertFalse(NoticeBody.shouldCollapse(text))
        assertEquals(text, NoticeBody.preview(text))
    }

    @Test
    fun collapsesAfterAboutOneHundredEightyCharacters() {
        val text = "甲".repeat(181)
        assertFalse(NoticeBody.shouldCollapse("甲".repeat(180)))
        assertTrue(NoticeBody.shouldCollapse(text))
        assertEquals("甲".repeat(180), NoticeBody.preview(text))
    }

    @Test
    fun previewEndsOnPunctuationInsteadOfMidSentence() {
        val text = "甲".repeat(150) + "。" + "乙".repeat(80)
        val preview = NoticeBody.preview(text)
        assertTrue(NoticeBody.shouldCollapse(text))
        assertTrue(preview.endsWith("。"))
        assertFalse(preview.contains("乙"))
    }

    @Test
    fun longSentenceBreaksAfterAClosingBracket() {
        val text = "甲".repeat(172) + "（72号）等文件规定后面还有一句。" + "乙".repeat(40)
        val preview = NoticeBody.preview(text)
        assertTrue(preview.endsWith("）"))
        assertFalse(preview.endsWith("规"))
        assertFalse(preview.contains("等文件"))
    }

    @Test
    fun previewDoesNotSplitANumberOrLatinWord() {
        val text = "甲".repeat(178) + "652号后面还有很多内容说明招聘条件。" + "乙".repeat(20)
        val preview = NoticeBody.preview(text)
        assertFalse(preview.contains("65"))
        assertTrue(preview.endsWith("甲"))
    }

    @Test
    fun sixLinesStayAndTheSeventhCollapses() {
        val six = (1..6).joinToString("\n") { "第${it}行" }
        val seven = (1..7).joinToString("\n") { "第${it}行" }
        assertFalse(NoticeBody.shouldCollapse(six))
        assertTrue(NoticeBody.shouldCollapse(seven))
        assertEquals(six, NoticeBody.preview(seven))
    }

    @Test
    fun oldHardCutOfTwoHundredTwentyCharactersLooksClipped() {
        val clipped = "甲".repeat(219) + "的"
        assertEquals(220, clipped.length)
        assertTrue(NoticeBody.storedLooksClipped(clipped))
        assertFalse(NoticeBody.storedLooksClipped(clipped.dropLast(1) + "。"))
        assertFalse(NoticeBody.storedLooksClipped("$clipped\n下一段"))
        assertFalse(NoticeBody.storedLooksClipped("甲".repeat(100)))
    }
}
