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
fun FavoritesScreen(
    state: UiState,
    onOpenNotice: (Notice) -> Unit,
    onClose: () -> Unit,
) {
    val today = LocalDate.now()
    val notices = NoticeOrder.favorites(state.notices, state.favoriteUrls)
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
            Text("收藏", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        if (notices.isEmpty()) {
            Text(
                "还没有收藏。在公告详情里点收藏。",
                color = Muted,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        } else {
            Text(
                "${notices.size} 条 · 最近收藏的在前",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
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
