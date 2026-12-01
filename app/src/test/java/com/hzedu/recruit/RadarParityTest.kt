package com.hzedu.recruit

import com.hzedu.recruit.data.DeadlineLine
import com.hzedu.recruit.data.NoticeRules
import com.hzedu.recruit.data.SignupCalendar
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.Stage
import com.hzedu.recruit.ui.UiState
import com.hzedu.recruit.ui.filteredNotices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RadarParityTest {
    private val today = LocalDate.of(2026, 12, 1)

    @Test
    fun closingSoonIsSevenDaysInclusiveWhileStillSigning() {
        assertEquals(7L, NoticeRules.CLOSING_SOON_DAYS)
        assertTrue(NoticeRules.isClosingSoon(notice("today", signupText = until(12, 1)), today))
        assertTrue(NoticeRules.isClosingSoon(notice("edge", signupText = until(12, 8)), today))
        assertFalse(NoticeRules.isClosingSoon(notice("later", signupText = until(12, 9)), today))
        assertFalse(NoticeRules.isClosingSoon(notice("past", signupText = until(11, 30)), today))
        assertFalse(NoticeRules.isClosingSoon(notice("none"), today))
        assertFalse(
            NoticeRules.isClosingSoon(
                notice("progress", stage = Stage.PROGRESS, signupText = until(12, 4)),
                today,
            ),
        )
    }

    @Test
    fun fitsPreferencesMatchesDistrictOrSubjectAndIgnoresEmpty() {
        val westMath = notice("west-math", title = "诚聘数学教师", district = "西湖区")
        val eastChinese = notice("east-chinese", title = "诚聘小学语文教师", district = "滨江区")
        val eastMath = notice("east-math", title = "诚聘数学教师", district = "滨江区")
        val general = notice("general", title = "杭州市教育局公开招聘公告", district = "市本级")

        assertFalse(NoticeRules.fitsPreferences(westMath, emptySet(), emptySet()))
        assertFalse(NoticeRules.fitsPreferences(general, emptySet(), setOf("")))
        assertTrue(NoticeRules.fitsPreferences(westMath, setOf("西湖区"), emptySet()))
        assertFalse(NoticeRules.fitsPreferences(eastMath, setOf("西湖区"), emptySet()))
        assertTrue(NoticeRules.fitsPreferences(eastChinese, emptySet(), setOf("语文")))
        assertFalse(NoticeRules.fitsPreferences(eastMath, emptySet(), setOf("语文")))
        assertFalse(NoticeRules.fitsPreferences(general, emptySet(), setOf("语文")))
        assertTrue(NoticeRules.fitsPreferences(westMath, setOf("西湖区"), setOf("语文")))
        assertTrue(NoticeRules.fitsPreferences(eastChinese, setOf("西湖区"), setOf("语文")))
        assertFalse(NoticeRules.fitsPreferences(eastMath, setOf("西湖区"), setOf("语文")))
    }

    @Test
    fun calendarGroupsSigningDeadlinesAndRecentClosures() {
        assertEquals(14L, SignupCalendar.RECENT_DAYS)
        val sameDayLaterTitle = notice("b", title = "乙校招聘", signupText = until(12, 6))
        val sameDayEarlierTitle = notice("a", title = "甲校招聘", signupText = until(12, 6))
        val later = notice("later", title = "稍后", signupText = until(12, 20))
        val todayEnd = notice("today", title = "今天截止", signupText = until(12, 1))
        val recent = notice("recent", title = "近", signupText = until(11, 20))
        val boundary = notice("boundary", title = "边缘", signupText = until(11, 17))
        val tooOld = notice("old", title = "旧", signupText = until(11, 16))
        val may = notice("may", title = "五月", signupText = "报名时间：2026年5月6日—5月11日")
        val progress = notice("progress", title = "面试", stage = Stage.PROGRESS, signupText = until(12, 6))
        val publicity = notice("pub", title = "拟聘公示", stage = Stage.PUBLICITY, signupText = until(11, 20))
        val blank = notice("blank", title = "无时间")

        val board = SignupCalendar.collect(
            listOf(
                sameDayLaterTitle,
                later,
                todayEnd,
                recent,
                boundary,
                tooOld,
                may,
                progress,
                publicity,
                blank,
                sameDayEarlierTitle,
            ),
            today,
        )

        assertEquals(
            listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 6), LocalDate.of(2026, 12, 20)),
            board.upcoming.map { it.date },
        )
        assertEquals(listOf("甲校招聘", "乙校招聘"), board.upcoming[1].notices.map { it.title })
        assertEquals(
            listOf(LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 17)),
            board.recent.map { it.date },
        )
        assertEquals(listOf("拟聘公示", "近"), board.recent[0].notices.map { it.title })
        assertEquals(listOf(todayEnd), board.marked()[LocalDate.of(2026, 12, 1)])
        assertFalse(board.marked().containsKey(LocalDate.of(2026, 11, 16)))
        assertFalse(board.marked().containsKey(LocalDate.of(2026, 5, 11)))
    }

    @Test
    fun dayCaptionCountsFromToday() {
        val date = LocalDate.of(2026, 12, 6)
        val week = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")[date.dayOfWeek.value - 1]
        assertEquals("12月6日 $week · 剩5天", SignupCalendar.dayCaption(date, today))
        assertTrue(SignupCalendar.dayCaption(today, today).startsWith("12月1日") &&
            SignupCalendar.dayCaption(today, today).endsWith("今天"))
        assertTrue(SignupCalendar.dayCaption(today.plusDays(1), today).endsWith("明天"))
        assertTrue(SignupCalendar.dayCaption(today.minusDays(1), today).endsWith("昨天"))
        assertTrue(SignupCalendar.dayCaption(today.minusDays(11), today).endsWith("11天前"))
    }

    @Test
    fun deadlineLineStatesTheCutoffOnce() {
        assertEquals(
            DeadlineLine("报名截止 12月6日 · 剩5天", urgent = true),
            NoticeRules.deadlineLine(notice("open", signupText = until(12, 6)), today),
        )
        assertEquals(
            DeadlineLine("报名截止 12月8日 · 剩7天", urgent = true),
            NoticeRules.deadlineLine(notice("edge", signupText = until(12, 8)), today),
        )
        assertEquals(
            DeadlineLine("报名截止 12月1日 · 今日截止", urgent = true),
            NoticeRules.deadlineLine(notice("today", signupText = until(12, 1)), today),
        )
        assertEquals(
            DeadlineLine("报名截止 11月20日 · 已结束", urgent = false),
            NoticeRules.deadlineLine(notice("past", signupText = until(11, 20)), today),
        )
        assertEquals(
            DeadlineLine("报名截止 12月10日", urgent = false),
            NoticeRules.deadlineLine(
                notice("progress", stage = Stage.PROGRESS, signupText = until(12, 10)),
                today,
            ),
        )
        assertNull(NoticeRules.deadlineLine(notice("blank"), today))
    }

    @Test
    fun filteredNoticesClosingSoonRespectsDistrictEmploymentAndYear() {
        val soonWest = notice("soon-west", district = "西湖区", signupText = until(12, 5))
        val laterWest = notice("later-west", district = "西湖区", signupText = until(12, 9))
        val soonContract = notice(
            "soon-contract",
            district = "西湖区",
            employment = Employment.CONTRACT,
            signupText = until(12, 3),
        )
        val soonEast = notice("soon-east", district = "滨江区", signupText = until(12, 4))
        val oldYear = notice("old-year", publishedOn = "2025-12-01", signupText = until(12, 3))
        val state = UiState(
            notices = listOf(soonWest, laterWest, soonContract, soonEast, oldYear),
            closingSoonOnly = true,
            employment = Employment.ESTABLISHMENT,
            district = "西湖区",
        )
        assertEquals(listOf("soon-west"), filteredNotices(state, today).map { it.url })
    }

    @Test
    fun existingSigningAndEmploymentFiltersStay() {
        val open = notice("open", signupText = until(12, 20))
        val shut = notice("shut", signupText = until(11, 1))
        val contract = notice("contract", employment = Employment.CONTRACT, signupText = until(12, 3))
        val signing = UiState(notices = listOf(open, shut, contract), signingOnly = true)
        assertEquals(listOf("open", "contract"), filteredNotices(signing, today).map { it.url })

        val establishment = UiState(
            notices = listOf(open, contract),
            employment = Employment.ESTABLISHMENT,
        )
        assertEquals(listOf("open"), filteredNotices(establishment, today).map { it.url })
    }
}

private fun until(month: Int, day: Int): String = "报名截止：2026年${month}月${day}日"

private fun notice(
    url: String,
    title: String = "公开招聘教师",
    district: String = "西湖区",
    employment: Employment = Employment.ESTABLISHMENT,
    stage: Stage = Stage.OPENING,
    signupText: String? = null,
    publishedOn: String = "2026-11-20",
): Notice = Notice(
    url = url,
    title = title,
    publishedOn = publishedOn,
    sourceId = "test",
    sourceName = "测试",
    district = district,
    employment = employment,
    stage = stage,
    headcount = null,
    signupText = signupText,
    excerpt = null,
    firstSeenAt = 1L,
)
