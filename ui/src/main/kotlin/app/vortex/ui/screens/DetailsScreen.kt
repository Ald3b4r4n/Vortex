package app.vortex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.vortex.core.Format
import app.vortex.core.TorrentFileItem
import app.vortex.core.TorrentItem
import app.vortex.core.TorrentState
import app.vortex.ui.AppState
import app.vortex.ui.components.GradientProgressBar
import app.vortex.ui.components.ProgressRing
import app.vortex.ui.components.SectionTitle
import app.vortex.ui.components.StatTile
import app.vortex.ui.components.StateChip
import app.vortex.ui.components.VortexCard
import app.vortex.ui.theme.Brand
import app.vortex.ui.theme.LocalVortexColors
import app.vortex.ui.theme.MonoNumbers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/**
 * Detalhes de um torrent. [asPane] = painel lateral (telas largas); caso contrário ocupa a tela.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailsScreen(state: AppState, id: String, asPane: Boolean, modifier: Modifier = Modifier) {
    val torrents by state.engine.torrents.collectAsState()
    val t = torrents.firstOrNull { it.id == id }
    if (t == null) {
        LaunchedEffect(id) {
            delay(1_500)
            if (state.engine.torrents.value.none { it.id == id }) state.selectedId = null
        }
        return
    }
    var files by remember(id) { mutableStateOf<List<TorrentFileItem>>(emptyList()) }
    LaunchedEffect(id) {
        while (isActive) {
            files = withContext(Dispatchers.IO) { state.engine.files(id) }
            delay(1_500)
        }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 640.dp
        val pad = if (wide && !asPane) 28.dp else 16.dp
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = pad, end = pad, top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { state.selectedId = null }) {
                        Icon(if (asPane) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack, "Voltar")
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Detalhes", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                }
            }
            item {
                VortexCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text(t.name, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(8.dp))
                        StateChip(t.state)
                        Spacer(Modifier.height(18.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProgressRing(t.progress, t.state, size = 118.dp) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        Format.percent(t.progress),
                                        style = MaterialTheme.typography.titleLarge.merge(MonoNumbers),
                                    )
                                    if (t.state == TorrentState.DOWNLOADING) {
                                        Text(
                                            Format.eta(t.etaSeconds),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LocalVortexColors.current.muted,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(18.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                SpeedLine("Download", Format.speed(t.downloadRate), Brand.CyanLight)
                                SpeedLine("Upload", Format.speed(t.uploadRate), Brand.VioletLight)
                                SpeedLine("Pares", "${t.peers} (${t.seeds} semeadores)", MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        t.error?.let {
                            Spacer(Modifier.height(12.dp))
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item { Actions(state, t) }
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = if (wide && !asPane) 4 else 2,
                ) {
                    val tile = Modifier.weight(1f)
                    StatTile("Baixado", Format.bytes(t.downloaded), tile)
                    StatTile("Tamanho", if (t.hasMetadata) Format.bytes(t.totalSize) else "—", tile)
                    StatTile("Enviado", Format.bytes(t.uploaded), tile)
                    StatTile("Proporção", Format.ratio(t.ratio), tile)
                }
            }
            item {
                VortexCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text("Pasta de destino", style = MaterialTheme.typography.labelMedium, color = LocalVortexColors.current.muted)
                        Text(t.savePath, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Download sequencial", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Baixa as partes em ordem — útil para assistir enquanto baixa.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LocalVortexColors.current.muted,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(checked = t.sequential, onCheckedChange = { state.engine.setSequential(t.id, it) })
                        }
                    }
                }
            }
            if (files.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        SectionTitle("Arquivos (${files.size})", Modifier.weight(1f))
                        if (files.size > 1) {
                            TextButton(onClick = { state.engine.setAllFilesWanted(t.id, true) }) { Text("Todos") }
                            TextButton(onClick = { state.engine.setAllFilesWanted(t.id, false) }) { Text("Nenhum") }
                        }
                    }
                }
                items(files, key = { it.index }) { f ->
                    FileRow(f) { wanted ->
                        state.engine.setFileWanted(t.id, f.index, wanted)
                        files = files.map { if (it.index == f.index) it.copy(wanted = wanted) else it }
                    }
                }
            } else if (!t.hasMetadata) {
                item {
                    Text(
                        "A lista de arquivos aparece assim que os metadados forem recebidos dos pares.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalVortexColors.current.muted,
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedLine(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = LocalVortexColors.current.muted)
        Text(value, style = MaterialTheme.typography.titleSmall.merge(MonoNumbers), color = color, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Actions(state: AppState, t: TorrentItem) {
    val paused = t.state == TorrentState.PAUSED || t.state == TorrentState.ERROR
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { state.togglePause(t) }) {
            Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (paused) "Retomar" else "Pausar")
        }
        OutlinedButton(onClick = { state.openFolder(t) }) {
            Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Pasta")
        }
        OutlinedButton(onClick = { state.copyMagnet(t) }) {
            Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Magnet")
        }
        OutlinedButton(onClick = { state.engine.recheck(t.id) }) {
            Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Verificar")
        }
        OutlinedButton(onClick = { state.confirmRemove = t }) {
            Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(6.dp))
            Text("Remover", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
fun FileRow(f: TorrentFileItem, showProgress: Boolean = true, onToggle: (Boolean) -> Unit) {
    val v = LocalVortexColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable { onToggle(!f.wanted) }
            .padding(start = 4.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = f.wanted, onCheckedChange = onToggle)
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.InsertDriveFile, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                f.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (f.wanted) MaterialTheme.colorScheme.onSurface else v.muted,
            )
            val parent = f.path.replace('\\', '/').substringBeforeLast('/', "")
            if (parent.isNotEmpty()) {
                Text(parent, style = MaterialTheme.typography.labelSmall, color = v.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (showProgress && f.wanted) {
                Spacer(Modifier.height(6.dp))
                GradientProgressBar(f.progress, height = 4.dp, state = if (f.progress >= 1f) TorrentState.COMPLETED else null)
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(Format.bytes(f.size), style = MaterialTheme.typography.labelMedium.merge(MonoNumbers), color = v.muted)
    }
}
