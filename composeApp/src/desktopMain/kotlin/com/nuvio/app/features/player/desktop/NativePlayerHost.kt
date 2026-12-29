package com.nuvio.app.features.player.desktop

import java.awt.Canvas
import java.awt.Color
import java.awt.Cursor
import java.awt.Graphics
import java.awt.Point
import java.awt.Toolkit
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.MouseEvent
import java.awt.event.MouseMotionAdapter
import java.awt.image.BufferedImage

internal class NativePlayerHost : Canvas() {
    var onPeerReady: (() -> Unit)? = null
    var onDisplayableChanged: ((Boolean) -> Unit)? = null
    var onFirstPaint: (() -> Unit)? = null
    var onFirstFullSizePaint: (() -> Unit)? = null
    var onCursorActivity: (() -> Unit)? = null
    private var firstPaintNotified = false
    private var firstFullSizePaintNotified = false
    private val cursorIdleTimer = javax.swing.Timer(1800) { setCursorVisible(false) }.apply {
        isRepeats = false
    }
    private var cursorVisible = true

    private companion object {
        val hiddenCursor: Cursor by lazy {
            val image = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
            Toolkit.getDefaultToolkit().createCustomCursor(image, Point(0, 0), "nuvio-hidden-cursor")
        }
    }

    init {
        background = Color.BLACK
        ignoreRepaint = false
        addMouseMotionListener(object : MouseMotionAdapter() {
            override fun mouseMoved(event: MouseEvent) {
                if (!com.nuvio.app.controller.ControllerManager.isNavigationActive.value) noteCursorActivity()
            }

            override fun mouseDragged(event: MouseEvent) {
                noteCursorActivity()
            }
        })
        // XWayland can omit an expose-driven paint during the initial layout.
        if (DesktopHostOs.current == DesktopHostOs.LINUX) {
            addComponentListener(object : ComponentAdapter() {
                override fun componentResized(event: ComponentEvent) {
                    repaint()
                    notifyFirstPaints()
                }

                override fun componentShown(event: ComponentEvent) {
                    repaint()
                    notifyFirstPaints()
                }
            })
        }
        if (DesktopHostOs.current == DesktopHostOs.WINDOWS) {
            // The heavyweight peer can be laid out without a paint during a Compose screen change.
            // A visible peer with usable bounds is enough for mpv to create its child window.
            addComponentListener(object : ComponentAdapter() {
                override fun componentResized(event: ComponentEvent) = notifyWindowsHostReady()
            })
            addHierarchyListener { notifyWindowsHostReady() }
        }
    }

    fun notifyWindowsHostReady() {
        if (DesktopHostOs.current == DesktopHostOs.WINDOWS && isDisplayable && isShowing &&
            width > 1 && height > 1 && onFirstFullSizePaint != null
        ) {
            notifyFirstPaints()
        }
    }

    private fun notifyFirstPaints() {
        if (!firstPaintNotified) {
            firstPaintNotified = true
            onFirstPaint?.invoke()
        }
        if (!firstFullSizePaintNotified && width > 1 && height > 1 && onFirstFullSizePaint != null) {
            firstFullSizePaintNotified = true
            onFirstFullSizePaint?.invoke()
        }
    }

    fun setControlsVisible(visible: Boolean) {
        if (!visible) setCursorVisible(false)
    }

    fun noteCursorActivity() {
        if (com.nuvio.app.controller.ControllerManager.cursorHidden.value) return
        setCursorVisible(true)
        cursorIdleTimer.restart()
        onCursorActivity?.invoke()
    }

    fun resetCursorVisibility() {
        cursorIdleTimer.stop()
        setCursorVisible(!com.nuvio.app.controller.ControllerManager.cursorHidden.value)
    }

    private fun setCursorVisible(visible: Boolean) {
        if (cursorVisible == visible) return
        cursorVisible = visible
        cursor = if (visible) Cursor.getDefaultCursor() else hiddenCursor
    }

    override fun update(graphics: Graphics) {
        paint(graphics)
    }

    override fun paint(graphics: Graphics) {
        graphics.color = Color.BLACK
        graphics.fillRect(0, 0, width, height)
        notifyFirstPaints()
    }

    override fun addNotify() {
        setCursorVisible(false)
        super.addNotify()
        onDisplayableChanged?.invoke(true)
        repaint()
        onPeerReady?.invoke()
    }

    override fun removeNotify() {
        onDisplayableChanged?.invoke(false)
        firstPaintNotified = false
        firstFullSizePaintNotified = false
        onPeerReady = null
        resetCursorVisibility()
        super.removeNotify()
    }
}
