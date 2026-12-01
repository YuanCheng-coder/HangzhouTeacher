package com.hzedu.recruit.data

import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.RecruitChannel
import com.hzedu.recruit.model.SourceMode
import com.hzedu.recruit.model.Stage
import java.time.DateTimeException
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class Classification(
    val relevant: Boolean,
    val employment: Employment = Employment.OTHER,
    val stage: Stage = Stage.OTHER,
)

data class NoticeBrief(
    val headcount: Int?,
    val conditions: String?,
    val exam: String?,
    val recruitChannel: RecruitChannel,
)

data class DeadlineLine(
    val text: String,
    val urgent: Boolean,
)

/**
 * 用标题判断是不是教师招聘，以及编制 / 编外、公告阶段。
 * 正文只在标题写明「未注明」时再用来确认用人性质。
 */
object NoticeRules {
    private val contractWords = listOf("编外", "非事业", "非编", "劳动合同", "合同制", "聘用制", "代课", "顶岗")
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

    const val CLOSING_SOON_DAYS = 7L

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
        val total = Regex("(?:共招聘|合计招聘|计划招聘|计划指标|公开招聘)[^\\d]{0,16}(\\d{1,4})\\s*[人名]").find(text)
        val any = total ?: Regex("(?:拟聘用|拟招聘|拟聘|诚聘|招聘人数|招聘)[^\\d]{0,12}(\\d{1,4})\\s*[人名]").find(text)
        any?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..5000 }?.let { return it }
        return tableHeadcount(text)
    }

    /** 月薪，单位元。年薪按 12 个月折成月薪。原文没写待遇时返回 null。 */
    fun salaryMonthly(text: String): Int? {
        Regex("年薪\\s*(\\d{1,3}(?:\\.\\d)?)\\s*万").find(text)?.groupValues?.get(1)?.toDoubleOrNull()?.let { wan ->
            val monthly = (wan * 10000 / 12).toInt()
            if (monthly in 2000..80000) return monthly
        }
        Regex("(\\d{4,6})\\s*[-~～到至]\\s*(\\d{4,6})\\s*元").find(text)?.let { match ->
            val high = maxOf(match.groupValues[1].toInt(), match.groupValues[2].toInt())
            if (high in 2000..80000) return high
        }
        Regex("(?:月薪|月工资|薪酬|待遇|工资)\\s*[:：]?\\s*(\\d{4,6})").find(text)?.groupValues?.get(1)?.toIntOrNull()?.let { value ->
            if (value in 2000..80000) return value
        }
        return null
    }

    fun brief(text: String): NoticeBrief {
        val parts = listOfNotNull(degree(text), certificate(text), experience(text), age(text))
        val joined = parts.joinToString("，")
        val conditions = (if (joined.isNotBlank()) joined else conditionSnippet(text))?.take(60)
        return NoticeBrief(
            headcount = headcount(text),
            conditions = conditions,
            exam = exam(text),
            recruitChannel = recruitChannel(text),
        )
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

    /** 仍在报名，且截止日在今天起的 withinDays 天内（含今天和最后一天）。 */
    fun isClosingSoon(notice: Notice, today: LocalDate, withinDays: Long = CLOSING_SOON_DAYS): Boolean {
        if (!isSigning(notice, today)) return false
        val end = deadline(notice.signupText) ?: return false
        return ChronoUnit.DAYS.between(today, end) <= withinDays
    }

    /**
     * 提醒里保存的区县或学科对上了才返回 true。
     * 两边都没选时不标，避免把「不限」显示成全部适合。
     */
    fun fitsPreferences(notice: Notice, districts: Set<String>, subjects: Set<String>): Boolean {
        if (districts.isEmpty() && subjects.isEmpty()) return false
        val districtHit = notice.district in districts
        val subjectHit = subjects.any { it.isNotEmpty() && it in notice.title }
        return districtHit || subjectHit
    }

    /** 详情页用的一行截止状态。倒计时写在同一行里，不再另起一行重复。 */
    fun deadlineLine(notice: Notice, today: LocalDate): DeadlineLine? {
        val end = deadline(notice.signupText) ?: return null
        val date = "${end.monthValue}月${end.dayOfMonth}日"
        if (isSigning(notice, today)) {
            val days = ChronoUnit.DAYS.between(today, end)
            val remain = if (days <= 0L) "今日截止" else "剩${days}天"
            return DeadlineLine("报名截止 $date · $remain", urgent = true)
        }
        if (end.isBefore(today)) return DeadlineLine("报名截止 $date · 已结束", urgent = false)
        return DeadlineLine("报名截止 $date", urgent = false)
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
        if ("直接考核" in title && ("教育局" in title || "事业单位" in title || "教师" in title)) return true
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
        if ("直接考核" in title && ("事业单位" in title || "事业编制" in title)) return Employment.ESTABLISHMENT
        return Employment.OTHER
    }

    private fun stage(title: String): Stage {
        if (listOf("拟聘", "拟录", "公示").any { it in title } && "招聘公告" !in title) return Stage.PUBLICITY
        if (progressWords.any { it in title }) return Stage.PROGRESS
        if (listOf("招聘", "诚聘", "人才引进", "代课", "顶岗", "直接考核").any { it in title }) return Stage.OPENING
        return Stage.OTHER
    }

    private fun tableHeadcount(text: String): Int? {
        val marker = text.indexOf("招聘人数")
        if (marker < 0) return null
        val end = listOf("招聘条件", "报考条件", "应聘条件", "报名方式", "报名时间")
            .map { text.indexOf(it, marker + 4) }
            .filter { it > marker }
            .minOrNull() ?: return null
        val slice = text.substring(marker, end)
        val counts = Regex("(\\d{1,2})\\s*[\\u4e00-\\u9fa5A-Za-z]{1,12}\\s*(\\d{1,3})")
            .findAll(slice)
            .mapNotNull { it.groupValues[2].toIntOrNull() }
            .filter { it in 1..500 }
            .toList()
        if (counts.isEmpty()) return null
        return counts.sum().takeIf { it in 1..5000 }
    }

    private fun recruitChannel(text: String): RecruitChannel {
        val campus = listOf("校园招聘", "校招", "应届毕业生", "应届高校毕业生", "高校应届").any { hasTerm(text, it) }
        val social = listOf("社会招聘", "社招", "社会人员", "面向社会", "社会公开招聘", "在职教师", "在职人员").any { hasTerm(text, it) }
        return when {
            campus && social -> RecruitChannel.BOTH
            campus -> RecruitChannel.CAMPUS
            social -> RecruitChannel.SOCIAL
            else -> RecruitChannel.UNKNOWN
        }
    }

    private fun exam(text: String): String? {
        val noWritten = listOf("不组织笔试", "免笔试", "无需笔试", "不进行笔试").any { it in text }
        val written = "笔试" in text && !noWritten
        val interview = listOf("面试", "试讲", "模拟上课").any { it in text }
        return when {
            noWritten && interview -> "面试"
            written && interview -> "笔试+面试"
            written -> "笔试"
            interview -> "面试"
            listOf("直接考核", "采取考核", "考核方式").any { it in text } -> "考核"
            else -> null
        }
    }

    private fun degree(text: String): String? {
        val graduate = hasTerm(text, "研究生及以上") || hasTerm(text, "硕士研究生及以上") || hasTerm(text, "硕士及以上")
        val bachelor = hasTerm(text, "本科及以上") || hasTerm(text, "本科以上") || hasTerm(text, "大学本科")
        val socialNeedsGraduate = hasTerm(text, "社会人员") && (hasTerm(text, "研究生") || hasTerm(text, "硕士"))
        return when {
            socialNeedsGraduate && bachelor -> "应届本科及以上，社会人员须研究生"
            graduate && !bachelor -> "研究生及以上"
            bachelor -> "本科及以上"
            hasTerm(text, "大专及以上") || hasTerm(text, "专科及以上") -> "大专及以上"
            else -> null
        }
    }

    private fun certificate(text: String): String? {
        if (!hasTerm(text, "教师资格")) return null
        val required = listOf("必须取得", "必须具备", "须取得", "须具备", "应当取得", "须有教师资格").any { it in text }
        val optional = listOf("暂不要求", "无需提供教师资格", "不要求提供教师资格").any { it in text }
        return when {
            required && optional -> "多数岗位须有教师资格证"
            required -> "须有教师资格证"
            else -> null
        }
    }

    private fun experience(text: String): String? {
        val match = Regex("([0-9]{1,2}|[一二三四五六七八九十]{1,3})年以上.{0,6}(教学|工作)").find(text) ?: return null
        val label = "${match.groupValues[1]}年以上${match.groupValues[2]}经验"
        return if ("放宽学历" in text) label + "可放宽学历" else label
    }

    private fun age(text: String): String? {
        Regex("(\\d{2})周岁以下").find(text)?.groupValues?.get(1)?.let { return "${it}周岁以下" }
        val born = Regex("(19\\d{2})年(\\d{1,2})月\\d{1,2}日以后出生").find(text) ?: return null
        return "${born.groupValues[1]}年${born.groupValues[2]}月后出生"
    }

    private fun conditionSnippet(text: String): String? {
        val markers = listOf("招聘条件", "报考条件", "应聘条件", "基本条件", "具体要求")
        val hit = markers.mapNotNull { key ->
            text.indexOf(key).takeIf { it >= 0 }?.let { it to key }
        }.minByOrNull { it.first } ?: return null
        var body = text.substring(hit.first + hit.second.length).trimStart(' ', '：', ':', '。', '】')
        body = body.replace(Regex("^[0-9]+[.、]"), "")
        val stop = listOf("报名方式", "报名时间", "其他说明", "联系人")
            .map { body.indexOf(it) }
            .filter { it >= 0 }
            .minOrNull()
        if (stop != null) body = body.substring(0, stop)
        return body.replace(Regex("\\s+"), "").take(40).ifBlank { null }
    }

    private fun hasTerm(text: String, term: String): Boolean {
        var index = text.indexOf(term)
        while (index >= 0) {
            val prefix = text.substring(maxOf(0, index - 4), index)
            val negated = Regex("(不|非|未|勿).{0,3}$").containsMatchIn(prefix)
            if (!negated) return true
            index = text.indexOf(term, index + term.length)
        }
        return false
    }

    private fun dateOrNull(year: Int, month: Int, day: Int): LocalDate? = try {
        LocalDate.of(year, month, day)
    } catch (_: DateTimeException) {
        null
    }
}
