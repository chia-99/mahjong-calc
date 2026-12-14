package tw.mjcalc.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import tw.mjcalc.AppViewModel
import tw.mjcalc.core.Meld
import tw.mjcalc.core.MeldType
import tw.mjcalc.core.Scoring
import tw.mjcalc.core.Tiles

/** 點牌時要放到哪裡 */
private val MODES = listOf("手牌", "胡的牌", "吃", "碰", "明槓", "暗槓")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalcScreen(vm: AppViewModel, onOpenRules: () -> Unit, onRecord: () -> Unit) {
    val h = vm.hand
    val r = vm.score
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var me by rememberSaveable { mutableIntStateOf(0) }
    val game = vm.active

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        // ---- 結果 ----
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (r.isWin) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        if (r.isWin) "${r.totalTai}" else "—",
                        fontSize = 44.sp, fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(" 台", fontSize = 20.sp, modifier = Modifier.padding(bottom = 8.dp))
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onOpenRules) { Text("台數表") }
                }
                Text(r.message, style = MaterialTheme.typography.bodyMedium)
                if (r.isWin) {
                    Spacer(Modifier.height(6.dp))
                    (r.items + r.dealerItems).forEach { item ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(item.label, Modifier.weight(1f))
                            Text("${item.tai} 台", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (r.items.isEmpty()) Text("（沒有台，屁胡）")
                    if (r.dealerTai > 0) {
                        Text(
                            "牌型 ${r.handTai} 台＋莊家 ${r.dealerTai} 台。記入牌局時只帶牌型台，莊家台會依付錢的人自動加。",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                if (r.waits.isNotEmpty() && !r.isWin) {
                    Text("聽：", Modifier.padding(top = 6.dp))
                    FlowRow { r.waits.forEach { TileView(it, 30.dp) { vm.setWinTile(it); } } }
                }
                if (r.isWin && game != null) {
                    Button(
                        onClick = {
                            vm.pendingTai = r.handTai
                            vm.pendingZimo = h.selfDrawn
                            onRecord()
                        },
                        modifier = Modifier.padding(top = 8.dp),
                    ) { Text("記入牌局（${r.handTai} 台）") }
                }
            }
        }

        // ---- 手牌 ----
        val expected = Scoring.expectedHandSize(h.melds)
        SectionTitle("手牌 ${h.concealed.size}/$expected（點牌可拿掉）")
        FlowRow(Modifier.heightIn(min = 50.dp)) {
            h.concealed.forEachIndexed { i, t -> TileView(t, 32.dp) { vm.removeConcealed(i) } }
            if (h.concealed.isEmpty()) Text("用下面的牌選手牌", color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(8.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("胡的牌：")
            val win = h.winTile
            if (win != null) TileView(win, 32.dp, selected = true) { vm.setWinTile(null) }
            else Text("（未選）", color = MaterialTheme.colorScheme.outline)
        }
        if (h.melds.isNotEmpty()) {
            SectionTitle("明牌／槓（點一下拿掉）")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                h.melds.forEachIndexed { i, m ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row { m.tiles().forEach { TileView(it, 24.dp) { vm.removeMeld(i) } } }
                        Text(m.type.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // ---- 選牌 ----
        SectionTitle("點牌放到：")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MODES.forEachIndexed { i, label -> FilterChip(selected = mode == i, onClick = { mode = i }, label = { Text(label) }) }
        }
        if (mode == 2) Text("吃：點順子最小的那張（例：吃 345 點 3）", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        val rows = listOf(0 until 9, 9 until 18, 18 until 27, 27 until 34)
        rows.forEach { row ->
            Row {
                row.forEach { t ->
                    val enabled = when (mode) {
                        0 -> vm.usedCount(t) < 4 && h.concealed.size < expected
                        1 -> vm.usedCount(t, ignoreWin = true) < 4
                        2 -> Meld.canChow(t) && (0..2).all { vm.usedCount(t + it) < 4 } && h.melds.size < 5
                        3 -> vm.usedCount(t) <= 1 && h.melds.size < 5
                        else -> vm.usedCount(t) == 0 && h.melds.size < 5
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        TileView(t, 32.dp, enabled = enabled, selected = mode == 1 && h.winTile == t) {
                            when (mode) {
                                0 -> vm.addConcealed(t)
                                1 -> { vm.setWinTile(t); mode = 0 }
                                2 -> vm.addMeld(Meld(MeldType.CHOW, t))
                                3 -> vm.addMeld(Meld(MeldType.PUNG, t))
                                4 -> vm.addMeld(Meld(MeldType.KONG, t))
                                5 -> vm.addMeld(Meld(MeldType.CONCEALED_KONG, t))
                            }
                        }
                    }
                }
                // 字牌那排只有 7 張，補空位讓寬度一致
                repeat(9 - row.count()) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (h.concealed.size == expected && h.winTile == null && mode == 0) {
            Text("手牌齊了，切到「胡的牌」選最後那張", color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 4.dp))
        }

        HorizontalDivider(Modifier.padding(vertical = 10.dp))

        // ---- 狀況 ----
        SectionTitle("怎麼胡的")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(h.selfDrawn, { vm.updateHand { it.copy(selfDrawn = !it.selfDrawn) } }, { Text("自摸") })
            FilterChip(h.kongBloom, { vm.updateHand { it.copy(kongBloom = !it.kongBloom, selfDrawn = true) } }, { Text("槓上開花") })
            FilterChip(h.robKong, { vm.updateHand { it.copy(robKong = !it.robKong, selfDrawn = false) } }, { Text("搶槓") })
            FilterChip(h.lastTile, { vm.updateHand { it.copy(lastTile = !it.lastTile) } }, { Text(if (h.selfDrawn) "海底撈月" else "河底撈魚") })
            FilterChip(h.heaven, { vm.updateHand { it.copy(heaven = !it.heaven) } }, { Text("天胡") })
            FilterChip(h.earth, { vm.updateHand { it.copy(earth = !it.earth) } }, { Text("地胡") })
            FilterChip(h.human, { vm.updateHand { it.copy(human = !it.human) } }, { Text("人胡") })
        }

        if (game != null) {
            SectionTitle("誰胡的（自動帶入圈風、門風、莊家）")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                game.names.forEachIndexed { i, n ->
                    FilterChip(me == i, { me = i; vm.syncHandWithGame(i) }, { Text(n) })
                }
            }
            TextButton(onClick = { vm.syncHandWithGame(me) }) { Text("重新帶入目前牌局狀態") }
        }

        SectionTitle("圈風")
        Choice(Tiles.WINDS, h.roundWind) { w -> vm.updateHand { it.copy(roundWind = w) } }
        SectionTitle("門風（莊家是東）")
        Choice(Tiles.WINDS, h.seatWind) { w -> vm.updateHand { it.copy(seatWind = w) } }

        SectionTitle("花牌（正花：${Tiles.FLOWERS[h.seatWind]}、${Tiles.FLOWERS[h.seatWind + 4]}）")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Tiles.FLOWERS.forEachIndexed { i, f ->
                FilterChip(i in h.flowers, {
                    vm.updateHand { it.copy(flowers = if (i in it.flowers) it.flowers - i else it.flowers + i) }
                }, { Text(f) })
            }
        }

        SectionTitle("莊家")
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip(h.dealer, { vm.updateHand { it.copy(dealer = !it.dealer) } }, { Text("我是莊家") })
            Spacer(Modifier.width(16.dp))
            if (h.dealer) {
                Text("連莊 ")
                Stepper(h.dealerStreak, { n -> vm.updateHand { it.copy(dealerStreak = n) } })
            }
        }

        Row(Modifier.padding(vertical = 16.dp)) {
            OutlinedButton(onClick = { vm.clearHand(); mode = 0 }) { Text("清除重來") }
        }
    }
}
