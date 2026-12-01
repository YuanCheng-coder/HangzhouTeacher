package com.hzedu.recruit.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
            TextButton(onClick = onBack, modifier = Modifier.padding(top = 8.dp)) { Text("返回") }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("提醒", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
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
            Text("系统可能会把提醒稍稍推迟到有网络的时候。", style = MaterialTheme.typography.bodySmall)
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

            HorizontalDivider()
            Text("提醒里关注的区县", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("不选就是全市。首页的筛选不会改这里。", style = MaterialTheme.typography.bodySmall)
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

            Text("提醒里关注的学科", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("没写具体学科的汇总公告仍会提醒。写了语文、数学这类词的，按这里筛选。", style = MaterialTheme.typography.bodySmall)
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

            HorizontalDivider()
            Text("报名入口", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("这些系统里的岗位不一定出现在政府栏目列表中，报名直接从这里进。", style = MaterialTheme.typography.bodySmall)
            SourceCatalog.portals.forEach { portal ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portal.url))) }
                        .padding(vertical = 4.dp),
                ) {
                    Text(portal.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    Text(portal.note, style = MaterialTheme.typography.bodySmall)
                }
            }

            HorizontalDivider()
            Text("正在抓取的栏目", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            SourceCatalog.sources.forEach { source ->
                Text(
                    "${source.district}  ${source.name}",
                    modifier = Modifier.clickable {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(source.columnUrl)))
                    },
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                "手机重启后会重新登记提醒。如果在系统里强制停止了应用，需要再打开一次。",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 28.dp),
            )
        }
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
