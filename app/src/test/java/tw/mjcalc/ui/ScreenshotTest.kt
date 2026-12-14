package tw.mjcalc.ui

import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import tw.mjcalc.MainActivity
import java.io.File

/** 只在設了 -Dshots=1 時跑，用來產生畫面截圖檢查版面 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        if (System.getProperty("shots") == null) return
        val dir = File(System.getProperty("shotsDir") ?: "build/shots").apply { mkdirs() }
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bmp)) }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun screens() {
        shot("1_new_game")
        rule.onNodeWithText("開始").performClick()
        shot("2_table")
        rule.onNodeWithText("算台").performClick()
        shot("3_calc")
        rule.onNodeWithText("骰子").performClick()
        rule.onNodeWithText("擲骰子").performClick()
        rule.mainClock.advanceTimeBy(3000)
        shot("4_dice")
        rule.onNodeWithText("戰績").performClick()
        shot("5_history")
    }
}
