package tw.mjcalc.core

import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class RoundType { DISCARD, ZIMO, DRAW }

data class RoundRecord(
    val type: RoundType,
    val winner: Int = -1,
    val loser: Int = -1,
    /** 牌型台數（不含莊家、連莊，那部分由牌局自動加） */
    val tai: Int = 0,
    val roundWind: Int,
    val dealer: Int,
    val streak: Int,
    val deltas: List<Int>,
)

/** 目前輪到誰當莊、第幾圈 */
data class TableState(
    val dealer: Int,
    val streak: Int,
    val roundWind: Int,
    /** 第幾將（每打完東南西北四圈算一將） */
    val cycle: Int,
    /** 這一圈第幾個莊（0..3） */
    val handInRound: Int,
) {
    /** 玩家 i 的門風：莊家永遠是東 */
    fun seatWind(player: Int) = (player - dealer + 4) % 4
    val title get() = "${Tiles.WINDS[roundWind]}風圈 ${Tiles.WINDS[handInRound]}局" + if (streak > 0) " 連$streak" else ""
}

data class GameSession(
    val id: Long,
    val startedAt: Long,
    /** 依逆時針（下家方向）排列 */
    val names: List<String>,
    val base: Int,
    val perTai: Int,
    val startDealer: Int,
    /** 莊家台、連莊每次的台數（開局時從台數表帶入，之後固定） */
    val dealerTai: Int = 1,
    val streakTai: Int = 2,
    val rounds: List<RoundRecord> = emptyList(),
    val finished: Boolean = false,
) {
    fun state(): TableState {
        var dealer = startDealer
        var streak = 0
        var passes = 0
        for (r in rounds) {
            if (r.type == RoundType.DRAW || r.winner == dealer) streak++
            else { dealer = (dealer + 1) % 4; streak = 0; passes++ }
        }
        return TableState(dealer, streak, (passes / 4) % 4, passes / 16, passes % 4)
    }

    fun totals(): List<Int> = List(4) { p -> rounds.sumOf { it.deltas[p] } }

    /** 算這一把每個人輸贏多少 */
    fun settle(type: RoundType, winner: Int, loser: Int, tai: Int): List<Int> {
        val s = state()
        val bonus = dealerTai + streakTai * s.streak
        val d = IntArray(4)
        if (type == RoundType.DRAW) return d.toList()
        fun pay(from: Int) {
            val extra = if (winner == s.dealer || from == s.dealer) bonus else 0
            val amount = base + perTai * (tai + extra)
            d[from] -= amount; d[winner] += amount
        }
        if (type == RoundType.ZIMO) (0 until 4).filter { it != winner }.forEach(::pay) else pay(loser)
        return d.toList()
    }

    fun addRound(type: RoundType, winner: Int = -1, loser: Int = -1, tai: Int = 0): GameSession {
        val s = state()
        val rec = RoundRecord(type, winner, loser, tai, s.roundWind, s.dealer, s.streak, settle(type, winner, loser, tai))
        return copy(rounds = rounds + rec)
    }

    fun undo() = copy(rounds = rounds.dropLast(1))
}

object Export {
    private val nf = NumberFormat.getIntegerInstance(Locale.TAIWAN)
    fun signed(n: Int) = (if (n > 0) "+" else "") + nf.format(n)

    fun roundLine(g: GameSession, i: Int, r: RoundRecord): String {
        val head = "${i + 1}. ${Tiles.WINDS[r.roundWind]}圈 莊${g.names[r.dealer]}" + (if (r.streak > 0) "連${r.streak}" else "")
        val body = when (r.type) {
            RoundType.DRAW -> "流局"
            RoundType.ZIMO -> "${g.names[r.winner]} 自摸 ${r.tai}台"
            RoundType.DISCARD -> "${g.names[r.winner]} 胡 ${g.names[r.loser]} ${r.tai}台"
        }
        val money = if (r.type == RoundType.DRAW) "" else "（${signed(r.deltas[r.winner])}）"
        return "$head｜$body$money"
    }

    fun text(g: GameSession): String = buildString {
        val df = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.TAIWAN)
        appendLine("【麻將戰績】${df.format(Date(g.startedAt))}")
        appendLine("底 ${nf.format(g.base)}／台 ${nf.format(g.perTai)}，共 ${g.rounds.size} 把")
        appendLine()
        appendLine("▍總結算")
        val totals = g.totals()
        totals.indices.sortedByDescending { totals[it] }.forEachIndexed { rank, p ->
            appendLine("${rank + 1}. ${g.names[p]}　${signed(totals[p])}")
        }
        if (g.rounds.isNotEmpty()) {
            appendLine()
            appendLine("▍每把紀錄")
            g.rounds.forEachIndexed { i, r -> appendLine(roundLine(g, i, r)) }
        }
        val wins = List(4) { p -> g.rounds.count { it.winner == p } }
        val zimo = List(4) { p -> g.rounds.count { it.winner == p && it.type == RoundType.ZIMO } }
        val gun = List(4) { p -> g.rounds.count { it.loser == p } }
        appendLine()
        appendLine("▍統計（胡／自摸／放槍）")
        for (p in 0 until 4) appendLine("${g.names[p]}　${wins[p]}／${zimo[p]}／${gun[p]}")
    }.trimEnd()
}

/** 擲骰子決定從誰的牌牆開門 */
object Dice {
    /** 從擲骰者（莊家）算起逆時針：0 自己、1 下家、2 對家、3 上家 */
    fun openSeat(sum: Int) = (sum - 1) % 4
    val SEAT_NAMES = listOf("自己（莊家）", "下家", "對家", "上家")
    const val STACKS = 18
}

object Json {
    fun encode(list: List<GameSession>): String = JSONArray().apply {
        list.forEach { g ->
            put(JSONObject().apply {
                put("id", g.id); put("startedAt", g.startedAt)
                put("names", JSONArray(g.names)); put("base", g.base); put("perTai", g.perTai)
                put("startDealer", g.startDealer); put("dealerTai", g.dealerTai); put("streakTai", g.streakTai)
                put("finished", g.finished)
                put("rounds", JSONArray().apply {
                    g.rounds.forEach { r ->
                        put(JSONObject().apply {
                            put("type", r.type.name); put("winner", r.winner); put("loser", r.loser); put("tai", r.tai)
                            put("roundWind", r.roundWind); put("dealer", r.dealer); put("streak", r.streak)
                            put("deltas", JSONArray(r.deltas))
                        })
                    }
                })
            })
        }
    }.toString()

    fun decode(s: String): List<GameSession> {
        val arr = JSONArray(s)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val names = o.getJSONArray("names")
            val rounds = o.getJSONArray("rounds")
            GameSession(
                id = o.getLong("id"), startedAt = o.getLong("startedAt"),
                names = (0 until names.length()).map { names.getString(it) },
                base = o.getInt("base"), perTai = o.getInt("perTai"), startDealer = o.getInt("startDealer"),
                dealerTai = o.optInt("dealerTai", 1), streakTai = o.optInt("streakTai", 2),
                finished = o.optBoolean("finished"),
                rounds = (0 until rounds.length()).map { j ->
                    val r = rounds.getJSONObject(j)
                    val d = r.getJSONArray("deltas")
                    RoundRecord(
                        RoundType.valueOf(r.getString("type")), r.getInt("winner"), r.getInt("loser"), r.getInt("tai"),
                        r.getInt("roundWind"), r.getInt("dealer"), r.getInt("streak"),
                        (0 until d.length()).map { d.getInt(it) },
                    )
                },
            )
        }
    }
}
