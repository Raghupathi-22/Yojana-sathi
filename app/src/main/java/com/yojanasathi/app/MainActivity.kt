package com.yojanasathi.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.yojanasathi.app.ui.AppViewModel
import com.yojanasathi.app.ui.screens.BrowseScreen
import com.yojanasathi.app.ui.screens.ChatScreen
import com.yojanasathi.app.ui.screens.CheckScreen
import com.yojanasathi.app.ui.screens.HomeScreen
import com.yojanasathi.app.ui.screens.ResultsScreen
import com.yojanasathi.app.ui.screens.SchemeDetailScreen
import com.yojanasathi.app.ui.screens.TrackScreen
import com.yojanasathi.app.ui.theme.Teal
import com.yojanasathi.app.ui.theme.YojanaSathiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { YojanaSathiTheme { App() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(vm: AppViewModel = viewModel()) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val titles = mapOf(
        "check" to R.string.check, "results" to R.string.check, "chat" to R.string.chat,
        "chatResults" to R.string.chat, "browse" to R.string.browse, "track" to R.string.track, "scheme" to R.string.app_name,
    )

    Scaffold(
        topBar = {
            if (route != "home") {
                TopAppBar(
                    title = { Text(stringResource(titles[route] ?: R.string.app_name)) },
                    navigationIcon = { TextButton(onClick = { nav.popBackStack() }) { Text("← " + stringResource(R.string.back), color = Color.White) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Teal, titleContentColor = Color.White),
                )
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") {
                HomeScreen(
                    onCheck = { nav.navigate("check") }, onChat = { nav.navigate("chat") },
                    onBrowse = { nav.navigate("browse") }, onTrack = { nav.navigate("track") },
                )
            }
            composable("check") { CheckScreen(vm) { nav.navigate("results") } }
            composable("results") { ResultsScreen(vm.eligibility) { vm.selected = it; nav.navigate("scheme") } }
            composable("chat") { ChatScreen(vm) { nav.navigate("chatResults") } }
            composable("chatResults") { ResultsScreen(vm.chatEligibility) { vm.selected = it; nav.navigate("scheme") } }
            composable("browse") { BrowseScreen(vm) { vm.selected = it; nav.navigate("scheme") } }
            composable("track") { TrackScreen(vm) }
            composable("scheme") { vm.selected?.let { SchemeDetailScreen(vm, it) } }
        }
    }
}
