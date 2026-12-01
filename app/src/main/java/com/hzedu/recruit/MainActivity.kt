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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hzedu.recruit.ui.BulletinScreen
import com.hzedu.recruit.ui.CalendarScreen
import com.hzedu.recruit.ui.DetailScreen
import com.hzedu.recruit.ui.FavoritesScreen
import com.hzedu.recruit.ui.FeedScreen
import com.hzedu.recruit.ui.MineScreen
import com.hzedu.recruit.ui.RecruitViewModel
import com.hzedu.recruit.ui.SearchScreen
import com.hzedu.recruit.ui.SignupScreen
import com.hzedu.recruit.ui.WeekScreen
import com.hzedu.recruit.ui.theme.HzTheme
import com.hzedu.recruit.ui.theme.Muted
import com.hzedu.recruit.ui.theme.RadarRed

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

private enum class Tab(val label: String) { Feed("首页"), Bulletin("公告"), Signup("报名"), Mine("我的") }

@Composable
private fun AppRoot(viewModel: RecruitViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(Tab.Feed) }
    var selectedUrl by remember { mutableStateOf<String?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var calendarOpen by remember { mutableStateOf(false) }
    var weekOpen by remember { mutableStateOf(false) }
    var favoritesOpen by remember { mutableStateOf(false) }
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
    BackHandler(enabled = searchOpen && selectedUrl == null) { searchOpen = false }
    BackHandler(enabled = calendarOpen && selectedUrl == null) { calendarOpen = false }
    BackHandler(enabled = weekOpen && selectedUrl == null) { weekOpen = false }
    BackHandler(enabled = favoritesOpen && selectedUrl == null) { favoritesOpen = false }
    BackHandler(enabled = selectedUrl != null) { selectedUrl = null }

    val notice = state.notices.find { it.url == selectedUrl }
    if (notice != null) {
        DetailScreen(
            notice = notice,
            commute = state.commutes[notice.url],
            favorite = notice.url in state.favoriteUrls,
            onToggleFavorite = { viewModel.toggleFavorite(notice.url) },
            onBack = { selectedUrl = null },
            refreshing = state.refreshing,
        )
        return
    }
    if (selectedUrl != null) {
        LaunchedEffect(selectedUrl) { selectedUrl = null }
    }
    if (searchOpen) {
        SearchScreen(
            state = state,
            onQuery = viewModel::setQuery,
            onOpenNotice = { selectedUrl = it.url },
            onClose = { searchOpen = false },
        )
        return
    }
    if (calendarOpen) {
        CalendarScreen(
            notices = state.notices,
            commutes = state.commutes,
            onBack = { calendarOpen = false },
            onOpenNotice = { selectedUrl = it.url },
        )
        return
    }
    if (weekOpen) {
        WeekScreen(
            state = state,
            onOpenNotice = { selectedUrl = it.url },
            onClose = { weekOpen = false },
        )
        return
    }
    if (favoritesOpen) {
        FavoritesScreen(
            state = state,
            onOpenNotice = { selectedUrl = it.url },
            onClose = { favoritesOpen = false },
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding(),
            ) {
                Tab.entries.forEach { item ->
                    val selected = tab == item
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { tab = item }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            item.label,
                            color = if (selected) RadarRed else Muted,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
        },
    ) { padding ->
        androidx.compose.foundation.layout.Box(Modifier.padding(padding)) {
            when (tab) {
                Tab.Feed -> FeedScreen(
                    state = state,
                    onRefresh = viewModel::refresh,
                    onOpenNotice = { selectedUrl = it.url },
                    onOpenSearch = { searchOpen = true },
                    onOpenCalendar = { calendarOpen = true },
                    onShowAll = {
                        viewModel.showAll()
                        tab = Tab.Bulletin
                    },
                    onShowEstablishment = {
                        viewModel.focusEmployment(com.hzedu.recruit.model.Employment.ESTABLISHMENT)
                        tab = Tab.Bulletin
                    },
                    onShowContract = {
                        viewModel.focusEmployment(com.hzedu.recruit.model.Employment.CONTRACT)
                        tab = Tab.Bulletin
                    },
                    onShowSigning = {
                        viewModel.focusSigning()
                        tab = Tab.Bulletin
                    },
                    onOpenWeek = { weekOpen = true },
                )
                Tab.Bulletin -> BulletinScreen(
                    state = state,
                    onRefresh = viewModel::refresh,
                    onOpenNotice = { selectedUrl = it.url },
                    onOpenSearch = { searchOpen = true },
                    onEmployment = viewModel::setEmployment,
                    onDistrict = viewModel::setDistrict,
                    onToggleYear = viewModel::toggleYear,
                    onToggleSigning = viewModel::toggleSigning,
                    onToggleClosingSoon = viewModel::toggleClosingSoon,
                    onShowAll = viewModel::showAll,
                    onDistanceSort = viewModel::toggleDistanceSort,
                )
                Tab.Signup -> SignupScreen()
                Tab.Mine -> MineScreen(
                    state = state,
                    notificationsEnabled = canNotify,
                    onReminderTime = viewModel::setReminderTime,
                    onReminderEnabled = viewModel::setReminderEnabled,
                    onSaveAddress = viewModel::saveHomeAddress,
                    onOpenFavorites = { favoritesOpen = true },
                    onFollowedSubjects = viewModel::setFollowedSubjects,
                    onFollowedDistricts = viewModel::setFollowedDistricts,
                )
            }
        }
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
