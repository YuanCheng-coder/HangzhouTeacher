package com.hzedu.recruit.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hzedu.recruit.data.Commute
import com.hzedu.recruit.data.CommuteBand
import com.hzedu.recruit.data.NoticeRules
import com.hzedu.recruit.data.SourceCatalog
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.Stage
import com.hzedu.recruit.model.employmentLabel
import com.hzedu.recruit.model.formatMonthDay
import com.hzedu.recruit.model.stageLabel
import com.hzedu.recruit.ui.theme.Amber
import com.hzedu.recruit.ui.theme.Teal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun HomeScreen(
    state: UiState,
    notificationsEnabled: Boolean,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotice: (Notice) -> Unit,
    onEmployment: (Employment?) -> Unit,
    onDistrict: (String?) -> Unit,
    onQuery: (String) -> Unit,
    onToggleYear: () -> Unit,
    onToggleSigning: () -> Unit,
    onReminderTime: (Int, Int) -> Unit,
    onSaveAddress: (String) -> Unit,
) {
    val today = LocalDate.now()
    val scoped = state.notices.filter { notice ->
        val inYear = !state.thisYearOnly || notice.publishedOn?.startsWith(today.year.toString()) == true
        val inDistrict = state.district == null || notice.district == state.district
        val query = state.query.trim()
        val matchesQuery = query.isEmpty() || query in notice.title
        inYear && inDistrict && matchesQuery
    }
    val shown = scoped.filter { notice ->
        val kind = state.employment == null || notice.employment == state.employment
        val signing = !state.signingOnly || NoticeRules.isSigning(notice, today)
        kind && signing
    }
    val establishment = scoped.count { it.employment == Employment.ESTABLISHMENT }
    val contract = scoped.count { it.employment == Employment.CONTRACT }
    val signing = scoped.count { NoticeRules.isSigning(it, today) }
    val districts = SourceCatalog.sources.map { it.district }.distinct()
    val context = LocalContext.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("杭教招聘", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "每天 ${"%02d:%02d".format(state.reminderHour, state.reminderMinute)} 汇总编制和编外",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                    )
                }
                TextButton(onClick = onRefresh, enabled = !state.refreshing) {
                    Text(if (state.refreshing) "更新中" else "刷新")
                }
                TextButton(onClick = onOpenSettings) { Text("设置") }
            }
        },
    ) { padding ->
        if (state.loading && state.notices.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text("正在读取各区官方栏目")
            }
            return@Scaffold
        }

        val pullRefreshState = rememberPullRefreshState(
            refreshing = state.refreshing,
            onRefresh = onRefresh,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .pullRefresh(pullRefreshState),
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    syncLabel(state.syncedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                )
                if (!notificationsEnabled) {
                    Text(
                        "通知权限没开，每天的提醒暂时不会弹出。到设置里打开。",
                        color = Amber,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (state.errors.isNotEmpty()) {
                    Text(
                        "这次有 ${state.errors.size} 个栏目没打开：" + state.errors.take(2).joinToString("；"),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            item {
                ReminderTimeCard(
                    hour = state.reminderHour,
                    minute = state.reminderMinute,
                    enabled = state.reminderEnabled,
                    onClick = {
                        showReminderTimePicker(
                            context,
                            state.reminderHour,
                            state.reminderMinute,
                            onReminderTime,
                        )
                    },
                )
            }
            item {
                AddressCard(
                    address = state.homeAddress,
                    locating = state.locating,
                    error = state.addressError,
                    onSave = onSaveAddress,
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    CountCard("编制", establishment, Teal, Modifier.weight(1f)) { onEmployment(Employment.ESTABLISHMENT) }
                    CountCard("编外", contract, Amber, Modifier.weight(1f)) { onEmployment(Employment.CONTRACT) }
                    CountCard("报名中", signing, Teal, Modifier.weight(1f)) { onToggleSigning() }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected = state.employment == null && !state.signingOnly, onClick = { onEmployment(null) }, label = { Text("全部") }) }
                    item { FilterChip(selected = state.employment == Employment.ESTABLISHMENT, onClick = { onEmployment(Employment.ESTABLISHMENT) }, label = { Text("编制") }) }
                    item { FilterChip(selected = state.employment == Employment.CONTRACT, onClick = { onEmployment(Employment.CONTRACT) }, label = { Text("编外") }) }
                    item { FilterChip(selected = state.thisYearOnly, onClick = onToggleYear, label = { Text("今年") }) }
                    item { FilterChip(selected = state.signingOnly, onClick = onToggleSigning, label = { Text("报名中") }) }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(selected = state.district == null, onClick = { onDistrict(null) }, label = { Text("全市") })
                    }
                    items(districts) { district ->
                        FilterChip(
                            selected = state.district == district,
                            onClick = { onDistrict(district) },
                            label = { Text(district) },
                        )
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQuery,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("搜索学科或学校，例如语文、幼儿园") },
                )
            }
            if (shown.isEmpty()) {
                item {
                    Text(
                        "这个筛选下还没有公告。换个区，或点右上角刷新。",
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            } else {
                items(shown, key = { it.url }) { notice ->
                    NoticeCard(notice, today, state.commutes[notice.url]) { onOpenNotice(notice) }
                }
            }
            item {
                Text(
                    "直线距离：5公里内为近，15公里内为中，更远为远。学校按校名估算，整区招聘按区中心估算。公告来自政府网站公开栏目，名额和截止时间以原文为准。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                    modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
                )
            }
        }
            PullRefreshIndicator(
                refreshing = state.refreshing,
                state = pullRefreshState,
                modifier = Modifier.align(Alignment.TopCenter),
                backgroundColor = MaterialTheme.colorScheme.surface,
                contentColor = Teal,
            )
        }
    }
}

