package com.nuvio.app.features.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nuvio.app.ProfileAction
import com.nuvio.app.ProfileActionBackground
import com.nuvio.app.ProfileCardSurface
import com.nuvio.app.ProfileMuted
import com.nuvio.app.ProfileWhite
import com.nuvio.app.htpcText
import com.nuvio.app.features.search.searchKey

@Composable
internal fun CollectionEditor(
    original: SavedCollection, lists: List<SavedCollection>, cards: Map<String, SavedCard>,
    dismiss: () -> Unit, submit: (SavedCollection?) -> Unit,
) {
    var draft by remember(original) { mutableStateOf(original) }
    var deleting by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val name = draft.name.trim()
    val duplicate = lists.any { it != original && it.name.equals(name, true) }
    val selected = remember(draft.keys) { draft.keys.toSet() }
    val rows = remember(cards, selected, query, draft.keys) {
        val term = searchKey(query)
        (draft.resolve(cards) + cards.values.filterNot { it.key in selected })
            .filter { term.isEmpty() || term in searchKey(it.item.name) }
    }
    AlertDialog(
        containerColor = ProfileCardSurface,
        titleContentColor = ProfileWhite,
        onDismissRequest = dismiss,
        title = { Text(when {
            deleting -> htpcText("Excluir a lista local?", "Delete local list?")
            original in lists -> htpcText("Editar lista local", "Edit local list")
            else -> htpcText("Nova lista local", "New local list")
        }) },
        text = {
            if (deleting) Text(htpcText("Os títulos continuam salvos na biblioteca.", "Titles stay in your library."), color = ProfileMuted)
            else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(draft.name, { draft = draft.copy(name = it.take(48)) }, Modifier.fillMaxWidth(),
                    label = { Text(htpcText("Nome", "Name")) }, singleLine = true, isError = duplicate)
                if (duplicate) Text(htpcText("Esse nome já está em uso.", "That name is already in use."), color = MaterialTheme.colorScheme.error)
                Text(htpcText("Selecione os salvos. O primeiro pôster será a capa.", "Select saved titles. The first poster is the cover."),
                    color = ProfileMuted, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                    placeholder = { Text(htpcText("Buscar nos salvos", "Search saved titles")) }, singleLine = true)
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
                    items(rows, key = { it.key }) { card ->
                        val index = draft.keys.indexOf(card.key)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            ProfileAction("local_toggle_${card.key}", card.item.name +
                                (libraryReleaseYear(card.item)?.let { " ($it)" } ?: ""), Modifier.weight(1f),
                                icon = if (index >= 0) Icons.Rounded.CheckCircle else Icons.Rounded.Add,
                                background = if (index >= 0) ProfileActionBackground.Subtle else ProfileActionBackground.Clear) {
                                draft = draft.toggle(card.key)
                            }
                            if (index >= 0) {
                                ProfileAction("local_up_${card.key}", htpcText("Subir", "Move up") + " " + card.item.name,
                                    icon = Icons.Rounded.ArrowUpward, iconOnly = true, enabled = index > 0) {
                                    draft = draft.move(card.key, -1)
                                }
                                ProfileAction("local_down_${card.key}", htpcText("Descer", "Move down") + " " + card.item.name,
                                    icon = Icons.Rounded.ArrowDownward, iconOnly = true, enabled = index < draft.keys.lastIndex) {
                                    draft = draft.move(card.key, 1)
                                }
                            }
                        }
                    }
                    if (rows.isEmpty()) item { Text(htpcText("Nenhum título encontrado.", "No matching titles."), color = ProfileMuted) }
                }
            }
        },
        confirmButton = {
            if (deleting) TextButton(onClick = { submit(null) }) {
                Text(htpcText("Excluir", "Delete"), color = MaterialTheme.colorScheme.error)
            } else ProfileAction("local_save", htpcText("Salvar", "Save"), enabled = name.isNotEmpty() && !duplicate,
                background = ProfileActionBackground.Primary) { submit(draft.copy(name = name)) }
        },
        dismissButton = {
            Row {
                if (!deleting && original in lists) TextButton(onClick = { deleting = true }) {
                    Text(htpcText("Excluir", "Delete"), color = MaterialTheme.colorScheme.error)
                }
                ProfileAction("local_cancel", htpcText("Cancelar", "Cancel")) { if (deleting) deleting = false else dismiss() }
            }
        },
    )
}
