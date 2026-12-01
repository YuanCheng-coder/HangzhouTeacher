package com.hzedu.recruit.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.hzedu.recruit.data.NoticeRules
import com.hzedu.recruit.data.SettingsStore
import com.hzedu.recruit.data.SourceCatalog
import com.hzedu.recruit.ui.theme.Muted
import com.hzedu.recruit.ui.theme.RadarRed
import com.hzedu.recruit.ui.theme.Sage
import kotlinx.coroutines.delay

@Composable
fun MineScreen(
    state: UiState,
    onSaveAddress: (String) -> Unit,
    onUseCurrentAddress: () -> Unit,
    onOpenFavorites: () -> Unit,
    onFollowedSubjects: (Set<String>) -> Unit,
    onFollowedDistricts: (Set<String>) -> Unit,
    onReminderTime: (Int, Int) -> Unit,
    onReminderEnabled: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val store = remember { SettingsStore(context) }
    var districts by remember { mutableStateOf(state.followedDistricts) }
    var subjects by remember { mutableStateOf(state.followedSubjects) }
    var draft by remember { mutableStateOf(state.homeAddress) }
    var filling by remember { mutableStateOf(false) }
    var onlyNew by remember { mutableStateOf(store.onlyWhenNew) }
    var notificationsOn by remember { mutableStateOf(notificationsAllowed(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsOn = notificationsAllowed(context)
    }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        if (granted.values.any { it }) {
            filling = true
            onUseCurrentAddress()
        }
    }
    val districtOptions = SourceCatalog.districts
    fun locationGranted(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }
    fun requestCurrentAddress() {
        if (locationGranted()) {
            filling = true
            onUseCurrentAddress()
        } else {
            locationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }
    LaunchedEffect(state.locating) {
        if (filling && !state.locating) {
            filling = false
            if (state.addressError == null) draft = state.homeAddress
        }
    }
    LaunchedEffect(draft) {
        if (draft.trim() == state.homeAddress.trim()) return@LaunchedEffect
        delay(600)
        onSaveAddress(draft)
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
        Section(title = "每天提醒") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "%02d:%02d".format(state.reminderHour, state.reminderMinute),
                    color = RadarRed,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clickable {
                            showReminderTimePicker(
                                context,
                                state.reminderHour,
                                state.reminderMinute,
                            ) { hour, minute ->
                                onReminderTime(hour, minute)
                            }
                        }
                        .padding(vertical = 4.dp),
                )
                Switch(
                    checked = state.reminderEnabled,
                    onCheckedChange = { checked ->
                        if (checked && Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onReminderEnabled(checked)
                    },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("只在有新公告时", fontSize = 14.sp)
                Switch(
                    checked = onlyNew,
                    onCheckedChange = {
                        onlyNew = it
                        store.onlyWhenNew = it
                    },
                )
            }
            if (!notificationsOn) {
                Text("通知没开", color = Muted, fontSize = 12.sp)
            }
        }
        Section(title = "出发地址") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("区、路或小区", color = Muted) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSaveAddress(draft) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RadarRed,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        cursorColor = RadarRed,
                    ),
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Sage)
                        .clickable(enabled = !state.locating) { requestCurrentAddress() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.locating) {
                        CircularProgressIndicator(
                            color = RadarRed,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            Icons.Outlined.MyLocation,
                            contentDescription = "获取当前位置",
                            tint = RadarRed,
                        )
                    }
                }
            }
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

private fun notificationsAllowed(context: Context): Boolean {
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
    if (Build.VERSION.SDK_INT >= 33) {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }
    return true
}


