package com.nuvio.app

import kotlin.test.*
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import javax.imageio.IIOImage
import javax.imageio.ImageTypeSpecifier
import javax.imageio.metadata.IIOMetadataNode
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data

class AvatarTimelineTest {
    @Test fun largeGifBecomesAnimatedAvatarWithinUploadBudget() {
        val image = BufferedImage(2048, 2048, BufferedImage.TYPE_BYTE_INDEXED)
        val pixels = (image.raster.dataBuffer as DataBufferByte).data
        val bytes = ByteArrayOutputStream()
        val writer = ImageIO.getImageWritersByFormatName("gif").next()
        try {
            ImageIO.createImageOutputStream(bytes).use { stream ->
                writer.output = stream
                writer.prepareWriteSequence(null)
                java.util.Random(42).nextBytes(pixels)
                writer.writeToSequence(IIOImage(image, null, null), null)
                pixels.fill(0)
                writer.writeToSequence(IIOImage(image, null, null), null)
                writer.endWriteSequence()
            }
        } finally {
            writer.dispose()
        }
        val original = bytes.toByteArray()
        assertTrue(original.size > 4 * 1024 * 1024)
        val preview = gifPreviewCanvas(original)
        assertEquals(1024, preview.width)
        val result = encodeAvatar(preview, original, AvatarCrop(0, 0, preview.width))
        assertTrue(result.size <= 500_000)
        Data.makeFromBytes(result).use { data ->
            Codec.makeFromData(data).use { codec ->
                assertEquals(256, codec.width)
                assertEquals(256, codec.height)
                assertEquals(2, codec.frameCount)
                assertEquals(200, codec.framesInfo.sumOf { it.duration })
            }
        }
        println("GIF bytes: ${original.size} -> ${result.size}")
    }

    @Test fun fastDetailedGifKeepsAllFiftyFrames() {
        val image = BufferedImage(256, 256, BufferedImage.TYPE_BYTE_INDEXED)
        val pixels = (image.raster.dataBuffer as DataBufferByte).data
        val bytes = ByteArrayOutputStream()
        val writer = ImageIO.getImageWritersByFormatName("gif").next()
        val random = java.util.Random(7)
        try {
            ImageIO.createImageOutputStream(bytes).use { stream ->
                writer.output = stream
                writer.prepareWriteSequence(null)
                val metadata = writer.getDefaultImageMetadata(ImageTypeSpecifier(image), null)
                val format = metadata.nativeMetadataFormatName
                val root = metadata.getAsTree(format) as IIOMetadataNode
                val control = root.getElementsByTagName("GraphicControlExtension").item(0) as IIOMetadataNode
                control.setAttribute("delayTime", "4")
                metadata.setFromTree(format, root)
                repeat(50) {
                    random.nextBytes(pixels)
                    writer.writeToSequence(IIOImage(image, null, metadata), null)
                }
                writer.endWriteSequence()
            }
        } finally {
            writer.dispose()
        }
        val result = encodeAvatar(image, bytes.toByteArray(), AvatarCrop(0, 0, 256))
        println("Fast GIF bytes: ${bytes.size()} -> ${result.size}")
        assertTrue(result.size <= 500_000)
        Data.makeFromBytes(result).use { data ->
            Codec.makeFromData(data).use { codec ->
                assertEquals(50, codec.frameCount)
                assertTrue(codec.framesInfo.all { it.duration == 40 })
            }
        }
    }

    @Test fun keepsTimingWhenSampling() {
        val samples = avatarTimeline(listOf(40, 60, 200, 0))
        assertEquals(listOf(0, 1, 2, 3), samples.map { it.index })
        assertEquals(listOf(40, 60, 200, 100), samples.map { it.duration })
    }

    @Test fun capsPreviewAndExport() {
        val samples = avatarTimeline(List(600) { 33 })
        assertEquals(5000, samples.sumOf { it.duration })
        assertEquals(50, samples.size)
        assertEquals(1, avatarTimeline(listOf(0)).size)
    }
}
