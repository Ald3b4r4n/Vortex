package app.vortex.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.vortex.core.Format
import app.vortex.core.SessionStats
import app.vortex.core.TorrentItem
import app.vortex.core.TorrentState
import app.vortex.ui.AppState
import app.vortex.ui.Filter
import app.vortex.ui.components.GradientProgressBar
import app.vortex.ui.components.Metric
import app.vortex.ui.components.StateChip
import app.vortex.ui.components.VortexCard
import app.vortex.ui.components.VortexLogo
import app.vortex.ui.components.VortexMark
import app.vortex.ui.theme.Brand
import app.vortex.ui.theme.LocalVortexColors
import app.vortex.ui.theme.MonoNumbers
import app.vortex.ui.theme.color

@Composable
fun TorrentsScreen(state: AppState, compact: Boolean, modifier: Modifier = Modifier) {
    val torrents by state.engine.torrents.collectAsState()
    val stats by state.engine.stats.collectAsState()
    val q = state.query.trim()
    val visible = torrents.filter { state.filter.matches(it) && (q.isEmpty() || it.name.contains(q, ignoreCase = true)) }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val hPad = if (maxWidth < 600.dp) 16.dp else 28.dp
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 360.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = hPad, end = hPad, top = 12.dp, bottom = 110.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Header(state, stats, compact)
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                UpdateBanner(state)
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                HeroCard(stats, torrents)
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Toolbar(state, torrents)
            }
            if (visible.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(state, hasAny = torrents.isNotEmpty())
                }
            } else {
                items(visible, key = { it.id }) { t ->
                    TorrentCard(
                        t = t,
                        selected = state.selectedId == t.id,
                        state = state,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(state: AppState, stats: SessionStats, compact: Boolean) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (compact) {
            VortexLogo(38.dp)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text("Vortex", style = MaterialTheme.typography.headlineSmall)
            Text(
                if (stats.total == 0) "Seu baixador de torrents" else "${stats.total} torrent${if (stats.total == 1) "" else "s"} · ${stats.active} ativo${if (stats.active == 1) "" else "s"}",
                style = MaterialTheme.typography.bodySmall,
                color = LocalVortexColors.current.muted,
            )
        }
        if (!compact) {
            OutlinedButton(onClick = { state.pickTorrentFile() }) {
                Icon(Icons.Rounded.FileOpen, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Abrir .torrent")
            }
            Spacer(Modifier.width(10.dp))
            FilledTonalButton(onClick = { state.openAddDialog() }) {
                Icon(Icons.Rounded.Link, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Link magnet")
            }
        }
    }
}

@Composable
private fun UpdateBanner(state: AppState) {
    val update by state.updater.state.collectAsState()
    AnimatedVisibility(
        update is app.vortex.ui.Updater.State.Available || update is app.vortex.ui.Updater.State.Downloading ||
            update is app.vortex.ui.Updater.State.Ready,
    ) {
        app.vortex.ui.screens.UpdateCard(state.updater, compact = true)
    }
}

@Composable
private fun HeroCard(stats: SessionStats, torrents: List<TorrentItem>) {
    val downloading = torrents.filter { it.state == TorrentState.DOWNLOADING || it.state == TorrentState.METADATA }
    val wanted = downloading.sumOf { it.totalSize }
    val done = downloading.sumOf { it.downloaded }
    val overall = if (wanted > 0) done.toFloat() / wanted else 0f
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brand.gradient),
    ) {
        VortexMark(
            size = 120.dp,
            color = Color.White.copy(alpha = 0.10f),
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 18.dp),
            spinning = stats.downloadRate > 0,
        )
        Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
            Text(
                if (downloading.isEmpty()) "Nada baixando agora" else "${downloading.size} em andamento",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                SpeedBlock(Icons.Rounded.ArrowDownward, "Download", Format.speed(stats.downloadRate))
                SpeedBlock(Icons.Rounded.ArrowUpward, "Upload", Format.speed(stats.uploadRate))
            }
            if (downloading.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier.fillMaxWidth(0.72f).height(6.dp).clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.22f)),
                ) {
                    Box(
                        Modifier.fillMaxWidth(overall.coerceIn(0.01f, 1f)).height(6.dp).clip(RoundedCornerShape(50))
                            .background(Color.White),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "${Format.bytes(done)} de ${Format.bytes(wanted)} · ${Format.percent(overall)}",
                    style = MaterialTheme.typography.labelMedium.merge(MonoNumbers),
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun SpeedBlock(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(22.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, Modifier.size(14.dp), tint = Color.White) }
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
        }
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.headlineSmall.merge(MonoNumbers), color = Color.White)
    }
}

