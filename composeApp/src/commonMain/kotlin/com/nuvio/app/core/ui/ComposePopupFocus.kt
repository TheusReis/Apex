package com.nuvio.app.core.ui

import androidx.compose.ui.focus.FocusManager
import com.nuvio.app.controller.ControllerEvent

/**
 * Tracks the [FocusManager] of the popup composition that currently owns the screen.
 *
 * Compose popups and modal sheets have their own focus owner; moving focus through the root
 * manager does nothing inside them. While a popup is visible its manager is on top of this stack
 * so the desktop key/gamepad bridge moves focus inside the popup (and Compose scrolls its lists).
 */
internal object ComposePopupFocus {
    private data class Popup(
        val manager: FocusManager,
        val capturesController: Boolean,
        val tvPad: Boolean,
        val onControllerEvent: ((ControllerEvent) -> Boolean)?,
    )
    private val managers = mutableListOf<Popup>()

    val capturesController: Boolean
        get() = synchronized(managers) { managers.lastOrNull()?.capturesController == true }

    val active: FocusManager?
        get() = synchronized(managers) { managers.lastOrNull()?.manager }

    fun handleControllerEvent(event: ControllerEvent): Boolean {
        val handler = synchronized(managers) { managers.lastOrNull()?.onControllerEvent }
        if (handler?.invoke(event) == true) return true
        return TvPad.popup?.let { TvPad.dispatch(it, event) } == true
    }

    fun push(
        manager: FocusManager,
        capturesController: Boolean = false,
        tvPad: Boolean = false,
        onControllerEvent: ((ControllerEvent) -> Boolean)? = null,
    ) {
        synchronized(managers) {
            managers.removeAll { it.manager === manager }
            managers.add(Popup(manager, capturesController, tvPad, onControllerEvent))
            TvPad.popup = manager.takeIf { tvPad }
        }
    }

    fun pop(manager: FocusManager) {
        synchronized(managers) {
            managers.removeAll { it.manager === manager }
            TvPad.popup = managers.lastOrNull()?.takeIf { it.tvPad }?.manager
        }
    }
}
