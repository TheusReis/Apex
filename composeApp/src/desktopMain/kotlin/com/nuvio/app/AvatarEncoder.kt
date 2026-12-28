package com.nuvio.app

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import org.jetbrains.skia.*

// Static WebP frames are muxed as full-canvas, no-blend frames. No source metadata is carried over.
private fun ByteArrayOutputStream.le(n: Int, count: Int) {
    repeat(count) { write(n ushr (8 * it)) }
}

private fun ByteArrayOutputStream.chunk(tag: String, block: ByteArrayOutputStream.() -> Unit) {
    val data = ByteArrayOutputStream().apply(block)
    write(tag.toByteArray())
    le(data.size(), 4)
    data.writeTo(this)
    if (data.size() % 2 != 0) write(0)
}

private fun animatedWebp(frames: List<Pair<ByteArray, Int>>): ByteArray {
    val body = ByteArrayOutputStream()
    body.write("WEBP".toByteArray())
    body.chunk("VP8X") { le(2, 4); le(255, 3); le(255, 3) }
    body.chunk("ANIM") { le(0, 4); le(0, 2) }
    for ((frame, delay) in frames) body.chunk("ANMF") {
        le(0, 3); le(0, 3); le(255, 3); le(255, 3)
        le(delay, 3); write(2)
        check(frame.decodeToString(12, 16) == "VP8 ")
        write(frame, 12, frame.size - 12)
    }
    return ByteArrayOutputStream().apply {
        write("RIFF".toByteArray()); le(body.size(), 4); body.writeTo(this)
    }.toByteArray()
}

internal data class AvatarSample(val index: Int, val start: Int, val duration: Int)

// Keep the crop preview and the exported avatar on the same five-second timeline.
internal fun avatarTimeline(durations: List<Int>): List<AvatarSample> {
    require(durations.size in 1..600)
    val starts = mutableListOf<Pair<Int, Int>>()
    var elapsed = 0
    for ((index, duration) in durations.withIndex()) {
        starts += index to elapsed
        elapsed += minOf(if (duration < 20) 100 else duration, 5000 - elapsed)
        if (elapsed == 5000) break
    }
    val selected = avatarIndices(starts.size, minOf(50, starts.size)).map { starts[it] }
    return selected.mapIndexed { i, (index, start) ->
        AvatarSample(index, start, (selected.getOrNull(i + 1)?.second ?: elapsed) - start)
    }
}

internal fun Codec.avatarSamples(): List<AvatarSample> {
    require(frameCount in 1..600)
    val info = framesInfo
    return avatarTimeline(List(frameCount) { info.getOrNull(it)?.duration ?: 100 })
}

// Spread unavoidable drops across the clip. Retained frames inherit the skipped time.
private fun avatarIndices(size: Int, count: Int) = List(count) { it * size / count }

private fun fitAvatar(samples: List<Pair<Image, Int>>, elapsed: Int): ByteArray {
    val limit = if (samples.size == 1) 30_000 else 500_000
    fun encode(index: Int, quality: Int): ByteArray =
        checkNotNull(samples[index].first.encodeToData(EncodedImageFormat.WEBP, quality)).use { it.bytes }

    // Cache the smallest candidates so testing progressively shorter sequences costs no re-encoding.
    val minimum = List(samples.size) { lazy { encode(it, 0) } }
    fun attempt(indices: List<Int>, quality: Int): ByteArray? {
        val frames = mutableListOf<Pair<ByteArray, Int>>()
        var size = if (indices.size == 1) 0 else 44
        for ((position, index) in indices.withIndex()) {
            val frame = if (quality == 0) minimum[index].value else encode(index, quality)
            // Animated WebP replaces each 12-byte RIFF header with a 24-byte ANMF header.
            size += frame.size + if (indices.size == 1) 0 else 12
            if (size > limit) return null
            val next = indices.getOrNull(position + 1)?.let { samples[it].second } ?: elapsed
            frames += frame to (next - samples[index].second)
        }
        val bytes = if (frames.size == 1) frames.single().first else animatedWebp(frames)
        return bytes.takeIf { it.size <= limit }
    }

    // Skia switches to lossless VP8L at 100. The avatar service accepts only VP8.
    for (count in samples.size downTo minOf(2, samples.size)) {
        val indices = avatarIndices(samples.size, count)
        var best = attempt(indices, 0) ?: continue
        attempt(indices, 99)?.let { return it }
        var low = 1
        var high = 98
        while (low <= high) {
            val quality = (low + high) / 2
            val candidate = attempt(indices, quality)
            if (candidate == null) high = quality - 1 else {
                best = candidate
                low = quality + 1
            }
        }
        return best
    }
    error("Avatar too large")
}

internal fun encodeAvatar(photo: BufferedImage, gif: ByteArray?, crop: AvatarCrop): ByteArray {
    val bytes = gif ?: ByteArrayOutputStream().use {
        check(ImageIO.write(photo, "png", it))
        it.toByteArray()
    }
    val samples = mutableListOf<Pair<Image, Int>>()
    try {
        Data.makeFromBytes(bytes).use { data ->
            Codec.makeFromData(data).use { codec ->
                val w = codec.width
                val h = codec.height
                require(gif == null || w.toLong() * h in 1..12_000_000L)
                val timeline = codec.avatarSamples()
                val scaleX = w.toFloat() / photo.width
                val scaleY = h.toFloat() / photo.height
                val src = Rect.makeXYWH(crop.x * scaleX, crop.y * scaleY, crop.side * scaleX, crop.side * scaleY)
                val dst = Rect.makeWH(256f, 256f)
                Surface.makeRasterN32Premul(256, 256).use { surface ->
                    Bitmap().use { bitmap ->
                        check(bitmap.allocPixels(ImageInfo.makeN32Premul(w, h)))
                        val elapsed = timeline.last().run { start + duration }
                        for (sample in timeline) {
                            codec.readPixels(bitmap, sample.index)
                            Image.makeFromBitmap(bitmap).use { frame ->
                                surface.canvas.clear(0xff202024.toInt())
                                surface.canvas.drawImageRect(frame, src, dst, SamplingMode.MITCHELL, null, true)
                            }
                            samples += surface.makeImageSnapshot() to sample.start
                        }
                        return fitAvatar(samples, elapsed)
                    }
                }
            }
        }
    } finally {
        samples.forEach { it.first.close() }
    }
}
