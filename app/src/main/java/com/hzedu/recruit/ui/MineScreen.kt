package com.hzedu.recruit.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.hzedu.recruit.data.LlmConfig
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.hzedu.recruit.data.NoticeRules
import com.hzedu.recruit.data.SettingsStore
import com.hzedu.recruit.data.SourceCatalog
import com.hzedu.recruit.remind.ReminderScheduler
import com.hzedu.recruit.ui.theme.Muted
import com.hzedu.recruit.ui.theme.RadarRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun MineScreen(
    state: UiState,
    notificationsEnabled: Boolean,
    onReminderTime: (Int, Int) -> Unit,
    onReminderEnabled: (Boolean) -> Unit,
    onSaveAddress: (String) -> Unit,
    onOpenFavorites: () -> Unit,
    onFollowedSubjects: (Set<String>) -> Unit,
    onFollowedDistricts: (Set<String>) -> Unit,
) {
    val context = LocalContext.current
    val store = remember { SettingsStore(context) }
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(state.reminderEnabled) }
    var onlyNew by remember { mutableStateOf(store.onlyWhenNew) }
    var districts by remember { mutableStateOf(store.districts) }
    var subjects by remember { mutableStateOf(store.subjects) }
    var showAddress by remember { mutableStateOf(false) }
    var llmOn by remember { mutableStateOf(store.llmEnabled) }
    var llmKey by remember { mutableStateOf(store.llmApiKey) }
    var llmModel by remember { mutableStateOf(store.llmModel.ifBlank { LlmConfig.DEFAULT_MODEL }) }
    var llmUrl by remember { mutableStateOf(store.llmBaseUrl.ifBlank { LlmConfig.DEFAULT_BASE_URL }) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val districtOptions = SourceCatalog.districts

    if (showAddress) {
        AddressDialog(
            address = state.homeAddress,
            locating = state.locating,
            error = state.addressError,
            onDismiss = { showAddress = false },
            onSave = onSaveAddress,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("我的", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
        val favoriteCount = state.notices.count { it.url in state.favoriteUrls }
        Section(title = "收藏") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenFavorites),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (favoriteCount == 0) "还没有收藏" else "$favoriteCount 条公告",
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (favoriteCount == 0) "在公告详情里点收藏" else "最近收藏的在前",
                        color = Muted,
                        fontSize = 12.sp,
                    )
                }
                Text("打开", color = RadarRed)
            }
        }
        if (!notificationsEnabled) {
            Text(
                "通知没开，每天的提醒不会弹出。",
                color = RadarRed,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        Section(title = "每天提醒") {
            RowSwitch(
                title = "开启提醒",
                checked = enabled,
                onChecked = { checked ->
                    enabled = checked
                    if (checked && Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    onReminderEnabled(checked)
                },
            )
            ReminderTimeCard(
                hour = state.reminderHour,
                minute = state.reminderMinute,
                enabled = enabled,
                onClick = {
                    showReminderTimePicker(context, state.reminderHour, state.reminderMinute) { hour, minute ->
                        onReminderTime(hour, minute)
                        enabled = true
                    }
                },
            )
            Text("系统可能会把提醒稍稍推迟到有网络的时候。", color = Muted, fontSize = 12.sp)
            RowSwitch(
                title = "只在有新公告时提醒",
                checked = onlyNew,
                onChecked = {
                    onlyNew = it
                    store.onlyWhenNew = it
                },
            )
            TextButton(onClick = {
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                scope.launch(Dispatchers.IO) { ReminderScheduler.runNow(context) }
            }) { Text("现在同步并提醒一次") }
        }
        Section(title = "大模型摘要") {
            RowSwitch(
                title = "用大模型写摘要",
                checked = llmOn,
                onChecked = {
                    llmOn = it
                    store.llmEnabled = it
                },
            )
            Text(
                "打开后，人数、条件、考试方式和社招或校招由大模型从原文提取。没填密钥时仍用原来的规则。密钥只存在这台手机。",
                color = Muted,
                fontSize = 12.sp,
            )
            OutlinedTextField(
                value = llmKey,
                onValueChange = {
                    llmKey = it
                    store.llmApiKey = it
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                label = { Text("API Key") },
                placeholder = { Text("sk-...") },
            )
            OutlinedTextField(
                value = llmModel,
                onValueChange = {
                    llmModel = it
                    store.llmModel = it
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("模型") },
            )
            OutlinedTextField(
                value = llmUrl,
                onValueChange = {
                    llmUrl = it
                    store.llmBaseUrl = it
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("接口") },
            )
            Text("默认是 DeepSeek。兼容 OpenAI 格式的接口也可以改这里。每次更新最多重写 12 条。", color = Muted, fontSize = 12.sp)
        }
        Section(title = "通勤距离") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAddress = true },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("出发地址", fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            state.locating -> "正在计算"
                            state.homeAddress.isBlank() -> "填写后，公告会标出远近"
                            else -> state.homeAddress
                        },
                        color = if (state.homeAddress.isBlank()) RadarRed else Muted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text("修改", color = RadarRed)
            }
        }
        Section(title = "关注的学科") {
            Text("选中后，刷新出来的公告会优先排这些学科。通知也只看这里。", color = Muted, fontSize = 12.sp)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NoticeRules.subjects.forEach { subject ->
                    FilterChip(
                        selected = subject in subjects,
                        onClick = {
                            subjects = if (subject in subjects) subjects - subject else subjects + subject
                            onFollowedSubjects(subjects)
                        },
                        label = { Text(subject) },
                    )
                }
            }
            Text("区县", fontWeight = FontWeight.SemiBold)
            Text("选中的区会一起提高排序，通知也只看这些区。", color = Muted, fontSize = 12.sp)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                districtOptions.forEach { district ->
                    FilterChip(
                        selected = district in districts,
                        onClick = {
                            districts = if (district in districts) districts - district else districts + district
                            onFollowedDistricts(districts)
                        },
                        label = { Text(district) },
                    )
                }
            }
        }
        Section(title = "公告来源") {
            SourceCatalog.sources.forEach { source ->
                Text(
                    "${source.district}  ${source.name}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.columnUrl)))
                        }
                        .padding(vertical = 4.dp),
                    color = RadarRed,
                )
            }
            Text(
                "手机重启后会重新登记提醒。强制停止应用后，需要再打开一次。",
                color = Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun RowSwitch(title: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Switch(checked = checked, onCheckedChange = onChecked)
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
                Text("每条公告会标出直线距离。5公里内为近，15公里内为中。", color = Muted, fontSize = 13.sp)
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("区、路或小区") },
                )
                if (awaiting && !error.isNullOrBlank()) {
                    Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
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
