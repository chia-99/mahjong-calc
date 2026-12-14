package tw.mjcalc.core

/** 台型與預設台數（台灣 16 張常見算法，可在 App 的「台數表」改）。 */
enum class Fan(val label: String, val default: Int, val note: String = "") {
    DEALER("莊家", 1),
    STREAK("連莊（每連一次）", 2, "連 N 拉 N：連 1 加 2 台"),
    ZIMO("自摸", 1),
    MENQING("門清", 1, "沒有吃、碰、明槓"),
    MENQING_ZIMO("門清自摸", 3, "取代門清＋自摸"),
    ROUND_WIND("圈風刻", 1),
    SEAT_WIND("門風刻", 1),
    DRAGON("三元牌刻（每組）", 1),
    FLOWER("正花（每張）", 1),
    FLOWER_KONG("花槓（每組四張）", 2, "春夏秋冬或梅蘭竹菊"),
    EIGHT_FLOWERS("八仙過海", 8, "八張花全拿，取代其他花台"),
    PINGHU("平胡", 2, "全順子、無字無花、非自摸、聽兩面以上"),
    QUANQIUREN("全求人", 2, "五組都亮出，單吊胡別人"),
    BANQIUREN("半求人", 1, "五組都亮出，單吊自摸"),
    DUTING("獨聽", 1, "只聽一種牌"),
    KONG_BLOOM("槓上開花", 1),
    ROB_KONG("搶槓", 1),
    HAIDI("海底撈月", 1, "最後一張自摸"),
    HEDI("河底撈魚", 1, "胡最後一張打出的牌"),
    THREE_CONCEALED("三暗刻", 2),
    FOUR_CONCEALED("四暗刻", 5),
    FIVE_CONCEALED("五暗刻", 8),
    PENGPENG("碰碰胡", 4),
    MIXED_SUIT("混一色", 4),
    PURE_SUIT("清一色", 8),
    ALL_HONORS("字一色", 16),
    SMALL_DRAGONS("小三元", 4),
    BIG_DRAGONS("大三元", 8),
    SMALL_WINDS("小四喜", 8),
    BIG_WINDS("大四喜", 16),
    LUGU("嚦咕嚦咕", 8, "七對＋一刻，門清"),
    HEAVEN("天胡", 16),
    EARTH("地胡", 16),
    HUMAN("人胡", 8);
}

typealias Rules = Map<Fan, Int>

fun defaultRules(): Rules = Fan.entries.associateWith { it.default }

data class HandInput(
    /** 不含胡的那張；張數應為 16 - 3 × 明牌組數 */
    val concealed: List<Int> = emptyList(),
    val melds: List<Meld> = emptyList(),
    val winTile: Int? = null,
    val selfDrawn: Boolean = false,
    /** 0 東 1 南 2 西 3 北 */
    val roundWind: Int = 0,
    val seatWind: Int = 0,
    val flowers: Set<Int> = emptySet(),
    val kongBloom: Boolean = false,
    val robKong: Boolean = false,
    val lastTile: Boolean = false,
    val heaven: Boolean = false,
    val earth: Boolean = false,
    val human: Boolean = false,
    val dealer: Boolean = false,
    val dealerStreak: Int = 0,
)

data class ScoreItem(val fan: Fan, val times: Int, val tai: Int) {
    val label get() = if (times > 1) "${fan.label} ×$times" else fan.label
}

data class ScoreResult(
    val isWin: Boolean,
    val message: String,
    /** 牌型台數明細（不含莊家、連莊） */
    val items: List<ScoreItem> = emptyList(),
    /** 莊家＋連莊 */
    val dealerItems: List<ScoreItem> = emptyList(),
    /** 不含胡的那張時，聽哪些牌 */
    val waits: List<Int> = emptyList(),
) {
    val handTai get() = items.sumOf { it.tai }
    val dealerTai get() = dealerItems.sumOf { it.tai }
    val totalTai get() = handTai + dealerTai
}

/** 拆牌結果裡的一組：順子或刻子 */
data class Group(val isSeq: Boolean, val tile: Int)

data class Decomposition(val groups: List<Group>, val pair: Int)

object Scoring {

    fun counts(tiles: List<Int>): IntArray {
        val c = IntArray(Tiles.COUNT)
        tiles.forEach { c[it]++ }
        return c
    }

    /** 把 counts 拆成 [groupsNeeded] 組＋一對眼的所有方法 */
    fun decompose(c: IntArray, groupsNeeded: Int): List<Decomposition> {
        if (c.sum() != groupsNeeded * 3 + 2) return emptyList()
        val out = LinkedHashSet<Decomposition>()
        val work = c.copyOf()
        for (p in 0 until Tiles.COUNT) {
            if (work[p] < 2) continue
            work[p] -= 2
            findGroups(work, mutableListOf()) { out += Decomposition(it.sortedBy { g -> g.tile * 2 + if (g.isSeq) 0 else 1 }, p) }
            work[p] += 2
        }
        return out.toList()
    }

