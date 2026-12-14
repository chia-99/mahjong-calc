package tw.mjcalc.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringTest {
    // 小工具：m(1)=一萬, p(1)=一筒, s(1)=一條
    private fun m(vararg r: Int) = r.map { it - 1 }
    private fun p(vararg r: Int) = r.map { 9 + it - 1 }
    private fun s(vararg r: Int) = r.map { 18 + it - 1 }
    private val E = 27; private val S = 28; private val W = 29; private val N = 30
    private val RED = 31; private val GREEN = 32; private val WHITE = 33

    private fun fans(r: ScoreResult) = r.items.map { it.fan }.toSet()

    @Test fun pinghu_twoSidedWait_byDiscard() {
        // 123 456 789萬 234筒 56條 99筒，胡 7 條（聽 4、7 條）
        val hand16 = m(1, 2, 3, 4, 5, 6, 7, 8, 9) + p(2, 3, 4) + s(5, 6) + p(9, 9)
        assertEquals(16, hand16.size)
        val r = Scoring.score(HandInput(concealed = hand16, winTile = s(7).first()))
        assertTrue(r.message, r.isWin)
        assertEquals(setOf(Fan.MENQING, Fan.PINGHU), fans(r))
        assertEquals(3, r.handTai)
    }

    @Test fun waits_listed_whenNoWinTile() {
        val hand16 = m(1, 2, 3, 4, 5, 6, 7, 8, 9) + p(2, 3, 4) + s(5, 6) + p(9, 9)
        val r = Scoring.score(HandInput(concealed = hand16))
        assertFalse(r.isWin)
        assertEquals(s(4, 7), r.waits)
    }

    @Test fun duting_middleWait_selfDrawn_menqing() {
        val hand16 = m(1, 2, 3, 4, 5, 6, 7, 8, 9) + p(2, 3, 4) + s(5, 7) + p(9, 9)
        val r = Scoring.score(HandInput(concealed = hand16, winTile = s(6).first(), selfDrawn = true))
        assertTrue(r.isWin)
        assertEquals(setOf(Fan.MENQING_ZIMO, Fan.DUTING), fans(r))
        assertEquals(4, r.handTai)
    }

    @Test fun pengpeng_threeConcealed_dragon_mixed() {
        // 碰 東、碰 中；手上 111萬 555萬 999萬 7萬 + 單吊 7 萬自摸
        val melds = listOf(Meld(MeldType.PUNG, E), Meld(MeldType.PUNG, RED))
        val hand = m(1, 1, 1, 5, 5, 5, 9, 9, 9, 7)
        val r = Scoring.score(
            HandInput(concealed = hand, melds = melds, winTile = m(7).first(), selfDrawn = true, roundWind = 0, seatWind = 0),
        )
        assertTrue(r.message, r.isWin)
        val f = fans(r)
        assertTrue(Fan.ZIMO in f && Fan.PENGPENG in f && Fan.THREE_CONCEALED in f && Fan.MIXED_SUIT in f)
        assertTrue(Fan.ROUND_WIND in f && Fan.SEAT_WIND in f && Fan.DRAGON in f)
        // 也能胡 6、8 萬（567／789 順子），所以不是獨聽
        assertEquals(m(6, 7, 8), r.waits)
        assertFalse(Fan.DUTING in f)
        // 自摸1 + 碰碰4 + 三暗刻2 + 混一色4 + 圈風1 + 門風1 + 中1 = 14
        assertEquals(14, r.handTai)
    }

    @Test fun discardOnPung_isNotConcealed() {
        // 吃 123、456 筒；手上 111 555 萬 + 77 88 萬（雙碰）
        val melds = listOf(Meld(MeldType.CHOW, p(1).first()), Meld(MeldType.CHOW, p(4).first()))
        val hand = m(1, 1, 1, 5, 5, 5, 7, 7, 8, 8)
        // 胡別人的 8 萬：888 不算暗刻 → 只有 2 暗刻
        val byDiscard = Scoring.score(HandInput(concealed = hand, melds = melds, winTile = m(8).first()))
        assertTrue(byDiscard.isWin)
        assertFalse(Fan.THREE_CONCEALED in fans(byDiscard))
        // 自摸 8 萬：三暗刻
        val bySelf = Scoring.score(HandInput(concealed = hand, melds = melds, winTile = m(8).first(), selfDrawn = true))
        assertTrue(Fan.THREE_CONCEALED in fans(bySelf))
    }

    @Test fun bigDragons_replacesDragonPungs() {
        val melds = listOf(Meld(MeldType.PUNG, RED), Meld(MeldType.PUNG, GREEN))
        val hand = listOf(WHITE, WHITE) + m(2, 3, 4, 6, 7, 8) + s(9, 9)
        val r = Scoring.score(HandInput(concealed = hand, melds = melds, winTile = WHITE))
        assertTrue(r.message, r.isWin)
        val f = fans(r)
        assertTrue(Fan.BIG_DRAGONS in f)
        assertFalse(Fan.DRAGON in f)
    }

    @Test fun pureSuit() {
        val hand16 = m(1, 1, 1, 2, 3, 4, 4, 5, 6, 6, 7, 8, 9, 9, 9, 5)
        val r = Scoring.score(HandInput(concealed = hand16, winTile = m(5).first(), selfDrawn = true))
        assertTrue(r.message, r.isWin)
        assertTrue(Fan.PURE_SUIT in fans(r))
    }

    @Test fun lugu() {
        val hand16 = m(1, 1, 3, 3) + p(5, 5, 7, 7) + s(2, 2, 8, 8) + listOf(E, E, E, RED)
        val r = Scoring.score(HandInput(concealed = hand16, winTile = RED))
        assertTrue(r.message, r.isWin)
        assertTrue(Fan.LUGU in fans(r))
    }

    @Test fun quanqiuren() {
        val melds = listOf(
            Meld(MeldType.CHOW, m(1).first()), Meld(MeldType.PUNG, p(2).first()),
            Meld(MeldType.CHOW, s(3).first()), Meld(MeldType.KONG, m(9).first()), Meld(MeldType.PUNG, S),
        )
        val r = Scoring.score(HandInput(concealed = listOf(p(8).first()), melds = melds, winTile = p(8).first()))
        assertTrue(r.isWin)
        assertTrue(Fan.QUANQIUREN in fans(r))
        assertFalse(Fan.DUTING in fans(r))
    }

    @Test fun flowers_seatAndKong() {
        // 門風南(1)：正花是 夏(1)、蘭(5)
        val hand16 = m(1, 2, 3, 4, 5, 6, 7, 8, 9) + p(2, 3, 4) + s(5, 6) + p(9, 9)
        val r = Scoring.score(
            HandInput(concealed = hand16, winTile = s(7).first(), seatWind = 1, flowers = setOf(0, 1, 2, 3, 5)),
        )
        val flower = r.items.first { it.fan == Fan.FLOWER }
        assertEquals(2, flower.times)
        assertTrue(Fan.FLOWER_KONG in fans(r))
        assertFalse(Fan.PINGHU in fans(r)) // 有花就不是平胡
    }

    @Test fun wrongHandSize_reported() {
        val r = Scoring.score(HandInput(concealed = m(1, 2, 3)))
        assertFalse(r.isWin)
        assertTrue(r.message.contains("16"))
    }

    @Test fun dealerItems() {
        val r = Scoring.score(HandInput(dealer = true, dealerStreak = 2))
        assertEquals(5, r.dealerTai)
    }
}

