package com.hzedu.recruit.data

import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.Stage
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 收藏顺序、距离排序和「这周要报」都在这里算。
 * 不读设置，也不碰界面。
 */
object NoticeOrder {
    const val WEEK_DAYS = 7L

    /** 新发布的在前。没有日期的排在最后。 */
    fun dateComparator(): Comparator<Notice> =
        compareByDescending<Notice> { it.publishedOn.orEmpty() }.thenBy { it.url }

    /**
     * 有通勤公里的按近到远。没算出来的排在后面。
     * 公里数一样时，仍按发布日期，新的在前。
     */
    fun distanceComparator(kilometers: Map<String, Double>): Comparator<Notice> =
        compareBy<Notice> { kilometers[it.url] ?: Double.POSITIVE_INFINITY }
            .then(dateComparator())

    /**
     * 默认按匹配分从高到低：关注学科、关注区县、距离近、月薪高、人数多、还在报名。
     * 打开按距离时，只按公里数排。
     */
    fun arrange(
        notices: List<Notice>,
        byDistance: Boolean,
        kilometers: Map<String, Double>,
        subjects: Set<String> = emptySet(),
        districts: Set<String> = emptySet(),
        today: LocalDate = LocalDate.now(),
    ): List<Notice> {
        if (byDistance) return notices.sortedWith(distanceComparator(kilometers))
        val prefs = MatchPrefs(subjects, districts, kilometers)
        return notices.sortedWith(
            compareByDescending<Notice> { matchScore(it, prefs, today) }.then(dateComparator()),
        )
    }

    fun matchScore(notice: Notice, prefs: MatchPrefs, today: LocalDate): Int {
        var score = 0
        if (prefs.subjects.any { it.isNotBlank() && it in notice.title }) score += 50
        if (notice.district in prefs.districts) score += 20
        prefs.kilometers[notice.url]?.let { km ->
            score += (40 - km).coerceIn(0.0, 40.0).toInt()
        }
        notice.salaryMonthly?.let { yuan -> score += (yuan / 1000).coerceAtMost(30) }
        notice.headcount?.let { people -> score += people.coerceAtMost(50) / 2 }
        if (NoticeRules.isSigning(notice, today)) score += 15
        return score
    }

    /**
     * 仍在招聘、报名截止日落在今天起 [days] 天内的公告。
     * 第 [days] 天当天算在内，昨天和更晚的不算。顺序跟传入列表一致。
     */
    fun dueWithin(notices: List<Notice>, today: LocalDate, days: Long = WEEK_DAYS): List<Notice> {
        return notices.filter { notice ->
            if (notice.stage != Stage.OPENING) return@filter false
            val end = NoticeRules.deadline(notice.signupText) ?: return@filter false
            ChronoUnit.DAYS.between(today, end) in 0..days
        }
    }

    /**
     * 这周要报：7 天内要截止的招聘。
     * 算出了距离就近的在前；都没有距离就截止更早的在前。
     */
    fun thisWeekToApply(
        notices: List<Notice>,
        today: LocalDate,
        kilometers: Map<String, Double> = emptyMap(),
    ): List<Notice> {
        val due = dueWithin(notices, today, WEEK_DAYS)
        val comparator = if (due.any { it.url in kilometers }) {
            compareBy<Notice> { kilometers[it.url] ?: Double.POSITIVE_INFINITY }
                .thenBy { deadlineOrFar(it) }
                .then(dateComparator())
        } else {
            compareBy<Notice> { deadlineOrFar(it) }.then(dateComparator())
        }
        return due.sortedWith(comparator)
    }

    /** 按收藏时的顺序取出还在本地的公告，最近收藏的排在前面。 */
    fun favorites(notices: List<Notice>, urls: List<String>): List<Notice> {
        if (urls.isEmpty() || notices.isEmpty()) return emptyList()
        val byUrl = notices.associateBy { it.url }
        return urls.distinct().mapNotNull { byUrl[it] }
    }

    data class MatchPrefs(
        val subjects: Set<String> = emptySet(),
        val districts: Set<String> = emptySet(),
        val kilometers: Map<String, Double> = emptyMap(),
    )

    private fun deadlineOrFar(notice: Notice): LocalDate =
        NoticeRules.deadline(notice.signupText) ?: LocalDate.MAX
}
