package tw.novelshelf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tw.novelshelf.ImportMode
import tw.novelshelf.ImportOptions
import tw.novelshelf.LibraryViewModel
import tw.novelshelf.PendingFile
import tw.novelshelf.core.Encoding
import tw.novelshelf.core.TextImport

/** 選好檔案後：決定要建成新書、合併成一本，還是加進現有的書 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(vm: LibraryViewModel, files: List<PendingFile>) {
    val multi = files.size > 1
    val target0 = vm.pendingTarget
    var mode by remember { mutableStateOf(if (target0 != null) ImportMode.Append else if (multi) ImportMode.MergeNew else ImportMode.EachNew) }
    var target by remember { mutableStateOf(target0 ?: vm.books.firstOrNull()?.id) }
    var enc by remember { mutableStateOf(Encoding.Auto) }
    var autoSplit by remember { mutableStateOf(true) }
    val parsed = remember { TextImport.parseFileName(files.first().name) }
    var title by remember { mutableStateOf(parsed.first) }
    var author by remember { mutableStateOf(parsed.second) }
    var bookMenu by remember { mutableStateOf(false) }

    var preview by remember { mutableStateOf<Pair<Int, String>?>(null) }
    LaunchedEffect(enc, autoSplit) {
        preview = null
        preview = withContext(Dispatchers.Default) {
            val each = files.map { vm.preview(it, enc, autoSplit) }
            each.sumOf { it.first } to each.first().second
        }
    }

    val needsTitle = mode == ImportMode.MergeNew || (mode == ImportMode.EachNew && !multi)

    BackHandler { vm.pending = null }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (multi) "匯入 ${files.size} 個檔案" else "匯入小說") },
                navigationIcon = { IconButton(onClick = { vm.pending = null }) { Icon(Icons.Filled.Close, "取消") } },
            )
        },
        bottomBar = {
            Button(
                modifier = Modifier.fillMaxWidth().padding(16.dp).navigationBarsPadding(),
                enabled = preview != null && (mode != ImportMode.Append || target != null) && (!needsTitle || title.isNotBlank()),
                onClick = {
                    vm.runImport(files, ImportOptions(mode, enc, autoSplit, if (needsTitle) title else "", if (needsTitle) author else "",
                        if (mode == ImportMode.Append) target else null))
                },
            ) { Text("匯入", fontSize = 16.sp) }
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(Modifier.heightIn(max = 96.dp).verticalScroll(rememberScrollState())) {
                files.forEach {
                    Text("・${it.name}", fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider()

            val option: @Composable (ImportMode, String) -> Unit = { m, label ->
                Row(Modifier.fillMaxWidth().clickable { mode = m }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(mode == m, { mode = m }); Text(label, fontSize = 14.sp)
                }
            }

            if (multi) {
                option(ImportMode.MergeNew, "合併成一本書（依檔名排序）")
                option(ImportMode.EachNew, "每個檔案各成一本書")
            } else option(ImportMode.EachNew, "建立新書")
            if (vm.books.isNotEmpty()) option(ImportMode.Append, "加到現有書籍的最後面")

            if (mode == ImportMode.Append) {
                OutlinedButton(onClick = { bookMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("《${vm.book(target ?: "")?.title ?: "選擇書籍"}》", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    DropdownMenu(bookMenu, { bookMenu = false }) {
                        vm.books.forEach { b ->
                            DropdownMenuItem(text = { Text(b.title) }, onClick = { target = b.id; bookMenu = false })
                        }
                    }
                }
            }
            if (needsTitle) {
                OutlinedTextField(title, { title = it }, label = { Text("書名") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(author, { author = it }, label = { Text("作者") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }

            Row(Modifier.fillMaxWidth().clickable { autoSplit = !autoSplit }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(autoSplit, { autoSplit = it })
                Text("自動分章（偵測「第X章」等標題）", fontSize = 14.sp)
            }
            Text("文字編碼（出現亂碼時請改選）", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Encoding.entries.forEach { e ->
                    FilterChip(enc == e, { enc = e }, label = { Text(e.label, fontSize = 12.sp) })
                }
            }
            val p = preview
            Text(
                if (p == null) "分析中…" else "共 ${p.first} 章\n開頭：${p.second}",
                fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
