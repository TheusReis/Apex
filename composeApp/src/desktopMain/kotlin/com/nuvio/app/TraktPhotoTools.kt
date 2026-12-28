package com.nuvio.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*
import androidx.compose.ui.graphics.asComposeImageBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import kotlinx.coroutines.*
import org.jetbrains.compose.resources.decodeToImageBitmap
import java.awt.FileDialog
import java.awt.Frame
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.awt.EventQueue
import javax.imageio.ImageIO
import kotlin.math.roundToInt

// A modal AWT dialog pumps events. Open it after Compose finishes dispatching the click.
internal suspend fun <T> deferredPhotoDialog(show: () -> T): T =
    suspendCancellableCoroutine { continuation ->
        EventQueue.invokeLater {
            if (continuation.isActive) continuation.resumeWith(runCatching(show))
        }
    }

private suspend fun selectFile(): File? = deferredPhotoDialog {
    val dialog = FileDialog(Frame.getFrames().firstOrNull { it.isActive }, "Escolher foto ou GIF", FileDialog.LOAD)
    try {
        dialog.isVisible = true
        dialog.file?.let { File(dialog.directory, it) }
    } finally {
        dialog.dispose()
    }
}

private fun readPhoto(file: File): BufferedImage =
    ImageIO.createImageInputStream(file).use { stream ->
        val reader = ImageIO.getImageReaders(stream).next()
        try {
            reader.input = stream
            require(reader.formatName.lowercase() in setOf("gif", "jpeg", "jpg", "png"))
            val w = reader.getWidth(0)
            val h = reader.getHeight(0)
            require(w.toLong() * h <= 100_000_000L)
            val step = (maxOf(w, h) + 3071) / 3072
            reader.read(0, reader.defaultReadParam.apply { setSourceSubsampling(step, step, 0, 0) })
        } finally {
            reader.dispose()
        }
    }

// Keep crop coordinates in preview space. Only the decoder needs a full-size frame.
internal fun gifPreviewCanvas(bytes: ByteArray): BufferedImage {
    require(bytes.size >= 10)
    val width = (bytes[6].toInt() and 255) + ((bytes[7].toInt() and 255) shl 8)
    val height = (bytes[8].toInt() and 255) + ((bytes[9].toInt() and 255) shl 8)
    require(width.toLong() * height in 1..12_000_000L)
    val scale = minOf(1.0, 1024.0 / maxOf(width, height))
    return BufferedImage((width * scale).roundToInt().coerceAtLeast(1),
        (height * scale).roundToInt().coerceAtLeast(1), BufferedImage.TYPE_INT_RGB)
}

internal data class AvatarCrop(val x: Int, val y: Int, val side: Int)

internal fun avatarCrop(w: Int, h: Int, zoom: Float, center: Offset): AvatarCrop {
    val side = (minOf(w, h) / zoom).roundToInt().coerceIn(1, minOf(w, h))
    return AvatarCrop((center.x - side / 2f).roundToInt().coerceIn(0, w - side),
        (center.y - side / 2f).roundToInt().coerceIn(0, h - side), side)
}

