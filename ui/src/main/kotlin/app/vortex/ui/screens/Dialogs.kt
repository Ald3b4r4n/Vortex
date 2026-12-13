package app.vortex.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.vortex.core.Format
import app.vortex.core.Magnet
import app.vortex.core.TorrentItem
import app.vortex.ui.AddRequest
import app.vortex.ui.AppState
import app.vortex.ui.components.VortexLogo
import app.vortex.ui.theme.LocalVortexColors
import kotlinx.coroutines.launch

@Composable
fun AddTorrentDialog(state: AppState, request: AddRequest) {
    val settings = state.settingsStore.current
    var useTorrent by remember(request) { mutableStateOf(request.startOnTorrentTab && request.torrent != null) }
    var magnet by remember(request) { mutableStateOf(request.magnet) }
    var saveDir by remember(request) { mutableStateOf(settings.downloadDir) }
    var sequential by remember(request) { mutableStateOf(settings.sequentialByDefault) }
    var wanted by remember(request) { mutableStateOf(request.preview?.files?.map { it.index }?.toSet() ?: emptySet()) }
    val scope = rememberCoroutineScope()
    val v = LocalVortexColors.current

    Dialog(onDismissRequest = { state.addRequest = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.padding(16.dp).widthIn(max = 560.dp).fillMaxWidth(),
        ) {
            Column(Modifier.padding(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VortexLogo(36.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Adicionar torrent", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(18.dp))

                // Abas: link magnet / arquivo .torrent
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(4.dp),
                ) {
                    TabPill("Link magnet", Icons.Rounded.Link, !useTorrent, Modifier.weight(1f)) { useTorrent = false }
                    TabPill("Arquivo .torrent", Icons.Rounded.Description, useTorrent, Modifier.weight(1f)) { useTorrent = true }
                }
                Spacer(Modifier.height(16.dp))

                if (!useTorrent) {
                    OutlinedTextField(
                        value = magnet,
                        onValueChange = { magnet = it },
                        label = { Text("Link magnet ou hash") },
                        placeholder = { Text("magnet:?xt=urn:btih:…") },
                        minLines = 2,
                        maxLines = 4,
                        isError = magnet.isNotBlank() && !Magnet.looksLikeMagnet(magnet),
                        trailingIcon = {
                            IconButton(onClick = { state.platform.clipboardText()?.let { magnet = it.trim() } }) {
                                Icon(Icons.Rounded.ContentPaste, "Colar")
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    val preview = request.preview
                    if (preview == null) {
                        FilledTonalButton(onClick = { state.pickTorrentFile() }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                            Icon(Icons.Rounded.Description, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Escolher arquivo .torrent")
                        }
                    } else {
                        Text(preview.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val selectedSize = preview.files.filter { it.index in wanted }.sumOf { it.size }
                        Text(
                            "${preview.files.size} arquivo(s) · ${Format.bytes(selectedSize)} de ${Format.bytes(preview.totalSize)} selecionados",
                            style = MaterialTheme.typography.bodySmall,
                            color = v.muted,
                        )
                        if (preview.alreadyAdded) {
                            Text("Este torrent já está na lista.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        if (preview.files.size > 1) {
                            Row {
                                TextButton(onClick = { wanted = preview.files.map { it.index }.toSet() }) { Text("Todos") }
                                TextButton(onClick = { wanted = emptySet() }) { Text("Nenhum") }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { state.pickTorrentFile() }) { Text("Outro arquivo") }
                            }
                        }
                        LazyColumn(
                            Modifier.fillMaxWidth().heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(preview.files, key = { it.index }) { f ->
                                FileRow(f.copy(wanted = f.index in wanted), showProgress = false) { on ->
                                    wanted = if (on) wanted + f.index else wanted - f.index
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                // Pasta de destino
                if (state.platform.supportsFolderPicker) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Salvar em", style = MaterialTheme.typography.labelSmall, color = v.muted)
                            Text(saveDir, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = {
                            scope.launch { state.platform.pickFolder(saveDir)?.let { saveDir = it } }
                        }) { Text("Alterar") }
                    }
                } else {
                    OutlinedTextField(
                        value = saveDir,
                        onValueChange = { saveDir = it },
                        label = { Text("Salvar em") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Folder, null) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { sequential = !sequential },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = sequential, onCheckedChange = { sequential = it })
                    Text("Download sequencial (para assistir enquanto baixa)", style = MaterialTheme.typography.bodyMedium)
                }

                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { state.addRequest = null }) { Text("Cancelar") }
                    Spacer(Modifier.width(8.dp))
                    val canAdd = if (useTorrent) {
                        request.preview != null && wanted.isNotEmpty() && !request.preview.alreadyAdded
                    } else {
                        Magnet.looksLikeMagnet(magnet)
                    }
                    Button(
                        enabled = canAdd,
                        onClick = {
                            val allWanted = request.preview?.files?.size == wanted.size
                            state.confirmAdd(
                                request.copy(magnet = magnet),
                                saveDir,
                                if (useTorrent && !allWanted) wanted else null,
                                sequential,
                                useTorrent,
                            )
                        },
                    ) { Text("Adicionar", fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

@Composable
private fun TabPill(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier.clip(RoundedCornerShape(50)).background(bg).clickable(onClick = onClick).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = fg)
        Spacer(Modifier.width(6.dp))
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
fun RemoveDialog(state: AppState, t: TorrentItem) {
    var deleteFiles by remember(t.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { state.confirmRemove = null },
        title = { Text("Remover torrent?") },
        text = {
            Column {
                Text(t.name, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { deleteFiles = !deleteFiles },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = deleteFiles, onCheckedChange = { deleteFiles = it })
                    Text("Apagar também os arquivos baixados", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { state.remove(t, deleteFiles) },
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) { Text("Remover") }
        },
        dismissButton = { OutlinedButton(onClick = { state.confirmRemove = null }) { Text("Cancelar") } },
        shape = RoundedCornerShape(24.dp),
    )
}

/** Mostra o erro que fechou o app na última vez, para o usuário copiar e enviar. */
@Composable
fun CrashDialog(state: AppState, report: String) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { state.crashReport = null },
        title = { Text("O Vortex fechou inesperadamente") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Seus downloads foram retomados. Copie os detalhes abaixo e envie ao desenvolvedor para corrigir o problema.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    report,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                state.platform.copyToClipboard(report)
                state.message("Detalhes copiados")
                state.crashReport = null
            }) { Text("Copiar detalhes") }
        },
        dismissButton = { TextButton(onClick = { state.crashReport = null }) { Text("Fechar") } },
    )
}
