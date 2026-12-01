package com.hzedu.recruit.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.RecruitChannel
import com.hzedu.recruit.model.channelLabel

@Composable
fun NoticeSummary(notice: Notice, compact: Boolean) {
    val rows = listOf(
        "人数" to summaryValue(notice.summarized, notice.headcount?.let { "${it}人" }),
        "条件" to summaryValue(notice.summarized, notice.conditions),
        "考试" to summaryValue(notice.summarized, notice.exam),
        "招聘" to summaryValue(
            notice.summarized,
            notice.recruitChannel.takeIf { it != RecruitChannel.UNKNOWN }?.let(::channelLabel),
        ),
    )
    val visible = if (compact) {
        rows.filter { (_, value) -> value != "未写明" && value != "读取中" }
    } else {
        rows
    }
    if (visible.isEmpty()) {
        if (compact && !notice.summarized) {
            Text(
                "摘要还在读取",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        return
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        visible.forEach { (label, value) ->
            SummaryLine(label, value, compact)
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String, compact: Boolean) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            modifier = Modifier.width(36.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
        )
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = if (compact) 2 else 6,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun summaryValue(ready: Boolean, text: String?): String = when {
    !text.isNullOrBlank() -> text
    ready -> "未写明"
    else -> "读取中"
}
