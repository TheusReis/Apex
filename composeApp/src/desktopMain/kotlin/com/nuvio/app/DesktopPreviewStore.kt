package com.nuvio.app

import com.nuvio.app.core.storage.DesktopStorage
import com.nuvio.app.features.details.DetailPreview
import com.nuvio.app.features.details.PreviewStore
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

internal class DesktopPreviewStore(
    private val directory: Path = DesktopStorage.rootDir.resolve("detail-previews"),
    private val capacity: Int = 160,
) : PreviewStore {
    init { require(capacity > 0) }

    // Only accessed by the serial writer. Reconcile external changes periodically.
    private val oldestFirst = linkedSetOf<Path>()
    private var writesUntilScan = 0
    private val io = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + io)

    private fun file(key: String): Path {
        val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).toHexString()
        return directory.resolve("$hash.json")
    }

    override suspend fun read(key: String): DetailPreview? = withContext(io) {
        runCatching {
            val path = file(key)
            val age = System.currentTimeMillis() - Files.getLastModifiedTime(path).toMillis()
            if (age !in 0L..86_400_000L || Files.size(path) > 32_768) return@runCatching null
            Json.decodeFromString<DetailPreview>(Files.readString(path))
        }.getOrNull()
    }

    override fun write(key: String, preview: DetailPreview) {
        scope.launch { runCatching { persist(key, preview) } }
    }

    internal fun persist(key: String, preview: DetailPreview) {
        Files.createDirectories(directory)
        val target = file(key)
        if (writesUntilScan <= 0) {
            val files = Files.newDirectoryStream(directory, "*.json").use { it.toList() }
            val ordered = files.associateWith { Files.getLastModifiedTime(it) }.entries.sortedBy { it.value }
            oldestFirst.clear()
            ordered.forEach { oldestFirst.add(it.key) }
            writesUntilScan = capacity.coerceAtLeast(1)
        }
        val tmp = Files.createTempFile(directory, "preview", ".tmp")
        try {
            Files.writeString(tmp, Json.encodeToString(preview))
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(tmp)
        }
        writesUntilScan--
        oldestFirst.remove(target)
        oldestFirst.add(target)
        while (oldestFirst.size > capacity) {
            val expired = oldestFirst.first()
            Files.deleteIfExists(expired)
            oldestFirst.remove(expired)
        }
    }
}
