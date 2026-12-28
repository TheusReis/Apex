package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nuvio.app.LocalTvDockConfiguration
import com.nuvio.app.HtpcTab
import com.nuvio.app.ProfileCardShape
import com.nuvio.app.TvModernSidebar
import com.nuvio.app.TvDockIdleBehavior
import com.nuvio.app.TvDockPosition
import com.nuvio.app.TvDockSize
import com.nuvio.app.TvDockStyle
import com.nuvio.app.core.ui.Chip
import com.nuvio.app.core.ui.DialogSurface
import com.nuvio.app.htpcText

@Composable
internal fun TvDockSettingsRow(isTablet: Boolean) {
    var open by remember { mutableStateOf(false) }
    val title = htpcText("Menu suspenso", "Navigation dock")
    SettingsNavigationRow(
        title = title,
        description = htpcText("Estilo, tamanho, posição e recolhimento", "Style, size, position and auto-hide"),
        isTablet = isTablet,
        onClick = { open = true },
    )
    if (!open) return

    val (preferences, update) = LocalTvDockConfiguration.current
    DialogSurface(onDismissRequest = { open = false }, title = title) {
        Text(htpcText("Prévia", "Preview"), style = MaterialTheme.typography.titleSmall)
        TvModernSidebar(
            selectedTab = HtpcTab.Home,
            onSelectTab = {},
            preview = true,
            modifier = Modifier.clip(ProfileCardShape)
                .background(Brush.horizontalGradient(listOf(Color(0xFF242C2C), Color(0xFF555046), Color(0xFF202427))))
                .padding(vertical = 4.dp),
        )
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DockChoices(htpcText("Estilo", "Style"), preferences.style, listOf(
                TvDockStyle.Glass to htpcText("Vidro discreto", "Soft glass"),
                TvDockStyle.DarkAcrylic to htpcText("Acrílico escuro", "Dark acrylic"),
                TvDockStyle.Graphite to htpcText("Grafite", "Graphite"),
                TvDockStyle.Frosted to htpcText("Vidro claro", "Frosted glass"),
            )) { update(preferences.copy(style = it)) }
            DockChoices(htpcText("Tamanho", "Size"), preferences.size, listOf(
                TvDockSize.Small to htpcText("Pequeno", "Small"),
                TvDockSize.Medium to htpcText("Médio", "Medium"),
                TvDockSize.Large to htpcText("Grande", "Large"),
            )) { update(preferences.copy(size = it)) }
            DockChoices(htpcText("Posição", "Position"), preferences.position, listOf(
                TvDockPosition.Left to htpcText("Esquerda", "Left"),
                TvDockPosition.Center to htpcText("Centro", "Center"),
                TvDockPosition.Right to htpcText("Direita", "Right"),
            )) { update(preferences.copy(position = it)) }
            DockChoices(htpcText("Após inatividade", "When idle"), preferences.idleBehavior, listOf(
                TvDockIdleBehavior.Adaptive to htpcText("Por dispositivo", "By input"),
                TvDockIdleBehavior.AlwaysVisible to htpcText("Manter aberto", "Keep open"),
                TvDockIdleBehavior.Minimize to htpcText("Reduzir", "Minimize"),
                TvDockIdleBehavior.Hide to htpcText("Ocultar", "Hide"),
            )) { update(preferences.copy(idleBehavior = it)) }

            val hint = when (preferences.idleBehavior) {
                TvDockIdleBehavior.Adaptive -> htpcText(
                    "Reduz com teclado e mouse. Oculta ao usar o controle.",
                    "Minimizes with keyboard and mouse. Hides with a controller.",
                )
                TvDockIdleBehavior.Hide -> htpcText(
                    "Passe o mouse no topo, na posição escolhida, para reabrir o menu.",
                    "Move the pointer to the chosen position at the top to reopen the dock.",
                )
                else -> null
            }
            if (hint != null) Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun <T> DockChoices(
    title: String,
    selected: T,
    choices: List<Pair<T, String>>,
    select: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        FlowRow(
            Modifier.tvChoiceRow(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            choices.forEach { (value, label) -> Chip(label, value == selected, { select(value) }) }
        }
    }
}
