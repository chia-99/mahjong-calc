package tw.mjcalc.core

/**
 * 牌的編號：
 * 0-8 萬（一～九）、9-17 筒、18-26 條、27-30 東南西北、31-33 中發白。
 * 花牌另外用 0-7 表示：春夏秋冬梅蘭竹菊。
 */
object Tiles {
    const val COUNT = 34
    const val EAST = 27
    const val RED = 31

    private val NUM = listOf("一", "二", "三", "四", "五", "六", "七", "八", "九")
    val WINDS = listOf("東", "南", "西", "北")
    val FLOWERS = listOf("春", "夏", "秋", "冬", "梅", "蘭", "竹", "菊")

    /** 0 萬、1 筒、2 條、3 字 */
    fun suit(t: Int) = if (t < 27) t / 9 else 3
    fun rank(t: Int) = t % 9
    fun isHonor(t: Int) = t >= 27
    fun isWind(t: Int) = t in 27..30
    fun isDragon(t: Int) = t in 31..33

    /** 牌面上半部的字 */
    fun top(t: Int): String = when {
        t < 27 -> NUM[t % 9]
        t < 31 -> WINDS[t - 27]
        else -> listOf("中", "發", "白")[t - 31]
    }

    /** 牌面下半部的字（字牌沒有） */
    fun bottom(t: Int): String = when (suit(t)) {
        0 -> "萬"; 1 -> "筒"; 2 -> "條"; else -> ""
    }

    fun name(t: Int): String = when {
        t < 27 -> top(t) + bottom(t)
        t < 31 -> WINDS[t - 27] + "風"
        else -> listOf("紅中", "青發", "白板")[t - 31]
    }
}

enum class MeldType(val label: String) {
    CHOW("吃"), PUNG("碰"), KONG("明槓"), CONCEALED_KONG("暗槓");
}

/** 已經亮出的牌組。吃的話 [tile] 是最小的那張。 */
data class Meld(val type: MeldType, val tile: Int) {
    fun tiles(): List<Int> = when (type) {
        MeldType.CHOW -> listOf(tile, tile + 1, tile + 2)
        MeldType.PUNG -> List(3) { tile }
        MeldType.KONG, MeldType.CONCEALED_KONG -> List(4) { tile }
    }

    val isSequence get() = type == MeldType.CHOW
    val isExposed get() = type != MeldType.CONCEALED_KONG

    companion object {
        /** 吃的最小那張只能是 1～7 的數字牌 */
        fun canChow(t: Int) = t < 27 && Tiles.rank(t) <= 6
    }
}
