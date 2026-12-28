package com.nuvio.app.controller

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Physical pad mappings only. Keyboard shortcuts and accessibility actions bypass these. */
internal object PadBindings {
    val buttons = listOf(XboxButton.X, XboxButton.Y, XboxButton.LB, XboxButton.RB, XboxButton.LT,
        XboxButton.RT, XboxButton.Menu, XboxButton.View, XboxButton.LS, XboxButton.RS)
    val playback = listOf(XboxButton.LB, XboxButton.RB, XboxButton.LT, XboxButton.RT, XboxButton.RS)
    val browsing = listOf(XboxButton.X, XboxButton.Y, XboxButton.LB, XboxButton.RB, XboxButton.LT,
        XboxButton.RT, XboxButton.Menu, XboxButton.View, XboxButton.RS)
    private var values by mutableStateOf<Map<String, String>>(emptyMap())
    private var save: (String) -> Unit = {}
    var editing by mutableStateOf(false)
    var available by mutableStateOf(false)
    val cursorEnabled get() = values["cursor"] != "off"

    fun install(encoded: String?, persist: (String) -> Unit) {
        values = encoded.orEmpty().split(';').mapNotNull {
            val parts = it.split('=')
            if (parts.size == 2) parts[0] to parts[1] else null
        }.toMap()
        save = persist
        available = true
    }

    private fun update(next: Map<String, String>) {
        save(next.entries.joinToString(";") { it.key + "=" + it.value })
        values = next
    }

    fun reset() = update(emptyMap())
    fun enableCursor(enabled: Boolean) = update(if (enabled) values - "cursor" else values + ("cursor" to "off"))
    fun canHold(button: XboxButton) = button in buttons && button !in listOf(XboxButton.LT, XboxButton.RT, XboxButton.LS)
    private fun key(player: Boolean, physical: XboxButton, hold: Boolean) =
        (if (player) "player." else "app.") + physical.name + (if (hold) ".hold" else ".tap")

    fun target(player: Boolean, physical: XboxButton, hold: Boolean = false): XboxButton? {
        val default = if (hold) null else physical
        if (physical !in buttons || (hold && !canHold(physical))) return default
        val name = values[key(player, physical, hold)] ?: return default
        if (name == "off") return null
        return (if (player) playback else browsing).firstOrNull { it.name == name } ?: default
    }

    fun bind(player: Boolean, physical: XboxButton, hold: Boolean, target: XboxButton?) {
        require(physical in buttons && (!hold || canHold(physical)))
        require(target == null || target in (if (player) playback else browsing) || (!hold && target == physical))
        val k = key(player, physical, hold)
        update(if (target == (if (hold) null else physical)) values - k else values + (k to (target?.name ?: "off")))
    }
}