    private fun findGroups(c: IntArray, acc: MutableList<Group>, emit: (List<Group>) -> Unit) {
        val i = c.indexOfFirst { it > 0 }
        if (i < 0) { emit(acc.toList()); return }
        if (c[i] >= 3) {
            c[i] -= 3; acc += Group(false, i)
            findGroups(c, acc, emit)
            acc.removeAt(acc.lastIndex); c[i] += 3
        }
        if (Meld.canChow(i) && c[i + 1] > 0 && c[i + 2] > 0) {
            c[i]--; c[i + 1]--; c[i + 2]--; acc += Group(true, i)
            findGroups(c, acc, emit)
            acc.removeAt(acc.lastIndex); c[i]++; c[i + 1]++; c[i + 2]++
        }
    }

    /** 嚦咕嚦咕：七對＋一組刻子（17 張、沒有明牌） */
    fun isLugu(c: IntArray): Boolean {
        if (c.sum() != 17) return false
        var triplets = 0
        for (n in c) when (n) {
            0, 2, 4 -> {}
            3 -> triplets++
            else -> return false
        }
        return triplets == 1
    }

    fun canWin(c: IntArray, groupsNeeded: Int, noMelds: Boolean): Boolean =
        decompose(c, groupsNeeded).isNotEmpty() || (noMelds && isLugu(c))

    /** 已用掉的張數（手牌＋明牌＋胡牌） */
    fun usedCounts(input: HandInput): IntArray {
        val c = counts(input.concealed)
        input.melds.forEach { m -> m.tiles().forEach { c[it]++ } }
        input.winTile?.let { c[it]++ }
        return c
    }

    fun expectedHandSize(melds: List<Meld>) = 16 - 3 * melds.size

    fun waits(input: HandInput): List<Int> {
        val hand = counts(input.concealed)
        val used = usedCounts(input.copy(winTile = null))
        val needed = 5 - input.melds.size
        return (0 until Tiles.COUNT).filter { t ->
            if (used[t] >= 4) return@filter false
            hand[t]++
            val ok = canWin(hand, needed, input.melds.isEmpty())
            hand[t]--
            ok
        }
    }

    fun score(input: HandInput, rules: Rules = defaultRules()): ScoreResult {
        val v = { f: Fan -> rules[f] ?: f.default }
        val dealerItems = buildList {
            if (input.dealer) {
                add(ScoreItem(Fan.DEALER, 1, v(Fan.DEALER)))
                if (input.dealerStreak > 0)
                    add(ScoreItem(Fan.STREAK, input.dealerStreak, v(Fan.STREAK) * input.dealerStreak))
            }
        }.filter { it.tai != 0 }

        if (input.melds.size > 5) return ScoreResult(false, "明牌最多 5 組")
        val expected = expectedHandSize(input.melds)
        val size = input.concealed.size
        if (size != expected) {
            return ScoreResult(false, "手牌要 $expected 張（不含胡的那張），目前 $size 張", dealerItems = dealerItems)
        }
        if (usedCounts(input).any { it > 4 }) return ScoreResult(false, "有牌超過 4 張了", dealerItems = dealerItems)

        val waits = waits(input)
        val win = input.winTile
            ?: return ScoreResult(
                false,
                if (waits.isEmpty()) "還沒聽牌" else "聽 ${waits.size} 種牌，選「胡的牌」就能算台",
                dealerItems = dealerItems, waits = waits,
            )
        if (win !in waits) return ScoreResult(false, "這副牌胡不了 ${Tiles.name(win)}", dealerItems = dealerItems, waits = waits)

        val full = counts(input.concealed + win)
        val needed = 5 - input.melds.size
        val candidates = mutableListOf<List<ScoreItem>>()

        for (d in decompose(full, needed)) {
            // 胡的那張可能落在不同組，影響暗刻與否，每種都算，取最高
            val placements = d.groups.indices.filter { i ->
                val g = d.groups[i]
                if (g.isSeq) win in g.tile..g.tile + 2 else win == g.tile
            } + if (d.pair == win) listOf(-1) else emptyList()
            for (p in placements) candidates += scoreStandard(input, d, p, waits, v)
        }
        if (input.melds.isEmpty() && Scoring.isLugu(full)) candidates += scoreLugu(input, full, v)

        val best = candidates.maxByOrNull { list -> list.sumOf { it.tai } } ?: emptyList()
        return ScoreResult(true, "胡牌！", best.filter { it.tai != 0 }, dealerItems, waits)
    }

    private class SetInfo(val isSeq: Boolean, val tile: Int, var concealed: Boolean)

