package com.example.ui.workspaces

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.DocumentStudioEngine
import com.example.engine.MediaProcessingEngine
import com.example.engine.NormalizedRect
import com.example.engine.PdfAndImageStudioEngine
import com.example.engine.PdfOutputResult
import com.example.registry.ToolWorkspaceType
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.copyToClipboard
import com.example.ui.components.shareTextContent
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun PdfESignWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var targetPage by remember { mutableStateOf("1") }
    var signerName by remember { mutableStateOf("") }
    var includeDate by remember { mutableStateOf(true) }
    var isBusy by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf<PdfOutputResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var padSize by remember { mutableStateOf(Size(600f, 240f)) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pdfUri = uri; output = null; errorMsg = null
            scope.launch {
                val res = withContext(Dispatchers.IO) { DocumentStudioEngine.getPdfPageCount(context, uri) }
                res.onSuccess { pageCount = it; targetPage = "$it" }
                    .onFailure { errorMsg = it.message }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = { picker.launch(arrayOf("application/pdf")) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp).testTag("esign_pick_pdf")) {
            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (pdfUri == null) "Select PDF Contract" else "PDF Selected ($pageCount pages)")
        }
        Text("Draw Signature Below", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { start -> currentStroke = listOf(start) },
                        onDrag = { change, _ -> change.consume(); currentStroke = currentStroke + change.position },
                        onDragEnd = { if (currentStroke.isNotEmpty()) strokes.add(currentStroke); currentStroke = emptyList() }
                    )
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                padSize = size
                fun drawPts(pts: List<Offset>) {
                    if (pts.size < 2) return
                    val path = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
                    drawPath(path, Color(0xFF1E1B4B), style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                strokes.forEach { drawPts(it) }
                drawPts(currentStroke)
            }
            if (strokes.isEmpty() && currentStroke.isEmpty()) {
                Text("Sign here with your finger", style = MaterialTheme.typography.bodySmall, color = Color.Gray, modifier = Modifier.align(Alignment.Center))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { strokes.clear(); currentStroke = emptyList() }, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp)) {
                Icon(Icons.Outlined.Clear, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Clear")
            }
            NumField("Page #", targetPage, Modifier.weight(1f)) { targetPage = it }
        }
        OutlinedTextField(value = signerName, onValueChange = { signerName = it }, label = { Text("Printed Name (optional)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = includeDate, onCheckedChange = { includeDate = it })
            Text("Stamp today's date below signature", style = MaterialTheme.typography.bodySmall)
        }
        GradientPrimaryButton(
            text = if (isBusy) "Signing PDF..." else "Apply Signature & Build PDF",
            leadingIcon = Icons.Outlined.Draw,
            enabled = !isBusy && pdfUri != null && strokes.isNotEmpty(),
            isLoading = isBusy,
            onClick = {
                val uri = pdfUri ?: return@GradientPrimaryButton
                val sigBmp = createBitmap(padSize.width.toInt().coerceAtLeast(300), padSize.height.toInt().coerceAtLeast(120))
                val c = AndroidCanvas(sigBmp)
                val p = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.rgb(30, 27, 75); style = AndroidPaint.Style.STROKE
                    strokeWidth = 7f; strokeCap = AndroidPaint.Cap.ROUND; strokeJoin = AndroidPaint.Join.ROUND
                }
                strokes.forEach { pts ->
                    if (pts.size >= 2) {
                        val path = AndroidPath().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
                        c.drawPath(path, p)
                    }
                }
                val pageIdx = ((targetPage.toIntOrNull() ?: 1) - 1).coerceAtLeast(0)
                isBusy = true; errorMsg = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        DocumentStudioEngine.applySignatureToPdf(context, uri, sigBmp, pageIdx, signerName, includeDate)
                    }
                    sigBmp.recycle()
                    isBusy = false
                    res.onSuccess { output = it; onToast("Signed PDF ready") }.onFailure { errorMsg = it.message }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("esign_apply_btn")
        )
        errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        output?.let { out ->
            out.previewBitmap?.let { bmp ->
                Image(bmp.asImageBitmap(), contentDescription = "Signed PDF preview", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)))
            }
            Text("${out.pageCount} page(s) • ${MediaProcessingEngine.formatBytes(out.sizeBytes)}", style = MaterialTheme.typography.labelMedium)
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val msg = withContext(Dispatchers.IO) { PdfAndImageStudioEngine.savePdfToDownloads(context, out.outputFile, out.outputFile.name) }
                        onToast(msg.getOrElse { it.message ?: "Save failed" })
                    }
                },
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Save Signed PDF to Downloads") }
        }
    }
}

