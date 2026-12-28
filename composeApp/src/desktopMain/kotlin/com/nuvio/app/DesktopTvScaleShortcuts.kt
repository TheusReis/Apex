package com.nuvio.app

import java.awt.KeyboardFocusManager
import java.awt.KeyEventDispatcher
import java.awt.Window
import java.awt.event.KeyEvent

internal fun KeyEvent.tvScaleDelta(): Int? {
    if (id != KeyEvent.KEY_PRESSED || !isControlDown || isAltDown || isMetaDown) return null
    return when (keyCode) {
        KeyEvent.VK_EQUALS, KeyEvent.VK_PLUS, KeyEvent.VK_ADD -> 1
        KeyEvent.VK_MINUS, KeyEvent.VK_SUBTRACT -> -1
        else -> when (keyChar) {
            '+' -> 1
            '-' -> -1
            else -> null
        }
    }
}

internal fun installTvScaleShortcuts(window: Window, adjust: (Int) -> Unit): () -> Unit {
    val focusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
    val dispatcher = KeyEventDispatcher { event ->
        val delta = event.tvScaleDelta() ?: return@KeyEventDispatcher false
        if (generateSequence(focusManager.activeWindow) { it.owner }.none { it === window }) {
            return@KeyEventDispatcher false
        }
        adjust(delta)
        true
    }
    focusManager.addKeyEventDispatcher(dispatcher)
    return { focusManager.removeKeyEventDispatcher(dispatcher) }
}
