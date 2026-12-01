package com.hzedu.recruit.data

import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.employmentLabel
import com.hzedu.recruit.model.formatMonthDay
import java.time.LocalDate

data class Digest(
    val title: String,
    val text: String,
    val bigText: String,
)

object DigestBuilder {
    fun build(notices: List<Notice>, today: LocalDate): Digest {
        val tracked = notices.filter { it.employment != Employment.OTHER }
        val establishment = tracked.count { it.employment == Employment.ESTABLISHMENT }
        val contract = tracked.count { it.employment == Employment.CONTRACT }
        val signing = tracked.count { NoticeRules.isSigning(it, today) }
        val title = "杭州教师招聘 · ${today.monthValue}月${today.dayOfMonth}日"
        val text = when {
            tracked.isEmpty() -> "最近两个月没有编制或编外公告"
            else -> buildString {
                append("编制 $establishment 条，编外 $contract 条")
                if (signing > 0) append("，$signing 条仍在报名")
            }
        }
        val lines = tracked
            .sortedWith(compareByDescending<Notice> { NoticeRules.isSigning(it, today) }.thenByDescending { it.publishedOn.orEmpty() })
            .take(5)
            .map { notice ->
                val kind = employmentLabel(notice.employment)
                val day = formatMonthDay(notice.publishedOn)
                val name = notice.title.take(28)
                "$kind · $day $name"
            }
        val big = if (lines.isEmpty()) text else lines.joinToString("\n")
        return Digest(title, text, big)
    }
}
