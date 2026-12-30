package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.graphics.withRotation
import androidx.core.graphics.withSave
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class PdfOutputResult(
    val outputFile: File,
    val pageCount: Int,
    val sizeBytes: Long,
    val previewBitmap: Bitmap?
)

data class FaviconBundleResult(
    val zipFile: File,
    val iconCount: Int,
    val previewBitmap: Bitmap,
    val htmlSnippet: String
)

data class PdfToJpgResult(
    val files: List<File>,
    val totalPages: Int,
    val previewBitmap: Bitmap?,
    val totalBytes: Long
)

enum class BeautifyTheme(val label: String, val colors: IntArray) {
    INDIGO("Indigo", intArrayOf(0xFF6C4DFF.toInt(), 0xFF805CFF.toInt(), 0xFF3B82F6.toInt())),
    OCEAN("Ocean", intArrayOf(0xFF0EA5E9.toInt(), 0xFF2563EB.toInt())),
    SUNSET("Sunset", intArrayOf(0xFFF97316.toInt(), 0xFFEC4899.toInt())),
    EMERALD("Emerald", intArrayOf(0xFF10B981.toInt(), 0xFF0EA5E9.toInt())),
    MIDNIGHT("Midnight", intArrayOf(0xFF101322.toInt(), 0xFF282F4F.toInt())),
    CLEAN("Clean Light", intArrayOf(0xFFF7F8FC.toInt(), 0xFFE8EAF2.toInt()))
}

object PdfAndImageStudioEngine {

    /**
     * Parses a 1-based page range spec like "1-3, 5, 7-9" into unique sorted 0-based page indices.
     * Blank input returns all pages [0, totalPages - 1].
     */
    fun parsePageRanges(spec: String, totalPages: Int): List<Int> {
        if (totalPages <= 0) return emptyList()
        val trimmed = spec.trim()
        if (trimmed.isEmpty()) return (0 until totalPages).toList()
        val indices = linkedSetOf<Int>()
        trimmed.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { token ->
            if ("-" in token) {
                val parts = token.split("-").map { it.trim() }
                val start = parts.getOrNull(0)?.toIntOrNull()
                val end = parts.getOrNull(1)?.toIntOrNull()
                if (start != null && end != null) {
                    val lo = minOf(start, end).coerceIn(1, totalPages)
                    val hi = maxOf(start, end).coerceIn(1, totalPages)
                    for (p in lo..hi) indices.add(p - 1)
                }
            } else {
                token.toIntOrNull()?.let { p ->
                    if (p in 1..totalPages) indices.add(p - 1)
                }
            }
        }
        return indices.toList()
    }