@Composable
private fun Toolbar(state: AppState, torrents: List<TorrentItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SearchField(state.query, onChange = { state.query = it })
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Filter.entries.forEach { f ->
                val count = torrents.count { f.matches(it) }
                FilterChip(
                    selected = state.filter == f,
                    onClick = { state.filter = f },
                    label = { Text(if (count > 0) "${f.label}  $count" else f.label) },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    val v = LocalVortexColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(v.card)
            .border(1.dp, v.cardBorder, RoundedCornerShape(50))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), tint = v.muted)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text("Buscar torrents", style = MaterialTheme.typography.bodyMedium, color = v.muted)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close,
                "Limpar",
                Modifier.size(18.dp).clip(CircleShape).clickable { onChange("") },
                tint = v.muted,
            )
        }
    }
}

@Composable
private fun EmptyState(state: AppState, hasAny: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VortexMark(110.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), spinning = true)
        Spacer(Modifier.height(18.dp))
        Text(
            if (hasAny) "Nenhum torrent neste filtro" else "Nenhum torrent ainda",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (hasAny) "Troque o filtro ou a busca para ver os outros." else "Cole um link magnet ou abra um arquivo .torrent para começar.",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalVortexColors.current.muted,
            textAlign = TextAlign.Center,
        )
        if (!hasAny) {
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(onClick = { state.openAddDialog() }) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Adicionar torrent")
                }
            }
        }
    }
}

@Composable
fun TorrentCard(t: TorrentItem, selected: Boolean, state: AppState, modifier: Modifier = Modifier) {
    val v = LocalVortexColors.current
    val accent = t.state.color()
    VortexCard(
        modifier
            .fillMaxWidth()
            .then(
                if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(20.dp)) else Modifier,
            )
            .clickable { state.selectedId = t.id },
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).padding(top = 2.dp)) {
                    Text(
                        t.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StateChip(t.state)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            sizeLine(t),
                            style = MaterialTheme.typography.labelMedium.merge(MonoNumbers),
                            color = v.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                val paused = t.state == TorrentState.PAUSED || t.state == TorrentState.ERROR
                FilledTonalIconButton(
                    onClick = { state.togglePause(t) },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = accent.copy(alpha = 0.16f),
                        contentColor = accent,
                    ),
                ) {
                    Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, if (paused) "Retomar" else "Pausar")
                }
                TorrentMenu(t, state)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                GradientProgressBar(
                    t.progress,
                    Modifier.weight(1f),
                    state = t.state,
                    indeterminate = t.state == TorrentState.METADATA,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    Format.percent(t.progress),
                    style = MaterialTheme.typography.labelLarge.merge(MonoNumbers),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(52.dp),
                    textAlign = TextAlign.End,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Metric(Icons.Rounded.ArrowDownward, Format.speed(t.downloadRate), Brand.CyanLight)
                Metric(Icons.Rounded.ArrowUpward, Format.speed(t.uploadRate), Brand.VioletLight)
                Metric(Icons.Rounded.Group, "${t.peers}", v.muted)
                if (t.state == TorrentState.DOWNLOADING) {
                    Metric(Icons.Rounded.Schedule, Format.eta(t.etaSeconds), v.muted)
                }
            }
            AnimatedVisibility(t.error != null) {
                Text(
                    t.error ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp, end = 8.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun sizeLine(t: TorrentItem): String = when {
    !t.hasMetadata -> "Aguardando pares…"
    t.isComplete -> Format.bytes(t.totalSize)
    else -> "${Format.bytes(t.downloaded)} / ${Format.bytes(t.totalSize)}"
}

@Composable
fun TorrentMenu(t: TorrentItem, state: AppState) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "Mais opções") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Abrir pasta") },
                leadingIcon = { Icon(Icons.Rounded.FolderOpen, null) },
                onClick = { open = false; state.openFolder(t) },
            )
            DropdownMenuItem(
                text = { Text("Copiar link magnet") },
                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                onClick = { open = false; state.copyMagnet(t) },
            )
            DropdownMenuItem(
                text = { Text("Verificar arquivos") },
                leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                onClick = { open = false; state.engine.recheck(t.id) },
            )
            DropdownMenuItem(
                text = { Text("Remover", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                onClick = { open = false; state.confirmRemove = t },
            )
        }
    }
}
