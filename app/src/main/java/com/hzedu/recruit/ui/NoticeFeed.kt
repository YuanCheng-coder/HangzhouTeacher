package com.hzedu.recruit.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hzedu.recruit.data.Commute
import com.hzedu.recruit.data.NoticeOrder
import com.hzedu.recruit.data.NoticeRules
import com.hzedu.recruit.data.SearchSuggest
import com.hzedu.recruit.data.SourceCatalog
import com.hzedu.recruit.data.SettingsStore
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.model.Stage
import com.hzedu.recruit.model.employmentLabel
import com.hzedu.recruit.model.formatMonthDay
import com.hzedu.recruit.ui.theme.Ink
import com.hzedu.recruit.ui.theme.Muted
import com.hzedu.recruit.ui.theme.Paper
import com.hzedu.recruit.ui.theme.RadarRed
import com.hzedu.recruit.ui.theme.Sage
import com.hzedu.recruit.ui.theme.Teal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

fun yearScoped(state: UiState, today: LocalDate): List<Notice> {
    return state.notices.filter { notice ->
        val inYear = !state.thisYearOnly || notice.publishedOn?.startsWith(today.year.toString()) == true
        val inDistrict = state.district == null || notice.district == state.district
        val query = state.query.trim()
        val matchesQuery = query.isEmpty() ||
            SearchSuggest.matches(query, notice.title) ||
            SearchSuggest.matches(query, notice.district)
        inYear && inDistrict && matchesQuery
    }
}

fun filteredNotices(state: UiState, today: LocalDate): List<Notice> {
    return yearScoped(state, today).filter { notice ->
        val kind = state.employment == null || notice.employment == state.employment
        val signing = !state.signingOnly || NoticeRules.isSigning(notice, today)
        val closing = !state.closingSoonOnly || NoticeRules.isClosingSoon(notice, today)
        kind && signing && closing
    }
}

fun shownNotices(state: UiState, today: LocalDate): List<Notice> {
    return NoticeOrder.arrange(
        filteredNotices(state, today),
        byDistance = state.sortByDistance && state.homeAddress.isNotBlank(),
        kilometers = state.commutes.mapValues { it.value.kilometers },
        subjects = state.followedSubjects,
        districts = state.followedDistricts,
        today = today,
    )
}

fun rankedNotices(notices: List<Notice>, state: UiState, today: LocalDate): List<Notice> {
    return NoticeOrder.arrange(
        notices,
        byDistance = false,
        kilometers = state.commutes.mapValues { it.value.kilometers },
        subjects = state.followedSubjects,
        districts = state.followedDistricts,
        today = today,
    )
}

@Composable
fun RadarNoticeCard(
    notice: Notice,
    today: LocalDate,
    commute: Commute?,
    onClick: () -> Unit,
) {
    val status = signupPhrase(notice, today)
    val context = LocalContext.current
    var copied by remember(notice.url) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SoftTag(notice.district, Sage, Teal)
            SoftTag(employmentLabel(notice.employment), Paper, Ink)
            if (notice.stage == Stage.PUBLICITY || notice.stage == Stage.PROGRESS) {
                SoftTag(stageWord(notice), Paper, Muted)
            }
            if (fitsCurrentPrefs(notice)) {
                Text(
                    "适合",
                    color = RadarRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(RadarRed.copy(alpha = 0.12f))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                if (copied) "已复制" else "复制",
                color = RadarRed,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard.setPrimaryClip(ClipData.newPlainText("招聘公告", shareText(notice)))
                        copied = true
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
            Text(formatMonthDay(notice.publishedOn), color = Muted, fontSize = 12.sp)
        }
        Text(
            notice.title,
            modifier = Modifier.padding(top = 8.dp),
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            cardMeta(notice, status, commute),
            modifier = Modifier.padding(top = 8.dp),
            color = if (status.hot) RadarRed else Muted,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        NoticeSummary(notice, compact = true)
    }
}

private fun stageWord(notice: Notice): String = when (notice.stage) {
    Stage.PUBLICITY -> "公示"
    Stage.PROGRESS -> "进展"
    else -> "公告"
}

private fun cardMeta(notice: Notice, status: SignupPhrase, commute: Commute?): String {
    return buildList {
        add(status.text)
        notice.headcount?.let { add("${it}人") }
        notice.salaryMonthly?.let { add("${it}元/月") }
        notice.exam?.let { add(it) }
        commute?.let { add(it.label()) }
    }.joinToString("  ·  ")
}

data class SignupPhrase(val text: String, val hot: Boolean)

@Composable
private fun fitsCurrentPrefs(notice: Notice): Boolean {
    val context = LocalContext.current
    val store = remember { SettingsStore(context) }
    return NoticeRules.fitsPreferences(notice, store.districts, store.subjects)
}

@Composable
private fun SoftTag(text: String, background: androidx.compose.ui.graphics.Color, foreground: androidx.compose.ui.graphics.Color) {
    Text(
        text,
        color = foreground,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .padding(end = 6.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(background)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

fun shareText(notice: Notice): String = buildString {
    append(notice.title)
    append('\n')
    append(notice.url)
    SourceCatalog.portalFor(notice.district)?.let { portal ->
        append("\n报名 ")
        append(portal.url)
    }
}

fun signupPhrase(notice: Notice, today: LocalDate): SignupPhrase {
    val deadline = NoticeRules.deadline(notice.signupText)
    if (NoticeRules.isSigning(notice, today) && deadline != null) {
        val days = ChronoUnit.DAYS.between(today, deadline)
        val text = if (days <= 0) "报名进行中 · 今日截止" else "报名进行中 · 剩${days}天"
        return SignupPhrase(text, hot = true)
    }
    if (notice.stage == Stage.OPENING && deadline != null) return SignupPhrase("报名已结束", hot = false)
    return SignupPhrase(stageWord(notice), hot = false)
}
