package com.example.ui.workspaces

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.core.graphics.toColorInt
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.CompressedPdfResult
import com.example.engine.HealthAndUnitEngine
import com.example.engine.ImageFilterPreset
import com.example.engine.MediaProcessingEngine
import com.example.engine.PdfAndImageStudioEngine
import com.example.engine.QrCodeEngine
import com.example.engine.TextDevSecurityEngine
import com.example.firebase.AiClientHelper
import com.example.registry.ToolDefinition
import com.example.ui.components.AnalyticsCard
import com.example.ui.components.BarMetricItem
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.HorizontalProgressBars
import com.example.ui.components.SpectrumMeterBar
import com.example.ui.components.copyToClipboard
import com.example.ui.components.shareTextContent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TvError
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvSecondary
import com.example.ui.theme.TvSuccess
import com.example.ui.theme.TvWarning
import com.example.viewmodel.AiTextUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun PdfCompressorWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var quality by remember { mutableFloatStateOf(55f) }
    var scale by remember { mutableFloatStateOf(0.72f) }
    var isWorking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<CompressedPdfResult?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            isWorking = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    MediaProcessingEngine.compressPdf(context, uri, scale, quality.toInt())
                }
                isWorking = false
                res.onSuccess { result = it; onToast("Compressed ${it.pageCount} page(s)") }
                    .onFailure { onToast(it.message ?: "PDF compression failed.") }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Image Quality: ${quality.toInt()}%", style = MaterialTheme.typography.labelLarge)
                Slider(value = quality, onValueChange = { quality = it }, valueRange = 25f..90f)
                Text("Resolution Scale: ${(scale * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                Slider(value = scale, onValueChange = { scale = it }, valueRange = 0.4f..1.0f)
            }
        }
        GradientPrimaryButton(
            text = if (isWorking) "Compressing PDF..." else "Pick PDF & Compress",
            leadingIcon = Icons.Outlined.PictureAsPdf,
            enabled = !isWorking,
            isLoading = isWorking,
            onClick = { picker.launch(arrayOf("application/pdf")) },
            modifier = Modifier.fillMaxWidth().testTag("pick_pdf_btn")
        )
        result?.let { r ->
            val savedPct = if (r.originalBytes > 0) ((r.originalBytes - r.compressedBytes) * 100 / r.originalBytes) else 0L
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Compressed ${r.pageCount} page(s)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    val maxB = maxOf(r.originalBytes, r.compressedBytes, 1L).toDouble()
                    HorizontalProgressBars(
                        items = listOf(
                            BarMetricItem("Original PDF", r.originalBytes.toDouble(), MediaProcessingEngine.formatBytes(r.originalBytes), TvSecondary, maxB),
                            BarMetricItem("Compressed PDF", r.compressedBytes.toDouble(), MediaProcessingEngine.formatBytes(r.compressedBytes), if (savedPct >= 0) TvSuccess else TvWarning, maxB)
                        )
                    )
                    Text("${MediaProcessingEngine.formatBytes(r.originalBytes)} → ${MediaProcessingEngine.formatBytes(r.compressedBytes)} ($savedPct% saved)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    r.previewBitmap?.let { bmp ->
                        Image(bitmap = bmp.asImageBitmap(), contentDescription = "First page preview", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp)))
                    }
                    Text("Saved locally to app cache: ${r.outputFile.name}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    GradientPrimaryButton(
                        text = "Save PDF to Downloads",
                        leadingIcon = Icons.Outlined.Download,
                        onClick = {
                            scope.launch {
                                val msg = withContext(Dispatchers.IO) {
                                    PdfAndImageStudioEngine.savePdfToDownloads(
                                        context, r.outputFile, "ToolVerse_Compressed_${System.currentTimeMillis()}.pdf"
                                    )
                                }
                                msg.onSuccess(onToast).onFailure { onToast(it.message ?: "Save failed.") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_compressed_pdf_btn")
                    )
                }
            }
        }
    }
}

