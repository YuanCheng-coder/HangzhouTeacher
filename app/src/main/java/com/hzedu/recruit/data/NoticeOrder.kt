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
     * 公告列表默认保持原来的日期顺序。
     * 只有打开按距离时才重排。
     */
    fun arrange(notices: List<Notice>, byDistance: Boolean, kilometers: Map<String, Double>): List<Notice> {
        if (!byDistance) return notices
        return notices.sortedWith(distanceComparator(kilometers))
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

    private fun deadlineOrFar(notice: Notice): LocalDate =
        NoticeRules.deadline(notice.signupText) ?: LocalDate.MAX
}