@Composable
private fun CountCard(label: String, count: Int, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$count", color = color, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AddressCard(
    address: String,
    locating: Boolean,
    error: String?,
    onSave: (String) -> Unit,
) {
    var draft by remember { mutableStateOf(address) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
    ) {
        Text("出发地址", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("例如西湖区文三路，或某个小区") },
        )
        TextButton(onClick = { onSave(draft) }, enabled = !locating) {
            Text(if (locating) "正在计算距离" else "按这个地址算距离")
        }
        if (!error.isNullOrBlank()) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun NoticeCard(notice: Notice, today: LocalDate, commute: Commute?, onClick: () -> Unit) {
    val context = LocalContext.current
    val kindColor = if (notice.employment == Employment.CONTRACT) Amber else Teal
    val deadline = NoticeRules.deadline(notice.signupText)
    val signing = NoticeRules.isSigning(notice, today)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Badge(employmentLabel(notice.employment), kindColor)
            if (notice.stage != Stage.OTHER) Badge(stageLabel(notice.stage), MaterialTheme.colorScheme.onSurface)
            if (signing) Badge("报名中", Teal)
            else if (deadline != null && notice.stage == Stage.OPENING) Badge("已截止", MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            if (commute != null) Badge(commute.label(), commuteColor(commute.band))
            Spacer(Modifier.weight(1f))
            Text(formatMonthDay(notice.publishedOn), style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(8.dp))
        Text(notice.title, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Text(
            "${notice.district} · ${notice.sourceName}" + (notice.headcount?.let { " · ${it}人" } ?: ""),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
        if (!notice.signupText.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(notice.signupText, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "查看原文",
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.clickable {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(notice.url)))
            },
        )
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

private val Far = Color(0xFFB42318)

private fun commuteColor(band: CommuteBand): Color = when (band) {
    CommuteBand.NEAR -> Teal
    CommuteBand.MID -> Amber
    CommuteBand.FAR -> Far
}

private fun syncLabel(syncedAt: Long?): String {
    if (syncedAt == null) return "还没有同步"
    val time = Instant.ofEpochMilli(syncedAt).atZone(ZoneId.systemDefault())
    return "${time.monthValue}月${time.dayOfMonth}日 %02d:%02d 已更新".format(time.hour, time.minute)
}
