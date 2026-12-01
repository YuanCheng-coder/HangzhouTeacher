package com.hzedu.recruit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.pullrefresh.PullRefreshIndicator
import androidx.compose.material.pullrefresh.pullRefresh
import androidx.compose.material.pullrefresh.rememberPullRefreshState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.net.Uri
import com.hzedu.recruit.data.SourceCatalog
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.ui.theme.Muted
import com.hzedu.recruit.ui.theme.RadarRed
import com.hzedu.recruit.ui.theme.Sage
import java.time.LocalDate

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun BulletinScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onOpenNotice: (Notice) -> Unit,
    onOpenSearch: () -> Unit,
    onEmployment: (Employment?) -> Unit,
    onDistrict: (String?) -> Unit,
    onToggleYear: () -> Unit,
    onToggleSigning: () -> Unit,
    onToggleClosingSoon: () -> Unit,
    onShowAll: () -> Unit,
    onDistanceSort: () -> Unit,
) {
    val today = LocalDate.now()
    val shown = shownNotices(state, today)
    val byDistance = state.sortByDistance && state.homeAddress.isNotBlank()
    val districts = SourceCatalog.districts
    val context = LocalContext.current
    val pullRefreshState = rememberPullRefreshState(refreshing = state.refreshing, onRefresh = onRefresh)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text(
            "公告",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(Modifier.fillMaxWidth()) {
            TabText("全部", state.employment == null && !state.signingOnly && !state.closingSoonOnly, onShowAll, Modifier.weight(1f))
            TabText("编制", state.employment == Employment.ESTABLISHMENT, { onEmployment(Employment.ESTABLISHMENT) }, Modifier.weight(1f))
            TabText("编外", state.employment == Employment.CONTRACT, { onEmployment(Employment.CONTRACT) }, Modifier.weight(1f))
            TabText("报名中", state.signingOnly, onToggleSigning, Modifier.weight(1f))
        }
        Row(Modifier.padding(horizontal = 12.dp, vertical = 2.dp)) {
            FilterChip(
                selected = state.closingSoonOnly,
                onClick = onToggleClosingSoon,
                label = { Text("即将截止") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Sage,
                    selectedLabelColor = RadarRed,
                ),
            )
        }
        Text(
            text = state.query.ifBlank { "搜索公告、学校、学科" },
            color = if (state.query.isBlank()) Muted else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .clickable(onClick = onOpenSearch)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { FilterChip(selected = state.thisYearOnly, onClick = onToggleYear, label = { Text("今年") }) }
            item {
                if (state.homeAddress.isBlank()) {
                    FilterChip(
                        selected = false,
                        onClick = {},
                        label = { Text("按距离先填出发地址") },
                    )
                } else {
                    FilterChip(
                        selected = state.sortByDistance,
                        onClick = onDistanceSort,
                        label = { Text("按距离") },
                    )
                }
            }
            item { FilterChip(selected = state.district == null, onClick = { onDistrict(null) }, label = { Text("全市") }) }
            items(districts) { district ->
                FilterChip(
                    selected = state.district == district,
                    onClick = { onDistrict(district) },
                    label = { Text(district) },
                )
            }
        }
        Box(Modifier.fillMaxSize().pullRefresh(pullRefreshState)) {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Text(
                        if (byDistance) "${shown.size} 条 · 近的在前" else "${shown.size} 条",
                        color = Muted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
                if (shown.isEmpty()) {
                    item {
                        val portal = state.district?.let { SourceCatalog.portalFor(it) }
                        Column(Modifier.padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("这个条件下还没有公告。")
                            if (portal != null) {
                                Text(
                                    "去报名 · ${portal.name}",
                                    color = RadarRed,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clickable {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portal.url)))
                                    },
                                )
                            }
                        }
                    }
                } else {
                    items(shown, key = { it.url }) { notice ->
                        RadarNoticeCard(notice, today, state.commutes[notice.url]) { onOpenNotice(notice) }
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
private fun TabText(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            label,
            color = if (selected) RadarRed else Muted,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 15.sp,
        )
        Box(
            Modifier
                .padding(top = 4.dp)
                .width(24.dp)
                .height(2.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) RadarRed else Color.Transparent),
        )
    }
}