@Composable
fun ImageResizerWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceBmp by remember { mutableStateOf<Bitmap?>(null) }
    var targetWidth by remember { mutableStateOf("1080") }
    var targetHeight by remember { mutableStateOf("1080") }
    var quality by remember { mutableFloatStateOf(82f) }
    var format by remember { mutableStateOf("JPEG") }
    var outBytes by remember { mutableStateOf<ByteArray?>(null) }
    var outBmp by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) { MediaProcessingEngine.decodeBitmap(context, uri) }
                res.onSuccess { (bmp, _) ->
                    sourceBmp = bmp; outBmp = null; outBytes = null
                    targetWidth = bmp.width.toString(); targetHeight = bmp.height.toString()
                }.onFailure { onToast(it.message ?: "Failed to load image.") }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pick_image_resize_btn")
        ) {
            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (sourceBmp == null) "Select Photo from Gallery" else "Replace Photo (${sourceBmp!!.width}×${sourceBmp!!.height})")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumField("Width (px)", targetWidth, Modifier.weight(1f)) { targetWidth = it }
            NumField("Height (px)", targetHeight, Modifier.weight(1f)) { targetHeight = it }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("JPEG", "PNG", "WEBP").forEach { f ->
                FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f) })
            }
        }
        if (format != "PNG") {
            Text("Quality: ${quality.toInt()}%", style = MaterialTheme.typography.labelLarge)
            Slider(value = quality, onValueChange = { quality = it }, valueRange = 20f..100f)
        }
        Button(
            onClick = {
                val src = sourceBmp ?: return@Button
                val fmt = when (format) {
                    "PNG" -> Bitmap.CompressFormat.PNG
                    "WEBP" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
                    else -> Bitmap.CompressFormat.JPEG
                }
                scope.launch {
                    val processed = withContext(Dispatchers.Default) {
                        MediaProcessingEngine.resizeAndCompress(src, targetWidth.toIntOrNull() ?: src.width, targetHeight.toIntOrNull() ?: src.height, fmt, quality.toInt())
                    }
                    outBmp = processed.bitmap; outBytes = processed.bytes
                    onToast("Ready: ${processed.width}×${processed.height} (${MediaProcessingEngine.formatBytes(processed.bytes.size.toLong())})")
                }
            },
            enabled = sourceBmp != null,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("Resize & Compress") }

        outBmp?.let { bmp ->
            Image(bitmap = bmp.asImageBitmap(), contentDescription = "Resized preview", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(16.dp)))
            val bytes = outBytes
            if (bytes != null) {
                Button(
                    onClick = {
                        val mime = if (format == "PNG") "image/png" else if (format == "WEBP") "image/webp" else "image/jpeg"
                        val ext = format.lowercase()
                        scope.launch {
                            val msg = withContext(Dispatchers.IO) {
                                MediaProcessingEngine.saveImageToGallery(context, bytes, "ToolVerse_Resized_${System.currentTimeMillis()}.$ext", mime)
                            }
                            msg.onSuccess { onToast(it) }.onFailure { onToast(it.message ?: "Save failed.") }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save to Gallery (${MediaProcessingEngine.formatBytes(bytes.size.toLong())})")
                }
            }
        }
    }
}

