package com.hzedu.recruit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hzedu.recruit.data.NoticeOrder
import com.hzedu.recruit.data.NoticeRules
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.ui.theme.Muted
import com.hzedu.recruit.ui.theme.RadarRed
import com.hzedu.recruit.ui.theme.Sage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun FeedScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onOpenNotice: (Notice) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenCalendar: () -> Unit,
    onShowAll: () -> Unit,
    onShowEstablishment: () -> Unit,
    onShowContract: () -> Unit,
    onShowSigning: () -> Unit,
    onOpenWeek: () -> Unit,
) {
    val today = LocalDate.now()
    val thisYear = state.notices.filter { it.publishedOn?.startsWith(today.year.toString()) == true }
    val signing = thisYear.count { NoticeRules.isSigning(it, today) }
    val establishment = thisYear.count { it.employment == Employment.ESTABLISHMENT }
    val contract = thisYear.count { it.employment == Employment.CONTRACT }
    val pullRefreshState = rememberPullRefreshState(refreshing = state.refreshing, onRefresh = onRefresh)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp).height(44.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (state.refreshing) "正在更新公告…" else "搜索公告、学校、学科",
                    color = Muted,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Sage)
                    .clickable(onClick = onOpenCalendar),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.CalendarMonth, contentDescription = "日历", tint = RadarRed)
            }
        }
        Box(Modifier.fillMaxSize().pullRefresh(pullRefreshState)) {
            if (state.loading && state.notices.isEmpty()) {
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = RadarRed)
                    Spacer(Modifier.height(12.dp))
                    Text("正在读取各区公告")
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            StatTile("报名中", signing, Modifier.weight(1f), onShowSigning)
                            StatTile("编制", establishment, Modifier.weight(1f), onShowEstablishment)
                            StatTile("编外", contract, Modifier.weight(1f), onShowContract)
                            StatTile("全部", thisYear.size, Modifier.weight(1f), onShowAll)
                        }
                    }
                    item {
                        val kilometers = state.commutes.mapValues { it.value.kilometers }
                        val week = NoticeOrder.thisWeekToApply(state.notices, today, kilometers)
                        val lead = week.firstOrNull()?.let { state.commutes[it.url]?.label() }
                        WeekEntry(week, lead, onOpenWeek)
                    }
                    if (state.errors.isNotEmpty()) {
                        item {
                            Text(
                                "这次有 ${state.errors.size} 个栏目没打开",
                                color = RadarRed,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                    item {
                        Text(
                            "优先匹配",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                        )
                    }
                    items(rankedNotices(thisYear, state, today), key = { it.url }) { notice ->
                        RadarNoticeCard(notice, today, state.commutes[notice.url]) { onOpenNotice(notice) }
                    }
                    item {
                        Text(
                            syncLabel(state.syncedAt),
                            color = Muted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                        )
                    }
                }
            }
            PullRefreshIndicator(
                refreshing = state.refreshing,
                state = pullRefreshState,
                modifier = Modifier.align(Alignment.TopCenter),
                contentColor = RadarRed,
            )
        }
    }
}

@Composable
private fun WeekEntry(week: List<Notice>, commuteLabel: String?, onClick: () -> Unit) {
    val detail = when {
        week.isEmpty() -> "近7天没有要报的"
        commuteLabel != null -> "7天内截止 · ${week.size} 条 · $commuteLabel"
        else -> "7天内截止 · ${week.size} 条"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("这周要报", fontWeight = FontWeight.Bold)
            Text(
                detail,
                color = if (week.isEmpty()) Muted else RadarRed,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text("查看", color = RadarRed, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StatTile(label: String, count: Int, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$count", color = RadarRed, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(label, color = Muted, fontSize = 12.sp)
    }
}

private fun syncLabel(syncedAt: Long?): String {
    if (syncedAt == null) return "还没有同步"
    val time = Instant.ofEpochMilli(syncedAt).atZone(ZoneId.systemDefault())
    return "${time.monthValue}月${time.dayOfMonth}日 %02d:%02d 已更新".format(time.hour, time.minute)
}
