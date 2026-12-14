package tw.novelshelf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tw.novelshelf.core.Book
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Light = lightColorScheme(
    primary = Color(0xFF6D4C41),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF1DED3),
    onPrimaryContainer = Color(0xFF2E1A12),
    secondary = Color(0xFF2E7D32),
    secondaryContainer = Color(0xFFD5EDD6),
    tertiary = Color(0xFFB26A00),
    background = Color(0xFFFBF7F2),
    surface = Color(0xFFFBF7F2),
    surfaceVariant = Color(0xFFF0E7DE),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFE0B9A6),
    onPrimary = Color(0xFF3A2218),
    primaryContainer = Color(0xFF55372B),
    onPrimaryContainer = Color(0xFFF7DED3),
    secondary = Color(0xFF8BCB8E),
    secondaryContainer = Color(0xFF1F4D22),
    tertiary = Color(0xFFFFC266),
)

@Composable
fun NovelTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}

private val coverColors = listOf(
    0xFF8D3B2F, 0xFF2F5D8D, 0xFF2F7A4F, 0xFF6A3F8D,
    0xFF9A6B1F, 0xFF3F6E73, 0xFF8D2F5E, 0xFF4E4E4E,
).map { Color(it) }

/** 書封：純色漸層加上書名 */
@Composable
fun BookCover(book: Book, width: Dp, modifier: Modifier = Modifier) {
    val base = coverColors[book.color.mod(coverColors.size)]
    val shape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp, topEnd = 8.dp, bottomEnd = 8.dp)
    Box(
        modifier
            .width(width)
            .aspectRatio(0.7f)
            .shadow(4.dp, shape)
            .clip(shape)
            .background(Brush.linearGradient(listOf(base, base.copy(alpha = 0.78f)))),
    ) {
        // 書背
        Box(Modifier.width(width * 0.07f).fillMaxHeight().background(Color.Black.copy(alpha = 0.18f)))
        Column(
            Modifier.fillMaxWidth().padding(start = width * 0.12f, end = 8.dp, top = 14.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                book.title, color = Color.White, fontWeight = FontWeight.Bold,
                fontSize = (width.value / 7.2f).coerceIn(12f, 22f).sp,
                lineHeight = (width.value / 5.6f).coerceIn(15f, 28f).sp,
                maxLines = 4, overflow = TextOverflow.Ellipsis,
            )
            if (book.author.isNotEmpty()) Text(
                book.author, color = Color.White.copy(alpha = 0.8f),
                fontSize = (width.value / 11f).coerceIn(10f, 14f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (book.finishedAt != null) Text(
            "讀完", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                .background(Color(0xFF2E7D32), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
        )
    }
}

fun formatDate(t: Long): String = SimpleDateFormat("yyyy/MM/dd", Locale.TAIWAN).format(Date(t))

fun formatChars(n: Long): String = when {
    n >= 10_000 -> String.format(Locale.TAIWAN, "%.1f 萬字", n / 10_000.0)
    else -> "$n 字"
}

/** 書名＋作者輸入框 */
@Composable
fun BookInfoDialog(
    heading: String,
    initTitle: String = "",
    initAuthor: String = "",
    confirm: String = "確定",
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var title by remember { mutableStateOf(initTitle) }
    var author by remember { mutableStateOf(initAuthor) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(heading) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("書名") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(author, { author = it }, label = { Text("作者（可不填）") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(title, author) }, enabled = title.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirm, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 22.sp)
    }
}
