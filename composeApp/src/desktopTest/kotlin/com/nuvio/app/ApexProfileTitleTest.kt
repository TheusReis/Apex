package com.nuvio.app

import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextLayoutResult
import com.nuvio.app.features.profiles.NuvioProfile
import com.nuvio.app.features.profiles.TvProfilePicker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@OptIn(ExperimentalTestApi::class, coil3.annotation.DelicateCoilApi::class)
class ApexProfileTitleTest {
    // AppEnvironment installs its own factory, even when another UI test already loaded an image.
    private lateinit var previousLoader: coil3.ImageLoader

    @kotlin.test.BeforeTest fun isolateLoader() {
        previousLoader = coil3.SingletonImageLoader.get(coil3.PlatformContext.INSTANCE)
        coil3.SingletonImageLoader.reset()
    }

    @kotlin.test.AfterTest fun restoreLoader() {
        coil3.SingletonImageLoader.setUnsafe(previousLoader)
    }

    @Test
    fun titleFitsBeforeAndAfterCreatingFirstProfile() = runDesktopComposeUiTest(width = 1600, height = 900) {
        var profiles by mutableStateOf(emptyList<NuvioProfile>())
        setContent {
            CompositionLocalProvider(
                LocalDesktopTvMode provides DesktopTvMode(true) {},
                LocalApexBrand provides true,
            ) {
                AppEnvironment {
                    TvProfilePicker(
                        profiles = profiles, editMode = false, enabled = true, pinVisible = false,
                        onProfileClick = {}, onAdd = {}, onManage = {}, onBack = null,
                    )
                }
            }
        }
        fun assertTitleFits() {
            waitForIdle()
            val layouts = mutableListOf<TextLayoutResult>()
            onNode(hasText("Quem está assistindo?") or hasText("Who’s watching?"))
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val title = layouts.single()
            assertEquals(1, title.lineCount)
            assertFalse(title.isLineEllipsized(0))
            assertEquals(title.layoutInput.text.length, title.getLineEnd(0))
            val available = title.layoutInput.constraints.maxWidth
            kotlin.test.assertTrue(title.getLineRight(0) <= available, "Line ends at ${title.getLineRight(0)} of $available px")
        }
        assertTitleFits()
        runOnIdle { profiles = listOf(NuvioProfile(name = "Lucas")) }
        assertTitleFits()
    }
}


