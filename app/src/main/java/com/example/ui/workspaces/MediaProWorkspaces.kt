package com.example.ui.workspaces

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.AudioDspEngine
import com.example.engine.AudioProcessOutput
import com.example.engine.MediaProcessingEngine
import com.example.engine.PdfAndImageStudioEngine
import com.example.engine.VideoAndSubtitleEngine
import com.example.engine.VideoProcessOutput
import com.example.registry.ToolWorkspaceType
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.copyToClipboard
import com.example.ui.components.shareTextContent
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun VideoStudioWorkspace(mode: ToolWorkspaceType, onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var durationSec by remember { mutableFloatStateOf(0f) }
    var startSec by remember { mutableFloatStateOf(0f) }
    var endSec by remember { mutableFloatStateOf(5f) }
    var fps by remember { mutableIntStateOf(6) }
    var bitrateKbps by remember { mutableIntStateOf(900) }
    var aspectPreset by remember { mutableStateOf("9:16") }
    var isBusy by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf<VideoProcessOutput?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            videoUri = uri; output = null; errorMsg = null
            scope.launch {
                val dur = withContext(Dispatchers.IO) { VideoAndSubtitleEngine.getMediaDurationSec(context, uri) }
                durationSec = dur.coerceAtLeast(1f)
                startSec = 0f
                endSec = dur.coerceIn(1f, if (mode == ToolWorkspaceType.VIDEO_TO_GIF) 4f else dur.coerceAtLeast(1f))
            }
        }
    }

    val buttonLabel = when (mode) {
        ToolWorkspaceType.VIDEO_COMPRESSOR -> "Compress to H.264 MP4"
        ToolWorkspaceType.VIDEO_TO_AUDIO -> "Extract Audio Track (.m4a)"
        ToolWorkspaceType.VIDEO_TRIMMER -> "Trim Video Losslessly"
        ToolWorkspaceType.VIDEO_TO_GIF -> "Create Animated GIF"
        ToolWorkspaceType.VIDEO_ASPECT_RESIZER -> "Reframe to $aspectPreset MP4"
        else -> "Convert to Universal MP4"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = { picker.launch(arrayOf("video/*")) },
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp).testTag("video_pick_btn")
        ) {
            Icon(Icons.Outlined.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (videoUri == null) "Select Video File" else "Video Loaded (${String.format(Locale.US, "%.1f", durationSec)}s)")
        }

        if (videoUri != null && (mode == ToolWorkspaceType.VIDEO_TRIMMER || mode == ToolWorkspaceType.VIDEO_TO_GIF)) {
            val maxDur = durationSec.coerceAtLeast(1f)
            Text("Start: ${String.format(Locale.US, "%.1f", startSec)}s", style = MaterialTheme.typography.labelLarge)
            Slider(value = startSec.coerceIn(0f, maxDur), onValueChange = { startSec = it.coerceIn(0f, (endSec - 0.5f).coerceAtLeast(0f)) }, valueRange = 0f..maxDur)
            Text("End: ${String.format(Locale.US, "%.1f", endSec)}s", style = MaterialTheme.typography.labelLarge)
            Slider(value = endSec.coerceIn(0f, maxDur), onValueChange = { endSec = it.coerceIn((startSec + 0.5f).coerceAtMost(maxDur), maxDur) }, valueRange = 0f..maxDur)
        }
        if (mode == ToolWorkspaceType.VIDEO_TO_GIF) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(4, 6, 8, 10).forEach { f -> FilterChip(selected = fps == f, onClick = { fps = f }, label = { Text("$f fps") }) }
            }
        }
        if (mode == ToolWorkspaceType.VIDEO_COMPRESSOR) {
            Text("Target Bitrate: $bitrateKbps kbps (first 10s preview clip)", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(500, 900, 1500).forEach { b -> FilterChip(selected = bitrateKbps == b, onClick = { bitrateKbps = b }, label = { Text("$b kbps") }) }
            }
        }
        if (mode == ToolWorkspaceType.VIDEO_ASPECT_RESIZER) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("9:16", "1:1", "16:9").forEach { p -> FilterChip(selected = aspectPreset == p, onClick = { aspectPreset = p }, label = { Text(p) }) }
            }
        }

        GradientPrimaryButton(
            text = if (isBusy) "Processing Media..." else buttonLabel,
            leadingIcon = Icons.Outlined.Videocam,
            enabled = !isBusy && videoUri != null,
            isLoading = isBusy,
            onClick = {
                val uri = videoUri ?: return@GradientPrimaryButton
                isBusy = true; errorMsg = null; output = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        when (mode) {
                            ToolWorkspaceType.VIDEO_TO_AUDIO -> VideoAndSubtitleEngine.extractAudioToM4a(context, uri)
                            ToolWorkspaceType.VIDEO_TRIMMER -> VideoAndSubtitleEngine.trimOrRemuxVideo(context, uri, startSec, endSec)
                            ToolWorkspaceType.VIDEO_CONVERTER -> VideoAndSubtitleEngine.trimOrRemuxVideo(context, uri, null, null)
                            ToolWorkspaceType.VIDEO_TO_GIF -> VideoAndSubtitleEngine.videoToGif(context, uri, startSec, (endSec - startSec).coerceAtLeast(1f), fps)
                            ToolWorkspaceType.VIDEO_COMPRESSOR -> VideoAndSubtitleEngine.reencodeVideoMp4(context, uri, 640, 360, bitrateKbps * 1000)
                            else -> {
                                val (tw, th) = when (aspectPreset) {
                                    "9:16" -> 544 to 960
                                    "1:1" -> 640 to 640
                                    else -> 960 to 544
                                }
                                VideoAndSubtitleEngine.reencodeVideoMp4(context, uri, tw, th, 1_200_000)
                            }
                        }
                    }
                    isBusy = false
                    res.onSuccess { output = it; onToast("Done: ${it.summary}") }.onFailure { errorMsg = it.message ?: "Processing failed." }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("video_run_btn")
        )
        errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        output?.let { out ->
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(out.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("${MediaProcessingEngine.formatBytes(out.originalBytes)} → ${MediaProcessingEngine.formatBytes(out.outputBytes)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val msg = withContext(Dispatchers.IO) { PdfAndImageStudioEngine.saveFileToDownloads(context, out.file, out.file.name, out.mimeType) }
                                onToast(msg.getOrElse { it.message ?: "Save failed" })
                            }
                        },
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Save to Downloads") }
                }
            }
        }
    }
}

