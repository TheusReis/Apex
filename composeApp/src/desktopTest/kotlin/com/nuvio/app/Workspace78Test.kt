package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nuvio.app.core.network.NetworkCondition
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.library.*
import com.nuvio.app.features.search.*
import com.nuvio.app.features.watchprogress.*
import java.awt.Color
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.math.*

@OptIn(ExperimentalTestApi::class, coil3.annotation.DelicateCoilApi::class)
class Workspace78Test {
    // Offline mock artwork for the same Compose grids used during playback browsing.
    private fun cover(i: Int): String {
        val file = File("build/mock78/cover$i.png").absoluteFile
        file.parentFile.mkdirs()
        val image = BufferedImage(340, 500, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        val hue = listOf(.06f, .53f, .63f, .96f, .41f, .1f, .73f, .55f)[i % 8]
        fun tone(h: Float, s: Float, b: Float) = Color.getHSBColor(h, s, b)
        g.paint = GradientPaint(0f, 0f, tone(hue + .04f,.74f,.24f), 115f, 360f, tone(hue,.6f,.96f))
        g.fillRect(0,0,340,500)
        g.color = Color(255,242,204,218)
        val radius = 38 + i * 37 % 69
        val x = 98 + i * 97 % 153
        val y = 126 + i * 53 % 125
        g.fillOval(x-radius,y-radius,2*radius,2*radius)
        for (j in 0..5) {
            g.color = tone(hue+.035f*j,.54f,.65f-.106f*j)
            for (a in 0..339) {
                val top = 239 + j*39 + (38*sin(a*.014 + i+j*3.7) + 13*cos(a*.035+i*j)).toInt()
                g.drawLine(a,top,a,500)
            }
        }
        g.dispose()
        ImageIO.write(image, "png", file)
        return file.toURI().toASCIIString()
    }

    @Test fun discovery() = preview(false)
    @Test fun myList() = preview(true)

    private fun preview(library: Boolean) = runDesktopComposeUiTest(width = 1200, height = 720) {
        val titles = listOf("Horizonte", "Mar Aberto", "Órbita", "Além da Serra", "A Travessia", "Sol de Inverno",
            "Outro Mundo", "O Farol", "Deserto", "Noite Azul", "A Montanha", "Estação Norte", "Amanhã", "A Ilha")
        val saved = titles.mapIndexed { i, name ->
            val item = LibraryItem("demo$i", "movie", name, poster = cover(i), releaseInfo = "2024",
                genres = listOf("Drama"), imdbRating = "8.0", savedAtEpochMs = 100L-i)
            val resume = if (i == 1 || i == 4) WatchProgressEntry("movie", item.id, "movie", item.id, name,
                lastPositionMs = i * 1200000L, durationMs = 6300000L, lastUpdatedEpochMs = 12).toContinueWatchingItem() else null
            SavedCard(item, if (resume == null) SavedStatus.Planned else SavedStatus.InProgress, 0L, resume, false)
        }
        val search = DockSearchState(mutableStateOf(""))
        val catalog = DiscoverCatalogOption("demo", "Demo", "", "movie", "top", "Populares", listOf("Drama", "Aventura"))
        val previous = coil3.SingletonImageLoader.get(coil3.PlatformContext.INSTANCE)
        val images = saved.associate { it.item.poster!! to File(java.net.URI(it.item.poster!!)).readBytes() }
        val loader = coil3.ImageLoader.Builder(coil3.PlatformContext.INSTANCE).components {
            add(coil3.intercept.Interceptor { chain ->
                val bytes = images[chain.request.data.toString()] ?: byteArrayOf()
                chain.withRequest(chain.request.newBuilder().data(bytes).build()).proceed()
            })
        }.build()
        try {
        coil3.SingletonImageLoader.setUnsafe(loader)
        setContent {
            NuvioTheme {
                CompositionLocalProvider(LocalDesktopTvMode provides DesktopTvMode(true) {}, LocalApexBrand provides true) {
                    Box(Modifier.fillMaxSize().background(ProfileBackground)) {
                        if (library) {
                            val rows = SmartLibraryRows(saved, listOf(SavedCollection("Família")), false, false,
                                7, "", emptySet(), emptySet(), {}, {}, {}) {}
                            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                item {
                                    Column(Modifier.padding(horizontal = 16.dp).padding(top = HtpcChromeHeight)) {
                                        Text(htpcText("Biblioteca", "Library"), Modifier.padding(bottom = 6.dp),
                                            color = ProfileWhite, style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.SemiBold)
                                        LibrarySourceSwitch(LibraryViewMode.Smart, false, true, true, true, {})
                                    }
                                }
                                rows()
                            }
                        } else {
                            TvSearchWorkspace("", rememberLazyListState(), SearchUiState(),
                                DiscoverUiState(listOf("movie", "series"), "movie", listOf(catalog), catalog.key, items = saved.map { it.item.toMetaPreview() }), false, false,
                                NetworkCondition.Unknown, emptySet(), emptySet(), null, {}, {}, {}, null,
                                topChromePadding = HtpcChromeHeight, recent = listOf("Horizonte", "O Farol"))
                        }
                        TvModernSidebar(if (library) HtpcTab.Library else HtpcTab.Search, {}, preview = false,
                            dockSearch = search, collapseAfterMillis = 60_000)
                    }
                }
            }
        }
        waitForIdle()
        val screen = if (library) "minha-lista" else "pesquisa"
        fun capture(name: String) {
            waitForIdle()
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File("build/$name.png"))
        }
        waitUntil(timeoutMillis = 8000L) {
            val image = onRoot().captureToImage().toAwtImage()
            val pixel = Color(image.getRGB(80, 302))
            pixel.red > 50 && pixel.red > pixel.blue
        }
        capture(screen)
        onNode(hasText("Filtros") or hasText("Filters")).performClick()
        capture("$screen-filtros")
        } finally {
            coil3.SingletonImageLoader.setUnsafe(previous)
            loader.shutdown()
        }
    }
}
