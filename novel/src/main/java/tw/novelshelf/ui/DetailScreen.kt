package tw.novelshelf.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tw.novelshelf.LibraryViewModel
import tw.novelshelf.Screen
import tw.novelshelf.core.Book
import tw.novelshelf.core.Status

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(vm: LibraryViewModel, book: Book, snackbar: SnackbarHostState, onImport: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var restarting by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(book.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "更多") }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text("編輯書名／作者") }, onClick = { menu = false; editing = true })
                        DropdownMenuItem(text = { Text("新增章節（貼上文字）") }, onClick = { menu = false; vm.go(Screen.Editor(book.id, null)) })
                        DropdownMenuItem(text = { Text("匯入 TXT 到這本書") }, onClick = { menu = false; onImport() })
                        if (book.readCount > 0 || book.finishedAt != null)
                            DropdownMenuItem(text = { Text("清除閱讀紀錄") }, onClick = { menu = false; restarting = true })
                        DropdownMenuItem(text = { Text("刪除這本書", color = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; deleting = true })
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), state = listState, contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Header(vm, book) }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("目錄・${book.chapters.size} 章", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("長按章節可編輯／排序", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider()
            }
            if (book.chapters.isEmpty()) item {
                EmptyHint("還沒有章節\n右上角選單可「新增章節」貼上文字，\n或「匯入 TXT 到這本書」")
            }
            itemsIndexed(book.chapters, key = { _, c -> c.id }) { i, c ->
                ChapterRow(vm, book, i, current = i == book.curChapter && book.lastReadAt > 0)
            }
        }
    }

    if (editing) BookInfoDialog("編輯書籍", book.title, book.author, "儲存", { editing = false }) { t, a ->
        vm.editBook(book.id, t, a); editing = false
    }
    if (deleting) ConfirmDialog("刪除書籍", "確定刪除《${book.title}》及全部 ${book.chapters.size} 章內容？無法復原。", "刪除",
        onDismiss = { deleting = false }) { vm.deleteBook(book.id) }
    if (restarting) ConfirmDialog("清除閱讀紀錄", "所有章節會變回未讀，完成紀錄也會清除。", "清除",
        onDismiss = { restarting = false }) { vm.restartBook(book.id) }
}

@Composable
private fun Header(vm: LibraryViewModel, book: Book) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BookCover(book, 96.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(book.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (book.author.isNotEmpty()) Text("作者：${book.author}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${book.chapters.size} 章・${formatChars(book.totalChars)}", fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                val statusColor = when (book.status) {
                    Status.Finished -> MaterialTheme.colorScheme.secondary
                    Status.Reading -> MaterialTheme.colorScheme.tertiary
                    Status.Unread -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    when (book.status) {
                        Status.Finished -> "✓ 已完成閱讀（${formatDate(book.finishedAt!!)}）"
                        Status.Reading -> "閱讀中・上次讀到 ${book.chapters.getOrNull(book.curChapter)?.title ?: ""}"
                        Status.Unread -> "未讀"
                    },
                    color = statusColor, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(progress = { book.progress }, modifier = Modifier.weight(1f).height(6.dp),
                        color = statusColor)
                    Text("${(book.progress * 100).toInt()}%", fontSize = 12.sp)
                }
                Text("已讀 ${book.readCount}／${book.chapters.size} 章", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (book.chapters.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val start = book.curChapter.coerceIn(0, book.chapters.lastIndex)
            Button(onClick = {
                if (book.finishedAt != null) { vm.restartBook(book.id); vm.go(Screen.Reader(book.id, 0)) }
                else vm.go(Screen.Reader(book.id, start))
            }, modifier = Modifier.weight(1f)) {
                Text(when (book.status) { Status.Unread -> "開始閱讀"; Status.Reading -> "繼續閱讀"; Status.Finished -> "重新閱讀" })
            }
            if (book.finishedAt == null) OutlinedButton(onClick = { vm.finishBook(book.id) }, modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.secondary)) {
                Text("✓ 完成閱讀")
            } else OutlinedButton(onClick = { vm.unfinishBook(book.id) }, modifier = Modifier.weight(1f)) {
                Text("取消完成標記")
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChapterRow(vm: LibraryViewModel, book: Book, i: Int, current: Boolean) {
    val c = book.chapters[i]
    var menu by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth()
                .background(if (current) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
                .combinedClickable(onClick = { vm.go(Screen.Reader(book.id, i)) }, onLongClick = { menu = true })
                .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${i + 1}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(36.dp))
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(
                    c.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (c.read) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                )
                Text(
                    (if (current) "上次讀到這裡・" else "") + "${c.chars} 字",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { vm.setChapterRead(book.id, i, !c.read) }) {
                Icon(
                    Icons.Filled.CheckCircle, if (c.read) "已讀（點一下改為未讀）" else "未讀（點一下標為已讀）",
                    tint = if (c.read) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem(text = { Text("編輯內容") }, onClick = { menu = false; vm.go(Screen.Editor(book.id, c.id)) })
            if (i > 0) DropdownMenuItem(text = { Text("上移") }, onClick = { menu = false; vm.moveChapter(book.id, i, -1) })
            if (i < book.chapters.lastIndex)
                DropdownMenuItem(text = { Text("下移") }, onClick = { menu = false; vm.moveChapter(book.id, i, 1) })
            DropdownMenuItem(text = { Text(if (c.read) "標為未讀" else "標為已讀") },
                onClick = { menu = false; vm.setChapterRead(book.id, i, !c.read) })
            DropdownMenuItem(text = { Text("刪除章節", color = MaterialTheme.colorScheme.error) },
                onClick = { menu = false; deleting = true })
        }
    }
    HorizontalDivider(Modifier.padding(start = 52.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    if (deleting) ConfirmDialog("刪除章節", "確定刪除「${c.title}」？", "刪除", { deleting = false }) {
        vm.deleteChapter(book.id, c.id)
    }
}
