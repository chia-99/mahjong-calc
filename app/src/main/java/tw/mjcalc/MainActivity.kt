package tw.mjcalc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import tw.mjcalc.ui.CalcScreen
import tw.mjcalc.ui.DiceScreen
import tw.mjcalc.ui.GameScreen
import tw.mjcalc.ui.HistoryScreen
import tw.mjcalc.ui.MjTheme
import tw.mjcalc.ui.RulesScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MjTheme {
                val vm: AppViewModel = viewModel()
                var tab by rememberSaveable { mutableIntStateOf(0) }
                var showRules by rememberSaveable { mutableStateOf(false) }
                var showRecord by rememberSaveable { mutableStateOf(false) }

                BackHandler(enabled = showRules) { showRules = false }

                val tabs = listOf("局" to "牌局", "台" to "算台", "骰" to "骰子", "績" to "戰績")
                Scaffold(
                    bottomBar = {
                        if (!showRules) NavigationBar {
                            tabs.forEachIndexed { i, (icon, label) ->
                                NavigationBarItem(
                                    selected = tab == i,
                                    onClick = { tab = i },
                                    icon = { Text(icon, fontSize = 20.sp, fontWeight = FontWeight.Black) },
                                    label = { Text(label) },
                                )
                            }
                        }
                    },
                ) { pad ->
                    Box(Modifier.fillMaxSize().padding(pad)) {
                        when {
                            showRules -> RulesScreen(vm) { showRules = false }
                            tab == 0 -> GameScreen(vm, showRecord) { showRecord = it }
                            tab == 1 -> CalcScreen(vm, onOpenRules = { showRules = true }, onRecord = { tab = 0; showRecord = true })
                            tab == 2 -> DiceScreen(vm)
                            else -> HistoryScreen(vm) { tab = 0 }
                        }
                    }
                }
            }
        }
    }
}
