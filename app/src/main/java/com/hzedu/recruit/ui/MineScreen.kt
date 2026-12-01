package com.hzedu.recruit.ui

import android.Manifest
import android.content.pm.PackageManager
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
    onUseCurrentAddress: () -> Unit,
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
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        if (granted.values.any { it }) onUseCurrentAddress()
    }
    val districtOptions = SourceCatalog.districts
    fun locationGranted(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }
    fun requestCurrentAddress() {
        if (locationGranted()) onUseCurrentAddress()
        else {
            locationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }
    LaunchedEffect(state.homeAddress) {
        if (state.homeAddress.isBlank() && !state.locating && locationGranted()) onUseCurrentAddress()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp)
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val favoriteCount = state.notices.count { it.url in state.favoriteUrls }
        Section(title = "收藏") {
            Text(
                if (favoriteCount == 0) "还没有收藏" else "$favoriteCount 条公告",
                color = if (favoriteCount == 0) Muted else MaterialTheme.colorScheme.onSurface,
                fontSize = if (favoriteCount == 0) 12.sp else 15.sp,
                fontWeight = if (favoriteCount == 0) FontWeight.Normal else FontWeight.SemiBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenFavorites),
            )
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
        Section(title = "出发地址") {
            Text(
                when {
                    state.locating -> "正在获取当前位置"
                    state.homeAddress.isBlank() -> "获取当前位置"
                    else -> state.homeAddress
                },
                color = if (state.homeAddress.isBlank() || state.locating) Muted else MaterialTheme.colorScheme.onSurface,
                fontSize = if (state.homeAddress.isBlank() || state.locating) 12.sp else 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { requestCurrentAddress() },
            )
            if (!state.addressError.isNullOrBlank()) {
                Text(state.addressError, color = RadarRed, fontSize = 12.sp)
            }
        }
        Section(title = "关注的学科") {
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

