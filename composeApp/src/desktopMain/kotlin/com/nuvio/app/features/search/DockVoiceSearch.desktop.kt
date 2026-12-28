package com.nuvio.app.features.search

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.nuvio.app.core.storage.DesktopStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.security.MessageDigest
import java.util.HexFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.TargetDataLine
import kotlin.math.sqrt

private const val SampleRate = 16_000
private const val MaxSamples = SampleRate * 10
private const val InitialSilenceSamples = SampleRate * 5
private const val FinalSilenceSamples = SampleRate * 9 / 10

internal actual suspend fun recognizeDockVoice(
    language: String,
    onPhase: (DockVoicePhase) -> Unit,
    onLevel: (Float) -> Unit,
    shouldStop: () -> Boolean,
): String = withContext(Dispatchers.IO) {
    onPhase(DockVoicePhase.Preparing)
    val model = DockVoiceModel.prepare()
    val microphone = openDockMicrophone()
    val samples = try {
        microphone.start()
        onPhase(DockVoicePhase.Listening)
        captureDockPhrase(microphone, onLevel, shouldStop)
    } finally {
        microphone.close()
        onLevel(0f)
    }
    if (samples.isEmpty()) return@withContext ""

    ensureActive()
    onPhase(DockVoicePhase.Recognizing)
    val recognizer = OfflineRecognizer(
        OfflineRecognizerConfig.builder()
            .setFeatureConfig(FeatureConfig.builder().setSampleRate(SampleRate).setFeatureDim(80).build())
            .setOfflineModelConfig(
                OfflineModelConfig.builder()
                    .setWhisper(OfflineWhisperModelConfig.builder()
                        .setEncoder(model.resolve("tiny-encoder.int8.onnx").toString())
                        .setDecoder(model.resolve("tiny-decoder.int8.onnx").toString())
                        .setLanguage(language.takeIf { it.length == 2 }.orEmpty())
                        .setTask("transcribe")
                        .build())
                    .setTokens(model.resolve("tiny-tokens.txt").toString())
                    .setNumThreads((Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4))
                    .setModelType("whisper")
                    .setProvider("cpu")
                    .setDebug(false)
                    .build(),
            )
            .setDecodingMethod("greedy_search")
            .build(),
    )
    try {
        val stream = recognizer.createStream()
        try {
            stream.acceptWaveform(samples, SampleRate)
            recognizer.decode(stream)
            recognizer.getResult(stream).text.trim()
        } finally {
            stream.release()
        }
    } finally {
        recognizer.release()
    }
}

private fun openDockMicrophone(): TargetDataLine {
    val format = AudioFormat(SampleRate.toFloat(), 16, 1, true, false)
    var microphone: TargetDataLine? = null
    return try {
        AudioSystem.getTargetDataLine(format).also {
            microphone = it
            it.open(format, SampleRate / 5 * format.frameSize)
        }
    } catch (error: Exception) {
        microphone?.close()
        throw DockVoiceMicrophoneUnavailable(error)
    }
}

private suspend fun captureDockPhrase(
    microphone: TargetDataLine,
    onLevel: (Float) -> Unit,
    shouldStop: () -> Boolean,
): FloatArray {
    val buffer = ByteArray(SampleRate / 25 * 2)
    val samples = FloatArray(MaxSamples)
    var count = 0
    var lastSpeech = 0
    var speechPackets = 0
    while (count < samples.size && !shouldStop()) {
        currentCoroutineContext().ensureActive()
        val length = microphone.read(buffer, 0, minOf(buffer.size, (samples.size - count) * 2))
        if (length <= 0) break
        var energy = 0f
        for (offset in 0 until length - 1 step 2) {
            val pcm = (buffer[offset + 1].toInt() shl 8) or (buffer[offset].toInt() and 0xff)
            val sample = pcm / 32768f
            samples[count++] = sample
            energy += sample * sample
        }
        val rms = sqrt(energy / (length / 2).coerceAtLeast(1))
        onLevel(((rms - .005f) * 11f).coerceIn(0f, 1f))
        if (rms >= .012f) {
            speechPackets++
            lastSpeech = count
        }
        if (lastSpeech == 0 && count >= InitialSilenceSamples) break
        if (lastSpeech > 0 && count - lastSpeech >= FinalSilenceSamples) break
    }
    return if (speechPackets < 3) FloatArray(0) else samples.copyOf(count)
}

private object DockVoiceModel {
    private const val Revision = "65176e2deb88badc814a94058666cadccc29b61c"
    private const val ModelUrl = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny/resolve/$Revision/"
    private val mutex = Mutex()
    private data class FileSpec(val name: String, val bytes: Long, val sha256: String)
    private val files = listOf(
        FileSpec("tiny-encoder.int8.onnx", 12_937_772, "d24fb083ae3b1041fc24e97971d60e280c9342201fbb67b0ab428a8b4a51a434"),
        FileSpec("tiny-decoder.int8.onnx", 89_855_401, "d2fece8dd42771f1df975c6c0445770d0c292bf7547c2cae04a6c0cc57540925"),
        FileSpec("tiny-tokens.txt", 816_730, "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126"),
    )

    suspend fun prepare(): Path = mutex.withLock {
        val directory = Files.createDirectories(DesktopStorage.cacheDir.resolve("dock-voice/whisper-tiny-65176e2"))
        for (file in files) {
            val target = directory.resolve(file.name)
            if (!Files.isRegularFile(target) || Files.size(target) != file.bytes) download(directory, file, target)
        }
        directory
    }

    private suspend fun download(directory: Path, file: FileSpec, target: Path) {
        val partial = Files.createTempFile(directory, file.name, ".part")
        val connection = URI.create(ModelUrl + file.name).toURL().openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            val digest = MessageDigest.getInstance("SHA-256")
            var bytes = 0L
            connection.inputStream.use { input ->
                Files.newOutputStream(partial).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        bytes += read
                        check(bytes <= file.bytes) { "Voice model file is larger than expected" }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            }
            check(bytes == file.bytes && HexFormat.of().formatHex(digest.digest()) == file.sha256) {
                "Voice model file failed verification"
            }
            Files.move(partial, target, REPLACE_EXISTING)
        } finally {
            connection.disconnect()
            Files.deleteIfExists(partial)
        }
    }
}
