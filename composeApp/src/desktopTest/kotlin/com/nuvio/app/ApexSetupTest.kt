package com.nuvio.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.tmdb.TmdbService
import kotlinx.coroutines.runBlocking
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.getString
import org.junit.Rule
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ApexSetupTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun guestCanSkipBothServicesAndGoBack() {
        var finished = false
        compose.setContent {
            CompositionLocalProvider(LocalApexBrand provides true) {
                NuvioTheme { ApexSetupScreen(guest = true) { finished = true } }
            }
        }
        fun click(label: org.jetbrains.compose.resources.StringResource) {
            compose.onNodeWithText(runBlocking { getString(label) }).performScrollTo().performClick()
            compose.waitForIdle()
        }
        click(Res.string.apex_later)
        val field = runBlocking { getString(Res.string.apex_key) }
        compose.onNodeWithText(field).assertDoesNotExist()
        click(Res.string.settings_tmdb_personal_api_key)
        compose.onNodeWithText(field).assertExists()
        click(Res.string.apex_back)
        assertFalse(finished)
        click(Res.string.apex_later)
        click(Res.string.apex_skip)
        assertTrue(finished)
    }

    @Test
    fun validatesConfigurationBeforeAcceptingKey() = runBlocking {
        val key = "a".repeat(32)
        var sent = false
        assertFalse(TmdbService.validateApiKey("invalid") { sent = true; "{}" })
        assertFalse(sent)
        assertFalse(TmdbService.validateApiKey(key) { error("Offline") })
        assertFalse(TmdbService.validateApiKey(key) { """{"success":false}""" })
        assertTrue(TmdbService.validateApiKey(key) {
            check(it == "https://api.themoviedb.org/3/configuration?api_key=$key")
            """{"images":{}}"""
        })
    }
}
