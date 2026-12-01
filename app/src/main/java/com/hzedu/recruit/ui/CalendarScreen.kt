package com.hzedu.recruit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hzedu.recruit.data.Commute
import com.hzedu.recruit.data.DeadlineDay
import com.hzedu.recruit.data.SignupCalendar
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.ui.theme.Muted
import com.hzedu.recruit.ui.theme.RadarRed
import com.hzedu.recruit.ui.theme.Sage
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarScreen(
    notices: List<Notice>,
    commutes: Map<String, Commute>,
    onBack: () -> Unit,
    onOpenNotice: (Notice) -> Unit,
) {
    val today = LocalDate.now()
    val board = remember(notices, today) { SignupCalendar.collect(notices, today) }
    val marked = remember(board) { board.marked() }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var focus by remember { mutableStateOf<LocalDate?>(null) }
    val pick: (LocalDate, List<Notice>) -> Unit = { date, items ->
        when {
            items.size == 1 -> onOpenNotice(items.first())
            items.size > 1 && focus == date -> focus = null
            items.size > 1 -> focus = date
        }
    }
    val upcomingShown = if (focus == null) board.upcoming else board.upcoming.filter { it.date == focus }
    val recentShown = if (focus == null) board.recent else board.recent.filter { it.date == focus }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("返回") }
            Text("报考日历", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                MonthCard(
                    month = month,
                    today = today,
                    marked = marked,
                    focus = focus,
                    onMonth = { month = it },
                    onDay = pick,
                )
            }
            item {
                Text(
                    "红点是报名截止日",
                    color = Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            if (focus != null) {
                item {
                    Text(
                        "全部日期",
                        color = RadarRed,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clickable { focus = null }
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }
            if (upcomingShown.isEmpty() && recentShown.isEmpty()) {
                item {
                    Text(
                        if (focus == null) "近期没有报名截止" else "这天没有公告",
                        color = Muted,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    )
                }
            }
            if (upcomingShown.isNotEmpty()) {
                item { SectionLabel(sectionLabel("未截止", upcomingShown)) }
                items(upcomingShown, key = { "u-${it.date}" }) { day ->
                    DayBlock(day, today, commutes, pick, onOpenNotice)
                }
            }
            if (recentShown.isNotEmpty()) {
                item { SectionLabel(sectionLabel("最近已截止", recentShown)) }
                items(recentShown, key = { "r-${it.date}" }) { day ->
                    DayBlock(day, today, commutes, pick, onOpenNotice)
                }
            }
        }
    }
}

@Composable
private fun MonthCard(
    month: YearMonth,
    today: LocalDate,
    marked: Map<LocalDate, List<Notice>>,
    focus: LocalDate?,
    onMonth: (YearMonth) -> Unit,
    onDay: (LocalDate, List<Notice>) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "上月",
                color = RadarRed,
                fontSize = 14.sp,
                modifier = Modifier
                    .clickable { onMonth(month.minusMonths(1)) }
                    .padding(8.dp),
            )
            Text(
                "${month.year}年${month.monthValue}月",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "下月",
                color = RadarRed,
                fontSize = 14.sp,
                modifier = Modifier
                    .clickable { onMonth(month.plusMonths(1)) }
                    .padding(8.dp),
            )
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            for (label in listOf("一", "二", "三", "四", "五", "六", "日")) {
                Text(
                    label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    color = Muted,
                    fontSize = 12.sp,
                )
            }
        }
        val lead = month.atDay(1).dayOfWeek.value - 1
        val count = month.lengthOfMonth()
        val rows = (lead + count + 6) / 7
        for (row in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val dayNumber = row * 7 + col - lead + 1
                    if (dayNumber !in 1..count) {
                        Spacer(Modifier.weight(1f).height(40.dp))
                    } else {
                        val date = month.atDay(dayNumber)
                        val items = marked[date].orEmpty()
                        DayCell(
                            dayNumber = dayNumber,
                            date = date,
                            today = today,
                            items = items,
                            selected = date == focus,
                            modifier = Modifier.weight(1f).height(40.dp),
                            onClick = { onDay(date, items) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    dayNumber: Int,
    date: LocalDate,
    today: LocalDate,
    items: List<Notice>,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val background = when {
        selected -> RadarRed
        date == today -> Sage
        else -> Color.Transparent
    }
    val fg = when {
        selected -> Color.White
        date == today || (items.isNotEmpty() && !date.isBefore(today)) -> RadarRed
        items.isNotEmpty() -> Muted
        else -> MaterialTheme.colorScheme.onSurface
    }
    val dot = when {
        items.isEmpty() -> Color.Transparent
        selected -> Color.White
        else -> RadarRed
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .clickable(enabled = items.isNotEmpty(), onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "$dayNumber",
            color = fg,
            fontSize = 13.sp,
            fontWeight = if (items.isNotEmpty() || date == today) FontWeight.Bold else FontWeight.Normal,
        )
        Spacer(
            Modifier
                .padding(top = 2.dp)
                .size(4.dp)
                .clip(CircleShape)
                .background(dot),
        )
    }
}

@Composable
private fun DayBlock(
    day: DeadlineDay,
    today: LocalDate,
    commutes: Map<String, Commute>,
    onDay: (LocalDate, List<Notice>) -> Unit,
    onOpenNotice: (Notice) -> Unit,
) {
    val caption = SignupCalendar.dayCaption(day.date, today) +
        if (day.notices.size > 1) " · ${day.notices.size}条" else ""
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            caption,
            color = if (day.date.isBefore(today)) Muted else RadarRed,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            modifier = Modifier
                .padding(start = 4.dp, top = 2.dp)
                .clickable { onDay(day.date, day.notices) },
        )
        day.notices.forEach { notice ->
            RadarNoticeCard(notice, today, commutes[notice.url]) { onOpenNotice(notice) }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

private fun sectionLabel(name: String, days: List<DeadlineDay>): String {
    val count = days.sumOf { it.notices.size }
    return "$name · ${count}条"
}
