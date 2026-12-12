package app.vortex.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.vortex.REPO_URL
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(state: AppState, modifier: Modifier = Modifier) {
    val s = state.settings
    var down by remember { mutableStateOf(s.downloadLimitKb.takeIf { it > 0 }?.toString() ?: "") }
    var up by remember { mutableStateOf(s.uploadLimitKb.takeIf { it > 0 }?.toString() ?: "") }
    var maxActive by remember { mutableFloatStateOf(s.maxActiveDownloads.toFloat()) }
    var seed by remember { mutableStateOf(s.seedAfterDownload) }

    Box(modifier.verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ScreenTitle("Ajustes", "Personalize o Vortex do seu jeito")

            SettingsCard("Aparência") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeChip(state, "system", "Sistema", Icons.Rounded.SettingsSuggest)
                    ThemeChip(state, "dark", "Escuro", Icons.Rounded.DarkMode)
                    ThemeChip(state, "light", "Claro", Icons.Rounded.LightMode)
                }
            }

            SettingsCard("Pasta de downloads") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        state.downloadDir,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val hint = state.platform.downloadDirHint
                if (hint != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(onClick = { state.changeDownloadDir() }) {
                    Text(if (state.platform.isDesktop) "Escolher pasta" else "Usar pasta Download/Vortex")
                }
            }

            SettingsCard("Velocidade e fila") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = down,
                        onValueChange = { v -> down = v.filter(Char::isDigit).take(7) },
                        label = { Text("Download (KB/s)") },
                        placeholder = { Text("Ilimitado") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = up,
                        onValueChange = { v -> up = v.filter(Char::isDigit).take(7) },
                        label = { Text("Upload (KB/s)") },
                        placeholder = { Text("Ilimitado") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text("Downloads simultâneos: ${maxActive.roundToInt()}", style = MaterialTheme.typography.bodyMedium)
                Slider(value = maxActive, onValueChange = { maxActive = it }, valueRange = 1f..10f, steps = 8)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Continuar semeando", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Compartilhar com outros usuários após concluir o download.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = seed, onCheckedChange = { seed = it })
                }
                Spacer(Modifier.height(14.dp))
                Button(onClick = {
                    state.applyLimits(down.toIntOrNull() ?: 0, up.toIntOrNull() ?: 0, maxActive.roundToInt(), seed)
                }) {
                    Icon(Icons.Rounded.Save, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Salvar")
                }
            }

            SettingsCard("Sobre") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VortexMark(Modifier.size(44.dp), spinning = true, durationMs = 8000)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Vortex ${state.platform.versionName}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Cliente BitTorrent livre, feito em Kotlin com libtorrent.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = { state.platform.openUrl(REPO_URL) }) {
                    Icon(Icons.Rounded.Code, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Código-fonte e versões no GitHub")
                }
                Text(
                    "Baixe apenas conteúdos que você tem direito de compartilhar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ThemeChip(state: AppState, mode: String, label: String, icon: ImageVector) {
    FilterChip(
        selected = state.themeMode == mode,
        onClick = { state.updateTheme(mode) },
        label = { Text(label) },
        leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) },
    )
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            SectionTitle(title)
            content()
        }
    }
}
