package com.hzedu.recruit.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hzedu.recruit.data.Commute
import com.hzedu.recruit.data.NoticeRules
import com.hzedu.recruit.data.SourceCatalog
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.employmentLabel
import com.hzedu.recruit.model.formatMonthDay
import com.hzedu.recruit.ui.theme.Amber
import com.hzedu.recruit.ui.theme.Far
import com.hzedu.recruit.ui.theme.Muted
import com.hzedu.recruit.ui.theme.RadarRed
import com.hzedu.recruit.ui.theme.Teal
import java.time.LocalDate

@Composable
fun DetailScreen(
    notice: Notice,
    commute: Commute?,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val status = signupPhrase(notice, today)
    val deadlineLine = NoticeRules.deadlineLine(notice, today)
    val portal = SourceCatalog.portalFor(notice.district)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier.statusBarsPadding().fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) { Text("返回") }
                Text(
                    "公告详情",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onToggleFavorite) {
                    Text(
                        if (favorite) "已收藏" else "收藏",
                        color = if (favorite) RadarRed else Muted,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (portal != null) {
                    OutlinedButton(
                        onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portal.url))) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("去报名") }
                }
                Button(
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(notice.url))) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = RadarRed, contentColor = Color.White),
                ) { Text("查看原文") }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("[${notice.district}]", color = RadarRed, fontWeight = FontWeight.SemiBold)
                Text("[${employmentLabel(notice.employment)}]", color = Muted)
                Text(formatMonthDay(notice.publishedOn), color = Muted)
            }
            Text(notice.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp)
            if (deadlineLine != null) {
                Text(
                    deadlineLine.text,
                    color = if (deadlineLine.urgent) RadarRed else Muted,
                    fontWeight = FontWeight.SemiBold,
                )
            } else {
                Text(status.text, color = if (status.hot) RadarRed else Muted, fontWeight = FontWeight.SemiBold)
            }
            if (commute != null) {
                Text(
                    "${commute.label()} · ${commute.placeName}" + if (commute.approximate) "（按区县估算）" else "",
                    color = when (commute.band) {
                        com.hzedu.recruit.data.CommuteBand.NEAR -> Teal
                        com.hzedu.recruit.data.CommuteBand.MID -> Amber
                        com.hzedu.recruit.data.CommuteBand.FAR -> Far
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                NoticeSummary(notice, compact = false)
            }
            if (!notice.signupText.isNullOrBlank()) {
                Text(
                    notice.signupText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    fontSize = 14.sp,
                )
            }
            if (!notice.excerpt.isNullOrBlank()) {
                Text(notice.excerpt, fontSize = 14.sp, lineHeight = 22.sp)
            }
            TextButton(onClick = {
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard.setPrimaryClip(ClipData.newPlainText("招聘公告", notice.url))
                copied = true
            }) { Text(if (copied) "链接已复制" else "复制链接") }
            Text(
                "摘要从政府网站摘出。人数、条件和报名时间以原文为准。",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
    }
}
