package com.hzedu.recruit

import com.hzedu.recruit.data.NoticeOrder
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.Stage
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class NoticeOrderTest {
    private val today = LocalDate.of(2026, 12, 1)

    @Test
    fun weekKeepsOpeningsDueTodayThroughTheSeventhDay() {
        val todayDue = notice("today", signup = signup(today))
        val day7 = notice("day7", signup = signup(today.plusDays(7)))
        val selected = NoticeOrder.dueWithin(listOf(day7, todayDue), today)
        assertEquals(listOf("day7", "today"), selected.map { it.url })
    }

    @Test
    fun weekDropsYesterdayDayEightAndNoticesThatAreNotOpenings() {
        val yesterday = notice("yesterday", signup = signup(today.minusDays(1)))
        val day8 = notice("day8", signup = signup(today.plusDays(8)))
        val progress = notice("progress", stage = Stage.PROGRESS, signup = signup(today.plusDays(1)))
        val publicity = notice("publicity", stage = Stage.PUBLICITY, signup = signup(today.plusDays(2)))
        val noDate = notice("nodate", signup = "没有时间")
        val blank = notice("blank", signup = null)
        val endsLate = notice("ends-late", signup = "报名时间：2026年12月1日—12月9日")
        val endsOnDay7 = notice("ends-day7", signup = "报名时间：2026年12月6日—12月8日")
        val selected = NoticeOrder.dueWithin(
            listOf(yesterday, day8, progress, publicity, noDate, blank, endsLate, endsOnDay7),
            today,
        )
        assertEquals(listOf("ends-day7"), selected.map { it.url })
    }

    @Test
    fun dateComparatorPutsNewerPublicationsFirst() {
        val older = notice("older", publishedOn = "2026-10-01")
        val newer = notice("newer", publishedOn = "2026-11-15")
        val undated = notice("undated", publishedOn = null)
        val sorted = listOf(undated, older, newer).sortedWith(NoticeOrder.dateComparator())
        assertEquals(listOf("newer", "older", "undated"), sorted.map { it.url })
    }

    @Test
    fun distanceComparatorPutsNearestFirstAndLeavesUnmeasuredLast() {
        val near = notice("near", publishedOn = "2026-10-01")
        val far = notice("far", publishedOn = "2026-11-20")
        val missingNew = notice("missing-new", publishedOn = "2026-11-28")
        val missingOld = notice("missing-old", publishedOn = "2026-11-02")
        val kilometers = mapOf("near" to 4.0, "far" to 18.0)
        val sorted = listOf(far, missingOld, near, missingNew)
            .sortedWith(NoticeOrder.distanceComparator(kilometers))
        assertEquals(listOf("near", "far", "missing-new", "missing-old"), sorted.map { it.url })
    }

    @Test
    fun distanceComparatorBreaksEqualKilometersByNewerDateThenUrl() {
        val older = notice("older", publishedOn = "2026-10-01")
        val newer = notice("newer", publishedOn = "2026-11-01")
        val b = notice("b", publishedOn = "2026-11-01")
        val a = notice("a", publishedOn = "2026-11-01")
        val kilometers = mapOf("older" to 6.0, "newer" to 6.0, "a" to 6.0, "b" to 6.0)
        val sorted = listOf(older, b, newer, a).sortedWith(NoticeOrder.distanceComparator(kilometers))
        assertEquals(listOf("a", "b", "newer", "older"), sorted.map { it.url })
    }

    @Test
    fun arrangeRanksSubjectAndNearCommuteAheadOfANewerFarPost() {
        val far = notice("far", title = "诚聘语文教师", publishedOn = "2026-11-20")
        val near = notice("near", title = "诚聘数学教师", publishedOn = "2026-10-01", headcount = 8, salary = 12000)
        val input = listOf(far, near)
        val kilometers = mapOf("near" to 1.0, "far" to 20.0)
        val ranked = NoticeOrder.arrange(
            input,
            byDistance = false,
            kilometers = kilometers,
            subjects = setOf("数学"),
            today = today,
        )
        assertEquals(listOf("near", "far"), ranked.map { it.url })
        assertEquals(listOf("near", "far"), NoticeOrder.arrange(input, byDistance = true, kilometers).map { it.url })
    }

    @Test
    fun thisWeekPutsTheNearerCommuteAheadOfASoonerFarDeadline() {
        val soonFar = notice("soon-far", publishedOn = "2026-11-28", signup = signup(today.plusDays(1)))
        val laterNear = notice("later-near", publishedOn = "2026-11-01", signup = signup(today.plusDays(6)))
        val unmeasured = notice("plain", publishedOn = "2026-11-30", signup = signup(today))
        val ordered = NoticeOrder.thisWeekToApply(
            listOf(soonFar, unmeasured, laterNear),
            today,
            mapOf("soon-far" to 22.0, "later-near" to 3.0),
        )
        assertEquals(listOf("later-near", "soon-far", "plain"), ordered.map { it.url })
    }

    @Test
    fun thisWeekWithoutDistanceUsesTheSoonerDeadline() {
        val later = notice("later", publishedOn = "2026-11-28", signup = signup(today.plusDays(6)))
        val sooner = notice("sooner", publishedOn = "2026-11-01", signup = signup(today.plusDays(1)))
        val todayDue = notice("today", publishedOn = "2026-10-01", signup = signup(today))
        val ordered = NoticeOrder.thisWeekToApply(listOf(later, sooner, todayDue), today)
        assertEquals(listOf("today", "sooner", "later"), ordered.map { it.url })
    }

    @Test
    fun favoritesFollowTheSavedUrlOrderAndSkipMissingOnes() {
        val notices = listOf(notice("a"), notice("b"), notice("c"))
        val picked = NoticeOrder.favorites(notices, listOf("c", "missing", "a", "a"))
        assertEquals(listOf("c", "a"), picked.map { it.url })
    }

    private fun signup(date: LocalDate): String =
        "报名截止：${date.year}年${date.monthValue}月${date.dayOfMonth}日"

    private fun notice(
        url: String,
        title: String = url,
        publishedOn: String? = "2026-11-20",
        stage: Stage = Stage.OPENING,
        signup: String? = null,
        headcount: Int? = null,
        salary: Int? = null,
    ) = Notice(
        url = url,
        title = title,
        publishedOn = publishedOn,
        sourceId = "x",
        sourceName = "来源",
        district = "西湖区",
        employment = Employment.ESTABLISHMENT,
        stage = stage,
        headcount = headcount,
        salaryMonthly = salary,
        signupText = signup,
        excerpt = null,
        firstSeenAt = 0L,
    )
}
