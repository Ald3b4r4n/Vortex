package app.vortex.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.vortex.core.TorrentItem
import app.vortex.core.TorrentState
import app.vortex.core.formatBytes
import app.vortex.core.formatEta
import app.vortex.core.formatPercent
import app.vortex.core.formatSpeed

@Composable
fun FilterRow(state: AppState, all: List<TorrentItem>, modifier: Modifier = Modifier) {
    LazyRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 6.dp),
    ) {
        items(Filter.entries.toList()) { f ->
            val count = when (f) {
                Filter.ALL -> all.size
                Filter.ACTIVE -> all.count { !it.isDone && !it.isStopped }
                Filter.DONE -> all.count { it.isDone }
                Filter.STOPPED -> all.count { it.isStopped }
            }
            FilterChip(
                selected = state.filter == f,
                onClick = { state.filter = f },
                label = { Text(if (count > 0) "${f.label}  $count" else f.label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
}

@Composable
fun TorrentList(
    state: AppState,
    items: List<TorrentItem>,
    hasAny: Boolean,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        EmptyState(state, hasAny, modifier)
        return
    }
    LazyColumn(
        modifier,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items, key = { it.id }) { item ->
            TorrentCard(
                item = item,
                selected = item.id == state.selectedId,
                onClick = { state.selectedId = if (state.selectedId == item.id) null else item.id },
                onToggle = { state.toggle(item) },
                onRemove = { state.pendingRemoval = item },
            )
        }
    }
}

@Composable
fun TorrentCard(
    item: TorrentItem,
    selected: Boolean,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) scheme.surfaceContainerHigh else scheme.surfaceContainer,
        ),
        border = BorderStroke(1.dp, if (selected) scheme.primary.copy(alpha = 0.6f) else scheme.outlineVariant),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StateBadge(item.state)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            sizeLine(item),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onToggle) {
                    Icon(
                        if (item.isStopped) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        if (item.isStopped) "Retomar" else "Pausar",
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Rounded.Delete, "Remover", tint = scheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                GradientProgress(
                    item.progress,
                    Modifier.weight(1f),
                    color = when (item.state) {
                        TorrentState.PAUSED, TorrentState.QUEUED -> VortexColors.Slate
                        TorrentState.ERROR -> VortexColors.Red
                        TorrentState.SEEDING, TorrentState.COMPLETED -> VortexColors.Green
                        else -> null
                    },
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    formatPercent(item.progress),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = 48.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Metric(Icons.Rounded.ArrowDownward, formatSpeed(item.downRate), VortexColors.Cyan)
                Metric(Icons.Rounded.ArrowUpward, formatSpeed(item.upRate), VortexColors.Violet)
                Metric(Icons.Rounded.Groups, "${item.peers}", scheme.onSurfaceVariant)
                if (!item.isDone && !item.isStopped) {
                    Metric(Icons.Rounded.Schedule, formatEta(item.etaSeconds), scheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun sizeLine(item: TorrentItem): String = when {
    item.state == TorrentState.METADATA -> "Aguardando pares…"
    item.error != null -> item.error ?: "Erro"
    item.isDone -> formatBytes(item.totalWanted)
    else -> "${formatBytes(item.totalDone)} de ${formatBytes(item.totalWanted)}"
}

@Composable
private fun Metric(icon: ImageVector, text: String, tint: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun EmptyState(state: AppState, hasAny: Boolean, modifier: Modifier) {
    Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 380.dp)) {
            VortexMark(Modifier.size(120.dp), spinning = true, durationMs = 6000)
            Spacer(Modifier.height(24.dp))
            Text(
                if (hasAny) "Nada por aqui" else "Seu vórtice está vazio",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (hasAny) "Nenhum torrent corresponde a este filtro."
                else "Cole um link magnet ou abra um arquivo .torrent para começar a baixar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!hasAny) {
                Spacer(Modifier.height(20.dp))
                Button(onClick = { state.showAddDialog = true }) {
                    Icon(Icons.Rounded.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Adicionar torrent")
                }
            }
        }
    }
}
