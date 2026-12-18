package com.moontv.app.ui

import android.content.Context
import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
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
import com.moontv.app.ui.theme.GlassBorder
import com.moontv.app.ui.theme.MoonViolet
import com.moontv.app.ui.theme.SpaceSurface
import com.moontv.app.ui.theme.TextSecondary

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

    Box(Modifier.fillMaxSize().background(Color(0xFF070A12))) {
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.fillMaxSize(),
            enterTransition = {
                fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 14 }
            },
            exitTransition = { fadeOut(tween(150)) },
            popEnterTransition = { fadeIn(tween(180)) },
            popExitTransition = {
                fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 14 }
            }
        ) {
            composable("home") {
                HomeScreen(
                    onOpenSearch = {
                        SearchIntents.requestFocus()
                        navController.navigate("search")
                    },
                    onSearchKeyword = { keyword ->
                        SearchIntents.search(keyword)
                        navController.navigate("search")
                    },
                    onOpenSettings = { navController.navigate("settings") },
                    updateViewModel = updateViewModel
                )
            }
            composable("search") {
                SearchScreen(
                    onOpenDetail = { group ->
                        DetailSession.save(context, group)
                        navController.navigate("detail/${Uri.encode(group.key)}")
                    }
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

        if (showBottomBar && !keyboardVisible) {
            MoonBottomBar(
                currentRoute = currentRoute,
                onSelect = { destination ->
                    navController.navigate(destination) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun MoonBottomBar(
    currentRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(30.dp))
            .background(SpaceSurface.copy(alpha = 0.97f))
            .border(1.dp, GlassBorder, RoundedCornerShape(30.dp))
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        topLevelDestinations.forEach { destination ->
            val selected = currentRoute == destination.route
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        if (selected) {
                            Brush.linearGradient(listOf(MoonViolet, Color(0xFF6D5DF6)))
                        } else {
                            Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                        }
                    )
                    .clickable { onSelect(destination.route) }
                    .padding(horizontal = if (selected) 18.dp else 15.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = destination.icon,
                    contentDescription = destination.label,
                    tint = if (selected) Color.White else TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                if (selected) {
                    Text(
                        text = destination.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                }
            }
        }
    }
}

