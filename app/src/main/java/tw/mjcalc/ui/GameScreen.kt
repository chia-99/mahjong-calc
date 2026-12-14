package tw.mjcalc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tw.mjcalc.AppViewModel
import tw.mjcalc.core.Export
import tw.mjcalc.core.GameSession
import tw.mjcalc.core.RoundType
import tw.mjcalc.core.Tiles

@Composable
fun GameScreen(vm: AppViewModel, showRecord: Boolean, onShowRecord: (Boolean) -> Unit) {
    val g = vm.active
    if (g == null) {
        NewGameForm(vm)
        return
    }
    var confirmDraw by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }
    val share = rememberShare()
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
    ) {
        TableView(g)

        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onShowRecord(true) }, modifier = Modifier.weight(1f)) { Text("記錄胡牌") }
            OutlinedButton(onClick = { confirmDraw = true }, modifier = Modifier.weight(1f)) { Text("流局") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.undo() }, enabled = g.rounds.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("復原上一把") }
            OutlinedButton(onClick = { share(Export.text(g)) }, modifier = Modifier.weight(1f)) { Text("分享戰績") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { clipboard.setText(AnnotatedString(Export.text(g))); copied = true }, modifier = Modifier.weight(1f)) {
                Text(if (copied) "已複製 ✓" else "複製文字")
            }
            OutlinedButton(onClick = { confirmEnd = true }, modifier = Modifier.weight(1f)) { Text("結束牌局") }
        }

        SectionTitle("每把紀錄（${g.rounds.size}）")
        if (g.rounds.isEmpty()) Text("還沒有紀錄", color = MaterialTheme.colorScheme.outline)
        g.rounds.withIndex().reversed().forEach { (i, r) ->
            Text(Export.roundLine(g, i, r), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp))
        }
        Text(
            "底 ${g.base}／台 ${g.perTai}；莊家 ${g.dealerTai} 台、連莊每次 ${g.streakTai} 台（只算跟莊家之間的輸贏）",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 12.dp),
        )
    }

    if (showRecord) RecordDialog(vm, g) { vm.pendingTai = null; vm.pendingZimo = false; onShowRecord(false) }
    if (confirmDraw) AlertDialog(
        onDismissRequest = { confirmDraw = false },
        title = { Text("流局？") },
        text = { Text("流局莊家連莊。") },
        confirmButton = { TextButton({ vm.record(RoundType.DRAW); confirmDraw = false }) { Text("確定") } },
        dismissButton = { TextButton({ confirmDraw = false }) { Text("取消") } },
    )
    if (confirmEnd) AlertDialog(
        onDismissRequest = { confirmEnd = false },
        title = { Text("結束這場牌局？") },
        text = { Text("結束後可以在「戰績」頁查看、分享，也能繼續打。") },
        confirmButton = { TextButton({ vm.finish(); confirmEnd = false }) { Text("結束") } },
        dismissButton = { TextButton({ confirmEnd = false }) { Text("取消") } },
    )
}

/** 牌桌：下方是第 1 位玩家，逆時針（右邊是下家）排 */
@Composable
private fun TableView(g: GameSession) {
    val s = g.state()
    val totals = g.totals()
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1.1f)
            .background(Color(0xFF1B5E20), RoundedCornerShape(20.dp))
            .padding(8.dp),
    ) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${Tiles.WINDS[s.roundWind]}風圈", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
            Text("${Tiles.WINDS[s.handInRound]}局" + if (s.streak > 0) "・連${s.streak}" else "", color = Color(0xFFC8E6C9), fontSize = 16.sp)
            if (s.cycle > 0) Text("第 ${s.cycle + 1} 將", color = Color(0xFFC8E6C9), fontSize = 12.sp)
        }
        val aligns = listOf(Alignment.BottomCenter, Alignment.CenterEnd, Alignment.TopCenter, Alignment.CenterStart)
        for (p in 0 until 4) {
            SeatCard(
                name = g.names[p], wind = Tiles.WINDS[s.seatWind(p)], dealer = p == s.dealer, streak = s.streak,
                total = totals[p], modifier = Modifier.align(aligns[p]),
            )
        }
    }
}

