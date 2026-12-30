package com.example.engine

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.tanh

data class DecodedPcmAudio(
    val samples: ShortArray,
    val sampleRate: Int,
    val channels: Int
) {
    val durationSec: Double get() = samples.size.toDouble() / (sampleRate.coerceAtLeast(1) * channels.coerceAtLeast(1))
}

data class AudioProcessOutput(
    val file: File,
    val mimeType: String,
    val summary: String,
    val originalBytes: Long,
    val outputBytes: Long
)

object AudioDspEngine {

    private fun copyUriToTemp(context: Context, uri: Uri, ext: String): Pair<File, Long> {
        val f = File(context.cacheDir, "tv_aud_${System.nanoTime()}.$ext")
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Could not open audio file.")
        input.use { inp -> FileOutputStream(f).use { out -> inp.copyTo(out) } }
        return f to f.length()
    }

    /**
     * Decodes any Android-supported audio file (WAV/MP3/M4A/AAC/OGG/FLAC) into 16-bit PCM.
     */
    fun decodeToPcm(context: Context, uri: Uri, maxSeconds: Int = 180): Result<Pair<DecodedPcmAudio, Long>> = runCatching {
        val (tmp, origSize) = copyUriToTemp(context, uri, "media")
        try {
            // Fast path for RIFF/WAVE PCM files
            val header = ByteArray(44)
            val read = tmp.inputStream().use { it.read(header) }
            if (read >= 44 && String(header, 0, 4) == "RIFF" && String(header, 8, 4) == "WAVE") {
                val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
                val audioFormat = bb.getShort(20).toInt()
                val channels = bb.getShort(22).toInt().coerceAtLeast(1)
                val sampleRate = bb.getInt(24).coerceAtLeast(8000)
                val bits = bb.getShort(34).toInt()
                if (audioFormat == 1 && bits == 16) {
                    val raw = tmp.readBytes()
                    // Find "data" chunk
                    var pos = 12
                    while (pos + 8 <= raw.size) {
                        val id = String(raw, pos, 4)
                        val chunkSize = ByteBuffer.wrap(raw, pos + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
                        if (id == "data") {
                            val start = pos + 8
                            val safeBytes = chunkSize.coerceAtMost(raw.size - start).coerceAtLeast(0)
                            val maxSamples = maxSeconds * sampleRate * channels
                            val totalSamples = (safeBytes / 2).coerceAtMost(maxSamples)
                            val out = ShortArray(totalSamples)
                            ByteBuffer.wrap(raw, start, totalSamples * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(out)
                            return@runCatching DecodedPcmAudio(out, sampleRate, channels) to origSize
                        }
                        pos += 8 + chunkSize + (chunkSize % 2)
                    }
                }
            }

            // General MediaExtractor + MediaCodec decode path
            val extractor = MediaExtractor()
            extractor.setDataSource(tmp.absolutePath)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    trackIndex = i; format = f; break
                }
            }
            if (trackIndex < 0 || format == null) throw IllegalArgumentException("No audio track found in selected file.")
            extractor.selectTrack(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
            var channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1) else 1
            var pcmEncoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) format.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT
            var maxBytes = maxSeconds * sampleRate * channels * 2

            val codec = MediaCodec.createDecoderByType(mime)
            val pcmOut = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var idlePolls = 0
            try {
                codec.configure(format, null, null, 0)
                codec.start()
                while (!outputDone && pcmOut.size() < maxBytes && idlePolls < 300) {
                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000)
                        if (inIdx >= 0) {
                            val buf = codec.getInputBuffer(inIdx)
                            if (buf != null) {
                                val sz = extractor.readSampleData(buf, 0)
                                if (sz < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    inputDone = true
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, sz, extractor.sampleTime, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }
                    val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            idlePolls = 0
                            val outFmt = codec.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8000)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                                pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            }
                            maxBytes = maxSeconds * sampleRate * channels * 2
                        }
                        outIdx >= 0 -> {
                            idlePolls = 0
                            val buf = codec.getOutputBuffer(outIdx)
                            if (buf != null && info.size > 0) {
                                val chunk = ByteArray(info.size)
                                buf.position(info.offset)
                                buf.get(chunk, 0, info.size)
                                if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                    val fb = ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                                    val converted = ByteBuffer.allocate(fb.remaining() * 2).order(ByteOrder.LITTLE_ENDIAN)
                                    while (fb.hasRemaining()) {
                                        val s = (fb.get().coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                                        converted.putShort(s)
                                    }
                                    pcmOut.write(converted.array())
                                } else {
                                    pcmOut.write(chunk)
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                        }
                        else -> idlePolls++
                    }
                }
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
                runCatching { extractor.release() }
            }
            val bytes = pcmOut.toByteArray()
            val sampleCount = bytes.size / 2
            require(sampleCount > 0) { "Could not decode audio samples from this file." }
            val samples = ShortArray(sampleCount)
            ByteBuffer.wrap(bytes, 0, sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
            DecodedPcmAudio(samples, sampleRate, channels) to origSize
        } finally { tmp.delete() }
    }

    fun writeWavFile(file: File, pcm: DecodedPcmAudio) {
        val dataBytes = pcm.samples.size * 2
        val byteRate = pcm.sampleRate * pcm.channels * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(pcm.channels.toShort())
            putInt(pcm.sampleRate)
            putInt(byteRate)
            putShort((pcm.channels * 2).toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }.array()
        val body = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        body.asShortBuffer().put(pcm.samples)
        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(body.array())
        }
    }

    fun encodePcmToAacM4a(context: Context, rawPcm: DecodedPcmAudio, bitrateBps: Int, originalBytes: Long): Result<AudioProcessOutput> = runCatching {
        require(rawPcm.samples.isNotEmpty()) { "Selected audio file contains no playable samples." }
        val pcm = if (rawPcm.channels > 2) {
            val frames = rawPcm.samples.size / rawPcm.channels
            val stereo = ShortArray(frames * 2)
            for (f in 0 until frames) {
                stereo[f * 2] = rawPcm.samples[f * rawPcm.channels]
                stereo[f * 2 + 1] = rawPcm.samples[f * rawPcm.channels + 1]
            }
            DecodedPcmAudio(stereo, rawPcm.sampleRate, 2)
        } else {
            DecodedPcmAudio(rawPcm.samples, rawPcm.sampleRate.coerceIn(8000, 48000), rawPcm.channels.coerceIn(1, 2))
        }
        val outFile = File(context.cacheDir, "ToolVerse_Audio_${System.currentTimeMillis()}.m4a")
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, pcm.sampleRate, pcm.channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps.coerceIn(32_000, 192_000))
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerTrack = -1
        var muxerStarted = false
        var samplesWritten = 0
        val info = MediaCodec.BufferInfo()

        val pcmBytes = ByteArray(pcm.samples.size * 2)
        ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcm.samples)
        var offset = 0
        var totalSamplesQueued = 0L
        var inputDone = false
        var outputDone = false
        var idlePolls = 0
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            while (!outputDone && idlePolls < 300) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)
                        if (buf != null) {
                            buf.clear()
                            val remaining = pcmBytes.size - offset
                            if (remaining <= 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val toCopy = remaining.coerceAtMost(buf.capacity())
                                buf.put(pcmBytes, offset, toCopy)
                                val ptsUs = (totalSamplesQueued * 1_000_000L) / (pcm.sampleRate * pcm.channels).coerceAtLeast(1)
                                codec.queueInputBuffer(inIdx, 0, toCopy, ptsUs, 0)
                                offset += toCopy
                                totalSamplesQueued += toCopy / 2
                            }
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        idlePolls = 0
                        if (!muxerStarted) {
                            muxerTrack = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outIdx >= 0 -> {
                        idlePolls = 0
                        val encoded = codec.getOutputBuffer(outIdx)
                        if (encoded != null && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && muxerStarted) {
                            encoded.position(info.offset)
                            encoded.limit(info.offset + info.size)
                            muxer.writeSampleData(muxerTrack, encoded, info)
                            samplesWritten++
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                    }
                    else -> idlePolls++
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            if (muxerStarted && samplesWritten > 0) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
        require(samplesWritten > 0 && outFile.exists() && outFile.length() > 0L) {
            "AAC encoder produced no output for this audio file."
        }
        AudioProcessOutput(
            file = outFile,
            mimeType = "audio/mp4",
            summary = "Encoded AAC ${bitrateBps / 1000} kbps • ${String.format(Locale.US, "%.1f", pcm.durationSec)}s",
            originalBytes = originalBytes,
            outputBytes = outFile.length()
        )
    }

    /** Applies 80 Hz high-pass rumble cut + soft noise gate to reduce background hiss. */
    fun cleanVoiceNoise(context: Context, pcm: DecodedPcmAudio, gateDb: Float, origBytes: Long): AudioProcessOutput {
        val rc = 1.0 / (2.0 * PI * 85.0)
        val dt = 1.0 / pcm.sampleRate.coerceAtLeast(8000)
        val alpha = rc / (rc + dt)
        val thresh = 10.0.pow(gateDb.toDouble() / 20.0) * 32767.0
        val out = ShortArray(pcm.samples.size)
        var prevIn = 0.0
        var prevOut = 0.0
        var env = 0.0
        for (i in pcm.samples.indices) {
            val x = pcm.samples[i].toDouble()
            val hp = alpha * (prevOut + x - prevIn)
            prevIn = x; prevOut = hp
            env = env * 0.995 + abs(hp) * 0.005
            val gain = if (env < thresh) (env / thresh).coerceIn(0.08, 1.0) else 1.0
            out[i] = (hp * gain).toInt().coerceIn(-32768, 32767).toShort()
        }
        val file = File(context.cacheDir, "ToolVerse_CleanVoice_${System.currentTimeMillis()}.wav")
        writeWavFile(file, DecodedPcmAudio(out, pcm.sampleRate, pcm.channels))
        return AudioProcessOutput(file, "audio/wav", "High-pass 85 Hz + noise gate (${gateDb.toInt()} dB)", origBytes, file.length())
    }

    /** Measures RMS loudness (approx dBFS) and normalizes gain toward target with soft limiter. */
    fun normalizeLoudness(context: Context, pcm: DecodedPcmAudio, targetDb: Float, origBytes: Long): AudioProcessOutput {
        var sumSq = 0.0
        var peak = 0
        for (s in pcm.samples) {
            val v = s / 32768.0
            sumSq += v * v
            if (abs(s.toInt()) > peak) peak = abs(s.toInt())
        }
        val rms = sqrt(sumSq / pcm.samples.size.coerceAtLeast(1)).coerceAtLeast(1e-6)
        val curDb = 20.0 * log10(rms)
        val desiredGain = 10.0.pow((targetDb - curDb) / 20.0).coerceIn(0.25, 10.0)
        val out = ShortArray(pcm.samples.size)
        for (i in pcm.samples.indices) {
            val scaled = (pcm.samples[i] / 32768.0) * desiredGain
            val limited = tanh(scaled * 1.05) / tanh(1.05)
            out[i] = (limited * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
        }
        val file = File(context.cacheDir, "ToolVerse_Normalized_${System.currentTimeMillis()}.wav")
        writeWavFile(file, DecodedPcmAudio(out, pcm.sampleRate, pcm.channels))
        return AudioProcessOutput(
            file, "audio/wav",
            String.format(Locale.US, "RMS %.1f dBFS → target %.0f dBFS (gain ×%.2f)", curDb, targetDb, desiredGain),
            origBytes, file.length()
        )
    }

    /** Trims PCM audio cleanly between startSec and endSec. */
    fun trimAudio(context: Context, pcm: DecodedPcmAudio, startSec: Float, endSec: Float, origBytes: Long): AudioProcessOutput {
        val frameSize = pcm.channels.coerceAtLeast(1)
        val totalFrames = pcm.samples.size / frameSize
        require(totalFrames > 0) { "Selected audio file contains no frames to trim." }
        val startFrame = (startSec * pcm.sampleRate).toInt().coerceIn(0, (totalFrames - 1).coerceAtLeast(0))
        val endFrame = (endSec * pcm.sampleRate).toInt().coerceIn((startFrame + 1).coerceAtMost(totalFrames), totalFrames)
        val slice = pcm.samples.copyOfRange(startFrame * frameSize, endFrame * frameSize)
        val file = File(context.cacheDir, "ToolVerse_Trimmed_${System.currentTimeMillis()}.wav")
        writeWavFile(file, DecodedPcmAudio(slice, pcm.sampleRate, pcm.channels))
        val dur = (endFrame - startFrame).toDouble() / pcm.sampleRate.coerceAtLeast(1)
        return AudioProcessOutput(file, "audio/wav", String.format(Locale.US, "Trimmed %.1fs → %.1fs (%.1fs clip)", startSec, endSec, dur), origBytes, file.length())
    }

    /** Adjusts playback speed via linear sample interpolation (0.5x to 2.0x). */
    fun changeSpeed(context: Context, pcm: DecodedPcmAudio, speed: Float, origBytes: Long): AudioProcessOutput {
        val spd = speed.coerceIn(0.5f, 2.0f).toDouble()
        val ch = pcm.channels.coerceAtLeast(1)
        val inFrames = pcm.samples.size / ch
        require(inFrames > 0) { "Selected audio file contains no frames to speed-adjust." }
        val outFrames = (inFrames / spd).toInt().coerceAtLeast(1)
        val out = ShortArray(outFrames * ch)
        for (f in 0 until outFrames) {
            val srcPos = f * spd
            val i0 = srcPos.toInt().coerceIn(0, inFrames - 1)
            val i1 = (i0 + 1).coerceIn(0, inFrames - 1)
            val frac = srcPos - i0
            for (c in 0 until ch) {
                val v0 = pcm.samples[i0 * ch + c].toDouble()
                val v1 = pcm.samples[i1 * ch + c].toDouble()
                out[f * ch + c] = (v0 + (v1 - v0) * frac).toInt().coerceIn(-32768, 32767).toShort()
            }
        }
        val file = File(context.cacheDir, "ToolVerse_Speed_${System.currentTimeMillis()}.wav")
        writeWavFile(file, DecodedPcmAudio(out, pcm.sampleRate, ch))
        return AudioProcessOutput(file, "audio/wav", String.format(Locale.US, "Speed %.2f× (%.1fs → %.1fs)", spd, pcm.durationSec, pcm.durationSec / spd), origBytes, file.length())
    }

    /** Cuts silent pauses below thresholdDb lasting longer than minPauseMs. */
    fun removeSilence(context: Context, pcm: DecodedPcmAudio, thresholdDb: Float, minPauseMs: Int, origBytes: Long): AudioProcessOutput {
        val ch = pcm.channels.coerceAtLeast(1)
        val winFrames = (pcm.sampleRate * 0.025).toInt().coerceAtLeast(64) // 25ms window
        val winSamples = winFrames * ch
        val threshRms = 10.0.pow(thresholdDb.toDouble() / 20.0)
        val maxSilentWins = (minPauseMs / 25).coerceAtLeast(2)

        val kept = ArrayList<Short>(pcm.samples.size)
        var silentRun = 0
        var i = 0
        while (i < pcm.samples.size) {
            val end = (i + winSamples).coerceAtMost(pcm.samples.size)
            var sumSq = 0.0
            for (k in i until end) {
                val v = pcm.samples[k] / 32768.0
                sumSq += v * v
            }
            val rms = sqrt(sumSq / (end - i).coerceAtLeast(1))
            if (rms < threshRms) {
                silentRun++
                if (silentRun <= 2 || silentRun < maxSilentWins) {
                    for (k in i until end) kept.add(pcm.samples[k])
                }
            } else {
                silentRun = 0
                for (k in i until end) kept.add(pcm.samples[k])
            }
            i = end
        }
        val resultSamples = kept.toShortArray()
        val outPcm = DecodedPcmAudio(resultSamples, pcm.sampleRate, ch)
        val file = File(context.cacheDir, "ToolVerse_NoSilence_${System.currentTimeMillis()}.wav")
        writeWavFile(file, outPcm)
        val savedSec = (pcm.durationSec - outPcm.durationSec).coerceAtLeast(0.0)
        return AudioProcessOutput(file, "audio/wav", String.format(Locale.US, "Removed %.1fs of silence (%.1fs → %.1fs)", savedSec, pcm.durationSec, outPcm.durationSec), origBytes, file.length())
    }
}
