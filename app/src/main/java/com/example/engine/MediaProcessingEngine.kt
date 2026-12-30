package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.core.graphics.scale
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

enum class ImageFilterPreset(val label: String) {
    ORIGINAL("Original"), GRAYSCALE("B&W"), SEPIA("Sepia"), WARM("Warm"), COOL("Cool"), INVERT("Invert"), HIGH_CONTRAST("Punch")
}

data class ProcessedImageResult(val bitmap: Bitmap, val bytes: ByteArray, val width: Int, val height: Int, val formatName: String)
data class CompressedPdfResult(val outputFile: File, val pageCount: Int, val originalBytes: Long, val compressedBytes: Long, val previewBitmap: Bitmap?)

object MediaProcessingEngine {

    fun decodeBitmap(context: Context, uri: Uri, maxDim: Int = 2048): Result<Pair<Bitmap, Long>> = try {
        val sizeBytes = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        var sample = 1
        while (boundsOpts.outWidth / sample > maxDim || boundsOpts.outHeight / sample > maxDim) sample *= 2
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return Result.failure(IllegalArgumentException("Could not decode image."))
        Result.success(bmp to sizeBytes)
    } catch (e: Exception) { Result.failure(e) }

    fun resizeAndCompress(source: Bitmap, targetWidth: Int, targetHeight: Int, format: Bitmap.CompressFormat, quality: Int): ProcessedImageResult {
        val w = targetWidth.coerceIn(16, 4096)
        val h = targetHeight.coerceIn(16, 4096)
        val scaled = source.scale(w, h)
        val bos = ByteArrayOutputStream()
        scaled.compress(format, quality.coerceIn(10, 100), bos)
        val label = when {
            format == Bitmap.CompressFormat.PNG -> "PNG"
            format.name.startsWith("WEBP") -> "WEBP"
            else -> "JPEG"
        }
        return ProcessedImageResult(scaled, bos.toByteArray(), w, h, label)
    }

    fun applyFilterAndTransform(source: Bitmap, preset: ImageFilterPreset, rotateDegrees: Float = 0f, watermarkText: String = ""): Bitmap {
        val rotated = if (rotateDegrees != 0f) {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, Matrix().apply { postRotate(rotateDegrees) }, true)
        } else source
        val out = createBitmap(rotated.width, rotated.height)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cm = when (preset) {
            ImageFilterPreset.ORIGINAL -> null
            ImageFilterPreset.GRAYSCALE -> ColorMatrix().apply { setSaturation(0f) }
            ImageFilterPreset.SEPIA -> ColorMatrix(floatArrayOf(0.393f,0.769f,0.189f,0f,0f, 0.349f,0.686f,0.168f,0f,0f, 0.272f,0.534f,0.131f,0f,0f, 0f,0f,0f,1f,0f))
            ImageFilterPreset.WARM -> ColorMatrix(floatArrayOf(1.12f,0f,0f,0f,14f, 0f,1.03f,0f,0f,6f, 0f,0f,0.90f,0f,-8f, 0f,0f,0f,1f,0f))
            ImageFilterPreset.COOL -> ColorMatrix(floatArrayOf(0.92f,0f,0f,0f,-6f, 0f,1.02f,0f,0f,6f, 0f,0f,1.15f,0f,14f, 0f,0f,0f,1f,0f))
            ImageFilterPreset.INVERT -> ColorMatrix(floatArrayOf(-1f,0f,0f,0f,255f, 0f,-1f,0f,0f,255f, 0f,0f,-1f,0f,255f, 0f,0f,0f,1f,0f))
            ImageFilterPreset.HIGH_CONTRAST -> ColorMatrix(floatArrayOf(1.35f,0f,0f,0f,-38f, 0f,1.35f,0f,0f,-38f, 0f,0f,1.35f,0f,-38f, 0f,0f,0f,1f,0f))
        }
        if (cm != null) paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(rotated, 0f, 0f, paint)
        if (watermarkText.isNotBlank()) {
            val wm = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(170, 255, 255, 255)
                textSize = (out.width / 16f).coerceIn(22f, 84f)
                isFakeBoldText = true
                setShadowLayer(4f, 2f, 2f, Color.argb(140, 0, 0, 0))
            }
            canvas.drawText(watermarkText, (out.width - wm.measureText(watermarkText) - 24f).coerceAtLeast(16f), (out.height - 28f).coerceAtLeast(32f), wm)
        }
        return out
    }

    fun extractDominantColors(bitmap: Bitmap, count: Int = 5): List<String> {
        val tiny = bitmap.scale(24, 24)
        val buckets = mutableMapOf<Int, Int>()
        for (y in 0 until tiny.height) for (x in 0 until tiny.width) {
            val p = tiny[x, y]
            val key = Color.rgb((Color.red(p) / 32) * 32, (Color.green(p) / 32) * 32, (Color.blue(p) / 32) * 32)
            buckets[key] = (buckets[key] ?: 0) + 1
        }
        return buckets.entries.sortedByDescending { it.value }.take(count)
            .map { String.format(java.util.Locale.US, "#%02X%02X%02X", Color.red(it.key), Color.green(it.key), Color.blue(it.key)) }
    }

    fun compressPdf(context: Context, sourceUri: Uri, scaleFactor: Float = 0.72f, jpegQuality: Int = 60, maxPages: Int = 25): Result<CompressedPdfResult> = runCatching {
        val tempIn = File(context.cacheDir, "tv_pdf_in_${System.currentTimeMillis()}.pdf")
        val doc = PdfDocument()
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            context.contentResolver.openInputStream(sourceUri)?.use { inp -> FileOutputStream(tempIn).use { inp.copyTo(it) } }
                ?: throw IllegalArgumentException("Unable to read PDF file.")
            val origSize = tempIn.length()
            pfd = ParcelFileDescriptor.open(tempIn, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            val pages = renderer.pageCount.coerceAtMost(maxPages)
            require(pages > 0) { "This PDF contains no readable pages." }
            var preview: Bitmap? = null
            for (i in 0 until pages) {
                val page = renderer.openPage(i)
                val w = (page.width * scaleFactor.coerceIn(0.35f, 1.0f)).toInt().coerceAtLeast(240)
                val h = (page.height * scaleFactor.coerceIn(0.35f, 1.0f)).toInt().coerceAtLeast(320)
                val bmp = createBitmap(w, h).apply { eraseColor(Color.WHITE) }
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                val bos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(25, 90), bos)
                val bytes = bos.toByteArray()
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: bmp
                if (i == 0) preview = decoded.copy(Bitmap.Config.ARGB_8888, false)
                val outPage = doc.startPage(PdfDocument.PageInfo.Builder(w, h, i + 1).create())
                outPage.canvas.drawBitmap(decoded, 0f, 0f, null)
                doc.finishPage(outPage)
                if (decoded !== bmp) decoded.recycle()
                bmp.recycle()
            }
            val outFile = File(context.cacheDir, "ToolVerse_Compressed_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            CompressedPdfResult(outFile, pages, origSize, outFile.length(), preview)
        } finally {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            runCatching { doc.close() }
            tempIn.delete()
        }
    }

    fun saveImageToGallery(context: Context, bytes: ByteArray, displayName: String, mimeType: String): Result<String> = try {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ToolVerse")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return Result.failure(IllegalStateException("Could not create gallery entry."))
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
        Result.success("Saved to Pictures/ToolVerse/$displayName")
    } catch (e: Exception) { Result.failure(e) }

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(java.util.Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
