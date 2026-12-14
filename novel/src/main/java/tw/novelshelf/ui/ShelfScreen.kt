package tw.novelshelf.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tw.novelshelf.LibraryViewModel
import tw.novelshelf.Screen
import tw.novelshelf.core.Book
import tw.novelshelf.core.Status

private enum class Filter(val label: String) { All("全部"), Reading("閱讀中"), Unread("未讀"), Finished("已完成") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShelfScreen(vm: LibraryViewModel, snackbar: SnackbarHostState, onImport: () -> Unit) {
    var filter by rememberSaveable { mutableStateOf(Filter.All) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var fabMenu by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Book?>(null) }

    val all = vm.books
    val shown = all
        .filter {
            when (filter) {
                Filter.All -> true
                Filter.Reading -> it.status == Status.Reading
                Filter.Unread -> it.status == Status.Unread
                Filter.Finished -> it.status == Status.Finished
            }
        }
        .filter { query.isBlank() || it.title.contains(query.trim(), true) || it.author.contains(query.trim(), true) }
        .sortedWith(
            if (filter == Filter.Finished) compareByDescending { it.finishedAt ?: 0 }
            else compareByDescending<Book> { maxOf(it.lastReadAt, it.createdAt) },
        )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searching) OutlinedTextField(
                        query, { query = it }, singleLine = true, placeholder = { Text("搜尋書名或作者") },
                        modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
                    ) else Text("我的書櫃", fontWeight = FontWeight.Bold)
                },
                actions = {
                    IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                        Icon(if (searching) Icons.Filled.Clear else Icons.Filled.Search, "搜尋")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { fabMenu = true }) {
                Icon(Icons.Filled.Add, "新增")
                DropdownMenu(fabMenu, { fabMenu = false }) {
                    DropdownMenuItem(text = { Text("匯入 TXT 檔案") }, onClick = { fabMenu = false; onImport() })
                    DropdownMenuItem(text = { Text("新建空白書（手動貼上章節）") }, onClick = { fabMenu = false; creating = true })
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(104.dp),
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val finished = all.count { it.status == Status.Finished }
                    val reading = all.count { it.status == Status.Reading }
                    Text(
                        "共 ${all.size} 本　閱讀中 $reading　已讀完 $finished",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Filter.entries.forEach { f ->
                            FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
                        }
                    }
                }
            }
            if (shown.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyHint(
                    if (all.isEmpty()) "書櫃還是空的\n點右下角 ＋ 匯入 TXT 小說，\n或新建一本書手動貼上內容"
                    else "這個分類沒有書",
                )
            }
            items(shown, key = { it.id }) { b ->
                ShelfItem(b, onClick = { vm.go(Screen.Detail(b.id)) }, onLongClick = { deleting = b })
            }
        }
    }

    if (creating) BookInfoDialog("新建書籍", confirm = "建立", onDismiss = { creating = false }) { t, a ->
        creating = false
        vm.go(Screen.Detail(vm.createBook(t, a)))
    }
    deleting?.let { b ->
        ConfirmDialog("刪除書籍", "確定刪除《${b.title}》及全部 ${b.chapters.size} 章內容？無法復原。", "刪除",
            onDismiss = { deleting = null }) { vm.deleteBook(b.id) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfItem(b: Book, onClick: () -> Unit, onLongClick: () -> Unit) {
    Column(
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        BookCover(b, 104.dp, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(2.dp))
        Text(b.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        when (b.status) {
            Status.Finished -> Text(
                "✓ ${formatDate(b.finishedAt!!)} 讀完", fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary,
            )
            Status.Unread -> Text("未讀・${b.chapters.size} 章", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Status.Reading -> {
                LinearProgressIndicator(progress = { b.progress }, modifier = Modifier.fillMaxWidth().height(3.dp))
                Text(
                    "${(b.progress * 100).toInt()}%・${b.readCount}/${b.chapters.size} 章",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
