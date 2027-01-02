package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class NormalizedRect(val left: Float, val top: Float, val right: Float, val bottom: Float)

object DocumentStudioEngine {

    private fun copyUriToTemp(context: Context, uri: Uri, ext: String): File {
        val f = File(context.cacheDir, "tv_doc_${System.nanoTime()}.$ext")
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Unable to open selected file.")
        input.use { inp -> FileOutputStream(f).use { out -> inp.copyTo(out) } }
        return f
    }

    fun getPdfPageCount(context: Context, uri: Uri): Result<Int> = runCatching {
        val tmp = copyUriToTemp(context, uri, "pdf")
        try {
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            }
        } finally { tmp.delete() }
    }

    fun renderPdfPageBitmap(context: Context, uri: Uri, pageIndex: Int, maxDim: Int = 1100): Result<Bitmap> = runCatching {
        val tmp = copyUriToTemp(context, uri, "pdf")
        try {
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    require(renderer.pageCount > 0) { "PDF has no pages." }
                    val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIdx).use { page ->
                        val scale = (maxDim.toFloat() / maxOf(page.width, page.height).coerceAtLeast(1)).coerceAtMost(2.0f)
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = createBitmap(w, h)
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        } finally { tmp.delete() }
    }

    fun applySignatureToPdf(
        context: Context,
        pdfUri: Uri,
        signatureBitmap: Bitmap,
        targetPageIndex: Int,
        signerName: String,
        includeDate: Boolean
    ): Result<PdfOutputResult> = runCatching {
        val tmp = copyUriToTemp(context, pdfUri, "pdf")
        val doc = PdfDocument()
        var preview: Bitmap? = null
        try {
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    require(renderer.pageCount > 0) { "PDF contains no pages." }
                    val signPageIdx = targetPageIndex.coerceIn(0, renderer.pageCount - 1)
                    for (i in 0 until renderer.pageCount.coerceAtMost(40)) {
                        renderer.openPage(i).use { page ->
                            val w = page.width.coerceAtLeast(1)
                            val h = page.height.coerceAtLeast(1)
                            val scale = 2.0f
                            val bmp = createBitmap((w * scale).toInt(), (h * scale).toInt())
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            if (i == signPageIdx) {
                                val c = Canvas(bmp)
                                val sigW = bmp.width * 0.30f
                                val aspect = signatureBitmap.height.toFloat() / signatureBitmap.width.coerceAtLeast(1).toFloat()
                                val sigH = (sigW * aspect).coerceAtMost(bmp.height * 0.14f)
                                val left = bmp.width - sigW - bmp.width * 0.06f
                                val top = bmp.height - sigH - bmp.height * 0.08f
                                c.drawBitmap(signatureBitmap, null, RectF(left, top, left + sigW, top + sigH), Paint(Paint.FILTER_BITMAP_FLAG))

                                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = Color.argb(180, 30, 41, 59)
                                    strokeWidth = 2f
                                }
                                c.drawLine(left, top + sigH + 4f, left + sigW, top + sigH + 4f, linePaint)

                                val caption = buildString {
                                    if (signerName.isNotBlank()) append(signerName.trim())
                                    if (includeDate) {
                                        if (isNotEmpty()) append(" • ")
                                        append(SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date()))
                                    }
                                }
                                if (caption.isNotBlank()) {
                                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                        color = Color.rgb(30, 41, 59)
                                        textSize = (bmp.width * 0.018f).coerceIn(14f, 28f)
                                    }
                                    c.drawText(caption, left, top + sigH + tp.textSize + 8f, tp)
                                }
                                preview = bmp.copy(Bitmap.Config.ARGB_8888, false)
                            }

                            val outPage = doc.startPage(PdfDocument.PageInfo.Builder(w, h, i + 1).create())
                            outPage.canvas.drawBitmap(bmp, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                            doc.finishPage(outPage)
                            bmp.recycle()
                        }
                    }
                }
            }
            val outFile = File(context.cacheDir, "ToolVerse_Signed_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            PdfOutputResult(outFile, doc.pages.size, outFile.length(), preview)
        } finally {
            doc.close()
            tmp.delete()
        }
    }

    /**
     * Burns permanent opaque black redaction rectangles directly into rasterized PDF pixels so
     * redacted text is completely unrecoverable in the exported document.
     */
    fun redactPdf(
        context: Context,
        pdfUri: Uri,
        redactionsByPage: Map<Int, List<NormalizedRect>>
    ): Result<PdfOutputResult> = runCatching {
        val tmp = copyUriToTemp(context, pdfUri, "pdf")
        val doc = PdfDocument()
        var preview: Bitmap? = null
        try {
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    require(renderer.pageCount > 0) { "PDF has no pages." }
                    for (i in 0 until renderer.pageCount.coerceAtMost(40)) {
                        renderer.openPage(i).use { page ->
                            val w = page.width.coerceAtLeast(1)
                            val h = page.height.coerceAtLeast(1)
                            val scale = 2.0f
                            val bmp = createBitmap((w * scale).toInt(), (h * scale).toInt())
                            val c = Canvas(bmp)
                            c.drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                            val blackPaint = Paint().apply { color = Color.BLACK; style = Paint.Style.FILL }
                            redactionsByPage[i].orEmpty().forEach { r ->
                                c.drawRect(
                                    r.left.coerceIn(0f, 1f) * bmp.width,
                                    r.top.coerceIn(0f, 1f) * bmp.height,
                                    r.right.coerceIn(0f, 1f) * bmp.width,
                                    r.bottom.coerceIn(0f, 1f) * bmp.height,
                                    blackPaint
                                )
                            }
                            if (preview == null && !redactionsByPage[i].isNullOrEmpty()) {
                                preview = bmp.copy(Bitmap.Config.ARGB_8888, false)
                            } else if (preview == null && i == 0) {
                                preview = bmp.copy(Bitmap.Config.ARGB_8888, false)
                            }

                            val outPage = doc.startPage(PdfDocument.PageInfo.Builder(w, h, i + 1).create())
                            outPage.canvas.drawBitmap(bmp, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                            doc.finishPage(outPage)
                            bmp.recycle()
                        }
                    }
                }
            }
            val outFile = File(context.cacheDir, "ToolVerse_Redacted_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            PdfOutputResult(outFile, doc.pages.size, outFile.length(), preview)
        } finally {
            doc.close()
            tmp.delete()
        }
    }

    /**
     * Parses a .docx OOXML zip archive and lays out paragraphs cleanly into a multi-page A4 PDF.
     */
    fun convertDocxToPdf(context: Context, docxUri: Uri): Result<PdfOutputResult> = runCatching {
        val tmp = copyUriToTemp(context, docxUri, "docx")
        var documentXml: String? = null
        try {
            ZipInputStream(tmp.inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        documentXml = zis.bufferedReader(Charsets.UTF_8).readText()
                        break
                    }
                    entry = zis.nextEntry
                }
            }
        } finally { tmp.delete() }

        val xml = documentXml ?: throw IllegalArgumentException("Selected file is not a valid .docx Word document.")
        val paragraphs = mutableListOf<String>()
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(xml))
        val cur = StringBuilder()
        var inText = false
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name.substringAfter(':')
                    if (name == "t") inText = true
                    else if (name == "br") cur.append('\n')
                    else if (name == "tab") cur.append("    ")
                }
                XmlPullParser.TEXT -> if (inText) cur.append(parser.text)
                XmlPullParser.END_TAG -> {
                    val name = parser.name.substringAfter(':')
                    if (name == "t") inText = false
                    else if (name == "p") {
                        paragraphs.add(cur.toString())
                        cur.clear()
                    }
                }
            }
            ev = parser.next()
        }
        val text = paragraphs.joinToString("\n\n").trim()
        require(text.isNotBlank()) { "Document contains no readable text." }
        renderTextToPdf(context, text, "ToolVerse_WordToPdf_${System.currentTimeMillis()}.pdf")
    }

    fun renderTextToPdf(context: Context, fullText: String, fileName: String): PdfOutputResult {
        val pageW = 595
        val pageH = 842
        val margin = 48
        val contentW = pageW - margin * 2
        val contentH = pageH - margin * 2
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(23, 21, 43)
            textSize = 11.5f
            typeface = Typeface.SANS_SERIF
        }
        val layout = StaticLayout.Builder.obtain(fullText, 0, fullText.length, paint, contentW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.25f)
            .build()

        val doc = PdfDocument()
        try {
            var lineStart = 0
            var pageNum = 1
            while (lineStart < layout.lineCount) {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                val c = page.canvas
                c.drawColor(Color.WHITE)
                val startY = layout.getLineTop(lineStart)
                var lineEnd = lineStart
                while (lineEnd < layout.lineCount && layout.getLineBottom(lineEnd) - startY <= contentH) {
                    lineEnd++
                }
                if (lineEnd == lineStart) lineEnd++
                val bottomY = layout.getLineBottom(lineEnd - 1)
                c.withTranslation(margin.toFloat(), margin.toFloat() - startY.toFloat()) {
                    clipRect(0, startY, contentW, bottomY)
                    layout.draw(this)
                }
                doc.finishPage(page)
                lineStart = lineEnd
                pageNum++
            }
            val outFile = File(context.cacheDir, fileName)
            FileOutputStream(outFile).use { doc.writeTo(it) }
            return PdfOutputResult(outFile, pageNum - 1, outFile.length(), null)
        } finally {
            doc.close()
        }
    }

    /**
     * Converts each PDF page into a valid PowerPoint (.pptx) OOXML slide deck using native XML + JPEG slides.
     */
    fun convertPdfToPptx(context: Context, pdfUri: Uri, maxSlides: Int = 20): Result<File> = runCatching {
        val tmp = copyUriToTemp(context, pdfUri, "pdf")
        val slideJpegs = mutableListOf<ByteArray>()
        try {
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    require(renderer.pageCount > 0) { "PDF has no pages." }
                    for (i in 0 until renderer.pageCount.coerceAtMost(maxSlides)) {
                        renderer.openPage(i).use { page ->
                            val maxDim = 1280f
                            val scale = maxDim / maxOf(page.width, page.height).coerceAtLeast(1)
                            val bmp = createBitmap(
                                (page.width * scale).toInt().coerceAtLeast(1),
                                (page.height * scale).toInt().coerceAtLeast(1)
                            )
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            val bos = ByteArrayOutputStream()
                            bmp.compress(Bitmap.CompressFormat.JPEG, 86, bos)
                            slideJpegs.add(bos.toByteArray())
                            bmp.recycle()
                        }
                    }
                }
            }
        } finally { tmp.delete() }

        val outFile = File(context.cacheDir, "ToolVerse_Slides_${System.currentTimeMillis()}.pptx")
        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun putText(path: String, xml: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            fun putBytes(path: String, data: ByteArray) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(data)
                zos.closeEntry()
            }

            val slideOverrides = slideJpegs.indices.joinToString("") { i ->
                """<Override PartName="/ppt/slides/slide${i + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.slide+xml"/>"""
            }
            putText(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Default Extension="jpg" ContentType="image/jpeg"/>
<Override PartName="/ppt/presentation.xml" ContentType="application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"/>
$slideOverrides
</Types>"""
            )
            putText(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="ppt/presentation.xml"/>
</Relationships>"""
            )
            val sldIds = slideJpegs.indices.joinToString("") { i ->
                """<p:sldId id="${256 + i}" r:id="rId${i + 1}"/>"""
            }
            putText(
                "ppt/presentation.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:presentation xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
<p:sldIdLst>$sldIds</p:sldIdLst>
<p:sldSz cx="12192000" cy="6858000" type="screen16x9"/>
<p:notesSz cx="6858000" cy="9144000"/>
</p:presentation>"""
            )
            val presRels = slideJpegs.indices.joinToString("") { i ->
                """<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/slide" Target="slides/slide${i + 1}.xml"/>"""
            }
            putText(
                "ppt/_rels/presentation.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$presRels</Relationships>"""
            )
            slideJpegs.forEachIndexed { i, jpeg ->
                val idx = i + 1
                putBytes("ppt/media/image$idx.jpg", jpeg)
                putText(
                    "ppt/slides/_rels/slide$idx.xml.rels",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/image$idx.jpg"/>
</Relationships>"""
                )
                putText(
                    "ppt/slides/slide$idx.xml",
                    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<p:sld xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main">
<p:cSld><p:spTree>
<p:nvGrpSpPr><p:cNvPr id="1" name=""/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>
<p:grpSpPr/>
<p:pic>
<p:nvPicPr><p:cNvPr id="2" name="Slide$idx"/><p:cNvPicPr/><p:nvPr/></p:nvPicPr>
<p:blipFill><a:blip r:embed="rId1"/><a:stretch><a:fillRect/></a:stretch></p:blipFill>
<p:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="12192000" cy="6858000"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></p:spPr>
</p:pic>
</p:spTree></p:cSld>
</p:sld>"""
                )
            }
        }
        outFile
    }

    /**
     * Packages extracted plain text into a valid Microsoft Word / Google Docs compatible .docx file.
     */
    fun buildDocxFromText(context: Context, text: String): Result<File> = runCatching {
        fun esc(s: String) = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
        val paragraphsXml = text.lines().joinToString("") { line ->
            """<w:p><w:r><w:t xml:space="preserve">${esc(line)}</w:t></w:r></w:p>"""
        }
        val outFile = File(context.cacheDir, "ToolVerse_Document_${System.currentTimeMillis()}.docx")
        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun put(path: String, xml: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            put(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""
            )
            put(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
            )
            put(
                "word/document.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
<w:body>$paragraphsXml<w:sectPr/></w:body>
</w:document>"""
            )
        }
        outFile
    }

    /**
     * Extracts text or CSV tables from PDF pages using Gemini Multimodal via Firebase AI Logic.
     */
    suspend fun extractPdfWithGemini(
        context: Context,
        pdfUri: Uri,
        asCsvTable: Boolean,
        maxPages: Int = 4
    ): Result<String> {
        val pageBitmaps = mutableListOf<Bitmap>()
        val tmp = try {
            copyUriToTemp(context, pdfUri, "pdf")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.failure(e)
        }
        try {
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) {
                        return Result.failure(IllegalArgumentException("PDF has no pages."))
                    }
                    for (i in 0 until renderer.pageCount.coerceAtMost(maxPages)) {
                        renderer.openPage(i).use { page ->
                            val maxDim = 1200f
                            val scale = maxDim / maxOf(page.width, page.height).coerceAtLeast(1)
                            val bmp = createBitmap(
                                (page.width * scale).toInt().coerceAtLeast(1),
                                (page.height * scale).toInt().coerceAtLeast(1)
                            )
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            pageBitmaps.add(bmp)
                        }
                    }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            pageBitmaps.forEach { it.recycle() }
            throw e
        } catch (e: Exception) {
            pageBitmaps.forEach { it.recycle() }
            return Result.failure(e)
        } finally { tmp.delete() }

        val instruction = if (asCsvTable) {
            "Extract all tables and structured rows from these PDF pages strictly as clean CSV (comma-separated values). Quote cells containing commas. Do not wrap in markdown fences or add commentary."
        } else {
            "Perform accurate OCR and transcribe all readable text from these PDF pages preserving paragraphs, headings, and bullet structure. Do not add commentary."
        }
        return try {
            val inputContent = content("user") {
                pageBitmaps.forEach { image(it) }
                text(instruction)
            }
            val raw = com.example.firebase.AiClientHelper.streamMultimodalWithFallback(inputContent)
            val txt = com.example.firebase.AiClientHelper.stripFileCodeFence(raw)
            if (txt.isEmpty()) Result.failure(IllegalStateException("No readable text returned from the PDF pages."))
            else Result.success(txt)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(com.example.firebase.AiClientHelper.formatAiError(e), e))
        } finally {
            pageBitmaps.forEach { it.recycle() }
        }
    }
}
