package tw.novelshelf.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tw.novelshelf.LibraryViewModel
import tw.novelshelf.core.Book

/** 新增或編輯一章：貼上文字即可 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(vm: LibraryViewModel, book: Book, chapterId: String?) {
    val existing = book.chapters.firstOrNull { it.id == chapterId }
    var title by rememberSaveable { mutableStateOf(existing?.title ?: "第 ${book.chapters.size + 1} 章") }
    var text by rememberSaveable { mutableStateOf("") }
    var loaded by rememberSaveable { mutableStateOf(existing == null) }
    LaunchedEffect(chapterId) {
        if (!loaded && existing != null) {
            text = withContext(Dispatchers.IO) { vm.chapterText(book.id, existing.id) }
            loaded = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "新增章節" else "編輯章節") },
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = {
                    TextButton(enabled = loaded && text.isNotBlank(), onClick = {
                        vm.saveChapter(book.id, chapterId, title, text)
                        vm.message = if (existing == null) "已新增「${title.trim()}」" else "已儲存"
                        vm.back()
                    }) { Text("儲存", fontSize = 16.sp) }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("《${book.title}》", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(title, { title = it }, label = { Text("章節標題") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                text, { text = it }, label = { Text(if (loaded) "內文（直接貼上）" else "載入中…") },
                modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = 12.dp),
                enabled = loaded,
            )
        }
    }
}
