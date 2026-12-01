package com.hzedu.recruit

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hzedu.recruit.ui.DetailScreen
import com.hzedu.recruit.ui.HomeScreen
import com.hzedu.recruit.ui.RecruitViewModel
import com.hzedu.recruit.ui.SettingsScreen
import com.hzedu.recruit.ui.theme.HzTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HzTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot(viewModel: RecruitViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var screen by remember { mutableStateOf(Screen.Home) }
    var selectedUrl by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    var canNotify by remember { mutableStateOf(notificationsAllowed(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        canNotify = notificationsAllowed(context)
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && !canNotify) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

    when (screen) {
        Screen.Settings -> SettingsScreen(
            reminderHour = state.reminderHour,
            reminderMinute = state.reminderMinute,
            reminderEnabled = state.reminderEnabled,
            onReminderTime = viewModel::setReminderTime,
            onReminderEnabled = viewModel::setReminderEnabled,
            onBack = { screen = Screen.Home },
        )
        Screen.Detail -> {
            val notice = state.notices.find { it.url == selectedUrl }
            if (notice == null) {
                LaunchedEffect(selectedUrl) { screen = Screen.Home }
            } else {
                DetailScreen(
                    notice = notice,
                    commute = state.commutes[notice.url],
                    onBack = { screen = Screen.Home },
                )
            }
        }
        Screen.Home -> HomeScreen(
            state = state,
            notificationsEnabled = canNotify,
            onRefresh = viewModel::refresh,
            onOpenSettings = { screen = Screen.Settings },
            onOpenNotice = { notice ->
                selectedUrl = notice.url
                screen = Screen.Detail
            },
            onEmployment = viewModel::setEmployment,
            onDistrict = viewModel::setDistrict,
            onQuery = viewModel::setQuery,
            onToggleYear = viewModel::toggleYear,
            onToggleSigning = viewModel::toggleSigning,
            onReminderTime = viewModel::setReminderTime,
            onSaveAddress = viewModel::saveHomeAddress,
        )
    }
}

private enum class Screen { Home, Detail, Settings }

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
