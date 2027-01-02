package com.example.ui.workspaces

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.webkit.WebView
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.engine.ImageProEngine
import com.example.engine.MediaProcessingEngine
import com.example.engine.ProcessedImageResult
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
fun BackgroundRemoverWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceBmp by remember { mutableStateOf<Bitmap?>(null) }
    var tolerance by remember { mutableFloatStateOf(44f) }
    var globalMode by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ProcessedImageResult?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) { MediaProcessingEngine.decodeBitmap(context, uri, 1280) }
                res.onSuccess { sourceBmp = it.first; result = null }.onFailure { onToast(it.message ?: "Failed to open photo") }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bgrm_pick_btn")
        ) { Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(if (sourceBmp == null) "Select Photo" else "Change Photo") }
        Text("Color Tolerance: ${tolerance.toInt()}", style = MaterialTheme.typography.labelLarge)
        Slider(value = tolerance, onValueChange = { tolerance = it }, valueRange = 12f..120f)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = globalMode, onCheckedChange = { globalMode = it })
            Text("Global color key (also removes enclosed gaps)", style = MaterialTheme.typography.bodySmall)
        }
        GradientPrimaryButton(
            text = if (isBusy) "Removing Background..." else "Remove Background (PNG)",
            leadingIcon = Icons.Outlined.AutoFixHigh,
            enabled = !isBusy && sourceBmp != null,
            isLoading = isBusy,
            onClick = {
                val bmp = sourceBmp ?: return@GradientPrimaryButton
                isBusy = true
                scope.launch {
                    val res = withContext(Dispatchers.IO) { runCatching { ImageProEngine.removeBackground(bmp, tolerance, globalMode) } }
                    isBusy = false
                    res.onSuccess { result = it; onToast("Transparent PNG ready") }
                        .onFailure { onToast(it.message ?: "Background removal failed.") }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("bgrm_run_btn")
        )
        (result?.bitmap ?: sourceBmp)?.let { bmp ->
            Box(modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFE5E7EB)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))) {
                Image(bmp.asImageBitmap(), contentDescription = "Background preview", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(220.dp))
            }
        }
        result?.let { out ->
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val msg = withContext(Dispatchers.IO) {
                            MediaProcessingEngine.saveImageToGallery(context, out.bytes, "ToolVerse_Cutout_${System.currentTimeMillis()}.png", "image/png")
                        }
                        onToast(msg.getOrElse { it.message ?: "Save failed" })
                    }
                },
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Save Transparent PNG (${MediaProcessingEngine.formatBytes(out.bytes.size.toLong())})") }
        }
    }
}

@Composable
fun ImageUpscalerWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sourceBmp by remember { mutableStateOf<Bitmap?>(null) }
    var factor by remember { mutableIntStateOf(2) }
    var sharpen by remember { mutableFloatStateOf(0.55f) }
    var isBusy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ProcessedImageResult?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) { MediaProcessingEngine.decodeBitmap(context, uri, 1024) }
                res.onSuccess { sourceBmp = it.first; result = null }.onFailure { onToast(it.message ?: "Failed to open photo") }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp).testTag("upscale_pick_btn")
        ) { Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(if (sourceBmp == null) "Select Photo to Upscale" else "Input: ${sourceBmp!!.width}×${sourceBmp!!.height} px") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = factor == 2, onClick = { factor = 2 }, label = { Text("2× Upscale") })
            FilterChip(selected = factor == 4, onClick = { factor = 4 }, label = { Text("4× Upscale (max 3072px)") })
        }
        Text("Clarity Sharpening: ${(sharpen * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
        Slider(value = sharpen, onValueChange = { sharpen = it }, valueRange = 0f..1f)
        GradientPrimaryButton(
            text = if (isBusy) "Enhancing..." else "Upscale ${factor}× & Sharpen",
            leadingIcon = Icons.Outlined.AutoFixHigh,
            enabled = !isBusy && sourceBmp != null,
            isLoading = isBusy,
            onClick = {
                val bmp = sourceBmp ?: return@GradientPrimaryButton
                isBusy = true
                scope.launch {
                    val res = withContext(Dispatchers.IO) { runCatching { ImageProEngine.upscaleImage(bmp, factor, sharpen) } }
                    isBusy = false
                    res.onSuccess { result = it; onToast("Upscaled to ${it.width}×${it.height}") }
                        .onFailure { onToast(it.message ?: "Image upscaling failed.") }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("upscale_run_btn")
        )
        result?.let { out ->
            Image(out.bitmap.asImageBitmap(), contentDescription = "Upscaled preview", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp)))
            Text("Output: ${out.width}×${out.height} px • ${MediaProcessingEngine.formatBytes(out.bytes.size.toLong())}", style = MaterialTheme.typography.labelMedium)
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val msg = withContext(Dispatchers.IO) {
                            MediaProcessingEngine.saveImageToGallery(context, out.bytes, "ToolVerse_Upscaled_${System.currentTimeMillis()}.png", "image/png")
                        }
                        onToast(msg.getOrElse { it.message ?: "Save failed" })
                    }
                },
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)); Text("Save Upscaled PNG") }
        }
    }
}

