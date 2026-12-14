package tw.novelshelf.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import tw.novelshelf.LibraryViewModel
import tw.novelshelf.ReaderTheme
import tw.novelshelf.Screen
import tw.novelshelf.core.Book

@Composable
fun ReaderScreen(vm: LibraryViewModel, book: Book, chapter: Int) {
    val ch = chapter.coerceIn(0, maxOf(0, book.chapters.lastIndex))
    val c = book.chapters.getOrNull(ch)
    val bg = Color(vm.theme.bg)
    val fg = Color(vm.theme.fg)
    var controls by remember { mutableStateOf(false) }
    var toc by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }

    // 連同章節 id 一起存，避免換章時短暫顯示到上一章的內容
    val loaded by produceState<Pair<String, List<String>>?>(null, book.id, c?.id) {
        value = if (c == null) null else c.id to withContext(Dispatchers.IO) {
            vm.chapterText(book.id, c.id).split('\n').filter { it.isNotBlank() }
        }
    }
    val paragraphs = loaded?.takeIf { it.first == c?.id }?.second

    // 每一章各自一個捲動狀態；回到上次那章時跳到上次的段落
    val state = remember(book.id, ch) {
        LazyListState(if (ch == book.curChapter) book.curPara else 0)
    }

    Box(
        Modifier.fillMaxSize().background(bg)
            .pointerInput(Unit) { detectTapGestures { controls = !controls; if (!controls) settings = false } },
    ) {
        val p = paragraphs
        if (c == null) EmptyHint("這本書還沒有章節")
        else if (p != null) ChapterBody(vm, book, ch, p, state, fg)

        // 上方控制列
        AnimatedVisibility(controls, enter = fadeIn() + slideInVertically { -it }, exit = fadeOut() + slideOutVertically { -it }) {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).statusBarsPadding().height(56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
                Column(Modifier.weight(1f)) {
                    Text(book.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(c?.title ?: "", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { toc = true }) { Icon(Icons.AutoMirrored.Filled.List, "目錄") }
            }
        }

        // 下方控制列
        AnimatedVisibility(
            controls, modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it },
        ) {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding().padding(8.dp)) {
                if (settings) ReaderSettings(vm)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { vm.replace(Screen.Reader(book.id, ch - 1)) }, enabled = ch > 0) { Text("上一章") }
                    Text("${ch + 1} / ${book.chapters.size}", modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontSize = 13.sp)
                    TextButton(onClick = { settings = !settings }) { Text("Aa 字體") }
                    TextButton(onClick = { toc = true }) { Text("目錄") }
                    TextButton(onClick = { vm.replace(Screen.Reader(book.id, ch + 1)) }, enabled = ch < book.chapters.lastIndex) {
                        Text("下一章")
                    }
                }
            }
        }
    }

    if (toc) TocSheet(vm, book, ch) { toc = false }
}

@Composable
private fun ChapterBody(vm: LibraryViewModel, book: Book, ch: Int, paragraphs: List<String>, state: LazyListState, fg: Color) {
    val c = book.chapters[ch]
    val size = vm.fontSize
    val style = TextStyle(
        color = fg, fontSize = size.sp, lineHeight = (size * vm.lineSpacing).sp,
        textIndent = TextIndent(firstLine = (size * 2).sp),
    )

    // 記住讀到哪一段
    LaunchedEffect(book.id, ch) {
        vm.savePosition(book.id, ch, state.firstVisibleItemIndex)
        snapshotFlow { state.firstVisibleItemIndex }.collectLatest { delay(500); vm.savePosition(book.id, ch, it) }
    }
    // 捲到章末就自動標為已讀
    val atEnd by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            info.totalItemsCount > 0 && (info.visibleItemsInfo.lastOrNull()?.index ?: -1) >= info.totalItemsCount - 1
        }
    }
    LaunchedEffect(atEnd) { if (atEnd && !c.read) vm.setChapterRead(book.id, ch, true) }

    val isLast = ch == book.chapters.lastIndex
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 0.dp),
    ) {
        item {
            Column(Modifier.statusBarsPadding().padding(top = 28.dp, bottom = 20.dp)) {
                Text(c.title, color = fg, fontSize = (size + 5).sp, fontWeight = FontWeight.Bold, lineHeight = (size + 12).sp)
            }
        }
        itemsIndexed(paragraphs) { _, p ->
            Text(p, style = style, modifier = Modifier.padding(bottom = (size * 0.7f).dp))
        }
        item {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 32.dp, bottom = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("— 本章完 —", color = fg.copy(alpha = 0.6f), fontSize = 13.sp)
                if (!isLast) {
                    Button(onClick = { vm.replace(Screen.Reader(book.id, ch + 1)) }, modifier = Modifier.fillMaxWidth()) {
                        Text("下一章：${book.chapters[ch + 1].title}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else if (book.finishedAt == null) {
                    Text("已經是最後一章了", color = fg, fontWeight = FontWeight.Medium)
                    Button(
                        onClick = { vm.finishBook(book.id) }, modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32), contentColor = Color.White),
                    ) {
                        Icon(Icons.Filled.CheckCircle, null); Spacer(Modifier.width(8.dp)); Text("完成閱讀", fontSize = 17.sp)
                    }
                } else {
                    Text("✓ 已於 ${formatDate(book.finishedAt)} 完成閱讀", color = Color(0xFF2E7D32), fontWeight = FontWeight.Bold)
                }
                if (ch > 0) OutlinedButton(onClick = { vm.replace(Screen.Reader(book.id, ch - 1)) }, modifier = Modifier.fillMaxWidth()) {
                    Text("上一章", color = fg)
                }
            }
        }
    }
}

@Composable
private fun ReaderSettings(vm: LibraryViewModel) {
    Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("字體大小", Modifier.width(72.dp), fontSize = 14.sp)
            OutlinedButton(onClick = { vm.changeFont(-1) }) { Text("A－") }
            Text("${vm.fontSize}", Modifier.width(48.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            OutlinedButton(onClick = { vm.changeFont(1) }) { Text("A＋") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("行距", Modifier.width(72.dp), fontSize = 14.sp)
            OutlinedButton(onClick = { vm.changeSpacing(-0.2f) }) { Text("緊") }
            Text(String.format(java.util.Locale.US, "%.1f", vm.lineSpacing), Modifier.width(48.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            OutlinedButton(onClick = { vm.changeSpacing(0.2f) }) { Text("鬆") }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("背景", Modifier.width(60.dp), fontSize = 14.sp)
            ReaderTheme.entries.forEach { t ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { vm.changeTheme(t) }) {
                    Box(
                        Modifier.size(34.dp).background(Color(t.bg), CircleShape).border(
                            if (vm.theme == t) 3.dp else 1.dp,
                            if (vm.theme == t) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape,
                        ),
                        contentAlignment = Alignment.Center,
                    ) { Text("文", color = Color(t.fg), fontSize = 13.sp) }
                    Text(t.label, fontSize = 11.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TocSheet(vm: LibraryViewModel, book: Book, ch: Int, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose) {
        Text("目錄（已讀 ${book.readCount}/${book.chapters.size}）", fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        val listState = rememberLazyListState(maxOf(0, ch - 3))
        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
            itemsIndexed(book.chapters, key = { _, it -> it.id }) { i, c ->
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (i == ch) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                        .clickable { onClose(); vm.replace(Screen.Reader(book.id, i)) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(c.title, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (i == ch) FontWeight.Bold else FontWeight.Normal,
                        color = if (c.read && i != ch) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                    if (c.read) Text("已讀", fontSize = 11.sp, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}
