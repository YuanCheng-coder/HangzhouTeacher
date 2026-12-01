package com.hzedu.recruit

import com.hzedu.recruit.data.NoticeRules
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.SourceMode
import com.hzedu.recruit.model.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NoticeRulesTest {
    @Test
    fun contractSchoolPostIsAnOpening() {
        val result = NoticeRules.classify("杭州市和家园小学诚聘数学教师（非事业）", SourceMode.MIXED)
        assertTrue(result.relevant)
        assertEquals(Employment.CONTRACT, result.employment)
        assertEquals(Stage.OPENING, result.stage)
    }

    @Test
    fun cityInstitutionPostIsEstablishment() {
        val result = NoticeRules.classify("杭州市教育局所属事业单位2026年4月批次公开招聘公告", SourceMode.DEDICATED)
        assertTrue(result.relevant)
        assertEquals(Employment.ESTABLISHMENT, result.employment)
        assertEquals(Stage.OPENING, result.stage)
    }

    @Test
    fun interviewNoticeStaysOnTheSameRecruitment() {
        val result = NoticeRules.classify("杭州市教育局所属事业单位2026年4月批次公开招聘面试公告", SourceMode.DEDICATED)
        assertEquals(Employment.ESTABLISHMENT, result.employment)
        assertEquals(Stage.PROGRESS, result.stage)
    }

    @Test
    fun canteenAndQualificationPostsAreDropped() {
        assertFalse(NoticeRules.classify("杭州市西子湖小学诚聘食堂帮工（非事业）", SourceMode.MIXED).relevant)
        assertFalse(NoticeRules.classify("2026年下半年桐庐县初级中学教师资格认定工作通告", SourceMode.MIXED).relevant)
        assertFalse(NoticeRules.classify("拱墅区残疾人联合会2026年度公开招聘街道残联专职委员面试公告", SourceMode.MIXED).relevant)
    }

    @Test
    fun deadlineUsesTheLaterDateInTheSignupWindow() {
        assertEquals(LocalDate.of(2026, 5, 11), NoticeRules.deadline("报名时间：2026年5月6日—5月11日"))
        assertEquals(LocalDate.of(2026, 12, 4), NoticeRules.deadline("应聘人员应于发布公告之日起至2026年12月4日期间"))
        assertNull(NoticeRules.deadline("没有时间"))
    }

    @Test
    fun subjectFilterKeepsGeneralAnnouncements() {
        assertTrue(NoticeRules.matchesSubject("杭州市教育局所属事业单位公开招聘公告", setOf("语文")))
        assertTrue(NoticeRules.matchesSubject("诚聘小学语文教师", setOf("语文")))
        assertFalse(NoticeRules.matchesSubject("诚聘数学教师（非事业）", setOf("语文")))
    }

    @Test
    fun bodyCanMarkEstablishmentWhenTheTitleDoesNot() {
        val body = "参加本次招聘被聘用的人员均列入事业编制。"
        assertEquals(Employment.ESTABLISHMENT, NoticeRules.refineEmployment(Employment.OTHER, body))
    }
}