@Composable
fun ImageFilterStudioWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceBmp by remember { mutableStateOf<Bitmap?>(null) }
    var preset by remember { mutableStateOf(ImageFilterPreset.ORIGINAL) }
    var rotateDeg by remember { mutableFloatStateOf(0f) }
    var watermark by remember { mutableStateOf("") }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var palette by remember { mutableStateOf<List<String>>(emptyList()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) { MediaProcessingEngine.decodeBitmap(context, uri, 1280) }
                res.onSuccess { (bmp, _) ->
                    sourceBmp = bmp; rotateDeg = 0f; preset = ImageFilterPreset.ORIGINAL
                    palette = withContext(Dispatchers.Default) { MediaProcessingEngine.extractDominantColors(bmp) }
                }.onFailure { onToast(it.message ?: "Load failed") }
            }
        }
    }

    LaunchedEffect(sourceBmp, preset, rotateDeg, watermark) {
        val src = sourceBmp ?: return@LaunchedEffect
        previewBmp = withContext(Dispatchers.Default) { MediaProcessingEngine.applyFilterAndTransform(src, preset, rotateDeg, watermark) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) { Text(if (sourceBmp == null) "Pick Photo to Edit" else "Change Photo") }

        previewBmp?.let { bmp ->
            Image(bitmap = bmp.asImageBitmap(), contentDescription = "Filtered image", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(18.dp)))
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ImageFilterPreset.entries) { p ->
                FilterChip(selected = preset == p, onClick = { preset = p }, label = { Text(p.label) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = watermark, onValueChange = { watermark = it }, label = { Text("Watermark text (optional)") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { rotateDeg = (rotateDeg + 90f) % 360f }, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(52.dp)) {
                Icon(Icons.Outlined.RotateRight, contentDescription = "Rotate 90°")
            }
        }
        if (palette.isNotEmpty()) {
            Text("Dominant Palette", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                palette.forEach { hex ->
                    val col = Color(hex.toColorInt())
                    Surface(onClick = { copyToClipboard(context, "Hex", hex); onToast("Copied $hex") }, shape = RoundedCornerShape(10.dp), color = col, modifier = Modifier.size(48.dp)) {}
                }
            }
        }
        previewBmp?.let { bmp ->
            Button(
                onClick = {
                    scope.launch {
                        val msg = withContext(Dispatchers.IO) {
                            val bos = ByteArrayOutputStream()
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
                            MediaProcessingEngine.saveImageToGallery(context, bos.toByteArray(), "ToolVerse_Edit_${System.currentTimeMillis()}.png", "image/png")
                        }
                        msg.onSuccess { onToast(it) }.onFailure { onToast(it.message ?: "Save failed.") }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Edited PNG")
            }
        }
    }
}

@Composable
fun QrGeneratorWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("https://toolverse.app") }
    var darkStyle by remember { mutableStateOf(true) }
    var qrBmp by remember { mutableStateOf<Bitmap?>(null) }
    var qrError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(text, darkStyle) {
        QrCodeEngine.generateBitmap(
            content = text,
            pixelSize = 720,
            fgColor = if (darkStyle) "#17152B".toColorInt() else "#6C4DFF".toColorInt(),
            bgColor = android.graphics.Color.WHITE
        ).onSuccess { qrBmp = it; qrError = null }
            .onFailure { qrBmp = null; qrError = it.message }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("URL or text (max ${QrCodeEngine.maxUtf8Bytes()} UTF-8 bytes)") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("qr_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(selected = darkStyle, onClick = { darkStyle = true }, label = { Text("Classic Dark") })
            FilterChip(selected = !darkStyle, onClick = { darkStyle = false }, label = { Text("ToolVerse Indigo") })
        }
        qrError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        qrBmp?.let { bmp ->
            Surface(shape = RoundedCornerShape(22.dp), color = Color.White, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shadowElevation = 8.dp, modifier = Modifier.padding(8.dp)) {
                Image(bitmap = bmp.asImageBitmap(), contentDescription = "Generated QR Code", modifier = Modifier.size(230.dp).padding(14.dp))
            }
            GradientPrimaryButton(
                text = "Save QR PNG to Gallery",
                leadingIcon = Icons.Outlined.Download,
                onClick = {
                    scope.launch {
                        val msg = withContext(Dispatchers.IO) {
                            val bos = ByteArrayOutputStream()
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
                            MediaProcessingEngine.saveImageToGallery(context, bos.toByteArray(), "ToolVerse_QR_${System.currentTimeMillis()}.png", "image/png")
                        }
                        msg.onSuccess { onToast(it) }.onFailure { onToast(it.message ?: "Failed to save QR") }
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("qr_save_btn")
            )
        }
    }
}

@Composable
fun JsonFormatterWorkspace(onSaveReport: (String, String, String) -> Unit, onToast: (String) -> Unit) {
    val context = LocalContext.current
    var raw by remember { mutableStateOf("{\"app\":\"ToolVerse\",\"tools\":250,\"ready\":true}") }
    var minify by remember { mutableStateOf(false) }
    var sortKeys by remember { mutableStateOf(false) }
    val res = remember(raw, minify, sortKeys) { TextDevSecurityEngine.formatJson(raw, 2, minify, sortKeys) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = raw,
            onValueChange = { raw = it },
            label = { Text("JSON Input") },
            minLines = 4,
            maxLines = 8,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
            modifier = Modifier.fillMaxWidth().testTag("json_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !minify, onClick = { minify = false }, label = { Text("Pretty") })
            FilterChip(selected = minify, onClick = { minify = true }, label = { Text("Minify") })
            FilterChip(selected = sortKeys, onClick = { sortKeys = !sortKeys }, label = { Text("Sort Keys") })
        }
        if (res.isValid) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(res.stats.joinToString(" • ") { "${it.first}: ${it.second}" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(res.formatted, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { copyToClipboard(context, "JSON", res.formatted); onToast("Copied JSON") }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Copy")
                        }
                        Button(onClick = { onSaveReport("Formatted JSON", "Valid JSON (${res.formatted.length} chars)", res.formatted) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Save") }
                    }
                }
            }
        } else {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Text(res.error ?: "Invalid JSON", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(14.dp))
            }
        }
    }
}

@Composable
fun DeveloperUtilityWorkspace(tool: ToolDefinition, onToast: (String) -> Unit) {
    val context = LocalContext.current
    val slug = (tool.name + " " + tool.slug).lowercase()
    var input by remember(tool.id) { mutableStateOf(if ("color" in slug || "hex" in slug) "#6C4DFF" else if ("time" in slug || "epoch" in slug) (System.currentTimeMillis() / 1000).toString() else "Hello ToolVerse!") }
    var second by remember(tool.id) { mutableStateOf(if ("regex" in slug) "\\b[A-Za-z]+\\b" else "newsletter") }
    var third by remember(tool.id) { mutableStateOf("email") }
    var fourth by remember(tool.id) { mutableStateOf("launch") }
    var output by remember(tool.id) { mutableStateOf("") }

    val actions = listOf(
        "Base64 Enc" to { TextDevSecurityEngine.encodeBase64(input) },
        "Base64 Dec" to { TextDevSecurityEngine.decodeBase64(input) },
        "URL Enc" to { TextDevSecurityEngine.encodeUrl(input) },
        "URL Dec" to { TextDevSecurityEngine.decodeUrl(input) },
        "SHA-256" to { TextDevSecurityEngine.hashText(input, "SHA-256") },
        "MD5" to { TextDevSecurityEngine.hashText(input, "MD5") },
        "5 UUIDs" to { TextDevSecurityEngine.generateUuids(5) },
        "Decode JWT" to { TextDevSecurityEngine.decodeJwt(input) },
        "Test Regex" to { TextDevSecurityEngine.testRegex(second, input) },
        "Format SQL" to { TextDevSecurityEngine.formatSql(input) },
        "Color HEX" to { TextDevSecurityEngine.convertHexColor(input) },
        "Timestamp" to { TextDevSecurityEngine.convertTimestamp(input) },
        "Build UTM" to { TextDevSecurityEngine.buildUtmUrl(input, second, third, fourth) }
    )
    val primaryLabel = remember(tool.id) {
        when {
            "url" in slug && "decode" in slug -> "URL Dec"
            "url" in slug -> "URL Enc"
            "base64" in slug && "decode" in slug -> "Base64 Dec"
            "base64" in slug -> "Base64 Enc"
            "md5" in slug -> "MD5"
            "sha" in slug || "hash" in slug -> "SHA-256"
            "uuid" in slug || "guid" in slug -> "5 UUIDs"
            "jwt" in slug -> "Decode JWT"
            "regex" in slug -> "Test Regex"
            "sql" in slug -> "Format SQL"
            "color" in slug || "hex" in slug -> "Color HEX"
            "time" in slug || "epoch" in slug -> "Timestamp"
            "utm" in slug -> "Build UTM"
            else -> "Base64 Enc"
        }
    }
    val orderedActions = remember(tool.id, primaryLabel, input, second, third, fourth) {
        actions.sortedBy { if (it.first == primaryLabel) 0 else 1 }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(value = input, onValueChange = { input = it }, label = { Text("Input / URL / Pattern Target") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
        if ("regex" in slug) OutlinedTextField(value = second, onValueChange = { second = it }, label = { Text("Regex Pattern") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if ("utm" in slug) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = second, onValueChange = { second = it }, label = { Text("Source") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = third, onValueChange = { third = it }, label = { Text("Medium") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = fourth, onValueChange = { fourth = it }, label = { Text("Campaign") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(orderedActions, key = { it.first }) { (label, action) ->
                if (label == primaryLabel) {
                    Button(onClick = { output = action() }) { Text(label) }
                } else {
                    OutlinedButton(onClick = { output = action() }) { Text(label) }
                }
            }
        }
        if (output.isNotEmpty()) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(output, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { copyToClipboard(context, tool.name, output); onToast("Copied output") }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Copy")
                        }
                        OutlinedButton(onClick = { shareTextContent(context, tool.name, output) }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Share")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TextProcessorWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("ToolVerse makes everyday writing, formatting, and analysis fast and private.") }
    val stats = remember(text) { TextDevSecurityEngine.analyzeText(text) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Enter or paste text") }, minLines = 5, maxLines = 10, modifier = Modifier.fillMaxWidth())
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(selected = false, onClick = { text = text.uppercase() }, label = { Text("UPPER") }) }
            item { FilterChip(selected = false, onClick = { text = text.lowercase() }, label = { Text("lower") }) }
            item { FilterChip(selected = false, onClick = { text = TextDevSecurityEngine.toTitleCase(text) }, label = { Text("Title Case") }) }
            item { FilterChip(selected = false, onClick = { text = TextDevSecurityEngine.toCamelCase(text) }, label = { Text("camelCase") }) }
            item { FilterChip(selected = false, onClick = { text = TextDevSecurityEngine.toSnakeCase(text) }, label = { Text("snake_case") }) }
            item { FilterChip(selected = false, onClick = { text = TextDevSecurityEngine.removeDuplicateLines(text) }, label = { Text("Dedupe Lines") }) }
            item { FilterChip(selected = false, onClick = { text = TextDevSecurityEngine.cleanWhitespace(text) }, label = { Text("Clean Spaces") }) }
            item { FilterChip(selected = false, onClick = { text = TextDevSecurityEngine.generateLoremIpsum(3) }, label = { Text("Lorem Ipsum") }) }
        }
        val letters = text.count { it.isLetter() }
        val digits = text.count { it.isDigit() }
        val spaces = text.count { it.isWhitespace() }
        val punct = (text.length - letters - digits - spaces).coerceAtLeast(0)
        if (text.isNotEmpty()) {
            AnalyticsCard("Text Composition", "${text.length} total characters") {
                val maxC = maxOf(letters, digits, spaces, punct, 1).toDouble()
                HorizontalProgressBars(
                    items = listOf(
                        BarMetricItem("Letters", letters.toDouble(), "$letters", TvPrimary, maxC),
                        BarMetricItem("Spaces", spaces.toDouble(), "$spaces", TvSecondary, maxC),
                        BarMetricItem("Digits", digits.toDouble(), "$digits", TvSuccess, maxC),
                        BarMetricItem("Punctuation", punct.toDouble(), "$punct", TvWarning, maxC)
                    ),
                    barHeight = 8.dp
                )
            }
        }
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                stats.forEach { (k, v) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(v, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        OutlinedButton(onClick = { copyToClipboard(context, "Text", text); onToast("Copied text") }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Copy Result")
        }
    }
}

@Composable
fun SecurityGeneratorWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    var len by remember { mutableFloatStateOf(16f) }
    var upper by remember { mutableStateOf(true) }
    var lower by remember { mutableStateOf(true) }
    var digits by remember { mutableStateOf(true) }
    var symbols by remember { mutableStateOf(true) }
    var password by remember { mutableStateOf(TextDevSecurityEngine.generatePassword(16)) }
    val strength = remember(password) { TextDevSecurityEngine.passwordStrength(password) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val entropyBits = remember(strength.headlineValue) {
            Regex("\\((\\d+)\\s*bits\\)").find(strength.headlineValue)?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 0f
        }
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(password, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily), color = MaterialTheme.colorScheme.primary)
                Text("${strength.headlineLabel}: ${strength.headlineValue}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SpectrumMeterBar(
                    fraction = (entropyBits / 110f).coerceIn(0f, 1f),
                    segments = listOf(
                        "Weak" to TvError,
                        "Fair" to TvWarning,
                        "Strong" to TvSecondary,
                        "Max" to TvSuccess
                    )
                )
            }
        }
        Text("Length: ${len.toInt()} characters", style = MaterialTheme.typography.labelLarge)
        Slider(value = len, onValueChange = { len = it }, valueRange = 8f..48f)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(upper, { upper = it }); Text("A–Z") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(lower, { lower = it }); Text("a–z") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(digits, { digits = it }); Text("0–9") }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(symbols, { symbols = it }); Text("!@#") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { password = TextDevSecurityEngine.generatePassword(len.toInt(), upper, lower, digits, symbols) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                modifier = Modifier.weight(1f).height(50.dp)
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Generate")
            }
            OutlinedButton(onClick = { copyToClipboard(context, "Password", password); onToast("Copied securely") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(50.dp)) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Copy")
            }
        }
    }
}

@Composable
fun UnitConverterWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    var catIndex by remember { mutableIntStateOf(0) }
    val cat = HealthAndUnitEngine.unitCategories[catIndex]
    var fromSymbol by remember(catIndex) { mutableStateOf(cat.units.first().symbol) }
    var toSymbol by remember(catIndex) { mutableStateOf(cat.units.last().symbol) }
    var valueStr by remember { mutableStateOf("10") }

    val converted = remember(catIndex, fromSymbol, toSymbol, valueStr) {
        val v = valueStr.toDoubleOrNull() ?: 0.0
        HealthAndUnitEngine.formatConverted(HealthAndUnitEngine.convert(cat.id, fromSymbol, toSymbol, v))
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(HealthAndUnitEngine.unitCategories.indices.toList()) { i ->
                FilterChip(selected = catIndex == i, onClick = { catIndex = i }, label = { Text(HealthAndUnitEngine.unitCategories[i].label) })
            }
        }
        NumField("Value ($fromSymbol)", valueStr) { valueStr = it }
        Text("From", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(cat.units) { u -> FilterChip(selected = fromSymbol == u.symbol, onClick = { fromSymbol = u.symbol }, label = { Text(u.symbol) }) }
        }
        Text("To", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(cat.units) { u -> FilterChip(selected = toSymbol == u.symbol, onClick = { toSymbol = u.symbol }, label = { Text(u.symbol) }) }
        }
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("$valueStr $fromSymbol =", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("$converted $toSymbol", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { copyToClipboard(context, "Conversion", "$converted $toSymbol"); onToast("Copied result") }, modifier = Modifier.height(48.dp)) { Text("Copy") }
            }
        }
    }
}

