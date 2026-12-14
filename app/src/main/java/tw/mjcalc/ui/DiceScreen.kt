package tw.mjcalc.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import tw.mjcalc.AppViewModel
import tw.mjcalc.core.Dice
import tw.mjcalc.core.Tiles
import kotlin.random.Random

@Composable
fun DiceScreen(vm: AppViewModel) {
    var d1 by rememberSaveable { mutableIntStateOf(0) }
    var d2 by rememberSaveable { mutableIntStateOf(0) }
    var d3 by rememberSaveable { mutableIntStateOf(0) }
    var rolling by remember { mutableStateOf(false) }
    var rollId by remember { mutableIntStateOf(0) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(rollId) {
        if (rollId == 0) return@LaunchedEffect
        rolling = true
        repeat(10) {
            d1 = Random.nextInt(1, 7); d2 = Random.nextInt(1, 7); d3 = Random.nextInt(1, 7)
            delay(50L + it * 12L)
        }
        rolling = false
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val game = vm.active
    val state = game?.state()
    // 座位相對莊家：0 莊家自己、1 下家、2 對家、3 上家
    fun seatName(rel: Int): String {
        val base = Dice.SEAT_NAMES[rel]
        return if (game != null && state != null) "${game.names[(state.dealer + rel) % 4]}（${listOf("莊家", "下家", "對家", "上家")[rel]}）" else base
    }

    val sum = d1 + d2 + d3
    val hasResult = d1 > 0 && !rolling

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf(d1, d2, d3).forEach { DieFace(it) }
        }
        Text(
            if (d1 == 0) "按下去擲三顆骰子" else "$sum 點",
            fontSize = 34.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 12.dp),
        )
        Button(onClick = { rollId++ }, enabled = !rolling, modifier = Modifier.padding(vertical = 8.dp)) {
            Text("擲骰子", fontSize = 18.sp)
        }

        if (hasResult) {
            val open = Dice.openSeat(sum)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("從 ${seatName(open)} 面前開門", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "由莊家算 1，逆時針數到 $sum。在那家的牌牆上，從他的右手邊數 $sum 墩留著當牌尾（補花用），" +
                            "莊家從第 ${sum + 1} 墩開始，順時針每次抓 4 張（2 墩）。",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().aspectRatio(1f)) {
                WallDiagram(openSeat = open, count = sum)
                Text(seatName(0), Modifier.align(Alignment.BottomCenter), fontWeight = FontWeight.Bold)
                Text(seatName(2), Modifier.align(Alignment.TopCenter), fontWeight = FontWeight.Bold)
                Text(shortName(game?.names, state?.dealer, 1), Modifier.align(Alignment.CenterEnd).padding(end = 2.dp), fontWeight = FontWeight.Bold)
                Text(shortName(game?.names, state?.dealer, 3), Modifier.align(Alignment.CenterStart).padding(start = 2.dp), fontWeight = FontWeight.Bold)
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("● 開始抓", color = Color(0xFFC62828), fontWeight = FontWeight.Bold)
                    Text("● 牌尾", color = Color(0xFF8D6E00), fontWeight = FontWeight.Bold)
                    Text("（你坐下方）", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (state != null && game != null) {
            Card(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text("目前：${state.title}", fontWeight = FontWeight.Bold)
                    for (p in 0 until 4) {
                        Text("${game.names[p]}　門風 ${Tiles.WINDS[state.seatWind(p)]}" + if (p == state.dealer) "　★莊" else "")
                    }
                }
            }
        }
    }
}

private fun shortName(names: List<String>?, dealer: Int?, rel: Int): String {
    val label = listOf("莊家", "下家", "對家", "上家")[rel]
    // 側邊空間窄，名字直排：每個字一行，名字和身分中間空一行
    fun vertical(s: String) = s.toList().joinToString("\n")
    if (names == null || dealer == null) return vertical(label)
    return vertical(names[(dealer + rel) % 4]) + "\n\n" + vertical(label)
}

@Composable
private fun DieFace(n: Int) {
    val pip = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(72.dp)) {
        val s = size.minDimension
        drawRoundRect(Color(0xFFFFFBF0), cornerRadius = CornerRadius(s * 0.18f))
        drawRoundRect(Color(0xFFBCAA84), cornerRadius = CornerRadius(s * 0.18f), style = Stroke(width = 3f))
        if (n == 0) return@Canvas
        val r = s * 0.09f
        val a = s * 0.25f; val b = s * 0.5f; val c = s * 0.75f
        val pts = when (n) {
            1 -> listOf(b to b)
            2 -> listOf(a to a, c to c)
            3 -> listOf(a to a, b to b, c to c)
            4 -> listOf(a to a, c to a, a to c, c to c)
            5 -> listOf(a to a, c to a, b to b, a to c, c to c)
            else -> listOf(a to a, c to a, a to b, c to b, a to c, c to c)
        }
        // 台灣骰子一點、四點是紅色
        val color = if (n == 1 || n == 4) Color(0xFFC62828) else pip
        pts.forEach { (x, y) -> drawCircle(color, if (n == 1) r * 1.6f else r, Offset(x, y)) }
    }
}

/**
 * 四面牌牆，每面 18 墩。墩的編號 k 從「那家的右手邊」算起：
 * 下方（自己）由右往左、右邊（下家）由上往下、上方（對家）由左往右、左邊（上家）由下往上。
 * 這也剛好是順時針抓牌的方向。
 */
@Composable
private fun WallDiagram(openSeat: Int, count: Int) {
    val normal = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val tail = Color(0xFFE0B84A)
    val start = Color(0xFFC62828)
    Canvas(Modifier.fillMaxSize().padding(30.dp)) {
        val n = Dice.STACKS
        val side = size.minDimension
        val stack = side / (n + 2)
        val thick = stack * 1.1f
        val left = (size.width - side) / 2 + stack
        val top = (size.height - side) / 2 + stack
        val right = left + stack * n
        val bottom = top + stack * n

        // 從開門那家第 count 墩開始抓；超過 18 就接到順時針下一家（= 上家方向）的第 0 墩
        val startSeat = if (count < n) openSeat else (openSeat + 3) % 4
        val startK = if (count < n) count else count - n

        for (seat in 0 until 4) for (k in 0 until n) {
            val color = when {
                seat == startSeat && (k == startK || k == startK + 1) -> start
                seat == openSeat && k < count -> tail
                else -> normal
            }
            val (x, y, w, h) = when (seat) {
                0 -> listOf(right - (k + 1) * stack, bottom, stack, thick)
                1 -> listOf(right, top + k * stack, thick, stack)
                2 -> listOf(left + k * stack, top - thick, stack, thick)
                else -> listOf(left - thick, bottom - (k + 1) * stack, thick, stack)
            }
            drawRoundRect(color, Offset(x + 1f, y + 1f), Size(w - 2f, h - 2f), CornerRadius(3f))
        }
    }
}