@Composable
private fun SeatCard(name: String, wind: String, dealer: Boolean, streak: Int, total: Int, modifier: Modifier) {
    Card(
        modifier.widthIn(min = 88.dp, max = 120.dp),
        colors = CardDefaults.cardColors(containerColor = if (dealer) Color(0xFFFFF3C4) else Color(0xFFFFFBF0)),
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(wind, color = Color(0xFFB71C1C), fontWeight = FontWeight.Black, fontSize = 18.sp)
                Spacer(Modifier.width(4.dp))
                Text(name, color = Color(0xFF212121), fontWeight = FontWeight.Bold, maxLines = 1)
            }
            if (dealer) Text("莊" + if (streak > 0) " 連$streak" else "", color = Color(0xFF8D6E00), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(
                Export.signed(total),
                color = when { total > 0 -> Color(0xFF1B5E20); total < 0 -> Color(0xFFB71C1C); else -> Color(0xFF616161) },
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecordDialog(vm: AppViewModel, g: GameSession, onDismiss: () -> Unit) {
    var winner by rememberSaveable { mutableIntStateOf(-1) }
    var zimo by rememberSaveable { mutableStateOf(vm.pendingZimo) }
    var loser by rememberSaveable { mutableIntStateOf(-1) }
    var tai by rememberSaveable { mutableIntStateOf(vm.pendingTai ?: 0) }
    val fromCalc = vm.pendingTai != null

    val ready = winner >= 0 && (zimo || (loser >= 0 && loser != winner))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("記錄胡牌") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("誰胡？")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    g.names.forEachIndexed { i, n -> FilterChip(winner == i, { winner = i; if (loser == i) loser = -1 }, { Text(n) }) }
                }
                Spacer(Modifier.height(8.dp))
                Choice(listOf("放槍", "自摸"), if (zimo) 1 else 0) { zimo = it == 1 }
                if (!zimo) {
                    Spacer(Modifier.height(8.dp))
                    Text("誰放槍？")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        g.names.forEachIndexed { i, n ->
                            if (i != winner) FilterChip(loser == i, { loser = i }, { Text(n) })
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("牌型台數（不含莊家、連莊）" + if (fromCalc) "：從算台帶入" else "")
                Stepper(tai, { tai = it })
                if (ready) {
                    val d = g.settle(if (zimo) RoundType.ZIMO else RoundType.DISCARD, winner, loser, tai)
                    Spacer(Modifier.height(8.dp))
                    Text("這把：", fontWeight = FontWeight.Bold)
                    g.names.forEachIndexed { i, n -> if (d[i] != 0) Text("$n　${Export.signed(d[i])}") }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = ready, onClick = {
                vm.record(if (zimo) RoundType.ZIMO else RoundType.DISCARD, winner, if (zimo) -1 else loser, tai)
                vm.clearHand()
                onDismiss()
            }) { Text("記錄") }
        },
        dismissButton = { TextButton(onDismiss) { Text("取消") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewGameForm(vm: AppViewModel) {
    val names = remember { mutableStateOf(listOf("", "", "", "")) }
    var base by rememberSaveable { mutableStateOf("100") }
    var perTai by rememberSaveable { mutableStateOf("20") }
    var dealer by rememberSaveable { mutableIntStateOf(0) }
    val defaults = listOf("玩家一", "玩家二", "玩家三", "玩家四")
    val labels = listOf("你（下方）", "下家（右）", "對家（上）", "上家（左）")

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("開新牌局", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("照座位逆時針輸入（下家在你右手邊）", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
        for (i in 0 until 4) {
            OutlinedTextField(
                value = names.value[i],
                onValueChange = { v -> names.value = names.value.toMutableList().also { it[i] = v.take(8) } },
                label = { Text(labels[i]) },
                placeholder = { Text(defaults[i]) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                base, { base = it.filter(Char::isDigit).take(6) }, label = { Text("底") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                perTai, { perTai = it.filter(Char::isDigit).take(6) }, label = { Text("每台") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
            )
        }
        SectionTitle("誰先當莊？（可以先去「骰子」頁擲骰決定）")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0 until 4) {
                FilterChip(dealer == i, { dealer = i }, { Text(names.value[i].ifBlank { defaults[i] }) })
            }
        }
        Button(
            onClick = {
                vm.startGame(
                    names.value.mapIndexed { i, n -> n.trim().ifBlank { defaults[i] } },
                    base.toIntOrNull() ?: 0, perTai.toIntOrNull() ?: 0, dealer,
                )
            },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        ) { Text("開始", fontSize = 18.sp) }
        Text(
            "莊家台與連莊台照「算台 → 台數表」目前的設定（預設莊家 1 台、連 N 拉 N）。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
