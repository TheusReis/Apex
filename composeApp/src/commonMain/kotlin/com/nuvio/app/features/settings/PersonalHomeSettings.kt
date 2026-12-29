package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.core.ui.nuvioFocusBorder
import com.nuvio.app.core.ui.tvPadAction
import com.nuvio.app.features.collection.CollectionRepository
import com.nuvio.app.features.home.*
import com.nuvio.app.features.profiles.ProfileRepository
import com.nuvio.app.htpcText

@Composable
internal fun personalHomeContent(items: List<HomeCatalogSettingsItem>): LazyListScope.() -> Unit {
    val profiles by ProfileRepository.state.collectAsState()
    val profile = profiles.activeProfile?.profileIndex ?: ProfileRepository.activeProfileId
    val prefs by personalHomeStore.state(profile)
    val collections by CollectionRepository.collections.collectAsState()
    val saved = desktopRows(items)
    val defaults = useApexRows(saved)
    val rows = homeLayoutRows(saved, defaultFolders(collections), defaults, prefs.useHistory)
    return personalHomeRows(prefs, prefs.arrange(rows.distinctBy { it.key })) {
        personalHomeStore.save(profile, it)
    }
}

internal fun personalHomeRows(
    prefs: PersonalHome, rows: List<HomeCatalogSettingsItem>, save: (PersonalHome) -> Unit,
): LazyListScope.() -> Unit = {
    val keys = rows.map { it.key }
    item("home_controls") {
        SettingsSection(htpcText("Neste perfil", "This profile"), true) {
            SettingsGroup(true) {
                SettingsSwitchRow(htpcText("Usar histórico", "Use watch history"),
                    htpcText("Veja sugestões com base no que você assistiu.",
                        "Personalize recommendations and find titles like your last watch."),
                    prefs.useHistory, isTablet = true) { save(prefs.copy(useHistory = it)) }
                SettingsGroupDivider(true)
                SettingsSwitchRow(htpcText("Ocultar assistidos nas recomendações", "Hide watched recommendations"),
                    htpcText("Filmes concluídos e séries completas continuam disponíveis na busca.",
                        "Finished movies and fully watched series remain searchable."),
                    prefs.hideWatched, isTablet = true) { save(prefs.copy(hideWatched = it)) }
                SettingsGroupDivider(true)
                SettingsSwitchRow(htpcText("Avisos de episódios novos", "New episode alerts"),
                    htpcText("Selecione o título da fileira de reprodução em andamento para ir até as novidades.",
                        "See how many series have new episodes and select the heading to jump to them."),
                    prefs.episodeAlerts, isTablet = true) { save(prefs.copy(episodeAlerts = it)) }
            }
        }
    }
    if (prefs.hiddenProgress.isNotEmpty() || prefs.hiddenRecommendations.isNotEmpty()) item("restore_titles") {
        SettingsSection(htpcText("Títulos ocultos", "Hidden titles"), true) {
            SettingsGroup(true) {
                if (prefs.hiddenProgress.isNotEmpty()) {
                    val restore = { save(prefs.copy(hiddenProgress = emptySet())) }
                    TextButton(restore, Modifier.tvPadAction { restore() }.nuvioFocusBorder(CircleShape)) {
                        Text(htpcText("Restaurar em andamento", "Restore continue watching") + " · " + prefs.hiddenProgress.size)
                    }
                }
                if (prefs.hiddenRecommendations.isNotEmpty()) {
                    val restore = { save(prefs.copy(hiddenRecommendations = emptySet())) }
                    TextButton(restore, Modifier.tvPadAction { restore() }.nuvioFocusBorder(CircleShape)) {
                        Text(htpcText("Restaurar recomendações", "Restore recommendations") + " · " + prefs.hiddenRecommendations.size)
                    }
                }
            }
        }
    }
    itemsIndexed(rows, key = { _, row -> "apex_layout_${row.key}" }) { index, row ->
        val name = row.displayTitle
        val visible = row.key !in prefs.hidden
        val toggled = prefs.toggle(keys, row.key)
        val card: @Composable () -> Unit = {
            SettingsGroup(true) {
                Row(Modifier.fillMaxWidth().tvChoiceRow().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val colors = MaterialTheme.nuvio.colors
                    Text("${index + 1}", Modifier.width(34.dp), color = colors.textMuted, style = MaterialTheme.typography.labelMedium)
                    Text(name, Modifier.weight(1f), color = if (visible) colors.textPrimary else colors.textMuted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                    LayoutButton(Icons.Rounded.ArrowUpward, htpcText("Subir", "Move up") + " $name", index > 0) {
                        save(prefs.move(keys, row.key, -1))
                    }
                    LayoutButton(Icons.Rounded.ArrowDownward, htpcText("Descer", "Move down") + " $name", index < rows.lastIndex) {
                        save(prefs.move(keys, row.key, 1))
                    }
                    LayoutButton(if (visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        (if (visible) htpcText("Ocultar", "Hide") else htpcText("Mostrar", "Show")) + " $name",
                        toggled != prefs) { save(toggled) }
                }
            }
        }
        if (index == 0) SettingsSection(htpcText("Ordem e visibilidade", "Order and visibility"), true, actions = {
            TextButton({ save(prefs.copy(order = emptyList(), hidden = emptySet())) },
                Modifier.tvPadAction { save(prefs.copy(order = emptyList(), hidden = emptySet())) }.nuvioFocusBorder(CircleShape)) {
                Text(htpcText("Restaurar fileiras", "Reset rows"), color = MaterialTheme.nuvio.colors.textPrimary)
            }
        }) { card() } else card()
    }
}

@Composable
private fun LayoutButton(icon: ImageVector, label: String, enabled: Boolean, action: () -> Unit) {
    IconButton(action, Modifier.tvPadAction(enabled, action).nuvioFocusBorder(CircleShape), enabled = enabled) {
        Icon(icon, label, Modifier.size(20.dp), tint = MaterialTheme.nuvio.colors.textPrimary.copy(alpha = if (enabled) .9f else .22f))
    }
}
