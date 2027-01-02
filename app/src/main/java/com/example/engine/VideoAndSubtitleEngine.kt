package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.Locale

data class VideoProcessOutput(
    val file: File,
    val mimeType: String,
    val summary: String,
    val originalBytes: Long,
    val outputBytes: Long
)

object VideoAndSubtitleEngine {

    private fun copyUriToTemp(context: Context, uri: Uri, ext: String = "mp4"): Pair<File, Long> {
        val f = File(context.cacheDir, "tv_vid_${System.nanoTime()}.$ext")
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Could not open selected video.")
        input.use { inp -> FileOutputStream(f).use { out -> inp.copyTo(out) } }
        return f to f.length()
    }

    fun getMediaDurationSec(context: Context, uri: Uri): Float {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(context, uri)
            val ms = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            (ms / 1000f).coerceAtLeast(0f)
        } catch (_: Exception) {
            0f
        } finally {
            mmr.release()
        }
    }

    /** Losslessly extracts the audio track into an .m4a container via MediaExtractor + MediaMuxer. */
    fun extractAudioToM4a(context: Context, videoUri: Uri): Result<VideoProcessOutput> = runCatching {
        val (tmp, origBytes) = copyUriToTemp(context, videoUri)
        val outFile = File(context.cacheDir, "ToolVerse_Audio_${System.currentTimeMillis()}.m4a")
        val extractor = MediaExtractor()
        extractor.setDataSource(tmp.absolutePath)
        try {
            var audioIdx = -1
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) { audioIdx = i; break }
            }
            if (audioIdx < 0) throw IllegalArgumentException("Selected video does not contain an audio track.")
            extractor.selectTrack(audioIdx)
            val format = extractor.getTrackFormat(audioIdx)
            val audioMime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            val maxSize = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 512 * 1024
            val buffer = ByteBuffer.allocate(maxSize.coerceAtLeast(65536))
            val info = MediaCodec.BufferInfo()
            val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var muxerStarted = false
            var sampleCount = 0
            try {
                val outTrack = try {
                    muxer.addTrack(format)
                } catch (e: Exception) {
                    throw IllegalArgumentException(
                        "Audio codec '$audioMime' cannot be copied directly into .m4a (try a video with AAC audio)."
                    )
                }
                muxer.start()
                muxerStarted = true
                while (true) {
                    val sz = extractor.readSampleData(buffer, 0)
                    if (sz < 0) break
                    info.offset = 0; info.size = sz; info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                    info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                    muxer.writeSampleData(outTrack, buffer, info)
                    sampleCount++
                    extractor.advance()
                }
            } finally {
                if (muxerStarted && sampleCount > 0) runCatching { muxer.stop() }
                runCatching { muxer.release() }
            }
            require(sampleCount > 0 && outFile.exists() && outFile.length() > 0L) {
                "No audio frames could be extracted from this video."
            }
            VideoProcessOutput(outFile, "audio/mp4", "Extracted audio track losslessly (.m4a)", origBytes, outFile.length())
        } finally {
            runCatching { extractor.release() }
            tmp.delete()
        }
    }

    /** Losslessly trims or remuxes a video clip to universal MP4 between startSec and endSec. */
    fun trimOrRemuxVideo(context: Context, videoUri: Uri, startSec: Float?, endSec: Float?): Result<VideoProcessOutput> = runCatching {
        val (tmp, origBytes) = copyUriToTemp(context, videoUri)
        val outFile = File(context.cacheDir, "ToolVerse_Clip_${System.currentTimeMillis()}.mp4")
        val extractor = MediaExtractor()
        extractor.setDataSource(tmp.absolutePath)
        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false
        var writtenSamples = 0
        try {
            val trackMap = HashMap<Int, Int>()
            var maxBuf = 1024 * 1024
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    val added = runCatching { muxer.addTrack(f) }.getOrNull() ?: continue
                    extractor.selectTrack(i)
                    trackMap[i] = added
                    if (f.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBuf = maxOf(maxBuf, f.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                }
            }
            if (trackMap.isEmpty()) throw IllegalArgumentException("No MP4-compatible video/audio tracks found.")
            muxer.start()
            muxerStarted = true
            val startUs: Long = startSec?.let { (it * 1_000_000f).toLong().coerceAtLeast(0L) } ?: 0L
            val endUs: Long = endSec?.let { (it * 1_000_000f).toLong() } ?: Long.MAX_VALUE
            if (startUs > 0L) extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

            val buf = ByteBuffer.allocate(maxBuf)
            val info = MediaCodec.BufferInfo()
            var basePtsUs: Long? = null
            while (true) {
                val track = extractor.sampleTrackIndex
                if (track < 0) break
                val pts = extractor.sampleTime
                if (pts > endUs && writtenSamples > 0) break
                val sz = extractor.readSampleData(buf, 0)
                if (sz < 0) break
                val dstTrack = trackMap[track]
                if (dstTrack != null) {
                    val origin = basePtsUs ?: pts.also { basePtsUs = it }
                    info.offset = 0; info.size = sz
                    info.presentationTimeUs = (pts - origin).coerceAtLeast(0L)
                    info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                    muxer.writeSampleData(dstTrack, buf, info)
                    writtenSamples++
                }
                extractor.advance()
            }
            require(writtenSamples > 0) { "No frames were found in the selected range." }
            val label = if (startSec != null && endSec != null) {
                String.format(Locale.US, "Trimmed %.1fs → %.1fs (lossless MP4)", startSec, endSec)
            } else "Remuxed to universal MP4"
            VideoProcessOutput(outFile, "video/mp4", label, origBytes, outFile.length())
        } finally {
            if (muxerStarted && writtenSamples > 0) runCatching { muxer.stop() }
            runCatching { extractor.release() }
            runCatching { muxer.release() }
            tmp.delete()
        }
    }

    /** Creates a real looping animated GIF89a from a video clip segment. */
    fun videoToGif(
        context: Context,
        videoUri: Uri,
        startSec: Float,
        durationSec: Float,
        fps: Int = 6,
        targetWidth: Int = 320
    ): Result<VideoProcessOutput> = runCatching {
        val (tmp, origBytes) = copyUriToTemp(context, videoUri)
        val mmr = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        try {
            mmr.setDataSource(tmp.absolutePath)
            val totalMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 3000L
            val startMs = (startSec * 1000L).toLong().coerceIn(0L, (totalMs - 200L).coerceAtLeast(0L))
            val clipMs = (durationSec * 1000L).toLong().coerceIn(500L, 6000L).coerceAtMost(totalMs - startMs)
            val safeFps = fps.coerceIn(3, 10)
            val stepMs = 1000L / safeFps
            val count = (clipMs / stepMs).toInt().coerceIn(2, 48)
            for (i in 0 until count) {
                val tUs = (startMs + i * stepMs) * 1000L
                val raw = mmr.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                val ratio = raw.height.toFloat() / raw.width.coerceAtLeast(1).toFloat()
                val w = targetWidth.coerceIn(160, 480)
                val h = (w * ratio).toInt().coerceAtLeast(90)
                val scaled = raw.scale(w, h)
                frames.add(scaled)
                if (raw !== scaled) raw.recycle()
            }
            if (frames.isEmpty()) throw IllegalStateException("Could not extract frames from this video.")
            val outFile = File(context.cacheDir, "ToolVerse_${System.currentTimeMillis()}.gif")
            FileOutputStream(outFile).use { out ->
                GifEncoder.encodeAnimatedGif(frames, (100 / safeFps).coerceAtLeast(5), out)
            }
            VideoProcessOutput(outFile, "image/gif", "${frames.size} frames • ${safeFps} fps looping GIF", origBytes, outFile.length())
        } finally {
            frames.forEach { it.recycle() }
            mmr.release(); tmp.delete()
        }
    }

    /**
     * Re-encodes video frames into a compressed or aspect-reframed MP4 using MediaCodec AVC/H.264.
     * Supports Compress (downscale + lower bitrate) and Aspect Reframe (9:16, 1:1, 16:9).
     */
    fun reencodeVideoMp4(
        context: Context,
        videoUri: Uri,
        targetW: Int,
        targetH: Int,
        bitrateBps: Int,
        maxDurationSec: Float = 10f
    ): Result<VideoProcessOutput> = runCatching {
        val (tmp, origBytes) = copyUriToTemp(context, videoUri)
        val outFile = File(context.cacheDir, "ToolVerse_Encoded_${System.currentTimeMillis()}.mp4")
        val mmr = MediaMetadataRetriever()
        val safeW = (targetW / 16) * 16
        val safeH = (targetH / 16) * 16
        val fps = 12
        val mime = MediaFormat.MIMETYPE_VIDEO_AVC
        val format = MediaFormat.createVideoFormat(mime, safeW, safeH).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps.coerceIn(300_000, 4_000_000))
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val encoder = MediaCodec.createEncoderByType(mime)
        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var trackIdx = -1
        var muxerStarted = false
        var writtenFrames = 0
        val info = MediaCodec.BufferInfo()
        val canvasBmp = createBitmap(safeW, safeH)
        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
            mmr.setDataSource(tmp.absolutePath)
            val totalMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 3000L
            val clipMs = totalMs.coerceAtMost((maxDurationSec * 1000L).toLong())
            val frameCount = ((clipMs * fps) / 1000L).toInt().coerceIn(4, 150)

            val canvas = Canvas(canvasBmp)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            val argb = IntArray(safeW * safeH)

            fun drain(eos: Boolean) {
                var idlePolls = 0
                while (idlePolls < 120) {
                    val outIdx = encoder.dequeueOutputBuffer(info, 10_000)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            idlePolls = 0
                            if (!muxerStarted) {
                                trackIdx = muxer.addTrack(encoder.outputFormat)
                                muxer.start(); muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            idlePolls = 0
                            val buf = encoder.getOutputBuffer(outIdx)
                            if (buf != null && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && info.size > 0 && muxerStarted) {
                                buf.position(info.offset); buf.limit(info.offset + info.size)
                                muxer.writeSampleData(trackIdx, buf, info)
                                writtenFrames++
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                        }
                        else -> if (!eos) return else idlePolls++
                    }
                }
            }

            for (i in 0 until frameCount) {
                val ptsUs = (i * 1_000_000L) / fps
                val raw = mmr.getFrameAtTime(ptsUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (raw != null) {
                    canvas.drawColor(Color.BLACK)
                    val scale = minOf(safeW.toFloat() / raw.width, safeH.toFloat() / raw.height)
                    val dw = raw.width * scale
                    val dh = raw.height * scale
                    canvas.drawBitmap(raw, null, RectF((safeW - dw) / 2f, (safeH - dh) / 2f, (safeW + dw) / 2f, (safeH + dh) / 2f), paint)
                    raw.recycle()
                }
                canvasBmp.getPixels(argb, 0, safeW, 0, 0, safeW, safeH)
                val inIdx = encoder.dequeueInputBuffer(20_000)
                if (inIdx >= 0) {
                    val inBuf = encoder.getInputBuffer(inIdx)
                    if (inBuf != null) {
                        inBuf.clear()
                        val yuv = encodeYuv420SemiPlanar(argb, safeW, safeH)
                        val bytesToCopy = yuv.size.coerceAtMost(inBuf.capacity())
                        inBuf.put(yuv, 0, bytesToCopy)
                        encoder.queueInputBuffer(inIdx, 0, bytesToCopy, ptsUs, 0)
                    }
                }
                drain(false)
            }
            val eosIdx = encoder.dequeueInputBuffer(20_000)
            if (eosIdx >= 0) {
                encoder.queueInputBuffer(eosIdx, 0, 0, (frameCount * 1_000_000L) / fps, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            drain(true)
            require(writtenFrames > 0) { "Hardware video encoder produced no frames for this device/clip." }
            VideoProcessOutput(outFile, "video/mp4", "${safeW}×${safeH} H.264 • ${bitrateBps / 1000} kbps • $frameCount frames", origBytes, outFile.length())
        } finally {
            canvasBmp.recycle()
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted && writtenFrames > 0) runCatching { muxer.stop() }
            runCatching { muxer.release() }
            runCatching { mmr.release() }
            tmp.delete()
        }
    }

    private fun encodeYuv420SemiPlanar(argb: IntArray, width: Int, height: Int): ByteArray {
        val frameSize = width * height
        val yuv = ByteArray(frameSize * 3 / 2)
        var yIdx = 0
        var uvIdx = frameSize
        for (j in 0 until height) {
            for (i in 0 until width) {
                val c = argb[j * width + i]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yIdx++] = y.coerceIn(0, 255).toByte()
                if (j % 2 == 0 && i % 2 == 0 && uvIdx + 1 < yuv.size) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    yuv[uvIdx++] = u.coerceIn(0, 255).toByte()
                    yuv[uvIdx++] = v.coerceIn(0, 255).toByte()
                }
            }
        }
        return yuv
    }

    /** Generates timestamped .SRT or .VTT subtitles from audio/video using Gemini Multimodal. */
    suspend fun generateSubtitlesWithGemini(context: Context, mediaUri: Uri, format: String = "SRT"): Result<String> {
        val (tmp, size) = try {
            copyUriToTemp(context, mediaUri, "media")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            val mime = context.contentResolver.getType(mediaUri) ?: "audio/mp4"
            if (size > 10 * 1024 * 1024) {
                return Result.failure(IllegalArgumentException("Please select a clip under 10 MB for subtitle transcription."))
            }
            val payloadBytes = tmp.readBytes()
            val prompt = if (format.equals("VTT", true)) {
                "Transcribe the speech in this media into a valid WebVTT (.vtt) subtitle file starting with WEBVTT and accurate HH:MM:SS.mmm timestamps. Output ONLY the VTT content without markdown fences."
            } else {
                "Transcribe the speech in this media into a valid SubRip (.srt) subtitle file with numbered cues and HH:MM:SS,mmm --> HH:MM:SS,mmm timestamps. Output ONLY the SRT content without markdown fences."
            }
            val inputContent = content("user") {
                inlineData(payloadBytes, mime)
                text(prompt)
            }
            val raw = com.example.firebase.AiClientHelper.streamMultimodalWithFallback(inputContent)
            val cleaned = com.example.firebase.AiClientHelper.stripFileCodeFence(raw)
            if (cleaned.isBlank()) Result.failure(IllegalStateException("No speech detected or empty transcript."))
            else Result.success(cleaned)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(com.example.firebase.AiClientHelper.formatAiError(e), e))
        } finally {
            tmp.delete()
        }
    }
}
