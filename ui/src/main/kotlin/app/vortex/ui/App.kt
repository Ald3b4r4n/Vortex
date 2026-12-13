package app.vortex.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.vortex.core.ThemeMode
import app.vortex.ui.components.VortexLogo
import app.vortex.ui.screens.AboutScreen
import app.vortex.ui.screens.AddTorrentDialog
import app.vortex.ui.screens.DetailsScreen
import app.vortex.ui.screens.CrashDialog
import app.vortex.ui.screens.RemoveDialog
import app.vortex.ui.screens.SettingsScreen
import app.vortex.ui.screens.TorrentsScreen
import app.vortex.ui.theme.VortexTheme

private enum class WidthClass { COMPACT, MEDIUM, EXPANDED }

@Composable
fun VortexApp(state: AppState) {
    val settings by state.settingsStore.settings.collectAsState()
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    VortexTheme(dark) {
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            val width = when {
                maxWidth < 600.dp -> WidthClass.COMPACT
                maxWidth < 1100.dp -> WidthClass.MEDIUM
                else -> WidthClass.EXPANDED
            }
            if (width == WidthClass.COMPACT) CompactLayout(state) else WideLayout(state, expanded = width == WidthClass.EXPANDED)

            state.addRequest?.let { AddTorrentDialog(state, it) }
            state.confirmRemove?.let { RemoveDialog(state, it) }
            state.crashReport?.let { CrashDialog(state, it) }
        }
    }
}

@Composable
private fun CompactLayout(state: AppState) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(state.snackbar) },
        bottomBar = {
            if (state.selectedId == null) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    NavigationBarItem(
                        selected = state.screen == Screen.TORRENTS,
                        onClick = { state.screen = Screen.TORRENTS },
                        icon = { Icon(Icons.Rounded.Download, null) },
                        label = { Text("Torrents") },
                    )
                    NavigationBarItem(
                        selected = state.screen == Screen.SETTINGS || state.screen == Screen.ABOUT,
                        onClick = { state.screen = Screen.SETTINGS },
                        icon = { Icon(Icons.Rounded.Settings, null) },
                        label = { Text("Ajustes") },
                    )
                }
            }
        },
        floatingActionButton = {
            if (state.screen == Screen.TORRENTS && state.selectedId == null) {
                Column(horizontalAlignment = Alignment.End) {
                    SmallFloatingActionButton(
                        onClick = { state.pickTorrentFile() },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ) { Icon(Icons.Rounded.FileOpen, "Abrir arquivo .torrent") }
                    Spacer(Modifier.height(12.dp))
                    ExtendedFloatingActionButton(
                        onClick = { state.openAddDialog() },
                        icon = { Icon(Icons.Rounded.Add, null) },
                        text = { Text("Adicionar") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val target = when {
                state.selectedId != null -> "details:${state.selectedId}"
                state.screen == Screen.SETTINGS -> "settings"
                state.screen == Screen.ABOUT -> "about"
                else -> "torrents"
            }
            AnimatedContent(
                targetState = target,
                transitionSpec = {
                    if (targetState.startsWith("details")) {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith fadeOut()
                    } else {
                        fadeIn() togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
                    }
                },
                label = "screen",
            ) { key ->
                when {
                    key.startsWith("details:") -> DetailsScreen(state, key.removePrefix("details:"), asPane = false)
                    key == "settings" -> SettingsScreen(state, compact = true)
                    key == "about" -> AboutScreen(state)
                    else -> TorrentsScreen(state, compact = true)
                }
            }
        }
    }
}

@Composable
private fun WideLayout(state: AppState, expanded: Boolean) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(state.snackbar) },
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                header = {
                    Spacer(Modifier.height(10.dp))
                    VortexLogo(42.dp, spinning = false)
                    Spacer(Modifier.height(18.dp))
                    FloatingActionButton(
                        onClick = { state.openAddDialog() },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(16.dp),
                    ) { Icon(Icons.Rounded.Add, "Adicionar torrent") }
                    Spacer(Modifier.height(8.dp))
                },
            ) {
                Spacer(Modifier.height(8.dp))
                NavigationRailItem(
                    selected = state.screen == Screen.TORRENTS,
                    onClick = { state.screen = Screen.TORRENTS },
                    icon = { Icon(Icons.Rounded.Download, null) },
                    label = { Text("Torrents") },
                )
                NavigationRailItem(
                    selected = state.screen == Screen.SETTINGS || state.screen == Screen.ABOUT,
                    onClick = { state.screen = Screen.SETTINGS; state.selectedId = null },
                    icon = { Icon(Icons.Rounded.Settings, null) },
                    label = { Text("Ajustes") },
                )
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                when {
                    state.screen == Screen.SETTINGS -> SettingsScreen(state, compact = false)
                    state.screen == Screen.ABOUT -> AboutScreen(state)
                    !expanded && state.selectedId != null -> DetailsScreen(state, state.selectedId!!, asPane = false)
                    else -> TorrentsScreen(state, compact = false)
                }
            }
            AnimatedVisibility(
                visible = expanded && state.screen == Screen.TORRENTS && state.selectedId != null,
                enter = slideInHorizontally { it } + fadeIn(),
                exit = slideOutHorizontally { it } + fadeOut(),
            ) {
                Row {
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(Modifier.width(430.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surface)) {
                        state.selectedId?.let { DetailsScreen(state, it, asPane = true) }
                    }
                }
            }
        }
    }
}
