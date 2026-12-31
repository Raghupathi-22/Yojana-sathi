package com.yojanasathi.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yojanasathi.app.R
import com.yojanasathi.app.data.SchemeMatch
import com.yojanasathi.app.ui.AppViewModel
import com.yojanasathi.app.ui.EmptyState
import com.yojanasathi.app.ui.ErrorPanel
import com.yojanasathi.app.ui.SkeletonList
import com.yojanasathi.app.ui.Dropdown
import com.yojanasathi.app.ui.theme.Teal

@Composable
fun ChatScreen(vm: AppViewModel, onShowResults: () -> Unit) {
    val welcome = stringResource(R.string.chat_welcome)
    var text by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) { if (vm.chatMessages.isEmpty()) vm.resetChat(welcome) }
    LaunchedEffect(vm.chatMessages.size) { if (vm.chatMessages.isNotEmpty()) listState.animateScrollToItem(vm.chatMessages.size - 1) }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(vm.chatMessages) { _, message ->
                Box(Modifier.fillMaxWidth(), contentAlignment = if (message.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
                    Text(
                        message.text,
                        color = if (message.fromUser) Color.White else Color(0xFF1F2937),
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .background(if (message.fromUser) Teal else Color.White, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                    )
                }
            }
        }
        if (vm.chatState.loading) Text(stringResource(R.string.thinking), style = MaterialTheme.typography.bodySmall)
        if (vm.chatAiUnavailable) Text(stringResource(R.string.err_ai_unavailable_note), style = MaterialTheme.typography.bodySmall)
        ErrorPanel(vm.chatState.error, onRetry = { vm.retryChat() })
        if (vm.chatEligibility?.summary?.schemeCount?.let { it > 0 } == true) {
            Button(onClick = onShowResults, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.found, vm.chatEligibility!!.summary.schemeCount))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            OutlinedTextField(text, { text = it.take(1000) }, placeholder = { Text(stringResource(R.string.chat_hint)) },
                modifier = Modifier.weight(1f))
            Button(onClick = { vm.sendChat(text); text = "" }, enabled = text.isNotBlank() && !vm.chatState.loading,
                modifier = Modifier.padding(start = 8.dp)) { Text(stringResource(R.string.send)) }
        }
        TextButton(onClick = { vm.resetChat(welcome) }) { Text(stringResource(R.string.start_over)) }
    }
}

@Composable
fun BrowseScreen(vm: AppViewModel, latest: Boolean = false, onOpen: (SchemeMatch) -> Unit) {
    LaunchedEffect(vm.homeState) { vm.searchSchemes(vm.browseQuery) }
    val allCategories = stringResource(R.string.all_categories)
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(vm.browseQuery, { vm.searchSchemes(it) }, label = { Text(stringResource(R.string.search)) },
            singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        StatePicker(vm)
        Dropdown(
            title = stringResource(R.string.scheme_category),
            value = vm.browseCategory,
            options = listOf("") + vm.meta?.categories.orEmpty(),
            label = { it.ifBlank { allCategories } },
            onSelect = vm::filterSchemes,
        )
        if (vm.browseStale) Text(stringResource(R.string.showing_saved_data), style = MaterialTheme.typography.bodySmall)
        val state = vm.browseState
        when {
            state.error != null && vm.browseResults.isEmpty() ->
                ErrorPanel(state.error, onRetry = { vm.searchSchemes(vm.browseQuery) })
            state.loading && vm.browseResults.isEmpty() -> SkeletonList()
            vm.browseLoaded && vm.browseResults.isEmpty() && state.error == null ->
                EmptyState(stringResource(R.string.no_schemes_found))
            else -> {
                if (state.error != null) ErrorPanel(state.error, onRetry = { vm.searchSchemes(vm.browseQuery) })
                LazyColumn {
                    itemsIndexed(if (latest) vm.browseResults.sortedByDescending { it.lastVerifiedOn.orEmpty() + it.updatedAt.orEmpty() } else vm.browseResults, key = { _, s -> s.id }) { _, scheme ->
                        val match = SchemeMatch(scheme, emptyList(), emptyList())
                        com.yojanasathi.app.ui.SchemeCard(match) { onOpen(match) }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { vm.pageSchemes(vm.browsePage - 1) }, enabled = vm.browsePage > 0) { Text("←") }
                            Text("${vm.browsePage + 1}")
                            TextButton(onClick = { vm.pageSchemes(vm.browsePage + 1) }, enabled = vm.browseResults.size == 50) { Text("→") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TrackScreen(vm: AppViewModel) {
    var code by remember { mutableStateOf("") }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(code, { code = it.uppercase().take(20) }, label = { Text(stringResource(R.string.tracking_hint)) },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(onClick = { vm.track(code) }, enabled = code.isNotBlank() && !vm.trackState.loading, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.check_status))
        }
        if (vm.trackState.loading) SkeletonList(count = 1)
        ErrorPanel(vm.trackState.error, onRetry = { vm.retryTrack() })
        vm.tracking?.let {
            Text(it.schemeName.orEmpty())
            Text("${stringResource(R.string.status)}: ${it.status}")
        }
    }
}