    fun mergePdfs(
        context: Context,
        uris: List<Uri>,
        maxTotalPages: Int = 60
    ): Result<PdfOutputResult> = runCatching {
        require(uris.size >= 2) { "Please select at least 2 PDF files to merge." }
        val doc = PdfDocument()
        var outIndex = 1
        var preview: Bitmap? = null
        val tempFiles = mutableListOf<File>()
        try {
            for (uri in uris) {
                if (outIndex > maxTotalPages) break
                val tmp = copyUriToTempPdf(context, uri, "merge_${outIndex}")
                tempFiles.add(tmp)
                ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        for (i in 0 until renderer.pageCount) {
                            if (outIndex > maxTotalPages) break
                            val page = renderer.openPage(i)
                            val w = page.width.coerceIn(240, 1800)
                            val h = page.height.coerceIn(240, 2400)
                            val bmp = createBitmap(w, h)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            page.close()
                            if (preview == null) preview = bmp.copy(Bitmap.Config.ARGB_8888, false)
                            val pdfPage = doc.startPage(PdfDocument.PageInfo.Builder(w, h, outIndex).create())
                            pdfPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                            doc.finishPage(pdfPage)
                            bmp.recycle()
                            outIndex++
                        }
                    }
                }
            }
            val totalPages = outIndex - 1
            require(totalPages > 0) { "No readable PDF pages were found." }
            val outFile = File(context.cacheDir, "ToolVerse_Merged_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            PdfOutputResult(outFile, totalPages, outFile.length(), preview)
        } finally {
            doc.close()
            tempFiles.forEach { it.delete() }
        }
    }

    fun transformPdf(
        context: Context,
        sourceUri: Uri,
        pageRangeSpec: String = "",
        rotateDegrees: Float = 0f,
        watermarkText: String = "",
        addPageNumbers: Boolean = false,
        outputPrefix: String = "Edited",
        maxPages: Int = 50
    ): Result<PdfOutputResult> = runCatching {
        val tmp = copyUriToTempPdf(context, sourceUri, "transform")
        val doc = PdfDocument()
        var preview: Bitmap? = null
        try {
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val selected = parsePageRanges(pageRangeSpec, renderer.pageCount).take(maxPages)
                    require(selected.isNotEmpty()) { "No valid pages matched '${pageRangeSpec}'. This PDF has ${renderer.pageCount} page(s)." }
                    val totalOut = selected.size
                    selected.forEachIndexed { idx, pageIdx ->
                        val page = renderer.openPage(pageIdx)
                        val w = page.width.coerceIn(240, 1800)
                        val h = page.height.coerceIn(240, 2400)
                        val raw = createBitmap(w, h)
                        raw.eraseColor(Color.WHITE)
                        page.render(raw, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        val rendered = if (rotateDegrees % 360f != 0f) {
                            val rotated = Bitmap.createBitmap(
                                raw, 0, 0, raw.width, raw.height,
                                Matrix().apply { postRotate(rotateDegrees) }, true
                            )
                            raw.recycle()
                            rotated
                        } else raw

                        val outW = rendered.width
                        val outH = rendered.height
                        val pdfPage = doc.startPage(PdfDocument.PageInfo.Builder(outW, outH, idx + 1).create())
                        val canvas = pdfPage.canvas
                        canvas.drawBitmap(rendered, 0f, 0f, null)

                        if (watermarkText.isNotBlank()) {
                            val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = Color.argb(65, 108, 77, 255)
                                textSize = (minOf(outW, outH) / 9f).coerceIn(28f, 110f)
                                isFakeBoldText = true
                                textAlign = Paint.Align.CENTER
                            }
                            canvas.withRotation(-35f, outW / 2f, outH / 2f) {
                                drawText(watermarkText.trim(), outW / 2f, outH / 2f, wmPaint)
                            }
                        }

                        if (addPageNumbers) {
                            val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = Color.argb(190, 23, 21, 43)
                                textSize = (outH / 52f).coerceIn(11f, 20f)
                                textAlign = Paint.Align.CENTER
                            }
                            canvas.drawText("Page ${idx + 1} of $totalOut", outW / 2f, outH - (numPaint.textSize * 1.4f), numPaint)
                        }

                        if (idx == 0) {
                            preview = createBitmap(outW, outH)
                            val pCanvas = Canvas(preview!!)
                            pCanvas.drawBitmap(rendered, 0f, 0f, null)
                            if (watermarkText.isNotBlank()) {
                                val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = Color.argb(65, 108, 77, 255)
                                    textSize = (minOf(outW, outH) / 9f).coerceIn(28f, 110f)
                                    isFakeBoldText = true
                                    textAlign = Paint.Align.CENTER
                                }
                                pCanvas.withRotation(-35f, outW / 2f, outH / 2f) {
                                    drawText(watermarkText.trim(), outW / 2f, outH / 2f, wmPaint)
                                }
                            }
                            if (addPageNumbers) {
                                val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = Color.argb(190, 23, 21, 43)
                                    textSize = (outH / 52f).coerceIn(11f, 20f)
                                    textAlign = Paint.Align.CENTER
                                }
                                pCanvas.drawText("Page 1 of $totalOut", outW / 2f, outH - (numPaint.textSize * 1.4f), numPaint)
                            }
                        }
                        doc.finishPage(pdfPage)
                        rendered.recycle()
                    }
                    val outFile = File(context.cacheDir, "ToolVerse_${outputPrefix}_${System.currentTimeMillis()}.pdf")
                    FileOutputStream(outFile).use { doc.writeTo(it) }
                    PdfOutputResult(outFile, selected.size, outFile.length(), preview)
                }
            }
        } finally {
            doc.close()
            tmp.delete()
        }
    }

    fun imagesToPdf(
        context: Context,
        uris: List<Uri>,
        pageWidth: Int = 595,
        pageHeight: Int = 842,
        margin: Float = 24f
    ): Result<PdfOutputResult> = runCatching {
        require(uris.isNotEmpty()) { "Please select at least 1 photo." }
        val doc = PdfDocument()
        var preview: Bitmap? = null
        var count = 0
        try {
            uris.take(40).forEach { uri ->
                val bmp = MediaProcessingEngine.decodeBitmap(context, uri, 1600).getOrThrow().first
                count++
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, count).create())
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                val availW = pageWidth - margin * 2f
                val availH = pageHeight - margin * 2f
                val scale = minOf(availW / bmp.width.toFloat(), availH / bmp.height.toFloat())
                val drawW = bmp.width * scale
                val drawH = bmp.height * scale
                val left = (pageWidth - drawW) / 2f
                val top = (pageHeight - drawH) / 2f
                val dest = RectF(left, top, left + drawW, top + drawH)
                canvas.drawBitmap(bmp, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
                doc.finishPage(page)
                if (preview == null) preview = bmp.copy(Bitmap.Config.ARGB_8888, false)
                bmp.recycle()
            }
            val outFile = File(context.cacheDir, "ToolVerse_Images_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            PdfOutputResult(outFile, count, outFile.length(), preview)
        } finally {
            doc.close()
        }
    }

    fun renderPdfToJpgs(
        context: Context,
        sourceUri: Uri,
        quality: Int = 88,
        scale: Float = 1.5f,
        maxPages: Int = 30
    ): Result<PdfToJpgResult> = runCatching {
        val tmp = copyUriToTempPdf(context, sourceUri, "pdf2jpg")
        val outFiles = mutableListOf<File>()
        var preview: Bitmap? = null
        var totalBytes = 0L
        try {
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = minOf(renderer.pageCount, maxPages)
                    require(count > 0) { "This PDF contains no readable pages." }
                    val safeScale = scale.coerceIn(0.6f, 2.5f)
                    val safeQuality = quality.coerceIn(40, 100)
                    val stamp = System.currentTimeMillis()
                    for (i in 0 until count) {
                        val page = renderer.openPage(i)
                        val w = (page.width * safeScale).toInt().coerceIn(320, 2200)
                        val h = (page.height * safeScale).toInt().coerceIn(320, 2800)
                        val bmp = createBitmap(w, h)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        if (preview == null) {
                            preview = bmp.copy(Bitmap.Config.ARGB_8888, false)
                        }
                        val outFile = File(context.cacheDir, "ToolVerse_Page_${i + 1}_$stamp.jpg")
                        FileOutputStream(outFile).use { fos ->
                            bmp.compress(Bitmap.CompressFormat.JPEG, safeQuality, fos)
                        }
                        totalBytes += outFile.length()
                        outFiles.add(outFile)
                        bmp.recycle()
                    }
                    PdfToJpgResult(outFiles, renderer.pageCount, preview, totalBytes)
                }
            }
        } finally {
            tmp.delete()
        }
    }

    fun savePdfToDownloads(context: Context, sourceFile: File, displayName: String): Result<String> =
        saveFileToDownloads(context, sourceFile, displayName, "application/pdf")

    fun readExifMetadata(context: Context, uri: Uri): Result<List<Pair<String, String>>> = runCatching {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Could not open selected image.")
        val items = mutableListOf<Pair<String, String>>()
        stream.use { input ->
            val exif = ExifInterface(input)
            fun add(label: String, value: String?) {
                if (!value.isNullOrBlank() && value != "0" && value != "0/1") {
                    items.add(label to value)
                }
            }
            add("Camera Make", exif.getAttribute(ExifInterface.TAG_MAKE))
            add("Camera Model", exif.getAttribute(ExifInterface.TAG_MODEL))
            add("Date Taken", exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: exif.getAttribute(ExifInterface.TAG_DATETIME))
            val w = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
            val h = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
            if (w > 0 && h > 0) items.add("Dimensions" to "${w} × ${h} px")
            add("ISO Speed", exif.getAttribute("PhotographicSensitivity") ?: exif.getAttribute("ISOSpeedRatings"))
            add("Aperture (f-stop)", exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { "f/$it" })
            add("Shutter Speed", exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.let { "${it} s" })
            add("Focal Length", exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.let { "$it mm" })
            add("White Balance", when (exif.getAttributeInt(ExifInterface.TAG_WHITE_BALANCE, -1)) {
                0 -> "Auto"
                1 -> "Manual"
                else -> null
            })
            add("Orientation", when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED)) {
                ExifInterface.ORIENTATION_NORMAL -> "Normal (0°)"
                ExifInterface.ORIENTATION_ROTATE_90 -> "Rotated 90°"
                ExifInterface.ORIENTATION_ROTATE_180 -> "Rotated 180°"
                ExifInterface.ORIENTATION_ROTATE_270 -> "Rotated 270°"
                else -> null
            })
            add("Software", exif.getAttribute(ExifInterface.TAG_SOFTWARE))
            val hasGps = !exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE).isNullOrBlank()
            items.add("GPS Location Tag" to if (hasGps) "Present in file" else "None")
        }
        val sizeBytes = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        if (sizeBytes > 0) items.add(0, "File Size" to MediaProcessingEngine.formatBytes(sizeBytes))
        items
    }

    fun buildFaviconZip(context: Context, source: Bitmap): Result<FaviconBundleResult> = runCatching {
        val sizes = listOf(16, 32, 48, 64, 180, 192, 512)
        val zipFile = File(context.cacheDir, "ToolVerse_Favicons_${System.currentTimeMillis()}.zip")
        val manifest = """
            {
              "name": "My App",
              "short_name": "App",
              "icons": [
                { "src": "favicon-192x192.png", "sizes": "192x192", "type": "image/png" },
                { "src": "favicon-512x512.png", "sizes": "512x512", "type": "image/png" }
              ],
              "theme_color": "#6C4DFF",
              "background_color": "#FFFFFF",
              "display": "standalone"
            }
        """.trimIndent()
        val htmlSnippet = """
            <link rel="icon" type="image/png" sizes="32x32" href="/favicon-32x32.png">
            <link rel="icon" type="image/png" sizes="16x16" href="/favicon-16x16.png">
            <link rel="apple-touch-icon" sizes="180x180" href="/apple-touch-icon.png">
            <link rel="manifest" href="/site.webmanifest">
        """.trimIndent()

        var preview180: Bitmap? = null
        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            sizes.forEach { sz ->
                val scaled = source.scale(sz, sz)
                val bos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.PNG, 100, bos)
                val entryName = if (sz == 180) "apple-touch-icon.png" else "favicon-${sz}x${sz}.png"
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(bos.toByteArray())
                zos.closeEntry()
                if (sz == 180) preview180 = scaled else scaled.recycle()
            }
            zos.putNextEntry(ZipEntry("site.webmanifest"))
            zos.write(manifest.toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("head-snippet.html"))
            zos.write(htmlSnippet.toByteArray())
            zos.closeEntry()
        }
        FaviconBundleResult(zipFile, sizes.size, preview180 ?: source, htmlSnippet)
    }

    fun beautifyScreenshot(
        source: Bitmap,
        theme: BeautifyTheme,
        paddingRatio: Float = 0.08f,
        cornerRadiusRatio: Float = 0.04f
    ): Bitmap {
        val pad = (maxOf(source.width, source.height) * paddingRatio.coerceIn(0.03f, 0.22f)).toInt()
        val outW = source.width + pad * 2
        val outH = source.height + pad * 2
        val out = createBitmap(outW, outH)
        val canvas = Canvas(out)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, outW.toFloat(), outH.toFloat(), theme.colors, null, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), bgPaint)

        val radius = minOf(source.width, source.height) * cornerRadiusRatio.coerceIn(0f, 0.10f)
        val cardRect = RectF(pad.toFloat(), pad.toFloat(), (pad + source.width).toFloat(), (pad + source.height).toFloat())

        // Soft ambient shadow under framed screenshot
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(65, 16, 19, 34)
            maskFilter = android.graphics.BlurMaskFilter((pad * 0.45f).coerceIn(8f, 44f), android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
        canvas.drawRoundRect(
            RectF(cardRect.left, cardRect.top + pad * 0.18f, cardRect.right, cardRect.bottom + pad * 0.22f),
            radius, radius, shadowPaint
        )

        // Rounded clip for screenshot
        canvas.withSave {
            val clipPath = Path().apply { addRoundRect(cardRect, radius, radius, Path.Direction.CW) }
            clipPath(clipPath)
            drawBitmap(source, pad.toFloat(), pad.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))
        }

        // Thin glossy border around screenshot
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (outW / 320f).coerceIn(1.5f, 4f)
            color = Color.argb(90, 255, 255, 255)
        }
        canvas.drawRoundRect(cardRect, radius, radius, strokePaint)
        return out
    }

    private fun copyUriToTempPdf(context: Context, uri: Uri, tag: String): File {
        val file = File(context.cacheDir, "tv_${tag}_${System.nanoTime()}.pdf")
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Could not open selected PDF.")
        input.use { inp -> FileOutputStream(file).use { out -> inp.copyTo(out) } }
        return file
    }

    fun saveFileToDownloads(context: Context, sourceFile: File, displayName: String, mimeType: String): Result<String> = runCatching {
        require(sourceFile.exists() && sourceFile.length() > 0L) { "Output file is empty or missing." }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ToolVerse")
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to save file to Downloads.")
            context.contentResolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { it.copyTo(out) }
            } ?: throw IllegalStateException("Unable to open Downloads output stream.")
            "Saved to Downloads/ToolVerse/$displayName"
        } else {
            val appDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir, "ToolVerse")
            appDir.mkdirs()
            val dest = File(appDir, displayName)
            sourceFile.copyTo(dest, overwrite = true)
            "Saved to app Downloads: ToolVerse/$displayName"
        }
    }
}
