package tw.novelshelf.core

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

enum class Encoding(val label: String, val charset: String?) {
    Auto("自動", null),
    Utf8("UTF-8", "UTF-8"),
    Big5("Big5 繁體", "Big5"),
    Gbk("GBK 簡體", "GBK"),
}

/** 一段切好的內容；title 為 null 表示沒偵測到章節標題，由呼叫端命名 */
data class Piece(val title: String?, val text: String)

object TextImport {
    // ---------- 編碼 ----------

    fun decode(bytes: ByteArray, enc: Encoding = Encoding.Auto): String {
        val s = when {
            enc.charset != null -> String(bytes, Charset.forName(enc.charset))
            bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() -> String(bytes, Charsets.UTF_16LE).drop(1)
            bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() -> String(bytes, Charsets.UTF_16BE).drop(1)
            else -> strictUtf8(bytes) ?: guessCjk(bytes)
        }
        return s.removePrefix("﻿")
    }

    private fun strictUtf8(bytes: ByteArray): String? = runCatching {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    }.getOrNull()

    // 繁簡最常見的字，用來判斷 Big5 / GBK 哪個解出來像中文
    private const val COMMON =
        "的一是不了在人有我他這个們中來上大為和國地到以說時要就出會可也你對生能而子那得於著下自之年過發後作里用道行所然家種事成方多經麼去法學如都同現當沒動面起看定天分還進好小部其些主樣理心她本前開但因只從想實日軍者意無力它與長把機十民第公此已工使情明性知全三又關點正業外將兩高間由問很最重並物手應戰向頭文體政美相見被利什二等產或新己制身果加西斯月話合回特代內信表化老給世位次度門任常先海通教兒原東聲提立及比員解水名真論處走義各入幾口認條平系氣題活爾更別打女變四神總何電數安少報才結反受目太量再感建務做接必場件計管期市直德資命山金指克許統區保至隊形社便空決治展馬科司五基眼書非則聽白卻界達光放強即像難且權思王象完設式色路記南品住告類求據程北邊死張該交規萬取拉格望覺術領共確傳師觀清今切院讓識候帶導爭運笑飛風步改收根干造言聯持組每濟車親極林服快辦議往元英士證近失轉夫令準布始怎呢存未遠叫台單影具羅字愛擊流備兵連調深商算質團集百需價花黨華城石級整府離況亞請技際約示復病息究線似官火斷精滿支視消越器容照須九增研寫稱企八功嗎包片史委乎查輕易早曾除農找裝廣顯吧阿李標談吃圖念六引歷首醫局突專費號盡另週較注語仍遇控愛"
    private val commonSet: Set<Char> by lazy {
        // 同時收進簡體寫法：常用字在兩種編碼裡都有
        COMMON.toSet() + "这们来为说时么对发后经过还进样实动现当没里与长机关点业从两问开边见间应给万东气电结论区党传觉风术运连调团满须规认议请师务头书"
            .toSet()
    }

    private fun guessCjk(bytes: ByteArray): String {
        val candidates = listOf("Big5", "GBK").map { cs ->
            val text = Charset.forName(cs).newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE)
                .decode(ByteBuffer.wrap(bytes)).toString()
            var score = 0
            val n = minOf(text.length, 200_000)
            for (i in 0 until n) {
                val c = text[i]
                if (c == '�') score -= 5 else if (c in commonSet) score += 1
            }
            text to score
        }
        return candidates.maxBy { it.second }.first
    }

    // ---------- 分章 ----------

    private const val NUM = "0-9０-９零〇一二三四五六七八九十百千万萬两兩壹贰貳叁參肆伍陆陸柒捌玖拾佰仟"
    private val heading = Regex(
        "^(第[ \\s]*[$NUM]+[ \\s]*[章回节節卷集部篇幕話话](?:[ \\s:：、.\\-—].*|\\S.*)?" +
            "|(?:序章|序言|序|楔子|引子|前言|尾声|尾聲|后记|後記|终章|終章|完本感言|番外)(?:[ \\s:：、.\\-—].*|[$NUM].*)?" +
            "|(?:Chapter|CHAPTER|chapter)\\s*[0-9IVXLC]+.*)$",
    )

    /** 把整理成一行一段（去掉頭尾空白、空行） */
    fun normalize(text: String): String =
        text.replace("\r\n", "\n").replace('\r', '\n')
            .split('\n')
            .map { it.trim { c -> c.isWhitespace() || c == '　' || c == ' ' } }
            .filter { it.isNotEmpty() }
            .joinToString("\n")

    fun isHeading(line: String): Boolean = line.length <= 40 && heading.matches(line)

    /**
     * 依「第X章」等標題自動分章。
     * 找不到標題時：短文整篇一章；長文每約 [chunk] 字切一段（title = null）。
     */
    fun split(text: String, autoSplit: Boolean = true, chunk: Int = 12_000): List<Piece> {
        val lines = normalize(text).split('\n').filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()
        if (autoSplit) {
            val result = mutableListOf<Piece>()
            var title: String? = null
            val buf = StringBuilder()
            var found = 0
            fun flush() {
                if (title != null || buf.isNotBlank()) {
                    result += Piece(title ?: "前言", buf.toString().trimEnd('\n'))
                }
                buf.clear()
            }
            for (l in lines) {
                if (isHeading(l)) {
                    found++
                    flush()
                    title = l
                } else {
                    buf.append(l).append('\n')
                }
            }
            flush()
            if (found > 0) return result.filterNot { it.title == "前言" && it.text.length < 5 }
        }
        // 沒有章節標題：依長度切
        val parts = mutableListOf<Piece>()
        val buf = StringBuilder()
        for (l in lines) {
            buf.append(l).append('\n')
            if (buf.length >= chunk) { parts += Piece(null, buf.toString().trimEnd('\n')); buf.clear() }
        }
        if (buf.isNotEmpty()) parts += Piece(null, buf.toString().trimEnd('\n'))
        return parts
    }

    // ---------- 檔名 ----------

    /** 從檔名取出書名和作者，例如「《星海》作者：某某.txt」→ (星海, 某某) */
    fun parseFileName(name: String): Pair<String, String> {
        var base = name.substringAfterLast('/').replace(Regex("\\.(txt|TXT|text)$"), "").trim()
        var author = ""
        Regex("^(.+?)[\\s_\\-—]*(?:作者|著者|作\\s*者)[：:\\s]\\s*(.+)$").find(base)?.let {
            base = it.groupValues[1]; author = it.groupValues[2].trim()
        } ?: Regex("^(.+?)\\s*[（(](.+?)著?[)）]$").find(base)?.let {
            base = it.groupValues[1]; author = it.groupValues[2].trim()
        }
        val m = Regex("《(.+?)》").find(base)
        val title = (m?.groupValues?.get(1) ?: base).trim().ifEmpty { "未命名" }
        return title to author
    }

    /** 檔名自然排序：第2章 排在 第10章 前面 */
    val naturalOrder: Comparator<String> = Comparator { a, b ->
        val ra = Regex("\\d+|\\D+").findAll(a).map { it.value }.toList()
        val rb = Regex("\\d+|\\D+").findAll(b).map { it.value }.toList()
        for (i in 0 until minOf(ra.size, rb.size)) {
            val x = ra[i]; val y = rb[i]
            val c = if (x[0].isDigit() && y[0].isDigit())
                compareValuesBy(x, y, { it.trimStart('0').length }, { it.trimStart('0') })
            else x.compareTo(y)
            if (c != 0) return@Comparator c
        }
        ra.size - rb.size
    }
}