    private fun scoreStandard(
        input: HandInput, d: Decomposition, placement: Int, waits: List<Int>, v: (Fan) -> Int,
    ): List<ScoreItem> {
        val items = mutableListOf<ScoreItem>()
        fun add(f: Fan, times: Int = 1) { if (times > 0) items += ScoreItem(f, times, v(f) * times) }

        val sets = d.groups.map { SetInfo(it.isSeq, it.tile, true) }.toMutableList()
        // 胡別人打的牌湊成的刻子不算暗刻
        if (!input.selfDrawn && placement >= 0 && !sets[placement].isSeq) sets[placement].concealed = false
        sets += input.melds.map { SetInfo(it.isSequence, it.tile, !it.isExposed) }

        val pungs = sets.filter { !it.isSeq }
        val allTiles = input.concealed + input.winTile!! + input.melds.flatMap { it.tiles() }
        val exposed = input.melds.count { it.isExposed }
        val menqing = exposed == 0

        addCommon(input, menqing, ::add)

        // 風牌
        val windPungs = pungs.count { Tiles.isWind(it.tile) }
        when {
            windPungs == 4 -> add(Fan.BIG_WINDS)
            windPungs == 3 && Tiles.isWind(d.pair) -> add(Fan.SMALL_WINDS)
            else -> {
                if (pungs.any { it.tile == Tiles.EAST + input.roundWind }) add(Fan.ROUND_WIND)
                if (pungs.any { it.tile == Tiles.EAST + input.seatWind }) add(Fan.SEAT_WIND)
            }
        }
        // 三元牌
        val dragonPungs = pungs.count { Tiles.isDragon(it.tile) }
        when {
            dragonPungs == 3 -> add(Fan.BIG_DRAGONS)
            dragonPungs == 2 && Tiles.isDragon(d.pair) -> add(Fan.SMALL_DRAGONS)
            else -> add(Fan.DRAGON, dragonPungs)
        }

        val allHonors = addSuitPatterns(allTiles, ::add)
        if (pungs.size == 5 && !allHonors) add(Fan.PENGPENG)

        when (pungs.count { it.concealed }) {
            5 -> add(Fan.FIVE_CONCEALED)
            4 -> add(Fan.FOUR_CONCEALED)
            3 -> add(Fan.THREE_CONCEALED)
        }

        val allExposed = input.melds.size == 5 && exposed == 5
        when {
            allExposed && !input.selfDrawn -> add(Fan.QUANQIUREN)
            allExposed && input.selfDrawn -> add(Fan.BANQIUREN)
            waits.size == 1 -> add(Fan.DUTING)
        }

        val pinghu = input.flowers.isEmpty() && allTiles.none { Tiles.isHonor(it) } &&
            sets.all { it.isSeq } && !input.selfDrawn && waits.size >= 2 && !allExposed
        if (pinghu) add(Fan.PINGHU)

        return items
    }

    private fun scoreLugu(input: HandInput, full: IntArray, v: (Fan) -> Int): List<ScoreItem> {
        val items = mutableListOf<ScoreItem>()
        fun add(f: Fan, times: Int = 1) { if (times > 0) items += ScoreItem(f, times, v(f) * times) }
        add(Fan.LUGU)
        addCommon(input, true, ::add)
        val tiles = full.indices.flatMap { t -> List(full[t]) { t } }
        addSuitPatterns(tiles, ::add)
        return items
    }

    /** 自摸／門清／花／特殊狀況，各種牌型都一樣 */
    private fun addCommon(input: HandInput, menqing: Boolean, add: (Fan, Int) -> Unit) {
        when {
            menqing && input.selfDrawn -> add(Fan.MENQING_ZIMO, 1)
            menqing -> add(Fan.MENQING, 1)
            input.selfDrawn -> add(Fan.ZIMO, 1)
        }
        addFlowers(input.flowers, input.seatWind, add)
        if (input.kongBloom && input.selfDrawn) add(Fan.KONG_BLOOM, 1)
        if (input.robKong && !input.selfDrawn) add(Fan.ROB_KONG, 1)
        if (input.lastTile) add(if (input.selfDrawn) Fan.HAIDI else Fan.HEDI, 1)
        if (input.heaven) add(Fan.HEAVEN, 1)
        if (input.earth) add(Fan.EARTH, 1)
        if (input.human) add(Fan.HUMAN, 1)
    }

    fun addFlowers(flowers: Set<Int>, seatWind: Int, add: (Fan, Int) -> Unit) {
        if (flowers.size == 8) { add(Fan.EIGHT_FLOWERS, 1); return }
        add(Fan.FLOWER, flowers.count { it == seatWind || it == seatWind + 4 })
        val kongs = (if (flowers.containsAll(listOf(0, 1, 2, 3))) 1 else 0) +
            (if (flowers.containsAll(listOf(4, 5, 6, 7))) 1 else 0)
        add(Fan.FLOWER_KONG, kongs)
    }

    /** 回傳是否字一色 */
    private fun addSuitPatterns(allTiles: List<Int>, add: (Fan, Int) -> Unit): Boolean {
        val suits = allTiles.filter { !Tiles.isHonor(it) }.map { Tiles.suit(it) }.toSet()
        val hasHonor = allTiles.any { Tiles.isHonor(it) }
        return when {
            suits.isEmpty() -> { add(Fan.ALL_HONORS, 1); true }
            suits.size == 1 && !hasHonor -> { add(Fan.PURE_SUIT, 1); false }
            suits.size == 1 -> { add(Fan.MIXED_SUIT, 1); false }
            else -> false
        }
    }
}
