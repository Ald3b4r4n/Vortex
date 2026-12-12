package app.vortex.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.vortex.REPO_URL

object Developer {
    const val NAME = "Antônio Rafael"
    const val ROLE = "Engenheiro de Software"
    const val COMPANY = "CEO — A&R Software Development"
    const val BIO = "Projeto e desenvolvo aplicativos para Android, computador e web — " +
            "nativos em Kotlin e Jetpack Compose, multiplataforma em Flutter, e softwares para desktop " +
            "em C++, C# e Python. Arquitetura sólida, desempenho e qualidade, do protótipo à entrega."
    const val SITE = "https://antoniorafael.com.br"
    const val GITHUB = "https://github.com/Ald3b4r4n"
    const val LINKEDIN = "https://www.linkedin.com/in/antonio-rafael-souza-cruz-de-noronha-249539111/"
    val SKILLS = listOf("Kotlin", "Jetpack Compose", "Flutter", "Android", "Desktop", "Web", "C++", "C#", "Python")
}

@Composable
fun AboutScreen(state: AppState, modifier: Modifier = Modifier) {
    Box(modifier.verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ScreenTitle("Sobre", "O app e quem o desenvolveu")

            // ---- App
            AboutCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VortexMark(Modifier.size(64.dp), spinning = true, durationMs = 8000)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Vortex", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "Versão ${state.platform.versionName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Cliente BitTorrent livre e de código aberto, feito em Kotlin com Compose e o motor libtorrent, " +
                            "para Windows, Linux e Android.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.updatesSupported) {
                        FilledTonalButton(onClick = { state.checkForUpdates(manual = true) }, enabled = !state.checkingUpdate) {
                            Icon(Icons.Rounded.NewReleases, null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (state.checkingUpdate) "Verificando…" else "Buscar atualizações")
                        }
                    }
                    OutlinedButton(onClick = { state.platform.openUrl(REPO_URL) }) {
                        Icon(Icons.Rounded.Code, null)
                        Spacer(Modifier.width(8.dp))
                        Text("GitHub")
                    }
                }
            }

            // ---- Desenvolvedor
            AboutCard {
                SectionTitle("Desenvolvedor")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(64.dp).clip(CircleShape).background(VortexGradient),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("AR", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Developer.NAME, style = MaterialTheme.typography.titleLarge)
                        Text(Developer.ROLE, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        Text(Developer.COMPANY, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(Developer.BIO, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                SkillRow(Developer.SKILLS)
                Spacer(Modifier.height(14.dp))
                LinkButton(Icons.Rounded.Language, "antoniorafael.com.br", primary = true) { state.platform.openUrl(Developer.SITE) }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    LinkButton(Icons.Rounded.Code, "GitHub", Modifier.weight(1f)) { state.platform.openUrl(Developer.GITHUB) }
                    LinkButton(Icons.Rounded.Work, "LinkedIn", Modifier.weight(1f)) { state.platform.openUrl(Developer.LINKEDIN) }
                }
            }

            Text(
                "Use o Vortex apenas para baixar conteúdos que você tem direito de compartilhar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SkillRow(skills: List<String>) {
    // Quebra manual em linhas de até 4 itens para funcionar bem em telas estreitas.
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        skills.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { s ->
                    Text(
                        s,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, primary: Boolean = false, onClick: () -> Unit) {
    if (primary) {
        FilledTonalButton(onClick = onClick, modifier = modifier.fillMaxWidth()) {
            Icon(icon, null)
            Spacer(Modifier.width(8.dp))
            Text(label)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) {
            Icon(icon, null)
            Spacer(Modifier.width(8.dp))
            Text(label)
        }
    }
}

@Composable
private fun AboutCard(content: @Composable () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) { content() }
    }
}
