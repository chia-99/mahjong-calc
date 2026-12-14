package tw.novelshelf.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextImportTest {
    private val sample = """
        《星海旅人》
        作者：林某

        第一章 啟程
        　　那天清晨，港口的霧還沒散。
        　　他背起行囊。

        第二章　風暴
        海面忽然起了大浪。

        第3章 歸來
        終於回到了家。
        番外 小貓
        貓在睡覺。
    """.trimIndent()

    @Test fun splitsByHeadings() {
        val p = TextImport.split(sample)
        assertEquals(listOf("前言", "第一章 啟程", "第二章　風暴", "第3章 歸來", "番外 小貓"), p.map { it.title })
        assertEquals("那天清晨，港口的霧還沒散。\n他背起行囊。", p[1].text)
    }

    @Test fun headingDetection() {
        assertTrue(TextImport.isHeading("第一百二十三章 大結局"))
        assertTrue(TextImport.isHeading("第十回"))
        assertTrue(TextImport.isHeading("Chapter 12 The End"))
        assertTrue(TextImport.isHeading("楔子"))
        assertFalse(TextImport.isHeading("第一次見面的時候，他什麼都沒說。"))
        assertFalse(TextImport.isHeading("他說第一章寫得很好，但是後面的內容太長了，讀者可能會不耐煩而直接跳過不看。"))
    }

    @Test fun noHeadingsSplitsByLength() {
        val text = (1..100).joinToString("\n") { "這是第${it}段文字，內容很普通。" }
        val p = TextImport.split(text, chunk = 500)
        assertTrue(p.size > 1)
        assertNull(p[0].title)
        assertEquals(text, p.joinToString("\n") { it.text })
        assertEquals(1, TextImport.split("短短一段").size)
    }

    @Test fun autoSplitOff() {
        assertEquals(1, TextImport.split(sample, autoSplit = false).size)
    }

    @Test fun decodesBig5GbkUtf8() {
        val tw = "這是一個繁體中文的測試，我們來看看編碼能不能正確判斷出來。"
        val cn = "这是一个简体中文的测试，我们来看看编码能不能正确判断出来。"
        assertEquals(tw, TextImport.decode(tw.toByteArray(Charsets.UTF_8)))
        assertEquals(tw, TextImport.decode(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + tw.toByteArray()))
        assertEquals(tw, TextImport.decode(tw.toByteArray(charset("Big5"))))
        assertEquals(cn, TextImport.decode(cn.toByteArray(charset("GBK"))))
        assertEquals(tw, TextImport.decode(tw.toByteArray(Charsets.UTF_16LE).let { byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + it }))
    }

    @Test fun fileNames() {
        assertEquals("星海旅人" to "林某", TextImport.parseFileName("《星海旅人》作者：林某.txt"))
        assertEquals("星海旅人" to "林某", TextImport.parseFileName("星海旅人 作者:林某.txt"))
        assertEquals("星海旅人" to "林某", TextImport.parseFileName("星海旅人(林某).txt"))
        assertEquals("星海旅人" to "", TextImport.parseFileName("星海旅人.txt"))
    }

    @Test fun naturalSort() {
        val names = listOf("第10章.txt", "第2章.txt", "第1章.txt", "序.txt")
        assertEquals(listOf("序.txt", "第1章.txt", "第2章.txt", "第10章.txt"), names.sortedWith(TextImport.naturalOrder))
    }

    @Test fun jsonRoundTrip() {
        val b = Book("a1", "書", "人", listOf(Chapter("c1", "第一章", 10, true), Chapter("c2", "第二章", 20)),
            createdAt = 5, lastReadAt = 6, curChapter = 1, curPara = 3, finishedAt = 9, color = 2)
        assertEquals(listOf(b), Store.decode(Store.encode(listOf(b))))
        val u = b.copy(finishedAt = null)
        assertEquals(listOf(u), Store.decode(Store.encode(listOf(u))))
        assertEquals(Status.Reading, u.status)
        assertEquals(0.5f, u.progress)
    }
}
