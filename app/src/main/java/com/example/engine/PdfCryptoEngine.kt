package com.example.engine

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import java.io.File
import java.io.FileOutputStream

data class PdfCryptoResult(
    val outputFile: File,
    val pageCount: Int,
    val sizeBytes: Long,
    val summary: String
)

object PdfCryptoEngine {

    @Volatile
    private var initialized = false

    private fun ensureInit(context: Context) {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    initialized = true
                }
            }
        }
    }

    /**
     * Encrypts a PDF locally with real standard PDF AES-256 or AES-128 encryption via Apache PDFBox.
     */
    fun protectPdf(
        context: Context,
        pdfUri: Uri,
        userPassword: String,
        ownerPassword: String = "",
        keyLengthBits: Int = 256,
        allowPrint: Boolean = true,
        allowCopy: Boolean = false,
        allowModify: Boolean = false
    ): Result<PdfCryptoResult> = runCatching {
        ensureInit(context)
        require(userPassword.isNotEmpty()) { "Please enter an open password." }
        val effectiveOwner = ownerPassword.ifBlank { userPassword }
        val safeBits = if (keyLengthBits == 128) 128 else 256

        val input = context.contentResolver.openInputStream(pdfUri)
            ?: throw IllegalArgumentException("Could not open selected PDF.")
        input.use { inp ->
            PDDocument.load(inp).use { doc ->
                if (doc.isEncrypted) {
                    throw IllegalStateException("This PDF is already encrypted. Unlock it first before applying a new password.")
                }
                val ap = AccessPermission().apply {
                    setCanPrint(allowPrint)
                    setCanPrintDegraded(allowPrint)
                    setCanExtractContent(allowCopy)
                    setCanExtractForAccessibility(true)
                    setCanModify(allowModify)
                    setCanModifyAnnotations(allowModify)
                    setCanFillInForm(allowModify)
                    setCanAssembleDocument(allowModify)
                }
                val policy = StandardProtectionPolicy(effectiveOwner, userPassword, ap).apply {
                    encryptionKeyLength = safeBits
                    permissions = ap
                    setPreferAES(true)
                }
                doc.protect(policy)
                val outFile = File(context.cacheDir, "ToolVerse_Protected_${System.currentTimeMillis()}.pdf")
                FileOutputStream(outFile).use { out -> doc.save(out) }
                PdfCryptoResult(
                    outputFile = outFile,
                    pageCount = doc.numberOfPages,
                    sizeBytes = outFile.length(),
                    summary = "Encrypted with AES-$safeBits (${doc.numberOfPages} page(s))"
                )
            }
        }
    }

    /**
     * Removes password protection from an owned encrypted PDF using the known password locally.
     */
    fun unlockPdf(
        context: Context,
        pdfUri: Uri,
        password: String
    ): Result<PdfCryptoResult> = runCatching {
        ensureInit(context)
        require(password.isNotEmpty()) { "Enter the PDF's current password." }
        val input = context.contentResolver.openInputStream(pdfUri)
            ?: throw IllegalArgumentException("Could not open selected PDF.")
        input.use { inp ->
            val doc = try {
                PDDocument.load(inp, password)
            } catch (_: InvalidPasswordException) {
                throw IllegalArgumentException("Incorrect password for this PDF.")
            }
            doc.use {
                val wasEncrypted = it.isEncrypted
                it.setAllSecurityToBeRemoved(true)
                val outFile = File(context.cacheDir, "ToolVerse_Unlocked_${System.currentTimeMillis()}.pdf")
                FileOutputStream(outFile).use { out -> it.save(out) }
                PdfCryptoResult(
                    outputFile = outFile,
                    pageCount = it.numberOfPages,
                    sizeBytes = outFile.length(),
                    summary = if (wasEncrypted) "Decrypted cleanly (${it.numberOfPages} page(s))" else "PDF had no password; saved clean copy (${it.numberOfPages} page(s))"
                )
            }
        }
    }
}
