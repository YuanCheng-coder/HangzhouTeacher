package com.hzedu.recruit

import com.hzedu.recruit.data.NoticeRules
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.RecruitChannel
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
    fun truncatedBinjiangAssessmentTitleStaysRelevant() {
        val result = NoticeRules.classify(
            "杭州高新区（滨江）教育局所属事业单位2026年8月直接考核招...",
            SourceMode.MIXED,
        )
        assertTrue(result.relevant)
        assertEquals(Employment.ESTABLISHMENT, result.employment)
        assertEquals(Stage.OPENING, result.stage)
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
    fun cityAnnouncementSummaryCoversCountConditionsExamAndBothChannels() {
        val text = "对通过资格初审人数不足招聘计划3倍的岗位不开考。" +
            "公开招聘事业编制人员171名。招聘对象包括在职教师、应届毕业生和社会人员。" +
            "应届毕业生须取得本科及以上学历。社会人员指具有研究生学历、硕士及以上学位的人员。" +
            "其他人员报名时必须具备适用的教师资格证书。部分2026届毕业生暂不要求提供教师资格证书。" +
            "年龄要求在1987年4月1日以后出生。考试包括笔试和面试。"
        val brief = NoticeRules.brief(text)
        assertEquals(171, brief.headcount)
        assertEquals(RecruitChannel.BOTH, brief.recruitChannel)
        assertEquals("笔试+面试", brief.exam)
        assertEquals("应届本科及以上，社会人员须研究生，多数岗位须有教师资格证，1987年4月后出生", brief.conditions)
    }

    @Test
    fun schoolTableSummarySumsPostsAndKeepsInterviewOnly() {
        val text = "现公开招聘高中教师。招聘岗位 序号 学科 招聘人数 1 语文 3 2 数学 2 3 物理 1 " +
            "招聘条件 1.研究生及以上学历，相关学科背景；2.有三年以上教学经验可适当放宽学历要求。" +
            "报名方式：由学校电话通知面试。"
        val brief = NoticeRules.brief(text)
        assertEquals(6, brief.headcount)
        assertEquals(RecruitChannel.UNKNOWN, brief.recruitChannel)
        assertEquals("面试", brief.exam)
        assertEquals("研究生及以上，三年以上教学经验可放宽学历", brief.conditions)
    }

    @Test
    fun campusOnlyAndSocialOnlyAreDistinct() {
        val campus = NoticeRules.brief("面向2026届高校应届毕业生校园招聘教师10名，只进行笔试。")
        assertEquals(10, campus.headcount)
        assertEquals(RecruitChannel.CAMPUS, campus.recruitChannel)
        assertEquals("笔试", campus.exam)

        val social = NoticeRules.brief(
            "面向社会公开招聘教师4名，不组织笔试，直接面试。报考条件：本科及以上学历，须取得教师资格证，35周岁以下。",
        )
        assertEquals(4, social.headcount)
        assertEquals(RecruitChannel.SOCIAL, social.recruitChannel)
        assertEquals("面试", social.exam)
        assertEquals("本科及以上，须有教师资格证，35周岁以下", social.conditions)
    }

    @Test
    fun salaryReadsMonthlyPayAndConvertsAnnualPay() {
        assertEquals(12000, NoticeRules.salaryMonthly("月薪8000-12000元"))
        assertEquals(12500, NoticeRules.salaryMonthly("年薪15万"))
        assertEquals(null, NoticeRules.salaryMonthly("报名费50元"))
    }

    @Test
    fun ratioWordingIsNotAHeadcount() {
        assertNull(NoticeRules.headcount("招聘计划3倍的岗位不开考"))
        assertEquals(1, NoticeRules.headcount("诚聘小学英语教师1名（非事业）"))
    }

    @Test
    fun bodyCanMarkEstablishmentWhenTheTitleDoesNot() {
        val body = "参加本次招聘被聘用的人员均列入事业编制。"
        assertEquals(Employment.ESTABLISHMENT, NoticeRules.refineEmployment(Employment.OTHER, body))
    }
}
