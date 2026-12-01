package com.hzedu.recruit.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.window.Dialog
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
    var showAddress by remember { mutableStateOf(false) }
    var showPortals by remember { mutableStateOf(false) }

    if (showAddress) {
        AddressDialog(
            address = state.homeAddress,
            locating = state.locating,
            error = state.addressError,
            onDismiss = { showAddress = false },
            onSave = onSaveAddress,
        )
    }
    if (showPortals) {
        PortalDialog(onDismiss = { showPortals = false })
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("杭教招聘", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            syncLabel(state.syncedAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        )
                    }
                    TextButton(onClick = onRefresh, enabled = !state.refreshing) {
                        Text(if (state.refreshing) "更新中" else "刷新")
                    }
                    TextButton(onClick = { showPortals = true }) { Text("报名") }
                    TextButton(onClick = onOpenSettings) { Text("设置") }
                }
                if (!notificationsEnabled) {
                    Text(
                        "通知没开，每天的提醒不会弹出。点这里去打开。",
                        color = Amber,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.clickable(onClick = onOpenSettings),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickAction(
                        title = if (state.reminderEnabled) "下次提醒" else "每天提醒",
                        value = if (state.reminderEnabled) {
                            nextReminderLabel(state.reminderHour, state.reminderMinute)
                        } else {
                            "已关闭"
                        },
                        valueColor = if (state.reminderEnabled) Teal else Amber,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showReminderTimePicker(
                                context,
                                state.reminderHour,
                                state.reminderMinute,
                                onReminderTime,
                            )
                        },
                    )
                    QuickAction(
                        title = "通勤距离",
                        value = when {
                            state.locating -> "计算中"
                            state.homeAddress.isBlank() -> "填写地址"
                            else -> state.homeAddress.removePrefix("杭州市")
                        },
                        valueColor = if (state.homeAddress.isBlank()) Amber else Teal,
                        modifier = Modifier.weight(1f),
                        onClick = { showAddress = true },
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(4.dp),
                ) {
                    FilterTile(
                        label = "全部",
                        count = scoped.size,
                        selected = state.employment == null && !state.signingOnly,
                        color = Teal,
                        modifier = Modifier.weight(1f),
                        onClick = { onEmployment(null) },
                    )
                    FilterTile(
                        label = "编制",
                        count = establishment,
                        selected = state.employment == Employment.ESTABLISHMENT,
                        color = Teal,
                        modifier = Modifier.weight(1f),
                        onClick = { onEmployment(Employment.ESTABLISHMENT) },
                    )
                    FilterTile(
                        label = "编外",
                        count = contract,
                        selected = state.employment == Employment.CONTRACT,
                        color = Amber,
                        modifier = Modifier.weight(1f),
                        onClick = { onEmployment(Employment.CONTRACT) },
                    )
                    FilterTile(
                        label = "报名中",
                        count = signing,
                        selected = state.signingOnly,
                        color = Teal,
                        modifier = Modifier.weight(1f),
                        onClick = onToggleSigning,
                    )
                }
                TextField(
                    value = state.query,
                    onValueChange = onQuery,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("搜索学科或学校") },
                    shape = RoundedCornerShape(14.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = Teal,
                    ),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = state.thisYearOnly,
                            onClick = onToggleYear,
                            label = { Text("今年") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.district == null,
                            onClick = { onDistrict(null) },
                            label = { Text("全市") },
                        )
                    }
                    items(districts) { district ->
                        FilterChip(
                            selected = state.district == district,
                            onClick = { onDistrict(district) },
                            label = { Text(district) },
                        )
                    }
                }
                if (state.errors.isNotEmpty()) {
                    Text(
                        "这次有 ${state.errors.size} 个栏目没打开：" + state.errors.take(2).joinToString("；"),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
    ) { padding ->
        if (state.loading && state.notices.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = Teal)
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.refreshing) {
                    item { Spacer(Modifier.height(36.dp)) }
                }
                if (shown.isEmpty()) {
                    item {
                        Text(
                            "这个条件下还没有公告。可以换个区，或下拉刷新。",
                            modifier = Modifier.padding(vertical = 28.dp),
                        )
                    }
                } else {
                    items(shown, key = { it.url }) { notice ->
                        NoticeCard(notice, today, state.commutes[notice.url]) { onOpenNotice(notice) }
                    }
                }
                item {
                    Text(
                        "直线距离：5公里内为近，15公里内为中。学校按校名估算，整区招聘按区中心估算。名额和截止时间以原文为准。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                        modifier = Modifier.padding(top = 4.dp, bottom = 20.dp),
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
private fun QuickAction(
    title: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        )
        Text(
            value,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FilterTile(
    label: String,
    count: Int,
    selected: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val foreground = if (selected) Color.White else color
    val labelColor = if (selected) Color.White.copy(alpha = 0.92f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) color else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$count", color = foreground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(label, color = labelColor, fontSize = 12.sp)
    }
}

@Composable
private fun AddressDialog(
    address: String,
    locating: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember { mutableStateOf(address) }
    var awaiting by remember { mutableStateOf(false) }
    var sawBusy by remember { mutableStateOf(false) }
    LaunchedEffect(locating, error, awaiting) {
        if (!awaiting) return@LaunchedEffect
        if (locating) sawBusy = true
        if (sawBusy && !locating) {
            awaiting = false
            sawBusy = false
            if (error == null) onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("出发地址") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "每条公告会标出直线距离。5公里内为近，15公里内为中。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("区、路或小区") },
                )
                if (awaiting && !error.isNullOrBlank()) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (draft.isBlank()) {
                        onSave("")
                        onDismiss()
                    } else {
                        sawBusy = false
                        awaiting = true
                        onSave(draft)
                    }
                },
                enabled = !locating,
            ) { Text(if (locating && awaiting) "计算中" else "计算距离") }
        },
        dismissButton = {
            Row {
                if (address.isNotBlank()) {
                    TextButton(onClick = {
                        onSave("")
                        onDismiss()
                    }) { Text("清除") }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}

@Composable
private fun PortalDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text("报名入口", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "这些区的岗位经常只发在报名系统里，点进去直接报。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                )
                Spacer(Modifier.height(8.dp))
                SourceCatalog.portals.forEach { portal ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portal.url)))
                                onDismiss()
                            }
                            .padding(vertical = 10.dp),
                    ) {
                        Text(portal.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            portal.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeCard(notice: Notice, today: LocalDate, commute: Commute?, onClick: () -> Unit) {
    val kindColor = if (notice.employment == Employment.CONTRACT) Amber else Teal
    val deadline = NoticeRules.deadline(notice.signupText)
    val signing = NoticeRules.isSigning(notice, today)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(kindColor),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Text(
                notice.title,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Badge(employmentLabel(notice.employment), kindColor)
                if (notice.stage == Stage.PROGRESS || notice.stage == Stage.PUBLICITY) {
                    Badge(stageLabel(notice.stage), MaterialTheme.colorScheme.onSurface)
                }
                if (signing) {
                    Badge("报名中", Teal)
                } else if (deadline != null && notice.stage == Stage.OPENING) {
                    Badge("已截止", MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    formatMonthDay(notice.publishedOn),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    buildString {
                        append(notice.district)
                        append(" · ")
                        append(notice.sourceName)
                        notice.headcount?.let { append(" · ${it}人") }
                    },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (commute != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(commute.label(), commuteColor(commute.band))
                }
            }
        }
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
