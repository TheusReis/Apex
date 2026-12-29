package com.nuvio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.ui.NuvioTheme
import org.junit.Rule
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.*

class SocialFeed80Test {
    @get:Rule val compose = createComposeRule()

    @Test fun datesUseTheFeedDayEvenOnAnEnglishSystem() {
        assertEquals("29 de dez. de 2026", socialDate("2026-12-29T00:15:00Z"))
        assertEquals("1 de jan. de 2027", socialDate("2027-01-01"))
        assertNull(socialDate("2026-02-30"))
        assertNull(socialDate(""))
    }

    @Test fun expandedListAndPresenceUseBrazilianNamesAndKeepMediaIds() {
        val friend = SocialPerson("bia", "Bia", "")
        val names = listOf("O último trem para o litoral", "A estação", "O caminho de volta",
            "A cidade das nuvens", "Além do rio", "O farol", "Um dia de verão", "O horizonte")
        val movies = names.indices.map {
            SocialEvent("bia", "2026-12-29", "Lista", "Movie $it", "tt${100 + it}", "movie")
        }
        val show = SocialEvent("bia", "2026-12-28", "Assistiu", "The Island", "tmdb:52", "series", "T1 E1")
        val catalog: @Composable (String, String, String) -> String = { id, type, fallback ->
            when {
                id == "tmdb:52" && type == "series" -> "A ilha"
                type == "movie" -> names[id.removePrefix("tt").toInt() - 100]
                else -> fallback
            }
        }
        var opened = ""
        compose.setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalSocialTitle provides catalog) {
                    Box(Modifier.size(1140.dp, 780.dp).testTag("feed80")) {
                        SocialBoard(true, "", "", false, listOf(friend), groupedFeed(movies + show), emptyList(),
                            mapOf("bia" to friend), false, "", rememberLazyListState(),
                            {}, {}, {}, {}, null, null, {}, { type, id, title -> opened = "$type/$id/$title" },
                            apexWatching = mapOf("bia" to SocialPlayback("The Island · T2 E5", true, "tmdb:52", true)))
                    }
                }
            }
        }
        val header = compose.onNodeWithText("Bia adicionou 8 títulos à lista")
        header.assertIsDisplayed()
        compose.onNodeWithText("A ilha · T2 E5").assertIsDisplayed()
        compose.onNodeWithText("A ilha").assertIsDisplayed()
        compose.onNodeWithText("29 de dez. de 2026").assertIsDisplayed()
        compose.onNodeWithText(names.first()).assertDoesNotExist()
        header.performClick()
        names.forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        ImageIO.write(compose.onNodeWithTag("feed80").captureToImage().toAwtImage(), "png", File("build/feed80.png"))
        names.forEachIndexed { i, name ->
            compose.onNodeWithText(name).performClick()
            assertEquals("movie/tt${100 + i}/$name", opened)
        }
        header.performClick()
        compose.onNodeWithText(names.last()).assertDoesNotExist()
    }

    @Test fun missingTranslationAndNonMediaKeepTheirOriginalNames() {
        val empty: @Composable (String, String, String) -> String = { _, _, _ -> "" }
        compose.setContent {
            CompositionLocalProvider(LocalSocialTitle provides empty) {
                val film = SocialEvent("bia", "", "Lista", "Original", "tt123", "movie")
                androidx.compose.material3.Text(film.displayTitle() + " / " +
                    film.copy(type = "medal", name = "Ouro").displayTitle() + " / " +
                    SocialPlayback("Original · T1 E3", false, "tt123", true).localized().title)
            }
        }
        compose.onNodeWithText("Original / Ouro / Original · T1 E3").assertExists()
    }
}
