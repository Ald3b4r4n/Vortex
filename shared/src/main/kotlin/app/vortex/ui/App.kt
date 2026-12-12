package app.vortex.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.vortex.core.GlobalStats
import app.vortex.core.TorrentItem
import app.vortex.core.formatSpeed

@Composable
fun VortexApp(state: AppState) {
    VortexTheme(state.themeMode) {
        val torrents by state.engine.torrents.collectAsState()
        val stats by state.engine.stats.collectAsState()

        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 840.dp
                val medium = maxWidth >= 600.dp
                if (medium) {
                    WideLayout(state, torrents, stats, showDetailSide = wide)
                } else {
                    CompactLayout(state, torrents, stats)
                }
            }
            AddTorrentDialog(state)
            RemoveDialog(state)
            UpdateDialog(state)
        }
    }
}

// ------------------------------------------------------------------ wide

@Composable
private fun WideLayout(state: AppState, torrents: List<TorrentItem>, stats: GlobalStats, showDetailSide: Boolean) {
    Scaffold(
        snackbarHost = { SnackbarHost(state.snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
            NavigationRail(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                header = {
                    Spacer(Modifier.height(12.dp))
                    VortexMark(Modifier.size(38.dp))
                    Spacer(Modifier.height(18.dp))
                    FilledTonalIconButton(onClick = { state.showAddDialog = true }) {
                        Icon(Icons.Rounded.Add, "Adicionar torrent")
                    }
                    Spacer(Modifier.height(8.dp))
                },
            ) {
                NavigationRailItem(
                    selected = state.screen == Screen.TORRENTS,
                    onClick = { state.screen = Screen.TORRENTS },
                    icon = { Icon(Icons.Rounded.Download, null) },
                    label = { Text("Torrents") },
                )
                NavigationRailItem(
                    selected = state.screen == Screen.SETTINGS,
                    onClick = { state.screen = Screen.SETTINGS },
                    icon = { Icon(Icons.Rounded.Settings, null) },
                    label = { Text("Ajustes") },
                )
                NavigationRailItem(
                    selected = state.screen == Screen.ABOUT,
                    onClick = { state.screen = Screen.ABOUT },
                    icon = { Icon(Icons.Rounded.Info, null) },
                    label = { Text("Sobre") },
                )
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Crossfade(state.screen, label = "screen") { screen ->
                when (screen) {
                    Screen.SETTINGS -> SettingsScreen(state, Modifier.fillMaxSize())
                    Screen.ABOUT -> AboutScreen(state, Modifier.fillMaxSize())
                    Screen.TORRENTS -> {
                        val selected = torrents.firstOrNull { it.id == state.selectedId }
                        Row(Modifier.fillMaxSize()) {
                            Column(Modifier.weight(1f).fillMaxHeight()) {
                                WideHeader(state, stats)
                                if (!showDetailSide && selected != null) {
                                    DetailPane(state, selected, Modifier.fillMaxSize(), onClose = { state.selectedId = null })
                                } else {
                                    FilterRow(state, torrents, Modifier.padding(horizontal = 24.dp))
                                    TorrentList(
                                        state = state,
                                        items = state.filtered(torrents),
                                        hasAny = torrents.isNotEmpty(),
                                        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            AnimatedVisibility(
                                visible = showDetailSide && selected != null,
                                enter = slideInHorizontally { it } + fadeIn(),
                                exit = slideOutHorizontally { it } + fadeOut(),
                            ) {
                                Row {
                                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    val item = selected
                                    if (item != null) {
                                        DetailPane(
                                            state, item,
                                            Modifier.width(400.dp).fillMaxHeight()
                                                .background(MaterialTheme.colorScheme.surfaceContainerLow),
                                            onClose = { state.selectedId = null },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WideHeader(state: AppState, stats: GlobalStats) {
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("Seus torrents", style = MaterialTheme.typography.headlineSmall)
            Text(
                "${stats.total} no total · ${stats.active} ativos",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SearchField(state, Modifier.widthIn(min = 180.dp, max = 300.dp))
        StatPill(Icons.Rounded.ArrowDownward, formatSpeed(stats.downRate), VortexColors.Cyan)
        StatPill(Icons.Rounded.ArrowUpward, formatSpeed(stats.upRate), VortexColors.Violet)
        GlobalToggle(state, stats)
    }
}

@Composable
private fun GlobalToggle(state: AppState, stats: GlobalStats) {
    val allStopped = stats.total > 0 && stats.active == 0
    IconButton(
        onClick = { if (allStopped) state.engine.resumeAll() else state.engine.pauseAll() },
        enabled = stats.total > 0,
    ) {
        Icon(
            if (allStopped) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
            if (allStopped) "Retomar todos" else "Pausar todos",
        )
    }
}

@Composable
private fun SearchField(state: AppState, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = state.query,
        onValueChange = { state.query = it },
        modifier = modifier,
        singleLine = true,
        placeholder = { Text("Buscar") },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        trailingIcon = {
            if (state.query.isNotEmpty()) {
                IconButton(onClick = { state.query = "" }) { Icon(Icons.Rounded.Close, "Limpar") }
            }
        },
        shape = RoundedCornerShape(50),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

// --------------------------------------------------------------- compact

@Composable
private fun CompactLayout(state: AppState, torrents: List<TorrentItem>, stats: GlobalStats) {
    val selected = torrents.firstOrNull { it.id == state.selectedId }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(state.snackbar) },
        bottomBar = {
            if (selected == null) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    NavigationBarItem(
                        selected = state.screen == Screen.TORRENTS,
                        onClick = { state.screen = Screen.TORRENTS },
                        icon = { Icon(Icons.Rounded.Download, null) },
                        label = { Text("Torrents") },
                    )
                    NavigationBarItem(
                        selected = state.screen == Screen.SETTINGS,
                        onClick = { state.screen = Screen.SETTINGS },
                        icon = { Icon(Icons.Rounded.Settings, null) },
                        label = { Text("Ajustes") },
                    )
                    NavigationBarItem(
                        selected = state.screen == Screen.ABOUT,
                        onClick = { state.screen = Screen.ABOUT },
                        icon = { Icon(Icons.Rounded.Info, null) },
                        label = { Text("Sobre") },
                    )
                }
            }
        },
        floatingActionButton = {
            if (selected == null && state.screen == Screen.TORRENTS) {
                ExtendedFloatingActionButton(
                    onClick = { state.showAddDialog = true },
                    icon = { Icon(Icons.Rounded.Add, null) },
                    text = { Text("Adicionar") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                selected != null -> DetailPane(state, selected, Modifier.fillMaxSize(), onClose = { state.selectedId = null })
                state.screen == Screen.SETTINGS -> SettingsScreen(state, Modifier.fillMaxSize())
                state.screen == Screen.ABOUT -> AboutScreen(state, Modifier.fillMaxSize())
                else -> Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BrandTitle(Modifier.weight(1f), compact = true)
                        GlobalToggle(state, stats)
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatPill(Icons.Rounded.ArrowDownward, formatSpeed(stats.downRate), VortexColors.Cyan, Modifier.weight(1f))
                        StatPill(Icons.Rounded.ArrowUpward, formatSpeed(stats.upRate), VortexColors.Violet, Modifier.weight(1f))
                    }
                    FilterRow(state, torrents, Modifier.padding(horizontal = 16.dp))
                    TorrentList(
                        state = state,
                        items = state.filtered(torrents),
                        hasAny = torrents.isNotEmpty(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
internal fun ScreenTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