@Composable
fun AudioStudioWorkspace(mode: ToolWorkspaceType, onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var audioUri by remember { mutableStateOf<Uri?>(null) }
    var durationSec by remember { mutableFloatStateOf(10f) }
    var bitrateKbps by remember { mutableIntStateOf(64) }
    var gateDb by remember { mutableFloatStateOf(-42f) }
    var targetDb by remember { mutableFloatStateOf(-14f) }
    var speed by remember { mutableFloatStateOf(1.25f) }
    var startSec by remember { mutableFloatStateOf(0f) }
    var endSec by remember { mutableFloatStateOf(10f) }
    var silenceDb by remember { mutableFloatStateOf(-38f) }
    var isBusy by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf<AudioProcessOutput?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            audioUri = uri; output = null; errorMsg = null
            scope.launch {
                val dur = withContext(Dispatchers.IO) { VideoAndSubtitleEngine.getMediaDurationSec(context, uri) }
                if (dur > 0f) { durationSec = dur; startSec = 0f; endSec = dur }
            }
        }
    }

    val btnLabel = when (mode) {
        ToolWorkspaceType.AUDIO_COMPRESSOR -> "Compress Audio to M4A"
        ToolWorkspaceType.WAV_TO_AAC -> "Convert WAV to M4A/AAC"
        ToolWorkspaceType.AUDIO_CLEANER -> "Clean Noise & Export WAV"
        ToolWorkspaceType.AUDIO_NORMALIZER -> "Normalize Loudness (WAV)"
        ToolWorkspaceType.AUDIO_TRIMMER -> "Trim Audio Segment (WAV)"
        ToolWorkspaceType.AUDIO_SPEED -> "Change Speed & Export WAV"
        else -> "Remove Silence (WAV)"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = { picker.launch(arrayOf("audio/*")) },
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp).testTag("audio_pick_btn")
        ) {
            Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (audioUri == null) "Select Audio File (WAV/MP3/M4A)" else "Audio Loaded (${String.format(Locale.US, "%.1f", durationSec)}s)")
        }

        when (mode) {
            ToolWorkspaceType.AUDIO_COMPRESSOR, ToolWorkspaceType.WAV_TO_AAC -> {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(48, 64, 96, 128).forEach { b -> FilterChip(selected = bitrateKbps == b, onClick = { bitrateKbps = b }, label = { Text("$b kbps") }) }
                }
            }
            ToolWorkspaceType.AUDIO_CLEANER -> {
                Text("Noise Gate Threshold: ${gateDb.toInt()} dB", style = MaterialTheme.typography.labelLarge)
                Slider(value = gateDb, onValueChange = { gateDb = it }, valueRange = -60f..-24f)
            }
            ToolWorkspaceType.AUDIO_NORMALIZER -> {
                Text("Target RMS Loudness: ${targetDb.toInt()} dBFS", style = MaterialTheme.typography.labelLarge)
                Slider(value = targetDb, onValueChange = { targetDb = it }, valueRange = -24f..-8f)
            }
            ToolWorkspaceType.AUDIO_SPEED -> {
                Text("Playback Speed: ${String.format(Locale.US, "%.2f", speed)}×", style = MaterialTheme.typography.labelLarge)
                Slider(value = speed, onValueChange = { speed = it }, valueRange = 0.5f..2.0f)
            }
            ToolWorkspaceType.AUDIO_TRIMMER -> {
                val maxDur = durationSec.coerceAtLeast(1f)
                Text("Start: ${String.format(Locale.US, "%.1f", startSec)}s  →  End: ${String.format(Locale.US, "%.1f", endSec)}s", style = MaterialTheme.typography.labelLarge)
                Slider(value = startSec.coerceIn(0f, maxDur), onValueChange = { startSec = it.coerceIn(0f, (endSec - 0.5f).coerceAtLeast(0f)) }, valueRange = 0f..maxDur)
                Slider(value = endSec.coerceIn(0f, maxDur), onValueChange = { endSec = it.coerceIn((startSec + 0.5f).coerceAtMost(maxDur), maxDur) }, valueRange = 0f..maxDur)
            }
            else -> {
                Text("Silence Threshold: ${silenceDb.toInt()} dB", style = MaterialTheme.typography.labelLarge)
                Slider(value = silenceDb, onValueChange = { silenceDb = it }, valueRange = -55f..-22f)
            }
        }

        GradientPrimaryButton(
            text = if (isBusy) "Processing Audio..." else btnLabel,
            leadingIcon = Icons.Outlined.GraphicEq,
            enabled = !isBusy && audioUri != null,
            isLoading = isBusy,
            onClick = {
                val uri = audioUri ?: return@GradientPrimaryButton
                isBusy = true; errorMsg = null; output = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        val decoded = AudioDspEngine.decodeToPcm(context, uri)
                        decoded.mapCatching { (pcm, origBytes) ->
                            when (mode) {
                                ToolWorkspaceType.AUDIO_COMPRESSOR, ToolWorkspaceType.WAV_TO_AAC ->
                                    AudioDspEngine.encodePcmToAacM4a(context, pcm, bitrateKbps * 1000, origBytes).getOrThrow()
                                ToolWorkspaceType.AUDIO_CLEANER -> AudioDspEngine.cleanVoiceNoise(context, pcm, gateDb, origBytes)
                                ToolWorkspaceType.AUDIO_NORMALIZER -> AudioDspEngine.normalizeLoudness(context, pcm, targetDb, origBytes)
                                ToolWorkspaceType.AUDIO_TRIMMER -> AudioDspEngine.trimAudio(context, pcm, startSec, endSec, origBytes)
                                ToolWorkspaceType.AUDIO_SPEED -> AudioDspEngine.changeSpeed(context, pcm, speed, origBytes)
                                else -> AudioDspEngine.removeSilence(context, pcm, silenceDb, 350, origBytes)
                            }
                        }
                    }
                    isBusy = false
                    res.onSuccess { output = it; onToast(it.summary) }.onFailure { errorMsg = it.message ?: "Audio processing failed." }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("audio_run_btn")
        )
        errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        output?.let { out ->
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(out.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("${MediaProcessingEngine.formatBytes(out.originalBytes)} → ${MediaProcessingEngine.formatBytes(out.outputBytes)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val msg = withContext(Dispatchers.IO) { PdfAndImageStudioEngine.saveFileToDownloads(context, out.file, out.file.name, out.mimeType) }
                                onToast(msg.getOrElse { it.message ?: "Save failed" })
                            }
                        },
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Save Audio to Downloads") }
                }
            }
        }
    }
}

