package com.example.ui.workspaces

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.BeautifyTheme
import com.example.engine.FaviconBundleResult
import com.example.engine.MediaProcessingEngine
import com.example.engine.PdfAndImageStudioEngine
import com.example.engine.PdfOutputResult
import com.example.engine.PdfToJpgResult
import com.example.registry.ToolWorkspaceType
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
private fun PdfResultCard(result: PdfOutputResult, fileLabel: String, onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Ready: ${result.pageCount} page(s) • ${MediaProcessingEngine.formatBytes(result.sizeBytes)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            result.previewBitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "First page preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp))
                )
            }
            GradientPrimaryButton(
                text = "Save PDF to Downloads",
                leadingIcon = Icons.Outlined.Download,
                onClick = {
                    scope.launch {
                        val msg = withContext(Dispatchers.IO) {
                            PdfAndImageStudioEngine.savePdfToDownloads(
                                context, result.outputFile, "ToolVerse_${fileLabel}_${System.currentTimeMillis()}.pdf"
                            )
                        }
                        msg.onSuccess(onToast).onFailure { onToast(it.message ?: "Save failed.") }
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("save_pdf_downloads_btn")
            )
        }
    }
}

@Composable
fun PdfMergerWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var isWorking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PdfOutputResult?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            selectedUris = uris
            result = null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = { picker.launch(arrayOf("application/pdf")) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pick_pdfs_merge_btn")
        ) {
            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (selectedUris.isEmpty()) "Select 2+ PDF Files" else "${selectedUris.size} PDF(s) Selected")
        }
        GradientPrimaryButton(
            text = if (isWorking) "Merging PDFs..." else "Merge Selected PDFs",
            leadingIcon = Icons.Outlined.PictureAsPdf,
            enabled = selectedUris.size >= 2 && !isWorking,
            isLoading = isWorking,
            onClick = {
                isWorking = true
                scope.launch {
                    val res = withContext(Dispatchers.IO) { PdfAndImageStudioEngine.mergePdfs(context, selectedUris) }
                    isWorking = false
                    res.onSuccess { result = it; onToast("Merged ${it.pageCount} page(s)!") }
                        .onFailure { onToast(it.message ?: "Merge failed.") }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("merge_pdfs_btn")
        )
        result?.let { PdfResultCard(it, "Merged", onToast) }
    }
}

