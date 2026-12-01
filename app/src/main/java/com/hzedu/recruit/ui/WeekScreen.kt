package com.hzedu.recruit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hzedu.recruit.data.NoticeOrder
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.ui.theme.Muted
import java.time.LocalDate

@Composable
fun WeekScreen(
    state: UiState,
    onOpenNotice: (Notice) -> Unit,
    onClose: () -> Unit,
) {
    val today = LocalDate.now()
    val kilometers = state.commutes.mapValues { it.value.kilometers }
    val notices = NoticeOrder.thisWeekToApply(state.notices, today, kilometers)
    val nearFirst = notices.any { it.url in kilometers }
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClose) { Text("返回") }
            Text("这周要报", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Text(
            if (nearFirst) "7天内截止，近的在前" else "7天内截止",
            color = Muted,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        if (notices.isEmpty()) {
            Text(
                "这7天没有要报的公告",
                color = Muted,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(notices, key = { it.url }) { notice ->
                    RadarNoticeCard(notice, today, state.commutes[notice.url]) { onOpenNotice(notice) }
                }
            }
        }
    }
}
