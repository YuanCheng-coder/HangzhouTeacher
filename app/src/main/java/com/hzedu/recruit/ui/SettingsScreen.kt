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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hzedu.recruit.data.NoticeRules
import com.hzedu.recruit.data.SettingsStore
import com.hzedu.recruit.data.SourceCatalog
import com.hzedu.recruit.remind.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    reminderHour: Int,
    reminderMinute: Int,
    reminderEnabled: Boolean,
    onReminderTime: (Int, Int) -> Unit,
    onReminderEnabled: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember { SettingsStore(context) }
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(reminderEnabled) }
    var onlyNew by remember { mutableStateOf(store.onlyWhenNew) }
    var districts by remember { mutableStateOf(store.districts) }
    var subjects by remember { mutableStateOf(store.subjects) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val districtScroll = rememberScrollState()
    val subjectScroll = rememberScrollState()
    val districtOptions = SourceCatalog.sources.map { it.district }.distinct()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) { Text("返回") }
                Text("设置", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section(title = "提醒") {
                RowSwitch(
                    title = "每天提醒",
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
                    hour = reminderHour,
                    minute = reminderMinute,
                    enabled = enabled,
                    onClick = {
                        showReminderTimePicker(context, reminderHour, reminderMinute) { hour, minute ->
                            onReminderTime(hour, minute)
                            enabled = true
                        }
                    },
                )
                Text(
                    "系统可能会把提醒稍稍推迟到有网络的时候。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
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

            Section(title = "提醒里关注的范围") {
                Text(
                    "不选就是不限。这里只影响通知，首页的筛选是另外一套。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
                Text("区县", fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(districtScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    districtOptions.forEach { district ->
                        FilterChip(
                            selected = district in districts,
                            onClick = {
                                districts = if (district in districts) districts - district else districts + district
                                store.districts = districts
                            },
                            label = { Text(district) },
                        )
                    }
                }
                Text("学科", fontWeight = FontWeight.SemiBold)
                Text(
                    "没写具体学科的汇总公告仍会提醒。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
                Row(
                    modifier = Modifier.horizontalScroll(subjectScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NoticeRules.subjects.forEach { subject ->
                        FilterChip(
                            selected = subject in subjects,
                            onClick = {
                                subjects = if (subject in subjects) subjects - subject else subjects + subject
                                store.subjects = subjects
                            },
                            label = { Text(subject) },
                        )
                    }
                }
            }

            Section(title = "报名入口") {
                Text(
                    "首页右上角的「报名」也是这些入口。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
                SourceCatalog.portals.forEach { portal ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portal.url))) }
                            .padding(vertical = 6.dp),
                    ) {
                        Text(portal.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Text(
                            portal.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        )
                    }
                }
            }

            Section(title = "正在抓取的栏目") {
                SourceCatalog.sources.forEach { source ->
                    Text(
                        "${source.district}  ${source.name}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.columnUrl)))
                            }
                            .padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    "手机重启后会重新登记提醒。如果在系统里强制停止了应用，需要再打开一次。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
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
