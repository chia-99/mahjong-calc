package tw.novelshelf.ui

import android.graphics.Bitmap
import android.os.Looper
import org.robolectric.Shadows.shadowOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tw.novelshelf.ImportMode
import tw.novelshelf.ImportOptions
import tw.novelshelf.LibraryViewModel
import tw.novelshelf.MainActivity
import tw.novelshelf.PendingFile
import tw.novelshelf.core.Status
import java.io.File

/** 匯入 → 書籍頁 → 閱讀 → 完成閱讀 的完整流程；加 -Dshots=1 會順便輸出截圖 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class FlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        if (System.getProperty("shots") == null) return
        val dir = File(System.getProperty("shotsDir") ?: "build/shots").apply { mkdirs() }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        File(dir, "novel_$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** 背景執行緒做完的工作要讓主執行緒跑一下才會回來 */
    private fun await(cond: () -> Boolean) {
        repeat(100) {
            if (cond()) return
            Thread.sleep(50)
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeBy(100)
        }
        throw AssertionError("timeout")
    }

    private fun novel(n: Int) = buildString {
        for (i in 1..n) {
            append("第${i}章 旅程之$i\n")
            repeat(if (i == n) 2 else 30) { append("　　這是第${i}章的第${it + 1}段。海風吹過甲板，他望向遠方，心裡想著還沒說完的故事。\n") }
        }
    }

    @Test fun importReadFinish() {
        val vm = ViewModelProvider(rule.activity)[LibraryViewModel::class.java]
        shot("1_empty")

        rule.runOnUiThread {
            vm.pending = listOf(
                PendingFile("《星海旅人》作者：林某.txt", novel(3).toByteArray(charset("Big5"))),
            )
        }
        shot("2_import_dialog")
        rule.onNodeWithText("共 3 章", substring = true).assertExists()
        rule.onNodeWithText("匯入").performClick()
        await { vm.books.isNotEmpty() }
        rule.runOnUiThread {
            vm.runImport(listOf(PendingFile("霧城.txt", "第一章 霧\n城裡起霧了。".toByteArray())), ImportOptions(ImportMode.EachNew))
            vm.runImport(listOf(PendingFile("短篇集.txt", "一篇短文。".toByteArray())), ImportOptions(ImportMode.EachNew))
        }
        await { vm.books.size == 3 }
        val id = vm.books.first { it.title == "星海旅人" }.id
        assertEquals("林某", vm.book(id)!!.author)
        assertEquals(3, vm.book(id)!!.chapters.size)
        rule.onNodeWithText("目錄・3 章").assertExists()
        shot("3_detail")

        rule.onNodeWithText("開始閱讀").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("第1章 旅程之1").assertExists()
        shot("4_reader")
        // 點一下叫出控制列
        rule.onNodeWithText("這是第1章的第1段", substring = true).performClick()
        rule.onNodeWithText("Aa 字體").performClick()
        shot("5_reader_controls")
        rule.onNodeWithText("目錄").performClick()
        rule.onAllNodesWithText("第3章 旅程之3")[0].performClick()
        rule.waitForIdle()
        // 最後一章很短，直接看到「完成閱讀」
        rule.onNodeWithText("完成閱讀").performClick()
        rule.waitForIdle()
        assertNotNull(vm.book(id)!!.finishedAt)
        assertEquals(Status.Finished, vm.book(id)!!.status)
        assertEquals(3, vm.book(id)!!.readCount)
        shot("6_finished")
        rule.onNodeWithText("回書櫃").performClick()
        rule.waitForIdle()
        shot("7_shelf")
        rule.onNodeWithText("已完成").performClick()
        rule.onNodeWithText("星海旅人").assertExists()

        // 第二本：讀到一半
        rule.runOnUiThread { vm.savePosition(vm.books.first { it.title == "霧城" }.id, 0, 0) }
        rule.onNodeWithText("全部").performClick()
        shot("8_shelf_all")
    }
}
