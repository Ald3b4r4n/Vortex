package app.vortex.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.vortex.core.ThemeMode
import app.vortex.ui.AppState
import app.vortex.ui.components.SectionTitle
import app.vortex.ui.components.VortexCard
import app.vortex.ui.components.VortexLogo
import app.vortex.ui.theme.LocalVortexColors
import kotlinx.coroutines.launch

const val REPO_URL = "https://github.com/Ald3b4r4n/Vortex"

@Composable
fun SettingsScreen(state: AppState, compact: Boolean, modifier: Modifier = Modifier) {
    val s by state.settingsStore.settings.collectAsState()
    val store = state.settingsStore
    val scope = rememberCoroutineScope()
    val pad = if (compact) 16.dp else 28.dp

    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 760.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = pad, end = pad, top = 16.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text("Configurações", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 4.dp))
            }

            item {
                SectionTitle("Downloads")
                VortexCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        if (state.platform.supportsFolderPicker) {
                            SettingRow(
                                title = "Pasta de downloads",
                                subtitle = s.downloadDir,
                                onClick = { scope.launch { state.platform.pickFolder(s.downloadDir)?.let { d -> store.update { it.copy(downloadDir = d) } } } },
                            ) {
                                TextButton(onClick = {
                                    scope.launch { state.platform.pickFolder(s.downloadDir)?.let { d -> store.update { it.copy(downloadDir = d) } } }
                                }) {
                                    Icon(Icons.Rounded.Folder, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Alterar")
                                }
                            }
                        } else {
                            var dir by remember(s.downloadDir) { mutableStateOf(s.downloadDir) }
                            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                                OutlinedTextField(
                                    value = dir,
                                    onValueChange = { dir = it },
                                    label = { Text("Pasta de downloads") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (dir != s.downloadDir) {
                                    TextButton(onClick = { store.update { it.copy(downloadDir = dir.trim()) } }) { Text("Salvar pasta") }
                                }
                            }
                        }
                        Divider()
                        Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Downloads simultâneos", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text("${s.maxActiveDownloads}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = s.maxActiveDownloads.toFloat(),
                                onValueChange = { v -> store.update { it.copy(maxActiveDownloads = v.toInt()) } },
                                valueRange = 1f..10f,
                                steps = 8,
                            )
                        }
                        Divider()
                        SwitchRow(
                            "Download sequencial por padrão",
                            "Novos torrents baixam em ordem, bom para vídeos.",
                            s.sequentialByDefault,
                        ) { v -> store.update { it.copy(sequentialByDefault = v) } }
                        Divider()
                        SwitchRow(
                            "Continuar semeando",
                            "Compartilhar os arquivos depois de concluir o download.",
                            s.seedAfterFinish,
                        ) { v -> store.update { it.copy(seedAfterFinish = v) } }
                        Divider()
                        SwitchRow(
                            "Avisar quando concluir",
                            "Mostrar uma notificação ao terminar cada download.",
                            s.notifyOnFinish,
                        ) { v -> store.update { it.copy(notifyOnFinish = v) } }
                    }
                }
            }

            item {
                SectionTitle("Velocidade e rede")
                VortexCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            NumberField("Limite de download (KB/s)", s.downloadLimitKb, Modifier.weight(1f)) { v ->
                                store.update { it.copy(downloadLimitKb = v) }
                            }
                            NumberField("Limite de upload (KB/s)", s.uploadLimitKb, Modifier.weight(1f)) { v ->
                                store.update { it.copy(uploadLimitKb = v) }
                            }
                        }
                        Text("Use 0 para velocidade ilimitada.", style = MaterialTheme.typography.bodySmall, color = LocalVortexColors.current.muted)
                        NumberField("Porta de escuta", s.listenPort, Modifier.fillMaxWidth()) { v ->
                            if (v in 1024..65535) store.update { it.copy(listenPort = v) }
                        }
                    }
                }
            }

            item {
                SectionTitle("Aparência")
                VortexCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeChip("Sistema", Icons.Rounded.SettingsBrightness, s.theme == ThemeMode.SYSTEM, Modifier.weight(1f)) {
                            store.update { it.copy(theme = ThemeMode.SYSTEM) }
                        }
                        ThemeChip("Escuro", Icons.Rounded.DarkMode, s.theme == ThemeMode.DARK, Modifier.weight(1f)) {
                            store.update { it.copy(theme = ThemeMode.DARK) }
                        }
                        ThemeChip("Claro", Icons.Rounded.LightMode, s.theme == ThemeMode.LIGHT, Modifier.weight(1f)) {
                            store.update { it.copy(theme = ThemeMode.LIGHT) }
                        }
                    }
                }
            }

            item { state.platform.ExtraSettings(state) }

            item {
                SectionTitle("Atualizações")
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    UpdateCard(state.updater)
                    VortexCard(Modifier.fillMaxWidth()) {
                        SwitchRow(
                            "Verificar ao abrir",
                            "Avisa na tela inicial quando houver versão nova no GitHub.",
                            s.autoCheckUpdates,
                        ) { v -> store.update { it.copy(autoCheckUpdates = v) } }
                    }
                }
            }

            item {
                SectionTitle("Sobre")
                VortexCard(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().clickable { state.screen = app.vortex.ui.Screen.ABOUT }.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VortexLogo(52.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Vortex ${state.platform.appVersion}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Desenvolvido por Antônio Rafael · toque para saber mais",
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalVortexColors.current.muted,
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = LocalVortexColors.current.muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun Divider() = HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
fun SettingRow(title: String, subtitle: String?, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalVortexColors.current.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingRow(title, subtitle, onClick = { onChange(!checked) }) {
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun NumberField(label: String, value: Int, modifier: Modifier, onCommit: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            val digits = input.filter(Char::isDigit).take(7)
            text = digits
            if (digits.isEmpty()) onCommit(0) else digits.toIntOrNull()?.let(onCommit)
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    )
}

@Composable
private fun ThemeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, modifier = Modifier.padding(vertical = 10.dp)) },
        leadingIcon = { Icon(icon, null, Modifier.size(18.dp)) },
        shape = RoundedCornerShape(14.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
        ),
        modifier = modifier.height(48.dp),
    )
}
