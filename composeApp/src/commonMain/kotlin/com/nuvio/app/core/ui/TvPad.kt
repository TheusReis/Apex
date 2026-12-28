package com.nuvio.app.core.ui

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.*
import androidx.compose.ui.platform.LocalFocusManager
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.controller.*
import com.nuvio.app.controller.audio.ControllerSoundPlayer

/** Each popup owns a separate Compose focus manager, even above another popup. */
internal object TvPad {
    var settings: FocusManager? = null
    var sliderOwner: FocusManager? = null
    val actions = mutableMapOf<FocusManager, () -> Unit>()
    var popup by mutableStateOf<FocusManager?>(null)

    fun dispatch(manager: FocusManager, event: ControllerEvent): Boolean {
        if (PlatformVirtualKeyboard.isKeyboardActive) return false
        if (event is ControllerEvent.Navigate) {
            val direction = when (event.direction) {
                ControllerDirection.Up -> FocusDirection.Up
                ControllerDirection.Down -> FocusDirection.Down
                ControllerDirection.Left -> FocusDirection.Left
                ControllerDirection.Right -> FocusDirection.Right
            }
            val slider = ControllerFocusEngine.adjustSettingsSlider
            if (slider != null && manager === sliderOwner &&
                (direction == FocusDirection.Left || direction == FocusDirection.Right)
            ) {
                slider(if (direction == FocusDirection.Right) 1 else -1)
            } else if (manager.moveFocus(direction)) {
                ControllerSoundPlayer.playNavigate()
            } else if (manager === settings && !FocusPresence.hasAnyFocus && actions[manager] == null &&
                sliderOwner == null && !ControllerFocusEngine.hasInteractiveContent
            ) {
                manager.moveFocus(FocusDirection.Next)
            }
            return true
        }
        if (event is ControllerEvent.ButtonPressed && event.button == XboxButton.A) {
            val activate = actions[manager] ?: return false
            activate()
            ControllerSoundPlayer.playSelect()
            return true
        }
        return false
    }
}

@Composable
internal fun Modifier.tvPadAction(enabled: Boolean = true, onSelect: () -> Unit): Modifier {
    if (LocalDesktopTvMode.current?.enabled != true) return this
    val manager = LocalFocusManager.current
    val latest by rememberUpdatedState(onSelect)
    val available by rememberUpdatedState(enabled)
    val action = remember(manager) { { if (available) latest() } }
    fun release() {
        if (TvPad.actions[manager] === action) TvPad.actions.remove(manager)
    }
    DisposableEffect(manager) { onDispose { release() } }
    return onFocusChanged {
        if (it.isFocused) TvPad.actions[manager] = action else release()
    }
}