@Composable
fun SubtitleGeneratorWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mediaUri by remember { mutableStateOf<Uri?>(null) }
    var format by remember { mutableStateOf("SRT") }
    var isBusy by remember { mutableStateOf(false) }
    var transcript by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { mediaUri = uri; transcript = null; errorMsg = null }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = { picker.launch(arrayOf("audio/*", "video/*")) },
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp).testTag("subtitle_pick_btn")
        ) {
            Icon(Icons.Outlined.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (mediaUri == null) "Select Audio / Video (< 10 MB)" else "Media Ready ✓")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = format == "SRT", onClick = { format = "SRT" }, label = { Text("SRT Format") })
            FilterChip(selected = format == "VTT", onClick = { format = "VTT" }, label = { Text("WebVTT Format") })
        }
        GradientPrimaryButton(
            text = if (isBusy) "Transcribing with Gemini..." else "Generate $format Subtitles",
            leadingIcon = Icons.Outlined.Subtitles,
            enabled = !isBusy && mediaUri != null,
            isLoading = isBusy,
            onClick = {
                val uri = mediaUri ?: return@GradientPrimaryButton
                isBusy = true; errorMsg = null; transcript = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) { VideoAndSubtitleEngine.generateSubtitlesWithGemini(context, uri, format) }
                    isBusy = false
                    res.onSuccess { transcript = it; onToast("$format captions ready") }.onFailure { errorMsg = it.message }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("subtitle_run_btn")
        )
        errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        transcript?.let { sub ->
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(sub.take(3500), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { copyToClipboard(context, "Subtitles", sub); onToast("Copied") }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Copy")
                        }
                        OutlinedButton(onClick = { shareTextContent(context, "captions.${format.lowercase()}", sub) }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Share")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val f = File(context.cacheDir, "ToolVerse_Captions_${System.currentTimeMillis()}.${format.lowercase()}").apply { writeText(sub) }
                                val msg = withContext(Dispatchers.IO) { PdfAndImageStudioEngine.saveFileToDownloads(context, f, f.name, "text/plain") }
                                onToast(msg.getOrElse { it.message ?: "Save failed" })
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Save .$format File") }
                }
            }
        }
    }
}
