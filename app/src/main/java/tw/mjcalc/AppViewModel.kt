package tw.mjcalc

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import tw.mjcalc.core.Fan
import tw.mjcalc.core.GameSession
import tw.mjcalc.core.HandInput
import tw.mjcalc.core.Json
import tw.mjcalc.core.Meld
import tw.mjcalc.core.RoundType
import tw.mjcalc.core.Rules
import tw.mjcalc.core.Scoring
import tw.mjcalc.core.defaultRules
import java.io.File

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("rules", Context.MODE_PRIVATE)
    private val file = File(app.filesDir, "games.json")

    // ---------- 台數表 ----------
    var rules: Rules by mutableStateOf(loadRules())
        private set

    private fun loadRules(): Rules = Fan.entries.associateWith { prefs.getInt(it.name, it.default) }

    fun setRule(f: Fan, value: Int) {
        rules = rules + (f to value.coerceIn(0, 99))
        prefs.edit().putInt(f.name, rules[f]!!).apply()
    }

    fun resetRules() {
        prefs.edit().clear().apply()
        rules = defaultRules()
    }

    // ---------- 算台 ----------
    var hand by mutableStateOf(HandInput())
        private set
    val score get() = Scoring.score(hand, rules)

    fun updateHand(block: (HandInput) -> HandInput) { hand = block(hand) }

    fun addConcealed(t: Int) {
        if (hand.concealed.size < Scoring.expectedHandSize(hand.melds) && canUse(t, 1))
            hand = hand.copy(concealed = (hand.concealed + t).sorted())
    }

    fun removeConcealed(index: Int) {
        hand = hand.copy(concealed = hand.concealed.toMutableList().apply { removeAt(index) })
    }

    fun setWinTile(t: Int?) {
        if (t == null || canUse(t, 1, ignoreWin = true)) hand = hand.copy(winTile = t)
    }

    fun addMeld(m: Meld) {
        if (hand.melds.size >= 5) return
        val need = Scoring.counts(m.tiles())
        if ((0 until 34).all { need[it] == 0 || canUse(it, need[it]) }) {
            val melds = hand.melds + m
            // 明牌變多，手牌上限變少，多的從後面拿掉
            val max = Scoring.expectedHandSize(melds)
            hand = hand.copy(melds = melds, concealed = hand.concealed.take(max.coerceAtLeast(0)))
        }
    }

    fun removeMeld(index: Int) {
        hand = hand.copy(melds = hand.melds.toMutableList().apply { removeAt(index) })
    }

    fun clearHand() {
        // 風位、莊家資訊保留，牌清掉
        hand = HandInput(roundWind = hand.roundWind, seatWind = hand.seatWind, dealer = hand.dealer, dealerStreak = hand.dealerStreak)
    }

    fun usedCount(t: Int, ignoreWin: Boolean = false) =
        Scoring.usedCounts(if (ignoreWin) hand.copy(winTile = null) else hand)[t]

    private fun canUse(t: Int, n: Int, ignoreWin: Boolean = false) = usedCount(t, ignoreWin) + n <= 4

    // ---------- 牌局 ----------
    var sessions: List<GameSession> by mutableStateOf(load())
        private set

    val active: GameSession? get() = sessions.firstOrNull { !it.finished }

    /** 從算台帶到「記錄這一把」的台數 */
    var pendingTai: Int? by mutableStateOf(null)
    var pendingZimo: Boolean by mutableStateOf(false)

    private fun load(): List<GameSession> = runCatching { Json.decode(file.readText()) }.getOrDefault(emptyList())

    private fun save() { runCatching { file.writeText(Json.encode(sessions)) } }

    private fun replace(g: GameSession) {
        sessions = sessions.map { if (it.id == g.id) g else it }
        save()
    }

    fun startGame(names: List<String>, base: Int, perTai: Int, startDealer: Int) {
        // 同時間只有一場進行中
        sessions = sessions.map { if (!it.finished) it.copy(finished = true) else it }
        val now = System.currentTimeMillis()
        val g = GameSession(
            id = now, startedAt = now, names = names, base = base, perTai = perTai, startDealer = startDealer,
            dealerTai = rules[Fan.DEALER] ?: 1, streakTai = rules[Fan.STREAK] ?: 2,
        )
        sessions = listOf(g) + sessions
        save()
    }

    fun record(type: RoundType, winner: Int = -1, loser: Int = -1, tai: Int = 0) {
        val g = active ?: return
        replace(g.addRound(type, winner, loser, tai))
        pendingTai = null
    }

    fun undo() { active?.let { replace(it.undo()) } }

    fun finish() { active?.let { replace(it.copy(finished = true)) } }

    fun resume(id: Long) {
        // 同時間只有一場進行中：選的那場繼續，其他都標成結束
        sessions = sessions.map { it.copy(finished = it.id != id) }
        save()
    }

    fun delete(id: Long) {
        sessions = sessions.filter { it.id != id }
        save()
    }

    /** 牌局進行中時，把算台的圈風、門風、莊家帶進來（以「我」=玩家 [me] 為準） */
    fun syncHandWithGame(me: Int) {
        val g = active ?: return
        val s = g.state()
        hand = hand.copy(
            roundWind = s.roundWind, seatWind = s.seatWind(me),
            dealer = s.dealer == me, dealerStreak = if (s.dealer == me) s.streak else 0,
        )
    }
}
