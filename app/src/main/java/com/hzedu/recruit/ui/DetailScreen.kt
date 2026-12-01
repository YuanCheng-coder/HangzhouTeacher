package com.hzedu.recruit.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hzedu.recruit.data.Commute
import com.hzedu.recruit.data.NoticeRules
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.Stage
import com.hzedu.recruit.model.employmentLabel
import com.hzedu.recruit.model.formatMonthDay
import com.hzedu.recruit.model.stageLabel
import java.time.LocalDate

@Composable
fun DetailScreen(notice: Notice, commute: Commute?, onBack: () -> Unit) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    val deadline = NoticeRules.deadline(notice.signupText)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) { Text("返回") }
                Text("公告详情", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(employmentLabel(notice.employment), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (notice.stage != Stage.OTHER) Text(stageLabel(notice.stage))
                Text(formatMonthDay(notice.publishedOn))
            }
            Text(notice.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("${notice.district} · ${notice.sourceName}", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
            if (commute != null) {
                Text(
                    "${commute.label()} · ${commute.placeName}" + if (commute.approximate) "（按区县估算）" else "",
                    color = when (commute.band) {
                        com.hzedu.recruit.data.CommuteBand.NEAR -> com.hzedu.recruit.ui.theme.Teal
                        com.hzedu.recruit.data.CommuteBand.MID -> com.hzedu.recruit.ui.theme.Amber
                        com.hzedu.recruit.data.CommuteBand.FAR -> Color(0xFFB42318)
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (notice.headcount != null) Text("公告里写的人数约 ${notice.headcount} 人")
            if (deadline != null) {
                val ended = deadline.isBefore(LocalDate.now())
                Text(if (ended) "报名截止 ${deadline.monthValue}月${deadline.dayOfMonth}日，已经过了" else "报名截止 ${deadline.monthValue}月${deadline.dayOfMonth}日")
            }
            if (!notice.signupText.isNullOrBlank()) {
                Text(
                    notice.signupText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                )
            }
            if (!notice.excerpt.isNullOrBlank()) {
                Text(notice.excerpt, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(notice.url))) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("打开原文") }
            OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard.setPrimaryClip(ClipData.newPlainText("招聘公告", notice.url))
                    copied = true
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (copied) "链接已复制" else "复制链接") }
            Text(
                "这是从政府网站摘出来的摘要。报名条件、附件和最终名额以原文为准。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                modifier = Modifier.padding(bottom = 28.dp),
            )
        }
    }
}