@Composable
fun PdfTransformWorkspace(mode: ToolWorkspaceType, onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pageRange by remember { mutableStateOf("1-2") }
    var rotateDeg by remember { mutableFloatStateOf(90f) }
    var watermark by remember { mutableStateOf("CONFIDENTIAL") }
    var isWorking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PdfOutputResult?>(null) }

    val label = when (mode) {
        ToolWorkspaceType.PDF_SPLITTER -> "Split"
        ToolWorkspaceType.PDF_ROTATOR -> "Rotated"
        ToolWorkspaceType.PDF_WATERMARK -> "Watermarked"
        ToolWorkspaceType.PDF_PAGE_NUMBERER -> "Numbered"
        else -> "Cleaned"
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isWorking = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    PdfAndImageStudioEngine.transformPdf(
                        context = context,
                        sourceUri = uri,
                        pageRangeSpec = if (mode == ToolWorkspaceType.PDF_SPLITTER) pageRange else "",
                        rotateDegrees = if (mode == ToolWorkspaceType.PDF_ROTATOR) rotateDeg else 0f,
                        watermarkText = if (mode == ToolWorkspaceType.PDF_WATERMARK) watermark else "",
                        addPageNumbers = mode == ToolWorkspaceType.PDF_PAGE_NUMBERER,
                        outputPrefix = label
                    )
                }
                isWorking = false
                res.onSuccess { result = it; onToast("$label PDF ready (${it.pageCount} page(s))") }
                    .onFailure { onToast(it.message ?: "Processing failed.") }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (mode) {
            ToolWorkspaceType.PDF_SPLITTER -> OutlinedTextField(
                value = pageRange,
                onValueChange = { pageRange = it },
                label = { Text("Pages to extract (e.g., 1-3, 5)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("pdf_split_range_input")
            )
            ToolWorkspaceType.PDF_ROTATOR -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(90f, 180f, 270f).forEach { d ->
                    FilterChip(selected = rotateDeg == d, onClick = { rotateDeg = d }, label = { Text("Rotate ${d.toInt()}°") })
                }
            }
            ToolWorkspaceType.PDF_WATERMARK -> OutlinedTextField(
                value = watermark,
                onValueChange = { watermark = it },
                label = { Text("Watermark text") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("pdf_watermark_input")
            )
            ToolWorkspaceType.PDF_METADATA_CLEANER -> Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    "Re-renders every page into a fresh PDF document so original Author, Producer, Creator, and XMP metadata tags are stripped.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
            else -> Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    "Adds clean centered footer numbering ('Page 1 of N') onto every page of the selected PDF.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
        GradientPrimaryButton(
            text = if (isWorking) "Processing PDF..." else "Pick PDF & Apply",
            leadingIcon = Icons.Outlined.PictureAsPdf,
            enabled = !isWorking,
            isLoading = isWorking,
            onClick = { picker.launch(arrayOf("application/pdf")) },
            modifier = Modifier.fillMaxWidth().testTag("pdf_transform_pick_btn")
        )
        result?.let { PdfResultCard(it, label, onToast) }
    }
}

@Composable
fun ImageToPdfWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isWorking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PdfOutputResult?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(25)) { uris ->
        if (uris.isNotEmpty()) {
            isWorking = true
            scope.launch {
                val res = withContext(Dispatchers.IO) { PdfAndImageStudioEngine.imagesToPdf(context, uris) }
                isWorking = false
                res.onSuccess { result = it; onToast("Created ${it.pageCount}-page PDF") }
                    .onFailure { onToast(it.message ?: "Conversion failed.") }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GradientPrimaryButton(
            text = if (isWorking) "Building PDF..." else "Select Photos & Create PDF",
            leadingIcon = Icons.Outlined.Image,
            enabled = !isWorking,
            isLoading = isWorking,
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth().testTag("img_to_pdf_btn")
        )
        result?.let { PdfResultCard(it, "Images", onToast) }
    }
}

@Composable
fun PdfToJpgWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var quality by remember { mutableFloatStateOf(88f) }
    var isWorking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PdfToJpgResult?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isWorking = true
            result = null
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    PdfAndImageStudioEngine.renderPdfToJpgs(context, uri, quality.toInt())
                }
                isWorking = false
                res.onSuccess {
                    result = it
                    onToast("Rendered ${it.files.size} page(s) to JPG")
                }.onFailure {
                    onToast(it.message ?: "Could not convert PDF pages to JPG.")
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("JPG Quality: ${quality.toInt()}%", style = MaterialTheme.typography.labelLarge)
                Slider(value = quality, onValueChange = { quality = it }, valueRange = 50f..100f)
                Text(
                    "Renders up to 30 pages as crisp JPG files ready for Gallery export.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        GradientPrimaryButton(
            text = if (isWorking) "Rendering JPG Pages..." else "Select PDF & Convert to JPG",
            leadingIcon = Icons.Outlined.Image,
            enabled = !isWorking,
            isLoading = isWorking,
            onClick = { picker.launch(arrayOf("application/pdf")) },
            modifier = Modifier.fillMaxWidth().testTag("pdf_to_jpg_btn")
        )
        result?.let { r ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val pageNote = if (r.totalPages > r.files.size) " (${r.files.size} of ${r.totalPages})" else ""
                    Text(
                        "Ready: ${r.files.size} JPG image(s)$pageNote • ${MediaProcessingEngine.formatBytes(r.totalBytes)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    r.previewBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "First rendered JPG page",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp))
                        )
                    }
                    GradientPrimaryButton(
                        text = "Save All ${r.files.size} JPG(s) to Gallery",
                        leadingIcon = Icons.Outlined.Download,
                        onClick = {
                            scope.launch {
                                var saved = 0
                                var lastErr: String? = null
                                withContext(Dispatchers.IO) {
                                    r.files.forEach { file ->
                                        val res = MediaProcessingEngine.saveImageToGallery(
                                            context, file.readBytes(), file.name, "image/jpeg"
                                        )
                                        res.onSuccess { saved++ }.onFailure { lastErr = it.message }
                                    }
                                }
                                if (saved > 0) onToast("Saved $saved of ${r.files.size} JPG(s) to Pictures/ToolVerse")
                                else onToast(lastErr ?: "Failed to save images to Gallery.")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_pdf_jpgs_btn")
                    )
                }
            }
        }
    }
}

