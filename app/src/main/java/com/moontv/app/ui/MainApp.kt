package com.moontv.app.ui

import android.content.Context
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.moontv.app.data.GroupSnapshotStore
import com.moontv.app.data.MovieGroup
import com.moontv.app.ui.screens.DetailScreen
import com.moontv.app.ui.screens.HomeScreen
import com.moontv.app.ui.screens.SearchScreen
import com.moontv.app.ui.screens.SettingsScreen
import com.moontv.app.ui.theme.CardSurface
import com.moontv.app.ui.theme.CinemaRedDark
import com.moontv.app.ui.theme.CinemaRedSoft
import com.moontv.app.ui.theme.Hairline
import com.moontv.app.ui.theme.InkSecondary
import com.moontv.app.ui.theme.PageBackground

object SearchIntents {
    private var pendingQuery: String? = null
    private var focusRequested = false

    fun search(keyword: String) {
        pendingQuery = keyword
        focusRequested = true
    }

    fun requestFocus() {
        focusRequested = true
    }

    fun consumeQuery(): String? {
        val value = pendingQuery
        pendingQuery = null
        return value
    }

    fun consumeFocus(): Boolean {
        val value = focusRequested
        focusRequested = false
        return value
    }
}

object DetailSession {
    fun save(context: Context, group: MovieGroup) {
        GroupSnapshotStore.put(context, group)
    }

    fun load(context: Context, key: String): MovieGroup? {
        return GroupSnapshotStore.find(context, key)
    }
}

private data class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val topLevelDestinations = listOf(
    TopLevelDestination("home", "首页", Icons.Rounded.Home),
    TopLevelDestination("search", "搜索", Icons.Rounded.Search),
    TopLevelDestination("settings", "设置", Icons.Rounded.Settings)
)

@Composable
fun MainApp(
    updateViewModel: UpdateViewModel,
    onDownloadUpdate: () -> Unit
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in topLevelDestinations.map { it.route }
    val density = LocalDensity.current
    val keyboardVisible = WindowInsets.ime.getBottom(density) > 0

    LaunchedEffect(currentRoute) {
        if (currentRoute != null) {
            updateViewModel.checkOnPageEntered()
        }
    }

    val navigateToTopLevel: (String) -> Unit = { destination ->
        if (destination != currentRoute) {
            if (destination == "search") SearchIntents.requestFocus()
            navController.navigate(destination) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }
    val openDetail: (MovieGroup) -> Unit = { group ->
        DetailSession.save(context, group)
        navController.navigate("detail/${Uri.encode(group.key)}")
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = PageBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar && !keyboardVisible,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                MoonBottomBar(
                    currentRoute = currentRoute,
                    onSelect = navigateToTopLevel
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            enterTransition = {
                fadeIn(tween(200)) + slideInHorizontally(tween(240)) { it / 16 }
            },
            exitTransition = { fadeOut(tween(140)) },
            popEnterTransition = { fadeIn(tween(180)) },
            popExitTransition = {
                fadeOut(tween(150)) + slideOutHorizontally(tween(220)) { it / 16 }
            }
        ) {
            composable("home") {
                HomeScreen(
                    onOpenSearch = {
                        SearchIntents.requestFocus()
                        navController.navigate("search") {
                            launchSingleTop = true
                        }
                    },
                    onSearchKeyword = { keyword ->
                        SearchIntents.search(keyword)
                        navController.navigate("search") {
                            launchSingleTop = true
                        }
                    },
                    onOpenSettings = { navigateToTopLevel("settings") },
                    onOpenDetail = openDetail,
                    updateViewModel = updateViewModel
                )
            }
            composable("search") {
                SearchScreen(
                    onOpenDetail = openDetail
                )
            }
            composable("settings") {
                SettingsScreen(
                    updateViewModel = updateViewModel,
                    onDownloadUpdate = onDownloadUpdate
                )
            }
            composable(
                route = "detail/{groupKey}",
                arguments = listOf(navArgument("groupKey") { type = NavType.StringType })
            ) { entry ->
                val groupKey = entry.arguments?.getString("groupKey")?.let(Uri::decode)
                val group = groupKey?.let { DetailSession.load(context, it) }
                if (group == null) {
                    LaunchedEffect(groupKey) {
                        navController.popBackStack()
                    }
                } else {
                    DetailScreen(
                        group = group,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}

@Composable
private fun MoonBottomBar(
    currentRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(CardSurface)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 1.dp, color = Hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            topLevelDestinations.forEach { destination ->
                val selected = currentRoute == destination.route
                val shape = RoundedCornerShape(14.dp)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(shape)
                        .background(if (selected) CinemaRedSoft else Color.Transparent)
                        .clickable(
                            role = Role.Tab,
                            onClick = { onSelect(destination.route) }
                        )
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                        tint = if (selected) CinemaRedDark else InkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = destination.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) CinemaRedDark else InkSecondary
                    )
                }
            }
        }
    }
}
