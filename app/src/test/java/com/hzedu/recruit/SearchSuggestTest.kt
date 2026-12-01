package com.hzedu.recruit

import com.hzedu.recruit.data.SearchSuggest
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchSuggestTest {
    @Test
    fun pinyinAndHomophoneFindTheSchoolWithoutTheFullName() {
        val terms = SearchSuggest.terms(listOf(notice("杭州市和家园小学诚聘数学教师（非事业）")))
        val byPinyin = SearchSuggest.suggest("hejiayuan", terms).map { it.label }
        val byInitials = SearchSuggest.suggest("hjy", terms).map { it.label }
        val byHomophone = SearchSuggest.suggest("河家园", terms).map { it.label }
        assertTrue(byPinyin.contains("和家园小学"))
        assertTrue(byInitials.contains("和家园小学"))
        assertTrue(byHomophone.contains("和家园小学"))
        assertEquals("拼音", SearchSuggest.suggest("hejiayuan", terms).first { it.label == "和家园小学" }.reason)
        assertEquals("谐音", SearchSuggest.suggest("河家园", terms).first { it.label == "和家园小学" }.reason)
    }

    @Test
    fun noticeMatchAcceptsPinyinInTheTitle() {
        assertTrue(SearchSuggest.matches("yuwen", "诚聘小学语文教师"))
        assertTrue(SearchSuggest.matches("西胡", "杭州市西湖区文三路"))
    }

    private fun notice(title: String) = Notice(
        url = title,
        title = title,
        publishedOn = "2026-11-24",
        sourceId = "xihu",
        sourceName = "西湖区·学校招聘",
        district = "西湖区",
        employment = Employment.CONTRACT,
        stage = Stage.OPENING,
        headcount = 1,
        signupText = null,
        excerpt = null,
        firstSeenAt = 0L,
    )
}
