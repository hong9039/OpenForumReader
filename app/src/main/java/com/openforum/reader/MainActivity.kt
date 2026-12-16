package com.openforum.reader

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.openforum.reader.ui.MainViewModel
import com.openforum.reader.ui.screens.BoardThreadsScreen
import com.openforum.reader.ui.screens.BookmarksScreen
import com.openforum.reader.ui.screens.ForumsScreen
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
            OpenForumTheme {
                val vm: MainViewModel = viewModel(factory = MainViewModel.Factory(app.repository))
                OpenForumRoot(viewModel = vm)
            }
        }
    }
}

private enum class TopLevelTab(val route: String, val label: String, val icon: ImageVector) {
    TIMELINE("timeline", "聚合", Icons.Default.DynamicFeed),
    FORUMS("forums", "板块", Icons.Default.Forum),
    BOOKMARKS("bookmarks", "待续", Icons.Default.Bookmarks),
    SITES("sites", "站点", Icons.Default.Public)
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

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = TopLevelTab.entries.any { it.route == currentRoute }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelTab.TIMELINE.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(TopLevelTab.TIMELINE.route) {
                TimelineScreen(
                    viewModel = viewModel,
                    onOpenThread = { siteId, fid, tid, page ->
                        navController.navigate("thread/$siteId/$fid/$tid/$page")
                    },
                    onGoToForums = { navController.navigate(TopLevelTab.FORUMS.route) }
                )
            }

            composable(TopLevelTab.FORUMS.route) {
                ForumsScreen(
                    viewModel = viewModel,
                    onOpenBoard = { siteId, fid, boardName ->
                        navController.navigate("board/$siteId/$fid/${Uri.encode(boardName)}")
                    },
                    onGoToSites = { navController.navigate(TopLevelTab.SITES.route) }
                )
            }

            composable(TopLevelTab.BOOKMARKS.route) {
                BookmarksScreen(
                    viewModel = viewModel,
                    onOpenThread = { siteId, fid, tid, page ->
                        navController.navigate("thread/$siteId/$fid/$tid/$page")
                    }
                )
            }

            composable(TopLevelTab.SITES.route) {
                SitesScreen(viewModel = viewModel)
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