@Composable
fun SvgRasterizerWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var svgCode by remember {
        mutableStateOf(
            """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 200 200">
  <defs>
    <linearGradient id="g" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop offset="0%" stop-color="#6C4DFF"/>
      <stop offset="100%" stop-color="#3B82F6"/>
    </linearGradient>
  </defs>
  <rect x="16" y="16" width="168" height="168" rx="40" fill="url(#g)"/>
  <circle cx="100" cy="100" r="42" fill="#FFFFFF" fill-opacity="0.92"/>
</svg>"""
        )
    }
    var exportSize by remember { mutableIntStateOf(512) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val htmlDoc = remember(svgCode) {
        """<!DOCTYPE html><html><head><style>html,body{margin:0;padding:0;width:100%;height:100%;display:flex;align-items:center;justify-content:center;background:transparent;}svg{width:100%;height:100%;max-width:100%;max-height:100%;}</style></head><body>$svgCode</body></html>"""
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = svgCode, onValueChange = { svgCode = it }, label = { Text("Paste SVG Markup") },
            minLines = 5, maxLines = 8, textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("svg_code_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(256, 512, 1024).forEach { sz ->
                FilterChip(selected = exportSize == sz, onClick = { exportSize = sz }, label = { Text("${sz}px") })
            }
        }
        Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFF1F5F9), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(AndroidColor.TRANSPARENT)
                        settings.javaScriptEnabled = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        tag = htmlDoc
                        loadDataWithBaseURL(null, htmlDoc, "text/html", "UTF-8", null)
                        webViewRef = this
                    }
                },
                update = { wv ->
                    if (wv.tag != htmlDoc) {
                        wv.tag = htmlDoc
                        wv.loadDataWithBaseURL(null, htmlDoc, "text/html", "UTF-8", null)
                    }
                    webViewRef = wv
                },
                onRelease = { wv ->
                    if (webViewRef === wv) webViewRef = null
                    try {
                        wv.stopLoading()
                        wv.destroy()
                    } catch (_: Exception) {
                    }
                },
                modifier = Modifier.fillMaxWidth().height(200.dp).padding(16.dp)
            )
        }
        GradientPrimaryButton(
            text = "Export ${exportSize}×${exportSize} PNG",
            leadingIcon = Icons.Outlined.Palette,
            onClick = {
                val wv = webViewRef
                if (wv == null || wv.width <= 0 || wv.height <= 0) {
                    onToast("SVG preview not ready yet."); return@GradientPrimaryButton
                }
                val snap = createBitmap(wv.width, wv.height)
                val canvas = Canvas(snap)
                wv.draw(canvas)
                val scaled = snap.scale(exportSize, exportSize)
                val bos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.PNG, 100, bos)
                val bytes = bos.toByteArray()
                snap.recycle()
                if (scaled !== snap) scaled.recycle()
                scope.launch {
                    val msg = withContext(Dispatchers.IO) {
                        MediaProcessingEngine.saveImageToGallery(context, bytes, "ToolVerse_SVG_${exportSize}_${System.currentTimeMillis()}.png", "image/png")
                    }
                    onToast(msg.getOrElse { it.message ?: "Save failed" })
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("svg_export_btn")
        )
    }
}
