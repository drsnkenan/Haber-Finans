package com.haberfinans.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(open: (String) -> Unit, search: () -> Unit, bookmarks: () -> Unit, settings: () -> Unit, vm: HomeViewModel = hiltViewModel()) {
    val tabs by vm.tabs.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val articles by vm.articles.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val showImages by vm.showImages.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val current = selected?.takeIf { id -> tabs.any { it.id == id } } ?: tabs.firstOrNull()?.id
    val listState = rememberLazyListState()

    LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); vm.message.value = null } }
    LaunchedEffect(current) { listState.scrollToItem(0) }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Haberler", fontWeight = FontWeight.Bold) },
                    actions = {
                        IconButton(onClick = search) { Icon(Icons.Filled.Search, "Ara") }
                        IconButton(onClick = bookmarks) { Icon(Icons.Filled.Star, "Kaydedilenler") }
                        IconButton(onClick = settings) { Icon(Icons.Filled.Settings, "Ayarlar") }
                    },
                )
                if (tabs.isNotEmpty()) {
                    PrimaryScrollableTabRow(selectedTabIndex = tabs.indexOfFirst { it.id == current }.coerceAtLeast(0), edgePadding = 8.dp) {
                        tabs.forEach { t ->
                            Tab(selected = t.id == current, onClick = { vm.select(t.id) }, text = { Text(t.name) })
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = { vm.refresh() }, modifier = Modifier.padding(pad).fillMaxSize()) {
            val list = articles
            when {
                list == null -> Box(Modifier.fillMaxSize())
                list.isEmpty() -> LazyColumn(Modifier.fillMaxSize()) {
                    item { EmptyState(if (refreshing) "Haberler yükleniyor…" else "Bu kategoride haber yok. Yenilemek için aşağı çekin.") }
                }
                else -> LazyColumn(Modifier.fillMaxSize(), state = listState) {
                    items(list, key = { it.id }) { a -> ArticleListItem(a, showImages) { open(a.id) } }
                }
            }
        }
    }
}
