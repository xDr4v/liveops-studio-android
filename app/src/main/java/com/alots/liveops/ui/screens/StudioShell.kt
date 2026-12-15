package com.alots.liveops.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alots.liveops.R
import com.alots.liveops.model.effectiveEconomy
import com.alots.liveops.ui.AppViewModel
import com.alots.liveops.ui.components.ActionDialog
import com.alots.liveops.ui.components.ActionRequest
import com.alots.liveops.ui.theme.Fredoka
import com.alots.liveops.ui.theme.Palette

enum class Screen(val title: String, val subtitle: String) {
    Overview("Command Overview", "Live bookshop health and one-click dispatches"),
    Players("Players & Co-op", "Online roster, Co-op rooms and moderation"),
    Broadcast("Broadcast Studio", "Forest-Glass dispatches with chimes"),
    Events("Events, MOTD & Economy", "Festivals, banners and multipliers"),
    More("More Workspaces", "Badges, catalog, releases and beta"),
    Badges("Team & Staff Badges", "DEV, STAFF, HELPER and STREAMER nameplates"),
    Catalog("Book Catalog Studio", "120 heirloom volumes and genre pricing"),
    Releases("Releases & Cloud Saves", "Auto-Updater manifest and COZY backups"),
    Beta("Beta & Anti-Leak", "Beta rounds, tester codes and teaser"),
}

private data class Tab(val screen: Screen, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Screen.Overview, "Overview", Icons.Filled.Dashboard),
    Tab(Screen.Players, "Players", Icons.Filled.Groups),
    Tab(Screen.Broadcast, "Broadcast", Icons.Filled.Campaign),
    Tab(Screen.Events, "Events", Icons.Filled.Celebration),
    Tab(Screen.More, "More", Icons.Filled.MoreHoriz),
)

/** Abre un diálogo de confirmación desde cualquier pantalla. */
typealias AskAction = (ActionRequest) -> Unit

@Composable
fun StudioShell(vm: AppViewModel) {
    var screen by rememberSaveable { mutableStateOf(Screen.Overview) }
    var pending by remember { mutableStateOf<ActionRequest?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val ask: AskAction = { pending = it }

    val toast = vm.toast
    LaunchedEffect(toast) {
        if (toast != null) {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(toast.text, withDismissAction = toast.error)
            vm.consumeToast()
        }
    }
    val lastToastWasError = remember(toast) { toast?.error == true }

    val isSubScreen = screen.ordinal > Screen.More.ordinal
    BackHandler(enabled = screen != Screen.Overview) {
        screen = if (isSubScreen) Screen.More else Screen.Overview
    }

    Scaffold(
        containerColor = Palette.Canvas,
        topBar = {
            StudioTopBar(
                screen = screen,
                showBack = isSubScreen,
                loading = vm.loading,
                onBack = { screen = Screen.More },
                onRefresh = { vm.refreshAll() },
                onLock = { vm.lock() },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Palette.Forest950, contentColor = Color.White, tonalElevation = 0.dp) {
                val econ = vm.liveConfig.effectiveEconomy()
                tabs.forEach { tab ->
                    val selected = screen == tab.screen || (tab.screen == Screen.More && isSubScreen)
                    NavigationBarItem(
                        selected = selected,
                        onClick = { screen = tab.screen },
                        icon = {
                            BadgedBox(badge = {
                                when {
                                    tab.screen == Screen.Players && vm.onlinePlayers.isNotEmpty() ->
                                        Badge(containerColor = Palette.Emerald500, contentColor = Color.White) { Text("${vm.onlinePlayers.size}") }
                                    tab.screen == Screen.Broadcast && vm.broadcast?.active == true ->
                                        Badge(containerColor = Palette.Amber500, contentColor = Palette.Ink900) { Text("LIVE") }
                                    tab.screen == Screen.Events && econ.anyModifier ->
                                        Badge(containerColor = Palette.Brass500, contentColor = Palette.Ink900) { Text("ON") }
                                    tab.screen == Screen.More && vm.isDirty ->
                                        Badge(containerColor = Palette.Crimson600)
                                }
                            }) { Icon(tab.icon, contentDescription = tab.label) }
                        },
                        label = { Text(tab.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Palette.Ink900,
                            selectedTextColor = Palette.Brass300,
                            indicatorColor = Palette.Brass400,
                            unselectedIconColor = Color.White.copy(alpha = 0.6f),
                            unselectedTextColor = Color.White.copy(alpha = 0.6f),
                        ),
                    )
                }
            }
        },
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                Snackbar(
                    data,
                    containerColor = if (lastToastWasError) Palette.Crimson700 else Palette.Forest800,
                    contentColor = Color.White,
                    dismissActionContentColor = Palette.Brass300,
                )
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            val pad = PaddingValues(16.dp)
            when (screen) {
                Screen.Overview -> OverviewScreen(vm, ask, pad) { screen = it }
                Screen.Players -> PlayersScreen(vm, ask, pad)
                Screen.Broadcast -> BroadcastScreen(vm, ask, pad)
                Screen.Events -> EventsScreen(vm, ask, pad)
                Screen.More -> MoreScreen(vm, ask, pad) { screen = it }
                Screen.Badges -> BadgesScreen(vm, ask, pad)
                Screen.Catalog -> CatalogScreen(vm, ask, pad)
                Screen.Releases -> ReleasesScreen(vm, ask, pad)
                Screen.Beta -> BetaScreen(vm, ask, pad)
            }
        }
    }

    pending?.let { req -> ActionDialog(req) { pending = null } }
}

@Composable
private fun StudioTopBar(screen: Screen, showBack: Boolean, loading: Boolean, onBack: () -> Unit, onRefresh: () -> Unit, onLock: () -> Unit) {
    Row(
        Modifier
            .background(Brush.horizontalGradient(listOf(Palette.Forest950, Palette.Forest850)))
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Palette.Brass300) }
        } else {
            Spacer(Modifier.width(8.dp))
            Image(painterResource(R.drawable.crest), contentDescription = null, modifier = Modifier.size(34.dp))
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(screen.title, fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, color = Palette.Brass300, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(screen.subtitle, fontSize = 11.5.sp, color = Color.White.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Palette.Brass400)
            Spacer(Modifier.width(12.dp))
        } else {
            IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "Sync", tint = Color.White.copy(alpha = 0.85f)) }
        }
        IconButton(onClick = onLock) { Icon(Icons.Filled.Lock, contentDescription = "Lock", tint = Palette.Brass400) }
    }
}