class GameTest {
    private fun game() = GameSession(1, 0, listOf("A", "B", "C", "D"), base = 100, perTai = 20, startDealer = 0)

    @Test fun dealerSelfDraw_everyonePaysDealerBonus() {
        val g = game().addRound(RoundType.ZIMO, winner = 0, tai = 3)
        // 每人付 100 + 20*(3+1)
        assertEquals(listOf(540, -180, -180, -180), g.rounds.last().deltas)
        assertEquals(1, g.state().streak)
        assertEquals(0, g.state().dealer)
    }

    @Test fun nonDealerDiscard_fromDealer_includesBonus() {
        val g = game().addRound(RoundType.ZIMO, winner = 0, tai = 0) // 連 1
            .addRound(RoundType.DISCARD, winner = 2, loser = 0, tai = 2)
        // 莊家放槍：100 + 20*(2 + 1 + 2*1) = 200
        assertEquals(listOf(-200, 0, 200, 0), g.rounds.last().deltas)
        assertEquals(1, g.state().dealer)
        assertEquals(0, g.state().streak)
    }

    @Test fun nonDealerSelfDraw_dealerPaysMore() {
        val g = game().addRound(RoundType.ZIMO, winner = 1, tai = 1)
        // 一般人付 100+20 = 120，莊家付 100+20*2 = 140
        assertEquals(listOf(-140, 380, -120, -120), g.rounds.last().deltas)
    }

    @Test fun roundWindAdvancesAfterFourDealers() {
        var g = game()
        repeat(4) { g = g.addRound(RoundType.DISCARD, winner = (g.state().dealer + 1) % 4, loser = g.state().dealer, tai = 1) }
        assertEquals(1, g.state().roundWind) // 南風圈
        assertEquals(0, g.state().dealer)
    }

    @Test fun drawKeepsDealer() {
        val g = game().addRound(RoundType.DRAW)
        assertEquals(0, g.state().dealer)
        assertEquals(1, g.state().streak)
    }

    @Test fun jsonRoundTrip() {
        val g = game().addRound(RoundType.ZIMO, winner = 2, tai = 4).addRound(RoundType.DRAW)
        assertEquals(listOf(g), Json.decode(Json.encode(listOf(g))))
    }

    @Test fun exportText() {
        val g = game().addRound(RoundType.DISCARD, winner = 1, loser = 3, tai = 5)
        val t = Export.text(g)
        assertTrue(t, t.contains("B　+200"))
        assertTrue(t, t.contains("B 胡 D 5台"))
    }

    @Test fun diceOpenSeat() {
        assertEquals(0, Dice.openSeat(5))
        assertEquals(1, Dice.openSeat(10))
        assertEquals(2, Dice.openSeat(15))
        assertEquals(3, Dice.openSeat(12))
    }
}
