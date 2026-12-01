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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hzedu.recruit.data.SearchSuggest
import com.hzedu.recruit.data.SettingsStore
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.ui.theme.Muted
import com.hzedu.recruit.ui.theme.RadarRed
import java.time.LocalDate

@Composable
fun SearchScreen(
    state: UiState,
    onQuery: (String) -> Unit,
    onOpenNotice: (Notice) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember { SettingsStore(context) }
    var draft by remember { mutableStateOf(state.query) }
    var history by remember { mutableStateOf(store.searchHistory) }
    val focus = remember { FocusRequester() }
    val today = LocalDate.now()
    val terms = remember(state.notices) { SearchSuggest.terms(state.notices) }
    val suggestions = SearchSuggest.suggest(draft, terms)
    val matched = if (draft.isBlank()) {
        emptyList()
    } else {
        state.notices.filter { notice ->
            SearchSuggest.matches(draft, notice.title) || SearchSuggest.matches(draft, notice.district)
        }.take(20)
    }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun commit(term: String) {
        val clean = term.trim()
        if (clean.isEmpty()) return
        draft = clean
        onQuery(clean)
        store.rememberSearch(clean)
        history = store.searchHistory
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClose) { Text("取消") }
            TextField(
                value = draft,
                onValueChange = {
                    draft = it
                    onQuery(it)
                },
                modifier = Modifier.weight(1f).focusRequester(focus),
                singleLine = true,
                placeholder = { Text("学校、学科、区县") },
                shape = RoundedCornerShape(18.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { commit(draft) }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = RadarRed,
                ),
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (draft.isBlank()) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("搜索历史", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (history.isNotEmpty()) {
                            Text(
                                "清空",
                                color = Muted,
                                modifier = Modifier.clickable {
                                    store.clearSearchHistory()
                                    history = emptyList()
                                },
                            )
                        }
                    }
                }
                if (history.isEmpty()) {
                    item { Text("还没有搜索记录", color = Muted, fontSize = 13.sp) }
                } else {
                    items(history) { term ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { commit(term) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(term, modifier = Modifier.weight(1f))
                            Text(
                                "删除",
                                color = Muted,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable {
                                    store.forgetSearch(term)
                                    history = store.searchHistory
                                },
                            )
                        }
                    }
                }
            } else {
                item { Text("联想", fontWeight = FontWeight.Bold) }
                if (suggestions.isEmpty()) {
                    item { Text("没有相近的关键字，下面是公告里对得上的结果", color = Muted, fontSize = 13.sp) }
                } else {
                    items(suggestions) { suggestion ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { commit(suggestion.label) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(suggestion.label, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(8.dp))
                            Text(suggestion.reason, color = RadarRed, fontSize = 12.sp)
                        }
                    }
                }
                item { Text("相关公告", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
                if (matched.isEmpty()) {
                    item { Text("还没对上公告", color = Muted, fontSize = 13.sp) }
                } else {
                    items(matched, key = { it.url }) { notice ->
                        RadarNoticeCard(notice, today, state.commutes[notice.url]) {
                            commit(draft)
                            onOpenNotice(notice)
                        }
                    }
                }
            }
        }
    }
}
