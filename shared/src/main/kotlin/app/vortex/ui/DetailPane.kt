package app.vortex.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.vortex.core.FileItem
import app.vortex.core.TorrentItem
import app.vortex.core.formatBytes
import app.vortex.core.formatEta
import app.vortex.core.formatPercent
import app.vortex.core.formatRatio
import app.vortex.core.formatSpeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

@Composable
fun DetailPane(state: AppState, item: TorrentItem, modifier: Modifier = Modifier, onClose: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var files by remember(item.id) { mutableStateOf<List<FileItem>>(emptyList()) }

    LaunchedEffect(item.id) {
        while (isActive) {
            files = withContext(Dispatchers.IO) { runCatching { state.engine.files(item.id) }.getOrDefault(emptyList()) }
            delay(2000)
        }
    }

    LazyColumn(modifier, contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar") }
                Spacer(Modifier.width(4.dp))
                Text(
                    "Detalhes",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { state.pendingRemoval = item }) {
                    Icon(Icons.Rounded.Delete, "Remover", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                ProgressRing(item.progress, Modifier.size(148.dp), stroke = 14.dp)
                Spacer(Modifier.height(14.dp))
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                StateBadge(item.state)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(onClick = { state.toggle(item) }, modifier = Modifier.weight(1f)) {
                    Icon(if (item.isStopped) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (item.isStopped) "Retomar" else "Pausar")
                }
                OutlinedButton(onClick = {
                    state.engine.recheck(item.id)
                    state.message("Verificando arquivos…")
                }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Refresh, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Verificar")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = {
                    val link = state.engine.magnetLink(item.id)
                    if (link != null) {
                        clipboard.setText(AnnotatedString(link))
                        state.message("Link magnet copiado")
                    }
                }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.ContentCopy, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Magnet")
                }
                if (state.platform.canOpenFolder) {
                    OutlinedButton(onClick = { state.platform.openFolder(item.savePath) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.FolderOpen, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Pasta")
                    }
                } else {
                    OutlinedButton(onClick = {
                        state.engine.reannounce(item.id)
                        state.message("Buscando mais pares…")
                    }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Sync, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Anunciar")
                    }
                }
            }
        }
        item {
            DetailCard {
                SectionTitle("Transferência")
                InfoRow("Baixado", "${formatBytes(item.totalDone)} de ${formatBytes(item.totalWanted)}")
                InfoRow("Download", formatSpeed(item.downRate))
                InfoRow("Upload", formatSpeed(item.upRate))
                InfoRow("Enviado", formatBytes(item.uploaded))
                InfoRow("Proporção", formatRatio(item.ratio))
                InfoRow("Tempo restante", if (item.isDone) "Concluído" else formatEta(item.etaSeconds))
                InfoRow("Pares / seeds", "${item.peers} / ${item.seeds}")
            }
        }
        item {
            DetailCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Download sequencial", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Baixa as partes em ordem — ideal para assistir enquanto baixa.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(checked = item.sequential, onCheckedChange = { state.engine.setSequential(item.id, it) })
                }
            }
        }
        item {
            DetailCard {
                SectionTitle("Informações")
                InfoRow("Salvo em", item.savePath)
                InfoRow("Hash", item.id)
                if (item.error != null) InfoRow("Erro", item.error)
            }
        }
        if (files.isNotEmpty()) {
            item { SectionTitle("Arquivos (${files.size})", Modifier.padding(top = 4.dp)) }
            items(files.take(500), key = { it.index }) { f -> FileRow(f) }
        }
    }
}

@Composable
private fun DetailCard(content: @Composable () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun FileRow(f: FileItem) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Description, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                f.path.substringAfterLast('/').substringAfterLast('\\'),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            GradientProgress(f.progress, height = 4.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(formatPercent(f.progress), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(formatBytes(f.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