@Composable
fun ExifViewerWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) { PdfAndImageStudioEngine.readExifMetadata(context, uri) }
                res.onSuccess { rows = it; loaded = true }
                    .onFailure { onToast(it.message ?: "Could not read EXIF metadata.") }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GradientPrimaryButton(
            text = if (loaded) "Inspect Another Photo" else "Pick Photo to Inspect EXIF",
            leadingIcon = Icons.Outlined.Image,
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth().testTag("exif_pick_btn")
        )
        if (loaded) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (rows.isEmpty()) {
                        Text("No EXIF metadata tags present in this image.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        rows.forEachIndexed { idx, (k, v) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                Text(v, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                            }
                            if (idx < rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "EXIF Metadata", rows.joinToString("\n") { "${it.first}: ${it.second}" })
                                onToast("Copied metadata")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Metadata")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FaviconBuilderWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bundle by remember { mutableStateOf<FaviconBundleResult?>(null) }
    var isWorking by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            isWorking = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val bmp = MediaProcessingEngine.decodeBitmap(context, uri, 1024).getOrThrow().first
                        PdfAndImageStudioEngine.buildFaviconZip(context, bmp).getOrThrow()
                    }
                }
                isWorking = false
                res.onSuccess {
                    bundle = it
                    onToast("Built ZIP with ${it.iconCount} favicon PNG sizes")
                }.onFailure {
                    onToast(it.message ?: "Could not generate favicon package from this image.")
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GradientPrimaryButton(
            text = if (isWorking) "Building Favicon ZIP..." else "Pick Logo & Build Favicon Pack",
            leadingIcon = Icons.Outlined.AutoAwesome,
            isLoading = isWorking,
            enabled = !isWorking,
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth().testTag("favicon_pick_btn")
        )
        bundle?.let { b ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Image(bitmap = b.previewBitmap.asImageBitmap(), contentDescription = "Favicon preview", modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)))
                        Column {
                            Text("${b.iconCount} PNG Sizes + Manifest", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("16, 32, 48, 64, 180, 192, 512px", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(b.htmlSnippet, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { copyToClipboard(context, "HTML Snippet", b.htmlSnippet); onToast("Copied <link> tags") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) { Text("Copy HTML") }
                        GradientPrimaryButton(
                            text = "Save ZIP",
                            leadingIcon = Icons.Outlined.Download,
                            onClick = {
                                scope.launch {
                                    val msg = withContext(Dispatchers.IO) {
                                        PdfAndImageStudioEngine.saveFileToDownloads(context, b.zipFile, b.zipFile.name, "application/zip")
                                    }
                                    msg.onSuccess(onToast).onFailure { onToast(it.message ?: "Save failed.") }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ScreenshotBeautifierWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceBmp by remember { mutableStateOf<Bitmap?>(null) }
    var theme by remember { mutableStateOf(BeautifyTheme.INDIGO) }
    var padding by remember { mutableFloatStateOf(0.08f) }
    var corner by remember { mutableFloatStateOf(0.04f) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) { MediaProcessingEngine.decodeBitmap(context, uri, 1280) }
                res.onSuccess { (bmp, _) -> sourceBmp = bmp }
                    .onFailure { onToast(it.message ?: "Failed to load screenshot.") }
            }
        }
    }

    LaunchedEffect(sourceBmp, theme, padding, corner) {
        val src = sourceBmp ?: return@LaunchedEffect
        previewBmp = withContext(Dispatchers.Default) {
            PdfAndImageStudioEngine.beautifyScreenshot(src, theme, padding, corner)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("beautify_pick_btn")
        ) {
            Text(if (sourceBmp == null) "Pick Screenshot to Frame" else "Change Screenshot")
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BeautifyTheme.entries) { t ->
                FilterChip(selected = theme == t, onClick = { theme = t }, label = { Text(t.label) })
            }
        }
        Text("Padding: ${(padding * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
        Slider(value = padding, onValueChange = { padding = it }, valueRange = 0.03f..0.20f)
        Text("Corner Radius: ${(corner * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
        Slider(value = corner, onValueChange = { corner = it }, valueRange = 0.0f..0.09f)

        previewBmp?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Beautified screenshot",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(18.dp))
            )
            GradientPrimaryButton(
                text = "Save Beautified PNG",
                leadingIcon = Icons.Outlined.Download,
                onClick = {
                    scope.launch {
                        val msg = withContext(Dispatchers.IO) {
                            val bos = ByteArrayOutputStream()
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
                            MediaProcessingEngine.saveImageToGallery(
                                context, bos.toByteArray(), "ToolVerse_Framed_${System.currentTimeMillis()}.png", "image/png"
                            )
                        }
                        msg.onSuccess(onToast).onFailure { onToast(it.message ?: "Save failed.") }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
