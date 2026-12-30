package com.apex.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.apex.app.controller.ControllerFocusEngine
import com.apex.app.controller.ControllerDirection
import com.apex.app.controller.ControllerEvent
import com.apex.app.controller.ControllerManager
import com.apex.app.controller.XboxButton
import com.apex.app.core.ui.ApexTheme
import com.apex.app.features.profiles.PinEntryDialog
import com.apex.app.features.profiles.PinVerifyResult
import com.apex.app.features.profiles.ApexProfile
import com.apex.app.features.profiles.TvProfilePicker
import org.junit.After
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertEquals

class ProfilePinControllerTest {
    @get:Rule
    val compose = createComposeRule()

    @After
    fun resetControllerState() {
        ControllerManager.forceDeactivateController()
        ControllerFocusEngine.deferNavigationToCompose = false
    }

    @Test
    fun gamepadCanSelectDigitsDeleteAndSubmitPin() {
        var submittedPin: String? = null
        compose.setContent {
            ApexTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) { PinEntryDialog(
                    profileName = "Test profile",
                    onVerify = {
                        submittedPin = it
                        PinVerifyResult(unlocked = true)
                    },
                    onDismiss = {},
                ) }
            }
        }

        press(XboxButton.A) // 5
        move(ControllerDirection.Right)
        press(XboxButton.A) // 6
        press(XboxButton.X) // Delete 6.
        move(ControllerDirection.Down)
        press(XboxButton.A) // 9
        move(ControllerDirection.Down)
        move(ControllerDirection.Left)
        press(XboxButton.A) // 0
        move(ControllerDirection.Up)
        press(XboxButton.A) // 8

        compose.runOnIdle { assertEquals("5908", submittedPin) }
    }

    @Test
    fun tvPickerFocusesFirstProfileAndKeepsAddAndManageAvailable() {
        val profiles = listOf(ApexProfile(name = "Matheus"), ApexProfile(profileIndex = 2, name = "Clara", pinEnabled = true))
        var selected: Int? = null
        var adds = 0
        var manages = 0
        ControllerManager.notifyControllerInput()
        ControllerFocusEngine.deferNavigationToCompose = true
        compose.setContent {
            CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}) {
                ApexTheme {
                    TvProfilePicker(profiles, editMode = false, enabled = true, pinVisible = false,
                        onProfileClick = { selected = it.profileIndex }, onAdd = { adds++ },
                        onManage = { manages++ }, onBack = null)
                }
            }
        }

        compose.onNodeWithTag("tv_picker_profile_1").assertIsDisplayed()
        compose.waitUntil(3_000) {
            compose.onAllNodes(hasTestTag("tv_picker_profile_1") and isFocused()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("tv_picker_profile_1").assertIsFocused()
        press(XboxButton.A)
        compose.runOnIdle { assertEquals(1, selected) }
        compose.onNodeWithText("Clara").performClick()
        compose.onNodeWithTag("tv_picker_add").performClick()
        press(XboxButton.X)
        compose.runOnIdle {
            assertEquals(2, selected)
            assertEquals(1, adds)
            assertEquals(1, manages)
        }
    }

    private fun press(button: XboxButton) {
        compose.runOnIdle { ControllerManager.dispatchEvent(ControllerEvent.ButtonPressed(button)) }
    }

    private fun move(direction: ControllerDirection) {
        compose.runOnIdle { ControllerManager.dispatchEvent(ControllerEvent.Navigate(direction)) }
    }
}
