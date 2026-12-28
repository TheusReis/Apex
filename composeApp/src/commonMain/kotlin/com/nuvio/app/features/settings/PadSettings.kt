package com.nuvio.app.features.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import com.nuvio.app.controller.PadBindings
import com.nuvio.app.controller.ControllerManager
import com.nuvio.app.controller.XboxButton
import com.nuvio.app.controller.XboxButtonGlyphBadge
import com.nuvio.app.controller.XboxGlyph
import com.nuvio.app.core.ui.*

@Composable
internal fun PadSettingsRow(isTablet: Boolean, showDivider: Boolean = true) {
    if (!PadBindings.available) return
    val pt = Locale.current.language == "pt"
    fun tr(br: String, en: String) = if (pt) br else en
    var open by remember { mutableStateOf(false) }
    val title = tr("Personalizar controle", "Controller bindings")
    SettingsNavigationRow(title, tr("Botões, toque longo e cursor", "Buttons, long press and pointer"), isTablet = isTablet) { open = true }
    if (showDivider) SettingsGroupDivider(isTablet)
    if (!open) return
    DisposableEffect(Unit) {
        PadBindings.editing = true
        onDispose { PadBindings.editing = false }
    }
    var player by remember { mutableStateOf(false) }
    var hold by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<XboxButton?>(null) }
    var reset by remember { mutableStateOf(false) }
    fun label(button: XboxButton) = when (button) {
        XboxButton.X -> "□  /  X"
        XboxButton.Y -> "△  /  Y"
        XboxButton.View -> "Create  /  View"
        XboxButton.Menu -> "Options  /  Menu"
        else -> button.name.replace("S", "3").replace("B", "1").replace("T", "2") + "  /  " + button.name
    }
    fun action(target: XboxButton?): String = when (target) {
        XboxButton.X -> tr("Ações do item", "Item actions")
        XboxButton.Y -> tr("Pesquisar", "Search")
        XboxButton.LB -> if (player) tr("Voltar 10 s", "Skip back 10 s") else tr("Aba anterior", "Previous tab")
        XboxButton.RB -> if (player) tr("Avançar 10 s", "Forward 10 s") else tr("Próxima aba", "Next tab")
        XboxButton.LT -> if (player) tr("Prévia para trás", "Preview back") else tr("Página anterior", "Page up")
        XboxButton.RT -> if (player) tr("Prévia para frente", "Preview forward") else tr("Próxima página", "Page down")
        XboxButton.Menu -> tr("Abrir menu", "Open menu")
        XboxButton.View -> tr("Meu Cinema (abas do modo TV)", "My Cinema (TV tabs)")
        XboxButton.RS -> if (player) tr("Próximo episódio", "Next episode") else tr("Surpreenda-me no catálogo", "Surprise me in catalog")
        null -> tr("Sem ação", "Unassigned")
        else -> tr("Padrão", "Default")
    }
    DialogSurface(onDismissRequest = { open = false }, title = title) {
        val controllerActive by ControllerManager.isControllerActive.collectAsState()
        Row(Modifier.fillMaxWidth().tvChoiceRow(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(tr("Navegação", "Browsing"), "Player").forEachIndexed { index, section ->
                val sectionFocus = remember { FocusRequester() }
                val isPlayer = index == 1
                Chip(
                    label = section,
                    selected = player == isPlayer,
                    onClick = {
                        sectionFocus.requestFocus()
                        player = isPlayer
                    },
                    modifier = Modifier.focusRequester(sectionFocus),
                    ownTvFocus = true,
                )
            }
        }
        SettingsSwitchRow(tr("Segurar", "Long press"), tr("Após 0,6 s", "After 0.6 s"), hold, isTablet = false) { hold = it }
        LazyColumn(Modifier.weight(1f, fill = false)) {
            items(PadBindings.buttons.filter {
                if (hold) PadBindings.canHold(it) else player || it != XboxButton.Menu
            }, key = { it.name }) { button ->
                val target = PadBindings.target(player, button, hold)
                val mapped = if (target in (if (player) PadBindings.playback else PadBindings.browsing) || target == null)
                    action(target) else tr("Padrão", "Default")
                SettingsNavigationRow(label(button), mapped, isTablet = false) { picking = button }
            }
            item {
                SettingsSwitchRow(
                    tr("Cursor de emergência", "Pointer mode"),
                    tr("Segure L3 fora do player. Mova com o analógico direito. Use ✕ para clicar e ○ para sair.",
                        "Hold L3 outside playback. Move with the right stick. A clicks and B exits."),
                    PadBindings.cursorEnabled, isTablet = false, onCheckedChange = PadBindings::enableCursor,
                )
                SettingsNavigationRow(tr("Restaurar padrões", "Restore defaults"), null, isTablet = false) { reset = true }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (controllerActive) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    XboxButtonGlyphBadge(XboxGlyph.A, followController = true)
                    Text(tr("Confirmar", "Select"), style = MaterialTheme.typography.bodyMedium)
                    XboxButtonGlyphBadge(XboxGlyph.B, followController = true)
                    Text(tr("Voltar", "Back"), style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            DialogButton(tr("Fechar", "Close"), onClick = { open = false })
        }
    }
    picking?.let { button ->
        val choices = if (player) PadBindings.playback else PadBindings.browsing
        val options = (if (hold) choices else listOf(button) + choices).distinct() + listOf<XboxButton?>(null)
        SettingsChoiceDialog(
            title = label(button), options = options, selected = PadBindings.target(player, button, hold),
            label = { if (it == button && !hold && it !in choices) tr("Padrão", "Default") else action(it) },
            onSelect = { PadBindings.bind(player, button, hold, it); picking = null },
            onDismiss = { picking = null },
        )
    }
    if (reset) DialogSurface({ reset = false }, title = tr("Restaurar os dois perfis?", "Reset both profiles?")) {
        DialogButtons {
            DialogButton(tr("Cancelar", "Cancel"), onClick = { reset = false })
            DialogButton(tr("Restaurar", "Reset"), onClick = { PadBindings.reset(); reset = false })
        }
    }
}
