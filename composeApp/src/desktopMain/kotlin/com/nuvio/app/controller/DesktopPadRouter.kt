package com.nuvio.app.controller

import com.nuvio.app.core.ui.ComposePopupFocus
import com.nuvio.app.core.ui.applyNavigationCursor
import java.awt.*
import java.awt.event.MouseEvent
import javax.swing.SwingUtilities
import javax.swing.Timer
import kotlin.math.abs
import kotlin.math.roundToInt

/** Invoked on the EDT by both XInput and SDL. Keep releases paired even across screen changes. */
internal class PadRouter(
    private val send: (ControllerEvent) -> Unit = ControllerManager::dispatchEvent,
    private val player: () -> Boolean = { ControllerManager.screenContext.value.screenType == ControllerScreenType.Player },
    private val foreground: () -> Boolean = { KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow != null },
) {
    private class Press(val tap: XboxButton?) {
        var sent: XboxButton? = null
        var timer: Timer? = null
    }
    private val down = mutableMapOf<XboxButton, Press>()
    private val pointer = PadPointer()
    val pointerActive get() = pointer.active

    fun dispatch(event: ControllerEvent) {
        if (pointer.active && (player() || !foreground())) pointer.close()
        if (event is ControllerEvent.ButtonReleased) {
            val press = down.remove(event.button) ?: return
            val pending = press.timer
            pending?.stop()
            if (pending != null && foreground()) press.start(press.tap)
            press.sent?.let { send(ControllerEvent.ButtonReleased(it)) }
            return
        }
        if (pointer.active) {
            when (event) {
                is ControllerEvent.AnalogScroll -> pointer.move(event.dx, event.dy)
                is ControllerEvent.ButtonPressed -> when (event.button) {
                    XboxButton.A -> pointer.click()
                    else -> pointer.close()
                }
                else -> pointer.close()
            }
            return
        }
        if (event !is ControllerEvent.ButtonPressed) {
            send(event)
            return
        }
        val button = event.button
        if (button in down) return
        val playback = player()
        val context = ControllerManager.screenContext.value.screenType
        val popup = ComposePopupFocus.active
        val bypass = PadBindings.editing || PlatformVirtualKeyboard.isKeyboardActive || ComposePopupFocus.active != null
        val tap = if (bypass) button else PadBindings.target(playback, button)
        val press = Press(tap)
        down[button] = press
        val cursor = !playback && !PlatformVirtualKeyboard.isKeyboardActive && button == XboxButton.LS && PadBindings.cursorEnabled
        val long = if (bypass) null else PadBindings.target(playback, button, hold = true)
        if (!cursor && long == null) {
            press.start(tap)
            return
        }
        press.timer = Timer(600) {
            press.timer = null
            if (down[button] === press && foreground() && player() == playback &&
                context == ControllerManager.screenContext.value.screenType && ComposePopupFocus.active === popup
            ) {
                if (cursor) pointer.open() else press.start(long)
            }
        }.apply { isRepeats = false; start() }
    }

    private fun Press.start(button: XboxButton?) {
        if (button == null) return
        sent = button
        send(ControllerEvent.ButtonPressed(button))
    }

    fun cancel() {
        down.values.toList().forEach { press ->
            press.timer?.stop()
            press.sent?.let { send(ControllerEvent.ButtonReleased(it)) }
        }
        down.clear()
        pointer.close()
    }
}

internal object DesktopPadRouter {
    private val router = PadRouter()
    val pointerActive get() = router.pointerActive
    fun cancel() = router.cancel()
    private val focusListener = java.beans.PropertyChangeListener { if (it.newValue == null) router.cancel() }

    fun install() {
        PadBindings.install(null) {}
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addPropertyChangeListener("activeWindow", focusListener)
    }

    fun uninstall() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removePropertyChangeListener("activeWindow", focusListener)
        router.cancel()
        PadBindings.available = false
    }

    fun dispatch(event: ControllerEvent) = router.dispatch(event)
}

/** Only move over the active Nuvio window. Click its local component, never a global mouse button. */
private class PadPointer {
    private val pointerWindow = androidx.compose.runtime.mutableStateOf<Window?>(null)
    private var window: Window?
        get() = pointerWindow.value
        set(value) { pointerWindow.value = value }
    private var robot: Robot? = null
    private var lastMove = 0L
    val active get() = window != null
    fun open() {
        val owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow ?: return
        val device = runCatching { Robot(owner.graphicsConfiguration.device) }.getOrNull() ?: return
        window = owner
        robot = device
        lastMove = System.nanoTime()
        ControllerManager.notifyControllerInput()
        applyNavigationCursor(false)
        val origin = owner.locationOnScreen
        device.mouseMove(origin.x + owner.width / 2, origin.y + owner.height / 2)
    }
    fun close() {
        if (!active) return
        window = null
        robot = null
        ControllerManager.notifyControllerInput()
        applyNavigationCursor(true)
    }
    private fun owner(): Window? {
        val w = window ?: return null
        if (w.isShowing && w.isActive) return w
        close()
        return null
    }
    fun move(dx: Float, dy: Float) {
        val w = owner() ?: return
        if (dx == 0f && dy == 0f) return
        val now = System.nanoTime()
        val distance = ((now - lastMove) / 1e9).coerceIn(.001, .035) * 1250
        lastMove = now
        val p = MouseInfo.getPointerInfo()?.location ?: return
        val origin = w.locationOnScreen
        fun delta(v: Float) = (distance * v * abs(v)).roundToInt()
        robot?.mouseMove(
            (p.x + delta(dx)).coerceIn(origin.x, origin.x + w.width - 1),
            (p.y + delta(dy)).coerceIn(origin.y, origin.y + w.height - 1),
        )
    }
    fun click() {
        val w = owner() ?: return
        val p = MouseInfo.getPointerInfo()?.location ?: return
        SwingUtilities.convertPointFromScreen(p, w)
        val target = SwingUtilities.getDeepestComponentAt(w, p.x, p.y) ?: return
        val point = SwingUtilities.convertPoint(w, p, target)
        for (id in listOf(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED)) {
            if (!target.isShowing || !w.isActive) break
            target.dispatchEvent(MouseEvent(target, id, System.currentTimeMillis(),
                if (id == MouseEvent.MOUSE_PRESSED) MouseEvent.BUTTON1_DOWN_MASK else 0,
                point.x, point.y, 1, false, MouseEvent.BUTTON1))
        }
    }
}
