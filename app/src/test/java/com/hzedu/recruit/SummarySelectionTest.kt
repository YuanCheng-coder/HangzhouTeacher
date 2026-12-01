package com.hzedu.recruit

import com.hzedu.recruit.data.noticesNeedingSummary
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.Stage
import org.junit.Assert.assertEquals
import org.junit.Test

class SummarySelectionTest {
    @Test
    fun rulesPassKeepsTheThirtyNewestThatStillNeedABody() {
        val notices = (1..40).map { index ->
            notice("u$index", publishedOn = date(index), summarized = index == 40)
        }
        val picked = noticesNeedingSummary(notices, llmEnabled = false, year = "2026")
        assertEquals((39 downTo 10).map { "u$it" }, picked.map { it.url })
    }

    @Test
    fun llmPassStopsAfterTwelve() {
        val notices = (1..20).map { index ->
            notice("u$index", publishedOn = date(index))
        }
        val picked = noticesNeedingSummary(notices, llmEnabled = true, year = "2026")
        assertEquals((20 downTo 9).map { "u$it" }, picked.map { it.url })
    }

    @Test
    fun llmPassStillReadsRuleBriefsThatTheModelHasNotSeen() {
        val notices = (1..20).map { index ->
            notice(
                "u$index",
                publishedOn = date(index),
                summarized = true,
                briefByLlm = index < 15,
            )
        }
        val picked = noticesNeedingSummary(notices, llmEnabled = true, year = "2026")
        assertEquals((20 downTo 15).map { "u$it" }, picked.map { it.url })
    }

    @Test
    fun oldNoticesStayOutUnlessTheTitleIsStillCutOff() {
        val old = notice("old", publishedOn = "2025-12-01")
        val cut = notice("cut", publishedOn = "2025-12-02", title = "余杭区公开招聘…")
        val picked = noticesNeedingSummary(listOf(old, cut), llmEnabled = false, year = "2026")
        assertEquals(listOf("cut"), picked.map { it.url })
    }

    @Test
    fun clippedBodyIsReadAgain() {
        val clipped = notice(
            "clip",
            publishedOn = "2026-03-01",
            summarized = true,
            briefByLlm = true,
            excerpt = "甲".repeat(219) + "的",
        )
        val done = notice(
            "done",
            publishedOn = "2026-03-02",
            summarized = true,
            briefByLlm = true,
            excerpt = "报名已结束。",
        )
        val picked = noticesNeedingSummary(listOf(clipped, done), llmEnabled = true, year = "2026")
        assertEquals(listOf("clip"), picked.map { it.url })
    }

    private fun date(index: Int): String {
        val month = (index - 1) / 28 + 1
        val day = (index - 1) % 28 + 1
        return "2026-%02d-%02d".format(month, day)
    }

    private fun notice(
        url: String,
        publishedOn: String?,
        title: String = "杭州市余杭区公开招聘事业编制教师公告",
        summarized: Boolean = false,
        briefByLlm: Boolean = false,
        excerpt: String? = "正文",
    ) = Notice(
        url = url,
        title = title,
        publishedOn = publishedOn,
        sourceId = "x",
        sourceName = "来源",
        district = "余杭区",
        employment = Employment.ESTABLISHMENT,
        stage = Stage.OPENING,
        headcount = null,
        signupText = null,
        excerpt = excerpt,
        firstSeenAt = 0L,
        summarized = summarized,
        briefByLlm = briefByLlm,
    )
}
