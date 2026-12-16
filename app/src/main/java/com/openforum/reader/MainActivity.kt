package com.openforum.reader

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.openforum.reader.ui.MainViewModel
import com.openforum.reader.ui.screens.BoardThreadsScreen
import com.openforum.reader.ui.screens.BookmarksScreen
import com.openforum.reader.ui.screens.ForumsScreen
import com.openforum.reader.ui.screens.HomeDashboardScreen
import com.openforum.reader.ui.screens.NotificationsScreen
import com.openforum.reader.ui.screens.SettingsScreen
import com.openforum.reader.ui.screens.SitesScreen
import com.openforum.reader.ui.screens.ThreadDetailScreen
import com.openforum.reader.ui.screens.TimelineScreen
import com.openforum.reader.ui.theme.OpenForumTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as OpenForumApp
        setContent {
            val vm: MainViewModel = viewModel(
                factory = MainViewModel.Factory(app.repository, app.preferences)
            )
            val settings by vm.appSettings.collectAsState()
            OpenForumTheme(settings = settings) {
                OpenForumRoot(viewModel = vm)
            }
        }
    }
}

@Composable
private fun OpenForumRoot(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage by viewModel.snackbarMessage.collectAsState()

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("home") {
                HomeDashboardScreen(
                    viewModel = viewModel,
                    onOpenMixedTimeline = { navController.navigate("timeline") },
                    onOpenBookmarks = { navController.navigate("bookmarks") },
                    onOpenSelectForum = { navController.navigate("sites") },
                    onOpenBoard = { siteId, fid, boardName ->
                        navController.navigate("board/$siteId/$fid/${Uri.encode(boardName)}")
                    },
                    onOpenThread = { siteId, fid, tid, page ->
                        navController.navigate("thread/$siteId/$fid/$tid/$page")
                    },
                    onOpenNotifications = { navController.navigate("notifications") },
                    onOpenSettings = { navController.navigate("settings") }
                )
            }

            composable("timeline") {
                TimelineScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenThread = { siteId, fid, tid, page ->
                        navController.navigate("thread/$siteId/$fid/$tid/$page")
                    },
                    onGoToForums = { navController.navigate("forums") },
                    onOpenNotifications = { navController.navigate("notifications") },
                    onOpenSettings = { navController.navigate("settings") }
                )
            }

            composable("forums") {
                ForumsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenBoard = { siteId, fid, boardName ->
                        navController.navigate("board/$siteId/$fid/${Uri.encode(boardName)}")
                    },
                    onGoToSites = { navController.navigate("sites") }
                )
            }

            composable("bookmarks") {
                BookmarksScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenThread = { siteId, fid, tid, page ->
                        navController.navigate("thread/$siteId/$fid/$tid/$page")
                    }
                )
            }

            composable("sites") {
                SitesScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenSiteBoards = { navController.navigate("forums") }
                )
            }

            composable("notifications") {
                NotificationsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenThread = { siteId, fid, tid, page ->
                        navController.navigate("thread/$siteId/$fid/$tid/$page")
                    }
                )
            }

            composable("settings") {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenSites = { navController.navigate("sites") }
                )
            }

            composable(
                route = "board/{siteId}/{fid}/{boardName}",
                arguments = listOf(
                    navArgument("siteId") { type = NavType.LongType },
                    navArgument("fid") { type = NavType.StringType },
                    navArgument("boardName") { type = NavType.StringType }
                )
            ) { entry ->
                val siteId = entry.arguments?.getLong("siteId") ?: 0L
                val fid = entry.arguments?.getString("fid").orEmpty()
                val boardName = Uri.decode(entry.arguments?.getString("boardName").orEmpty())
                BoardThreadsScreen(
                    viewModel = viewModel,
                    siteId = siteId,
                    fid = fid,
                    boardName = boardName,
                    onBack = { navController.popBackStack() },
                    onOpenThread = { sId, fId, tId, page ->
                        navController.navigate("thread/$sId/$fId/$tId/$page")
                    }
                )
            }

            composable(
                route = "thread/{siteId}/{fid}/{tid}/{page}",
                arguments = listOf(
                    navArgument("siteId") { type = NavType.LongType },
                    navArgument("fid") { type = NavType.StringType },
                    navArgument("tid") { type = NavType.StringType },
                    navArgument("page") { type = NavType.IntType }
                )
            ) { entry ->
                val siteId = entry.arguments?.getLong("siteId") ?: 0L
                val fid = entry.arguments?.getString("fid").orEmpty()
                val tid = entry.arguments?.getString("tid").orEmpty()
                val page = entry.arguments?.getInt("page") ?: 1
                ThreadDetailScreen(
                    viewModel = viewModel,
                    siteId = siteId,
                    fid = fid,
                    tid = tid,
                    initialPage = page,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