@Composable
internal actual fun TraktPhotoTools(onPhoto: (ByteArray) -> Unit, openTrakt: () -> Unit) {
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf<BufferedImage?>(null) }
    var gif by remember { mutableStateOf<ByteArray?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    fun pick() {
            if (!busy) scope.launch {
                busy = true
                message = ""
                try {
                    val file = selectFile() ?: return@launch
                    val (photo, animation) = withContext(Dispatchers.IO) {
                        require(file.length() in 1..25_000_000L)
                        val isGif = file.inputStream().use { it.readNBytes(3).decodeToString() == "GIF" }
                        if (isGif) {
                            val bytes = file.readBytes()
                            gifPreviewCanvas(bytes) to bytes
                        } else readPhoto(file) to null
                    }
                    gif = animation
                    source = photo
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { message = "Não foi possível ler a imagem. Tente outro JPG, PNG ou GIF." }
                finally { busy = false }
            }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SocialButton("Escolher foto ou GIF do computador") { pick() }
        Text("Ao salvar o perfil, a imagem ficará acessível por link público no Apex.", color = ProfileMuted)
        if (busy) LinearProgressIndicator()
        if (message.isNotEmpty()) Text(message, color = ProfileWhite)
    }
    source?.let { image ->
        var failure by remember(image) { mutableStateOf("") }
        val animation = gif
        val preview by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, image) {
            try {
                withContext(Dispatchers.Default) {
                    if (animation == null) {
                        value = ByteArrayOutputStream().use { ImageIO.write(image, "png", it); it.toByteArray().decodeToImageBitmap() }
                        return@withContext
                    }
                    Data.makeFromBytes(animation).use { data ->
                        Codec.makeFromData(data).use { codec ->
                            val samples = codec.avatarSamples()
                            val info = ImageInfo.makeN32Premul(codec.width, codec.height)
                            val output = ImageInfo.makeN32Premul(image.width, image.height)
                            val src = Rect.makeWH(codec.width.toFloat(), codec.height.toFloat())
                            val dst = Rect.makeWH(image.width.toFloat(), image.height.toFloat())
                            Bitmap().use { decoded ->
                                check(decoded.allocPixels(info))
                                while (isActive) {
                                    for (sample in samples) {
                                        ensureActive()
                                        val start = System.nanoTime()
                                        codec.readPixels(decoded, sample.index)
                                        val frame = Bitmap()
                                        check(frame.allocPixels(output))
                                        Image.makeFromBitmap(decoded).use { original ->
                                            org.jetbrains.skia.Canvas(frame).use { canvas ->
                                                canvas.clear(0xff202024.toInt())
                                                canvas.drawImageRect(original, src, dst, SamplingMode.LINEAR, null, true)
                                            }
                                        }
                                        frame.setImmutable()
                                        value = frame.asComposeImageBitmap()
                                        if (samples.size == 1) return@withContext
                                        delay((sample.duration - (System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L))
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                value = null
                failure = "Não foi possível exibir a prévia. Escolha outro arquivo."
            }
        }
        val origin = Offset(image.width / 2f, image.height / 2f)
        var center by remember(image) { mutableStateOf(origin) }
        var zoom by remember(image) { mutableStateOf(1f) }
        val crop = avatarCrop(image.width, image.height, zoom, center)
        fun move(point: Offset, half: Float) {
            center = Offset(point.x.coerceIn(half, image.width - half), point.y.coerceIn(half, image.height - half))
        }
        AlertDialog(
            onDismissRequest = { if (!busy) source = null },
            title = { Text(if (animation != null) "Enquadrar GIF" else "Enquadrar foto") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.size(240.dp).clip(CircleShape).pointerInput(crop.side, busy) {
                        if (!busy) detectDragGestures { change, delta ->
                            change.consume()
                            move(center - delta * (crop.side.toFloat() / size.width), crop.side / 2f)
                        }
                    }) {
                        preview?.let {
                            drawImage(it, IntOffset(crop.x, crop.y), IntSize(crop.side, crop.side),
                                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                                filterQuality = FilterQuality.High)
                        }
                    }
                    Text("Arraste a imagem para ajustar • Zoom ${(zoom * 100).roundToInt()}%")
                    Slider(zoom, { zoom = it; move(center, avatarCrop(image.width, image.height, it, center).side / 2f) },
                        valueRange = 1f..4f, enabled = !busy)
                    TextButton(onClick = { zoom = 1f; center = origin }, enabled = !busy) { Text("Centralizar e redefinir") }
                    Text(when {
                        gif != null -> "O Apex ajusta o GIF automaticamente e usa até 5 segundos."
                        else -> "O Apex ajusta a foto automaticamente."
                    })
                    if (failure.isNotBlank()) Text(failure, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { source = null }, enabled = !busy) { Text("Cancelar") } },
            confirmButton = {
                Button(enabled = !busy && preview != null, onClick = {
                    scope.launch {
                        busy = true
                        try {
                            val bytes = withContext(Dispatchers.Default) { encodeAvatar(image, gif, crop) }
                            onPhoto(bytes)
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { failure = "Não foi possível compactar a imagem. Tente uma foto ou um GIF menor." }
                        finally { busy = false }
                    }
                }) { Text(if (busy) "Compactando…" else "Usar no Apex") }
            },
        )
    }
}
