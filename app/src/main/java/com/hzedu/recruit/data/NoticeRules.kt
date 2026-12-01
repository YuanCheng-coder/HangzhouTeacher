package com.hzedu.recruit.data

import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.SourceMode
import com.hzedu.recruit.model.Stage
import java.time.DateTimeException
import java.time.LocalDate

data class Classification(
    val relevant: Boolean,
    val employment: Employment = Employment.OTHER,
    val stage: Stage = Stage.OTHER,
)

/**
 * 用标题判断是不是教师招聘，以及编制 / 编外、公告阶段。
 * 正文只在标题写明「未注明」时再用来确认用人性质。
 */
object NoticeRules {
    private val contractWords = listOf("编外", "非事业", "非编", "劳动合同", "合同制", "代课", "顶岗")
    private val establishmentWords = listOf("事业编制", "事业教师", "纳入事业编制", "列入事业编制")
    private val teacherWords = listOf("教师", "教职工", "幼师", "幼教", "教学科研", "教研员", "教研人员", "代课", "顶岗")
    private val orgWords = listOf("教育局", "教育系统", "中小学", "幼儿园", "中学", "小学", "职高", "中职", "技师学院", "学校")
    private val hireWords = listOf("招聘", "诚聘", "招录", "人才引进", "拟聘", "拟录", "入围", "面试", "笔试", "公示", "报到")
    private val sideJobs = listOf("食堂", "保育员", "保健", "大厨", "帮厨", "校医", "帮工", "保安", "社区工作者", "残联", "网格员")
    private val progressWords = listOf("成绩", "入围", "面试", "笔试", "考察", "体检", "准考证", "不开考", "核减", "报到", "资格再审", "递补")

    val subjects = listOf(
        "语文", "数学", "英语", "科学", "物理", "化学", "生物", "政治", "历史", "地理",
        "体育", "音乐", "美术", "信息", "心理", "幼儿园", "小学", "初中", "高中",
    )

    fun classify(title: String, mode: SourceMode): Classification {
        if (!relevant(title, mode)) return Classification(relevant = false)
        return Classification(relevant = true, employment = employment(title), stage = stage(title))
    }

    fun refineEmployment(current: Employment, body: String): Employment {
        if (current != Employment.OTHER) return current
        if (body.contains("列入事业编制") || body.contains("纳入事业编制") || body.contains("均列入事业编制")) {
            return Employment.ESTABLISHMENT
        }
        if (body.contains("编外") || body.contains("劳动合同制") || body.contains("非事业编制人员") || body.contains("均为非事业")) {
            return Employment.CONTRACT
        }
        return current
    }

    fun headcount(text: String): Int? {
        val match = Regex("(?:招聘|计划指标|拟聘用|录用)[^\\d\\n]{0,16}(\\d{1,4})\\s*[人名]").find(text)
            ?: return null
        return match.groupValues[1].toIntOrNull()?.takeIf { it in 1..5000 }
    }

    fun signupSnippet(text: String): String? {
        val index = text.indexOf("报名时间").takeIf { it >= 0 }
            ?: text.indexOf("报名截止").takeIf { it >= 0 }
            ?: return null
        return text.substring(index, minOf(text.length, index + 80))
            .replace(Regex("\\s+"), "")
            .take(72)
    }

    /** 报名窗口里出现的最晚日期，当作报名截止日。 */
    fun deadline(text: String?): LocalDate? {
        if (text.isNullOrBlank()) return null
        var last: LocalDate? = null
        var year: Int? = null
        for (match in Regex("(\\d{4})年(\\d{1,2})月(\\d{1,2})日").findAll(text)) {
            val date = dateOrNull(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
                ?: continue
            year = date.year
            val current = last
            if (current == null || date.isAfter(current)) last = date
        }
        for (match in Regex("(?<!年)(\\d{1,2})月(\\d{1,2})日").findAll(text)) {
            val date = dateOrNull(year ?: LocalDate.now().year, match.groupValues[1].toInt(), match.groupValues[2].toInt())
                ?: continue
            val current = last
            if (current == null || date.isAfter(current)) last = date
        }
        for (match in Regex("(20\\d{2})[-/](\\d{1,2})[-/](\\d{1,2})").findAll(text)) {
            val date = dateOrNull(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
                ?: continue
            val current = last
            if (current == null || date.isAfter(current)) last = date
        }
        return last
    }

    fun isSigning(notice: Notice, today: LocalDate): Boolean {
        if (notice.stage != Stage.OPENING) return false
        val end = deadline(notice.signupText) ?: return false
        return !end.isBefore(today)
    }

    fun matchesSubject(title: String, selected: Set<String>): Boolean {
        if (selected.isEmpty()) return true
        val mentioned = subjects.filter { it in title }
        if (mentioned.isEmpty()) return true
        return mentioned.any { it in selected }
    }

    private fun relevant(title: String, mode: SourceMode): Boolean {
        if (("教师资格认定" in title || "资格认定工作" in title || "教师资格考试" in title) && "招聘" !in title) {
            return false
        }
        if ("教师资格" in title && "招聘" !in title && "再审" !in title) return false
        if ("职称" in title && "招聘" !in title && "诚聘" !in title) return false
        if (sideJobs.any { it in title } && "教师" !in title) return false
        val teacher = teacherWords.any { it in title }
        val hire = hireWords.any { it in title }
        val org = orgWords.any { it in title }
        if (mode == SourceMode.DEDICATED) {
            if (teacher) return true
            if (hire && org) return true
            if (("公开招聘" in title || "招聘公告" in title || "诚聘" in title) && sideJobs.none { it in title }) {
                return true
            }
            return false
        }
        if (teacher && (hire || "公告" in title || "公示" in title)) return true
        if (("教育局" in title || "教育系统" in title) && ("招聘" in title || "诚聘" in title || "拟聘" in title)) {
            return true
        }
        return false
    }

    private fun employment(title: String): Employment {
        if (contractWords.any { it in title }) return Employment.CONTRACT
        if (establishmentWords.any { it in title }) return Employment.ESTABLISHMENT
        if (("事业单位" in title || "公办" in title) && "招聘" in title) return Employment.ESTABLISHMENT
        return Employment.OTHER
    }

    private fun stage(title: String): Stage {
        if (listOf("拟聘", "拟录", "公示").any { it in title } && "招聘公告" !in title) return Stage.PUBLICITY
        if (progressWords.any { it in title }) return Stage.PROGRESS
        if (listOf("招聘", "诚聘", "人才引进", "代课", "顶岗").any { it in title }) return Stage.OPENING
        return Stage.OTHER
    }

    private fun dateOrNull(year: Int, month: Int, day: Int): LocalDate? = try {
        LocalDate.of(year, month, day)
    } catch (_: DateTimeException) {
        null
    }
}
