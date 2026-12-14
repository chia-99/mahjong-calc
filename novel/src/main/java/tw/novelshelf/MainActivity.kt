package tw.novelshelf

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tw.novelshelf.ui.DetailScreen
import tw.novelshelf.ui.EditorScreen
import tw.novelshelf.ui.ImportScreen
import tw.novelshelf.ui.NovelTheme
import tw.novelshelf.ui.ReaderScreen
import tw.novelshelf.ui.ShelfScreen
import tw.novelshelf.ui.formatChars

class MainActivity : ComponentActivity() {
    private val vm: LibraryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            NovelTheme {
                val snackbar = remember { SnackbarHostState() }
                val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
                    val s = vm.screen
                    vm.loadUris(uris, (s as? Screen.Detail)?.bookId)
                }
                val pickTxt = { picker.launch(arrayOf("text/*", "application/octet-stream")) }

                LaunchedEffect(vm.message) {
                    vm.message?.let { snackbar.showSnackbar(it); vm.message = null }
                }
                BackHandler(enabled = vm.stack.size > 1) { vm.back() }

                Box(Modifier.fillMaxSize()) {
                    when (val s = vm.screen) {
                        Screen.Shelf -> ShelfScreen(vm, snackbar, onImport = pickTxt)
                        is Screen.Detail -> vm.book(s.bookId)?.let { DetailScreen(vm, it, snackbar, onImport = pickTxt) }
                            ?: LaunchedEffect(s) { vm.back() }
                        is Screen.Reader -> vm.book(s.bookId)?.let { ReaderScreen(vm, it, s.chapter) }
                            ?: LaunchedEffect(s) { vm.back() }
                        is Screen.Editor -> vm.book(s.bookId)?.let { EditorScreen(vm, it, s.chapterId) }
                            ?: LaunchedEffect(s) { vm.back() }
                    }
                    vm.pending?.let { ImportScreen(vm, it) }
                    if (vm.busy) CircularProgressIndicator(Modifier.align(Alignment.Center))
                }

                vm.celebrate?.let { id ->
                    val b = vm.book(id)
                    AlertDialog(
                        onDismissRequest = { vm.celebrate = null },
                        title = { Text("🎉 完成閱讀！", fontWeight = FontWeight.Bold) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("恭喜讀完《${b?.title ?: ""}》", fontSize = 17.sp)
                                if (b != null) Text("全書 ${b.chapters.size} 章・${formatChars(b.totalChars)}")
                                Text("目前已讀完 ${vm.books.count { it.finishedAt != null }} 本書", textAlign = TextAlign.Start)
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                vm.celebrate = null
                                while (vm.screen != Screen.Shelf && vm.back()) Unit
                            }) { Text("回書櫃") }
                        },
                        dismissButton = { TextButton(onClick = { vm.celebrate = null }) { Text("留在這裡") } },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** 從其他 App「開啟」或「分享」TXT 過來 */
    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data?.let { vm.loadUris(listOf(it)) }
            Intent.ACTION_SEND -> {
                val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
                if (uri != null) vm.loadUris(listOf(uri))
                else intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let { vm.loadSharedText(it) }
            }
        }
    }
}
