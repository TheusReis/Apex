package com.nuvio.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import com.nuvio.app.core.storage.DesktopCache
import com.nuvio.app.core.ui.NuvioTheme
import com.nuvio.app.features.plugins.configureDesktopQuickJsLibrary
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.library.*
import com.nuvio.app.features.search.*
import com.nuvio.app.features.player.desktop.DesktopWindowGeometry
import com.nuvio.app.features.player.desktop.DesktopWindowModeStorage
import com.nuvio.app.features.details.DetailPreview
import com.nuvio.app.features.details.MetaDetailsRepository
import java.lang.management.ManagementFactory
import java.net.URL
import java.nio.file.Files
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import kotlin.random.Random

/** Manual, offline comparison. Run via scripts/apex-benchmark.gradle with an isolated profile. */
internal object ApexBenchmark {
    @Volatile private var sink: Any? = null

    @JvmStatic fun main(args: Array<String>) {
        require(System.getProperty("apex.benchmark") == "isolated")
        if (args.firstOrNull() == "launch") {
            measureLaunch(args.getOrNull(1) == "eager")
            return
        }
        measure("navigation-misses") {
            repeat(100) { check(MetaDetailsRepository.peek("movie", "missing-$it") == null) }
        }
        val folder = Files.createTempDirectory("apex-preview-")
        try {
            val store = DesktopPreviewStore(folder)
            val preview = DetailPreview("Exemplo", null, "Resumo", "2026", "103 min", "8")
            repeat(160) { store.persist("movie:$it", preview) }
            var next = 160
            measure("preview-write") { store.persist("movie:${next++}", preview) }
        } finally {
            Files.newDirectoryStream(folder).use { paths -> paths.forEach { Files.delete(it) } }
            Files.delete(folder)
        }
        MetadataHeapSample.run()
        val random = Random(77)
        val titles = List(3000) { i ->
            MetaPreview("tt$i", "movie", "A viagem de verão número $i",
                releaseInfo = if (i % 7 == 0) null else "(${random.nextInt(1960, 2027)})",
                imdbRating = "${random.nextInt(1,10)},${random.nextInt(10)}",
                originalTitle = "The summer journey $i")
        }
        val cards = titles.map {
            SavedCard(LibraryItem(it.id, it.type, it.name, releaseInfo = it.releaseInfo,
                imdbRating = it.imdbRating, savedAtEpochMs = 0), SavedStatus.Planned, 0L, null, false)
        }
        val index = TitleIndex(titles)
        measure("search") { index.matches("viajem") }
        measure("suggest") { index.alternatives("viagem sem destino") }
        measure("discover-year") { DiscoveryFilters(order = DiscoveryOrder.Recent).applyTo(titles) }
        measure("discover-rating") { DiscoveryFilters(order = DiscoveryOrder.Rating).applyTo(titles) }
        measure("library-year") { SavedFilters(order = SavedOrder.Released).apply(cards) }
        measure("library-rating") { SavedFilters(order = SavedOrder.Rating).apply(cards) }

        var offset = 0f
        measure("window-state") {
            offset++
            DesktopWindowModeStorage.saveWindowedGeometry(DesktopWindowGeometry(offset, offset, 800 + offset, 600 + offset))
        }
        val jar = Files.createTempFile("apex-sample-", ".jar")
        try {
            JarOutputStream(Files.newOutputStream(jar)).use { out ->
                repeat(5000) {
                    out.putNextEntry(JarEntry("content/$it"))
                    out.write(it)
                    out.closeEntry()
                }
            }
            val resources = (0..11).associate { "$it.bin" to URL("jar:${jar.toUri()}!/content/$it") }
            measure("warm-resources") { DesktopCache.installVersionedResources("benchmark", resources) }
        } finally {
            Files.delete(jar)
        }
    }

    // Compare the same headless Compose launch with and without eager plugin preparation.
    // Excludes the Windows shell, native player, user accounts and network.
    @OptIn(ExperimentalTestApi::class)
    private fun measureLaunch(eager: Boolean) {
        val start = System.nanoTime()
        if (eager) configureDesktopQuickJsLibrary()
        runDesktopComposeUiTest(width = 1280, height = 720) {
            setContent {
                CompositionLocalProvider(LocalApexBrand provides true) {
                    NuvioTheme {
                        LaunchScreen(profile = null, backdropVisible = false, showProfiles = false,
                            onLoadingShown = {}) { }
                    }
                }
            }
            onNodeWithContentDescription(ApexName).assertIsDisplayed()
            println("launch eager=$eager visibleUs=${(System.nanoTime() - start) / 1000}")
        }
    }

    private fun measure(name: String, work: () -> Any) {
        val bean = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val thread = Thread.currentThread().id
        repeat(10) { sink = work() }
        val samples = List(21) {
            val bytes = bean.getThreadAllocatedBytes(thread)
            val start = System.nanoTime()
            sink = work()
            (System.nanoTime() - start) to (bean.getThreadAllocatedBytes(thread) - bytes)
        }
        println("$name medianUs=${samples.map { it.first }.sorted()[10] / 1000} medianBytes=${samples.map { it.second }.sorted()[10]}")
    }
}