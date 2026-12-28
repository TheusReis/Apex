package com.nuvio.app.controller

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.nuvio.app.DesktopTvMode
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.party.CodeField
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertEquals

class DesktopVirtualKeyboardTest {
    @get:Rule
    val compose = createComposeRule()

    private val rows = listOf(10, 10, 9, 10, 7)

    @Test
    fun controllerCanTypeEditAndDismissWithoutMovingFocusOffTheField() {
        compose.setContent {
            DesktopVirtualKeyboardHost {
                var value by remember { mutableStateOf("") }
                BasicTextField(value, { value = it }, Modifier.testTag("tv-editor"))
            }
        }
        val editor = compose.onNodeWithTag("tv-editor")
        editor.performClick()
        compose.runOnIdle {
            assertTrue(PlatformVirtualKeyboard.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A)))
            assertTrue(PlatformVirtualKeyboard.isKeyboardActive)
            PlatformVirtualKeyboard.handleEvent(ControllerEvent.ButtonPressed(XboxButton.A))
        }
        editor.assertTextEquals("q")
        compose.runOnIdle {
            PlatformVirtualKeyboard.handleEvent(ControllerEvent.ButtonPressed(XboxButton.X))
        }
        editor.assertTextEquals("")
        compose.runOnIdle {
            PlatformVirtualKeyboard.handleEvent(ControllerEvent.ButtonPressed(XboxButton.B))
            assertFalse(PlatformVirtualKeyboard.isKeyboardActive)
        }
    }

    @Test
    fun partyInviteCodeCanBeTypedCorrectedAndSubmittedWithAController() {
        val code = mutableStateOf("")
        var submitted: String? = null
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                    DesktopVirtualKeyboardHost {
                        val focus = remember { FocusRequester() }
                        LaunchedEffect(Unit) { focus.requestFocus() }
                        CodeField(code.value, { code.value = it }, { submitted = code.value }, focus, enabled = true)
                    }
                }
            }
        }

        fun press(button: XboxButton) = compose.runOnIdle {
            assertTrue(PlatformVirtualKeyboard.handleEvent(ControllerEvent.ButtonPressed(button)))
        }
        fun move(direction: ControllerDirection, steps: Int = 1) = compose.runOnIdle {
            repeat(steps) { assertTrue(PlatformVirtualKeyboard.handleEvent(ControllerEvent.Navigate(direction))) }
        }

        press(XboxButton.A)
        move(ControllerDirection.Down)
        compose.onNodeWithText("Space").assertExists()
        javax.imageio.ImageIO.write(compose.onAllNodes(isRoot())[1].captureToImage().toAwtImage(), "png", java.io.File("build/keyboard87.png"))
        press(XboxButton.A) // A
        move(ControllerDirection.Down)
        move(ControllerDirection.Right, 4)
        press(XboxButton.A) // B
        move(ControllerDirection.Left, 2)
        press(XboxButton.A) // C
        move(ControllerDirection.Up, 3)
        move(ControllerDirection.Left)
        press(XboxButton.A) // 2
        move(ControllerDirection.Right)
        press(XboxButton.A) // 3
        move(ControllerDirection.Right, 4)
        press(XboxButton.A) // 7
        press(XboxButton.X)
        move(ControllerDirection.Left, 3)
        press(XboxButton.A) // 4
        compose.runOnIdle { assertEquals("ABC234", code.value) }
        move(ControllerDirection.Down, 4)
        move(ControllerDirection.Right, 3)
        press(XboxButton.A) // Done
        compose.runOnIdle {
            assertEquals("ABC234", submitted)
            assertFalse(PlatformVirtualKeyboard.isKeyboardActive)
        }
    }

    @Test
    fun movingToAShorterRowKeepsFocusOnARealKey() {
        assertEquals(4 to 6, moveTvKeyboardFocus(3, 9, rows, ControllerDirection.Down))
        assertEquals(2 to 8, moveTvKeyboardFocus(3, 9, rows, ControllerDirection.Up))
    }

    @Test
    fun navigationStopsAtKeyboardEdges() {
        assertEquals(0 to 0, moveTvKeyboardFocus(0, 0, rows, ControllerDirection.Up))
        assertEquals(1 to 0, moveTvKeyboardFocus(1, 0, rows, ControllerDirection.Left))
        assertEquals(4 to 6, moveTvKeyboardFocus(4, 6, rows, ControllerDirection.Right))
        assertEquals(4 to 6, moveTvKeyboardFocus(4, 6, rows, ControllerDirection.Down))
    }
}
