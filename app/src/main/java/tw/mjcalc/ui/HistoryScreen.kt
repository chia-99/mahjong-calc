package tw.mjcalc.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import tw.mjcalc.AppViewModel
import tw.mjcalc.core.Export
import tw.mjcalc.core.GameSession
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(vm: AppViewModel, onResume: () -> Unit) {
    val list = vm.sessions
    var expanded by remember { mutableStateOf<Long?>(null) }
    var toDelete by remember { mutableStateOf<GameSession?>(null) }
    val share = rememberShare()
    val clipboard = LocalClipboardManager.current
    val df = remember { SimpleDateFormat("MM/dd HH:mm", Locale.TAIWAN) }

    if (list.isEmpty()) {
        Text("還沒有戰績。到「牌局」開一場吧！", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.outline)
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(list, key = { it.id }) { g ->
            val totals = g.totals()
            Card(Modifier.fillMaxWidth().clickable { expanded = if (expanded == g.id) null else g.id }) {
                Column(Modifier.padding(14.dp)) {
                    Row {
                        Text(df.format(Date(g.startedAt)), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(if (g.finished) "${g.rounds.size} 把" else "進行中・${g.rounds.size} 把", color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        g.names.indices.sortedByDescending { totals[it] }.joinToString("　") { "${g.names[it]} ${Export.signed(totals[it])}" },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (expanded == g.id) {
                        Text(Export.text(g), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                    }
                    Row {
                        TextButton({ share(Export.text(g)) }) { Text("分享") }
                        TextButton({ clipboard.setText(AnnotatedString(Export.text(g))) }) { Text("複製") }
                        if (g.finished) TextButton({ vm.resume(g.id); onResume() }) { Text("繼續打") }
                        TextButton({ toDelete = g }) { Text("刪除", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
    toDelete?.let { g ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("刪除這場戰績？") },
            text = { Text("${df.format(Date(g.startedAt))}，${g.rounds.size} 把。刪除後無法復原。") },
            confirmButton = { TextButton({ vm.delete(g.id); toDelete = null }) { Text("刪除", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ toDelete = null }) { Text("取消") } },
        )
    }
}