@Composable
fun DateTimeCalcWorkspace(onToast: (String) -> Unit) {
    var daysOffset by remember { mutableStateOf("30") }
    val fmt = remember { SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.US) }
    val target = remember(daysOffset) {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, daysOffset.toIntOrNull() ?: 0)
        fmt.format(cal.time)
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NumField("Add / Subtract Days (use - for past)", daysOffset) { daysOffset = it }
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Today: ${fmt.format(Calendar.getInstance().time)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Target Date", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(target, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Unix Epoch: ${System.currentTimeMillis() / 1000}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily))
            }
        }
    }
}

@Composable
fun AiToolRunnerWorkspace(
    tool: ToolDefinition,
    aiState: AiTextUiState,
    onRunPrompt: (toolName: String, instruction: String, userInput: String) -> Unit,
    onSaveReport: (String, String, String) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val profile = remember(tool.id) { AiClientHelper.profileForTool(tool.name, tool.description) }
    var prompt by remember(tool.id) { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (profile.samples.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(profile.samples, key = { it.first }) { (label, sampleText) ->
                    FilterChip(
                        selected = prompt == sampleText,
                        onClick = { prompt = sampleText },
                        label = { Text("Try: $label") }
                    )
                }
            }
        }
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text(profile.inputLabel) },
            placeholder = { Text(profile.placeholder) },
            supportingText = { Text("${prompt.length} characters") },
            minLines = 4,
            maxLines = 10,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("ai_tool_input")
        )
        GradientPrimaryButton(
            text = when (aiState) {
                AiTextUiState.Loading -> "Thinking..."
                is AiTextUiState.Streaming -> "Streaming response..."
                else -> "Run with Gemini AI"
            },
            leadingIcon = Icons.Outlined.AutoAwesome,
            enabled = prompt.isNotBlank() && aiState !is AiTextUiState.Loading && aiState !is AiTextUiState.Streaming,
            isLoading = aiState is AiTextUiState.Loading,
            onClick = { onRunPrompt(tool.name, profile.systemPrompt, prompt.trim()) },
            modifier = Modifier.fillMaxWidth().testTag("ai_tool_run_btn")
        )
        when (aiState) {
            AiTextUiState.Idle -> {}
            AiTextUiState.Loading -> Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Generating response with Gemini AI...")
                }
            }
            is AiTextUiState.Streaming -> Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))) {
                Text(aiState.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
            }
            is AiTextUiState.Success -> Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(aiState.text, style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { copyToClipboard(context, tool.name, aiState.text); onToast("Copied AI output") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                        OutlinedButton(
                            onClick = { shareTextContent(context, tool.name, aiState.text) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                        Button(
                            onClick = { onSaveReport(tool.name, aiState.text.take(120), aiState.text) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Save") }
                    }
                }
            }
            is AiTextUiState.Error -> Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                    OutlinedButton(
                        onClick = { if (prompt.isNotBlank()) onRunPrompt(tool.name, profile.systemPrompt, prompt.trim()) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp).testTag("ai_tool_retry_btn")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
            }
        }
    }
}

@Composable
fun BackendRequiredWorkspace(tool: ToolDefinition) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(32.dp))
            Text("Server Worker Setup Required", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "${tool.name} requires a dedicated server-side processing pipeline (e.g., FFmpeg media transcoding, headless document merge/OCR, or live third-party API credentials).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "ToolVerse intentionally disables fake or simulated outputs for tools that require backend infrastructure.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
