package tw.mjcalc.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tw.mjcalc.core.Tiles

private val Light = lightColorScheme(
    primary = Color(0xFF1B5E20),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8E6C9),
    onPrimaryContainer = Color(0xFF0A2E0C),
    secondary = Color(0xFFB71C1C),
    secondaryContainer = Color(0xFFFFDAD6),
    tertiary = Color(0xFF8D6E00),
    background = Color(0xFFF6F8F3),
    surface = Color(0xFFF6F8F3),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF81C784),
    onPrimary = Color(0xFF0A2E0C),
    primaryContainer = Color(0xFF1B5E20),
    onPrimaryContainer = Color(0xFFC8E6C9),
    secondary = Color(0xFFFF8A80),
    secondaryContainer = Color(0xFF7F1D1D),
    tertiary = Color(0xFFFFD54F),
)

@Composable
fun MjTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}

fun tileColor(t: Int): Color = when {
    t < 9 -> Color(0xFFB71C1C)      // 萬
    t < 18 -> Color(0xFF0D47A1)     // 筒
    t < 27 -> Color(0xFF1B5E20)     // 條
    t < 31 -> Color(0xFF212121)     // 風
    t == 31 -> Color(0xFFC62828)    // 中
    t == 32 -> Color(0xFF2E7D32)    // 發
    else -> Color(0xFF1565C0)       // 白
}

/** 一張麻將牌（象牙色底） */
@Composable
fun TileView(
    t: Int,
    width: Dp = 36.dp,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val h = width * 1.35f
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier
            .padding(1.5.dp)
            .size(width, h)
            .alpha(if (enabled) 1f else 0.3f)
            .background(Color(0xFFFFFBF0), shape)
            .border(
                if (selected) BorderStroke(2.5.dp, MaterialTheme.colorScheme.secondary)
                else BorderStroke(1.dp, Color(0xFFBCAA84)),
                shape,
            )
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val c = tileColor(t)
        val big = (width.value * 0.5f).sp
        if (Tiles.isHonor(t)) {
            Text(Tiles.top(t), color = c, fontSize = big * 1.15f, fontWeight = FontWeight.Bold)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(Tiles.top(t), color = c, fontSize = big, fontWeight = FontWeight.Bold, lineHeight = big)
                Text(Tiles.bottom(t), color = c, fontSize = big * 0.8f, lineHeight = big * 0.85f)
            }
        }
    }
}

/** 一排選項（像分段按鈕），用文字比較好按 */
@Composable
fun Choice(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .background(
                        if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(50),
                    )
                    .clickable { onSelect(i) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    label,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
fun Stepper(value: Int, onChange: (Int) -> Unit, min: Int = 0, max: Int = 99) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { onChange((value - 1).coerceAtLeast(min)) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("−", fontSize = 20.sp) }
        Text("$value", Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = { onChange((value + 1).coerceAtMost(max)) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("+", fontSize = 20.sp) }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
}

/** 用 Android 分享選單送出純文字（LINE、Messenger…） */
@Composable
fun rememberShare(): (String) -> Unit {
    val ctx = LocalContext.current
    return { text ->
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        ctx.startActivity(Intent.createChooser(send, "分享戰績"))
    }
}
