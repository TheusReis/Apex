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