@Composable
fun PdfRedactorWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var pageIdx by remember { mutableIntStateOf(0) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val redactions = remember { mutableStateListOf<Pair<Int, NormalizedRect>>() }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf<PdfOutputResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun loadPage(uri: Uri, idx: Int) {
        scope.launch {
            val res = withContext(Dispatchers.IO) { DocumentStudioEngine.renderPdfPageBitmap(context, uri, idx, 960) }
            res.onSuccess { pageBitmap = it }.onFailure { errorMsg = it.message }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pdfUri = uri; pageIdx = 0; redactions.clear(); output = null; errorMsg = null
            scope.launch {
                val res = withContext(Dispatchers.IO) { DocumentStudioEngine.getPdfPageCount(context, uri) }
                res.onSuccess { pageCount = it; loadPage(uri, 0) }.onFailure { errorMsg = it.message }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = { picker.launch(arrayOf("application/pdf")) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp).testTag("redact_pick_pdf")) {
            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (pdfUri == null) "Select PDF to Redact" else "Page ${pageIdx + 1} of $pageCount (${redactions.size} box(es))")
        }
        if (pageCount > 1 && pdfUri != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = pageIdx > 0, onClick = { pageIdx--; loadPage(pdfUri!!, pageIdx) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Prev") }
                OutlinedButton(enabled = pageIdx < pageCount - 1, onClick = { pageIdx++; loadPage(pdfUri!!, pageIdx) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Next") }
            }
        }
        pageBitmap?.let { bmp ->
            val ratio = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.6f, 1.5f)
            Text("Drag on the page to draw black redaction boxes.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    .pointerInput(pageIdx) {
                        detectDragGestures(
                            onDragStart = { dragStart = it; dragEnd = it },
                            onDrag = { change, _ -> change.consume(); dragEnd = change.position },
                            onDragEnd = {
                                val s = dragStart; val e = dragEnd
                                if (s != null && e != null && size.width > 0 && size.height > 0) {
                                    val l = (minOf(s.x, e.x) / size.width).coerceIn(0f, 1f)
                                    val r = (maxOf(s.x, e.x) / size.width).coerceIn(0f, 1f)
                                    val t = (minOf(s.y, e.y) / size.height).coerceIn(0f, 1f)
                                    val b = (maxOf(s.y, e.y) / size.height).coerceIn(0f, 1f)
                                    if (r - l > 0.02f && b - t > 0.01f) redactions.add(pageIdx to NormalizedRect(l, t, r, b))
                                }
                                dragStart = null; dragEnd = null
                            }
                        )
                    }
            ) {
                Image(bmp.asImageBitmap(), contentDescription = "PDF page", contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                Canvas(modifier = Modifier.fillMaxSize()) {
                    redactions.filter { it.first == pageIdx }.forEach { (_, r) ->
                        drawRect(Color.Black, Offset(r.left * size.width, r.top * size.height), Size((r.right - r.left) * size.width, (r.bottom - r.top) * size.height))
                    }
                    val s = dragStart; val e = dragEnd
                    if (s != null && e != null) {
                        drawRect(Color.Black.copy(alpha = 0.7f), Offset(minOf(s.x, e.x), minOf(s.y, e.y)), Size(kotlin.math.abs(e.x - s.x), kotlin.math.abs(e.y - s.y)))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = redactions.isNotEmpty(), onClick = { redactions.removeAt(redactions.lastIndex) }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Undo Box") }
                OutlinedButton(enabled = redactions.isNotEmpty(), onClick = { redactions.clear() }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Clear All") }
            }
        }
        GradientPrimaryButton(
            text = if (isBusy) "Redacting Permanently..." else "Export Redacted PDF",
            leadingIcon = Icons.Outlined.VisibilityOff,
            enabled = !isBusy && pdfUri != null && redactions.isNotEmpty(),
            isLoading = isBusy,
            onClick = {
                val uri = pdfUri ?: return@GradientPrimaryButton
                val map = redactions.groupBy({ it.first }, { it.second })
                isBusy = true; errorMsg = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) { DocumentStudioEngine.redactPdf(context, uri, map) }
                    isBusy = false
                    res.onSuccess { output = it; onToast("Permanent redaction applied") }.onFailure { errorMsg = it.message }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("redact_export_btn")
        )
        errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        output?.let { out ->
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val msg = withContext(Dispatchers.IO) { PdfAndImageStudioEngine.savePdfToDownloads(context, out.outputFile, out.outputFile.name) }
                        onToast(msg.getOrElse { it.message ?: "Save failed" })
                    }
                },
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Save Redacted PDF (${MediaProcessingEngine.formatBytes(out.sizeBytes)})") }
        }
    }
}

@Composable
fun OfficeConversionWorkspace(mode: ToolWorkspaceType, onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var extractedText by remember { mutableStateOf<String?>(null) }
    var outFile by remember { mutableStateOf<File?>(null) }
    var outMime by remember { mutableStateOf("application/pdf") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val mimeFilter = if (mode == ToolWorkspaceType.WORD_TO_PDF) {
        arrayOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/octet-stream", "*/*")
    } else arrayOf("application/pdf")

    val buttonLabel = when (mode) {
        ToolWorkspaceType.WORD_TO_PDF -> "Convert DOCX to PDF"
        ToolWorkspaceType.PDF_TO_WORD -> "Extract & Export .DOCX"
        ToolWorkspaceType.PDF_TO_EXCEL -> "Extract Tables to .CSV"
        ToolWorkspaceType.PDF_TO_PPTX -> "Convert PDF to .PPTX"
        else -> "Run OCR Extraction (Gemini)"
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { pickedUri = uri; extractedText = null; outFile = null; errorMsg = null }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = { picker.launch(mimeFilter) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp).testTag("office_pick_btn")) {
            Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (pickedUri == null) (if (mode == ToolWorkspaceType.WORD_TO_PDF) "Pick Word (.docx) File" else "Pick PDF Document") else "Document Ready ✓")
        }
        GradientPrimaryButton(
            text = if (isBusy) "Processing..." else buttonLabel,
            leadingIcon = Icons.Outlined.Add,
            enabled = !isBusy && pickedUri != null,
            isLoading = isBusy,
            onClick = {
                val uri = pickedUri ?: return@GradientPrimaryButton
                isBusy = true; errorMsg = null; extractedText = null; outFile = null
                scope.launch {
                    when (mode) {
                        ToolWorkspaceType.WORD_TO_PDF -> {
                            val res = withContext(Dispatchers.IO) { DocumentStudioEngine.convertDocxToPdf(context, uri) }
                            res.onSuccess { outFile = it.outputFile; outMime = "application/pdf"; onToast("PDF ready (${it.pageCount} pages)") }
                                .onFailure { errorMsg = it.message }
                        }
                        ToolWorkspaceType.PDF_TO_PPTX -> {
                            val res = withContext(Dispatchers.IO) { DocumentStudioEngine.convertPdfToPptx(context, uri) }
                            res.onSuccess { outFile = it; outMime = "application/vnd.openxmlformats-officedocument.presentationml.presentation"; onToast("PPTX deck ready") }
                                .onFailure { errorMsg = it.message }
                        }
                        ToolWorkspaceType.PDF_TO_WORD -> {
                            val res = withContext(Dispatchers.IO) { DocumentStudioEngine.extractPdfWithGemini(context, uri, asCsvTable = false) }
                            res.onSuccess { txt ->
                                extractedText = txt
                                val docx = withContext(Dispatchers.IO) { DocumentStudioEngine.buildDocxFromText(context, txt) }
                                docx.onSuccess { outFile = it; outMime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"; onToast(".DOCX ready") }
                                    .onFailure { errorMsg = it.message }
                            }.onFailure { errorMsg = it.message }
                        }
                        ToolWorkspaceType.PDF_TO_EXCEL -> {
                            val res = withContext(Dispatchers.IO) { DocumentStudioEngine.extractPdfWithGemini(context, uri, asCsvTable = true) }
                            res.onSuccess { csv ->
                                extractedText = csv
                                val file = File(context.cacheDir, "ToolVerse_Tables_${System.currentTimeMillis()}.csv").apply { writeText(csv) }
                                outFile = file; outMime = "text/csv"; onToast("CSV spreadsheet ready")
                            }.onFailure { errorMsg = it.message }
                        }
                        else -> {
                            val res = withContext(Dispatchers.IO) { DocumentStudioEngine.extractPdfWithGemini(context, uri, asCsvTable = false) }
                            res.onSuccess { extractedText = it; onToast("OCR text extracted") }.onFailure { errorMsg = it.message }
                        }
                    }
                    isBusy = false
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("office_run_btn")
        )
        errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        outFile?.let { file ->
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val msg = withContext(Dispatchers.IO) { PdfAndImageStudioEngine.saveFileToDownloads(context, file, file.name, outMime) }
                        onToast(msg.getOrElse { it.message ?: "Save failed" })
                    }
                },
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
                Text("Save ${file.name.substringAfterLast('.').uppercase()} (${MediaProcessingEngine.formatBytes(file.length())})")
            }
        }
        extractedText?.let { txt ->
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(txt.take(4000), style = MaterialTheme.typography.bodySmall.copy(fontFamily = if (mode == ToolWorkspaceType.PDF_TO_EXCEL) JetBrainsMonoFamily else MaterialTheme.typography.bodySmall.fontFamily))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { copyToClipboard(context, "Extracted Text", txt); onToast("Copied") }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Copy")
                        }
                        OutlinedButton(onClick = { shareTextContent(context, "ToolVerse Export", txt) }, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Share")
                        }
                    }
                }
            }
        }
    }
}
