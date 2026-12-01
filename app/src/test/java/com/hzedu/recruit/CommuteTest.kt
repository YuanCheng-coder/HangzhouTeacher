package com.hzedu.recruit

import com.hzedu.recruit.data.CommuteBand
import com.hzedu.recruit.data.CommuteMath
import com.hzedu.recruit.data.Geo
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommuteTest {
    @Test
    fun schoolNameIsUsedWhenTheTitleNamesOne() {
        val place = CommuteMath.placeOf(sample("杭州市和家园小学诚聘数学教师（非事业）", "西湖区"))
        assertEquals("和家园小学", place.search)
        assertTrue(place.schoolLevel)
    }

    @Test
    fun districtRecruitmentUsesTheDistrictCenter() {
        val place = CommuteMath.placeOf(sample("杭州市拱墅区教育局所属事业单位公开招聘专任教师拟聘用人员公示", "拱墅区"))
        assertFalse(place.schoolLevel)
        assertEquals("拱墅区", place.search)
    }

    @Test
    fun bandsSplitNearMediumAndFar() {
        assertEquals(CommuteBand.NEAR, CommuteMath.band(4.2))
        assertEquals(CommuteBand.MID, CommuteMath.band(12.0))
        assertEquals(CommuteBand.FAR, CommuteMath.band(28.0))
    }

    @Test
    fun distanceFromCityCenterToGongshuIsAShortCommute() {
        val km = CommuteMath.kilometers(CommuteMath.cityCenter(), CommuteMath.districtCenter("拱墅区")!!)
        assertTrue(km < 15)
    }

    private fun sample(title: String, district: String) = Notice(
        url = title,
        title = title,
        publishedOn = "2026-11-27",
        sourceId = "x",
        sourceName = "来源",
        district = district,
        employment = Employment.ESTABLISHMENT,
        stage = Stage.OPENING,
        headcount = null,
        signupText = null,
        excerpt = null,
        firstSeenAt = 0L,
    )
}
