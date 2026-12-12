package app.vortex.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun AddTorrentDialog(state: AppState) {
    if (!state.showAddDialog) return
    val clipboard = LocalClipboardManager.current
    var link by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val clip = clipboard.getText()?.text?.trim().orEmpty()
        if (clip.startsWith("magnet:?", ignoreCase = true)) link = clip
    }

    val valid = link.trim().startsWith("magnet:?", ignoreCase = true)
    val submit: () -> Unit = {
        if (valid && state.addMagnet(link)) {
            state.showAddDialog = false
        }
    }

    AlertDialog(
        onDismissRequest = { state.showAddDialog = false },
        icon = { VortexMark(Modifier.size(40.dp), spinning = true) },
        title = { Text("Adicionar torrent") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Link magnet") },
                    placeholder = { Text("magnet:?xt=urn:btih:…") },
                    leadingIcon = { Icon(Icons.Rounded.Link, null) },
                    trailingIcon = {
                        IconButton(onClick = { link = clipboard.getText()?.text?.trim().orEmpty() }) {
                            Icon(Icons.Rounded.ContentPaste, "Colar")
                        }
                    },
                    isError = link.isNotBlank() && !valid,
                    supportingText = { if (link.isNotBlank() && !valid) Text("O link deve começar com magnet:?") },
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HorizontalDivider(Modifier.weight(1f))
                    Text("  ou  ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider(Modifier.weight(1f))
                }
                OutlinedButton(onClick = { state.pickTorrentFile() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.FileOpen, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Abrir arquivo .torrent")
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "Salvar em: ${state.downloadDir}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        confirmButton = {
            Button(onClick = { submit() }, enabled = valid) { Text("Baixar") }
        },
        dismissButton = {
            TextButton(onClick = { state.showAddDialog = false }) { Text("Cancelar") }
        },
    )
}

@Composable
fun RemoveDialog(state: AppState) {
    val item = state.pendingRemoval ?: return
    var deleteFiles by remember(item.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { state.pendingRemoval = null },
        title = { Text("Remover torrent?") },
        text = {
            Column {
                Text(item.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = deleteFiles, onCheckedChange = { deleteFiles = it })
                    Text("Apagar também os arquivos baixados")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { state.confirmRemove(deleteFiles) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) { Text("Remover") }
        },
        dismissButton = {
            TextButton(onClick = { state.pendingRemoval = null }) { Text("Cancelar") }
        },
    )
}
