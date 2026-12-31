package com.yojanasathi.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import com.yojanasathi.app.ui.screens.Glyph
import com.yojanasathi.app.ui.screens.JobsScreen
import com.yojanasathi.app.ui.screens.JobDetailScreen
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
        "latest" to R.string.home_latest, "stateJobs" to R.string.home_state_jobs, "centralJobs" to R.string.home_central_jobs, "job" to R.string.job_details,
    )

    val sections = listOf(
        Triple("home", R.string.nav_home, "home"),
        Triple("browse", R.string.nav_schemes, "list"),
        Triple("stateJobs", R.string.nav_jobs, "job"),
        Triple("latest", R.string.nav_latest, "clock")
    )
    Scaffold(
        bottomBar = {
            if (route in sections.map { it.first } || route == "centralJobs") {
                NavigationBar {
                    sections.forEach { (destination, label, glyph) ->
                        val selected = route == destination || (destination == "stateJobs" && route == "centralJobs")
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) nav.navigate(destination) {
                                    popUpTo("home") { inclusive = destination == "home" }
                                    launchSingleTop = true
                                }
                            },
                            icon = { Glyph(glyph, if (selected) Teal else Color(0xFF687970), Modifier.size(24.dp)) },
                            label = { Text(stringResource(label), maxLines = 1) }
                        )
                    }
                }
            }
        },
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
                HomeScreen(vm = vm,
                    onCheck = { nav.navigate("check") }, onChat = { nav.navigate("chat") },
                    onBrowse = { nav.navigate("browse") }, onTrack = { nav.navigate("track") },
                    onLatest = { nav.navigate("latest") },
                    onStateJobs = { nav.navigate("stateJobs") }, onCentralJobs = { nav.navigate("centralJobs") },
                )
            }
            composable("check") { CheckScreen(vm) { nav.navigate("results") } }
            composable("results") { ResultsScreen(vm.eligibility) { vm.selected = it; nav.navigate("scheme") } }
            composable("chat") { ChatScreen(vm) { nav.navigate("chatResults") } }
            composable("chatResults") { ResultsScreen(vm.chatEligibility) { vm.selected = it; nav.navigate("scheme") } }
            composable("browse") { BrowseScreen(vm) { vm.selected = it; nav.navigate("scheme") } }
            composable("latest") { BrowseScreen(vm, latest = true) { vm.selected = it; nav.navigate("scheme") } }
            composable("stateJobs") { JobsScreen(vm, false, { nav.navigate("centralJobs") { popUpTo("stateJobs") { inclusive = true } } }) { vm.selectedJob = it; nav.navigate("job") } }
            composable("centralJobs") { JobsScreen(vm, true, { nav.navigate("stateJobs") { popUpTo("centralJobs") { inclusive = true } } }) { vm.selectedJob = it; nav.navigate("job") } }
            composable("job") { vm.selectedJob?.let { JobDetailScreen(it, vm) } }
            composable("track") { TrackScreen(vm) }
            composable("scheme") { vm.selected?.let { SchemeDetailScreen(vm, it) } }
        }
    }
}
