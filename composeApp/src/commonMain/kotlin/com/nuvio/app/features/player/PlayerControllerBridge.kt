package com.nuvio.app.features.player

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal val LocalPlayerRouteActive = staticCompositionLocalOf<() -> Boolean> { { true } }

/**
 * Commands the player understands from non-pointer input (keyboard arrows, gamepad).
 *
 * The desktop key dispatcher and the spatial focus engine both live outside the player composable,
 * so the active player registers itself here while it is on screen. Keyboard and controller input
 * then drive playback instead of moving focus around the invisible app shell behind the player.
 */
internal enum class PlayerCommand {
    SeekBack,
    SeekForward,
    VolumeUp,
    VolumeDown,
    TogglePlayback,
    ToggleChrome,
    Back,
    Subtitles,
    Audio,
    Episodes,
    Sources,
}

internal object PlayerControllerBridge {
    private data class Registration(
        val scope: CoroutineScope,
        val isActive: () -> Boolean,
        val handler: (PlayerCommand) -> Boolean,
    )

    @Volatile
    private var registration: Registration? = null

    fun register(scope: CoroutineScope, isActive: () -> Boolean, handler: (PlayerCommand) -> Boolean): () -> Unit {
        val current = Registration(scope, isActive, handler)
        registration = current
        return {
            if (registration === current) registration = null
        }
    }

    /**
     * Dispatches a command to the player. Gamepad input arrives on the polling thread, so the
     * command is always executed on the composition's dispatcher; the caller only needs to know
     * that an active player took it.
     */
    fun dispatch(command: PlayerCommand): Boolean {
        val current = registration ?: return false
        if (!current.isActive()) return false
        current.scope.launch {
            if (registration === current && current.isActive()) current.handler(command)
        }
        return true
    }
}
