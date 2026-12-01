package com.hzedu.recruit.data

import com.hzedu.recruit.model.Notice
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class DeadlineDay(
    val date: LocalDate,
    val notices: List<Notice>,
)

data class SignupBoard(
    val upcoming: List<DeadlineDay>,
    val recent: List<DeadlineDay>,
) {
    fun marked(): Map<LocalDate, List<Notice>> =
        (upcoming + recent).associate { it.date to it.notices }
}

/**
 * 按报名截止日分组。未截止的用 [NoticeRules.isSigning]，
 * 已经结束的只保留最近 [SignupCalendar.RECENT_DAYS] 天。
 */
object SignupCalendar {
    const val RECENT_DAYS = 14L

    private val weekdays = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun collect(notices: List<Notice>, today: LocalDate, recentDays: Long = RECENT_DAYS): SignupBoard {
        val upcoming = mutableMapOf<LocalDate, MutableList<Notice>>()
        val recent = mutableMapOf<LocalDate, MutableList<Notice>>()
        val recentStart = today.minusDays(recentDays)
        for (notice in notices) {
            val end = NoticeRules.deadline(notice.signupText) ?: continue
            if (NoticeRules.isSigning(notice, today)) {
                upcoming.getOrPut(end) { mutableListOf() }.add(notice)
            } else if (!end.isBefore(recentStart) && end.isBefore(today)) {
                recent.getOrPut(end) { mutableListOf() }.add(notice)
            }
        }
        return SignupBoard(
            upcoming = pack(upcoming.entries.sortedBy { it.key }),
            recent = pack(recent.entries.sortedByDescending { it.key }),
        )
    }

    fun dayCaption(date: LocalDate, today: LocalDate): String {
        val days = ChronoUnit.DAYS.between(today, date)
        val week = weekdays[date.dayOfWeek.value - 1]
        val hint = when {
            days == 0L -> "今天"
            days == 1L -> "明天"
            days > 1L -> "剩${days}天"
            days == -1L -> "昨天"
            else -> "${-days}天前"
        }
        return "${date.monthValue}月${date.dayOfMonth}日 $week · $hint"
    }

    private fun pack(entries: List<Map.Entry<LocalDate, MutableList<Notice>>>): List<DeadlineDay> {
        return entries.map { (date, items) ->
            DeadlineDay(date, items.sortedWith(compareByDescending<Notice> { it.publishedOn ?: "" }.thenBy { it.url }))
        }
    }
}
