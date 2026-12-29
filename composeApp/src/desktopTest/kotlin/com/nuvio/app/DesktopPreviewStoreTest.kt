package com.nuvio.app

import com.nuvio.app.features.details.DetailPreview
import java.nio.file.Files
import java.nio.file.attribute.FileTime
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopPreviewStoreTest {
    @get:Rule val temp = TemporaryFolder()
    private val preview = DetailPreview("Um Não-Lugar", null, "Sinopse", "2026", "103 min", "8")

    @Test
    fun survivesReopeningAndSeparatesProfilesAndLanguages() = runBlocking {
        val dir = temp.root.toPath()
        DesktopPreviewStore(dir).persist("1:pt:movie:a", preview)
        val reopened = DesktopPreviewStore(dir)
        assertEquals(preview, reopened.read("1:pt:movie:a"))
        assertNull(reopened.read("2:pt:movie:a"))
        assertNull(reopened.read("1:en:movie:a"))
    }

    @Test fun rewritingAPreviewKeepsItAheadOfOlderEntries() = runBlocking {
        val dir = temp.root.toPath()
        val store = DesktopPreviewStore(dir, capacity = 3)
        store.persist("one", preview.copy(title = "one"))
        val original = temp.root.listFiles()!!.single().toPath()
        store.persist("two", preview.copy(title = "two"))
        val second = temp.root.listFiles()!!.single { it.toPath() != original }.toPath()
        Files.setLastModifiedTime(second, FileTime.fromMillis(System.currentTimeMillis() - 60_000))
        for (key in listOf("one", "three", "four")) store.persist(key, preview.copy(title = key))
        val reopened = DesktopPreviewStore(dir, capacity = 3)
        assertNull(reopened.read("two"))
        for (key in listOf("one", "three", "four")) assertEquals(key, reopened.read(key)?.title)
        assertEquals(3, temp.root.listFiles()!!.size)
    }

    @Test
    fun ignoresExpiredAndBrokenEntriesAndBoundsStorage() = runBlocking {
        val dir = temp.root.toPath()
        val store = DesktopPreviewStore(dir, capacity = 1)
        store.persist("old", preview)
        val path = temp.root.listFiles()!!.single().toPath()
        Files.setLastModifiedTime(path, FileTime.fromMillis(1000))
        assertNull(store.read("old"))
        store.persist("new", preview)
        assertEquals(1, temp.root.listFiles()!!.size)
        assertEquals(preview, store.read("new"))
        Files.writeString(temp.root.listFiles()!!.single().toPath(), "{")
        assertNull(store.read("new"))
    }
}
