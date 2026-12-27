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
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.engine.MediaProcessingEngine
import com.example.engine.PdfAndImageStudioEngine
import com.example.engine.PdfCryptoEngine
import com.example.engine.PdfCryptoResult
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.theme.TvSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PdfPasswordProtectWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var keyBits by remember { mutableIntStateOf(256) }
    var allowPrint by remember { mutableStateOf(true) }
    var allowCopy by remember { mutableStateOf(false) }
    var allowModify by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PdfCryptoResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { pdfUri = uri; result = null; errorMsg = null }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = { picker.launch(arrayOf("application/pdf")) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pdf_lock_pick_btn")
        ) {
            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (pdfUri == null) "Select PDF to Encrypt" else "PDF Selected ✓")
        }
        OutlinedTextField(
            value = password,
            onValueChange = { password = it; errorMsg = null },
            label = { Text("Open Password") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = if (showPassword) "Hide password" else "Show password")
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("pdf_lock_pwd_input")
        )
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; errorMsg = null },
            label = { Text("Confirm Password") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("pdf_lock_confirm_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = keyBits == 256, onClick = { keyBits = 256 }, label = { Text("AES-256 (Strongest)") })
            FilterChip(selected = keyBits == 128, onClick = { keyBits = 128 }, label = { Text("AES-128") })
        }
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allowPrint, onCheckedChange = { allowPrint = it })
                    Text("Allow printing", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allowCopy, onCheckedChange = { allowCopy = it })
                    Text("Allow text/image copying", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allowModify, onCheckedChange = { allowModify = it })
                    Text("Allow editing & annotations", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        GradientPrimaryButton(
            text = if (isBusy) "Encrypting PDF..." else "Encrypt with AES-$keyBits",
            leadingIcon = Icons.Outlined.Lock,
            enabled = !isBusy && pdfUri != null && password.isNotEmpty(),
            isLoading = isBusy,
            onClick = {
                val uri = pdfUri ?: return@GradientPrimaryButton
                if (password != confirmPassword) {
                    errorMsg = "Passwords do not match."; return@GradientPrimaryButton
                }
                isBusy = true; errorMsg = null; result = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        PdfCryptoEngine.protectPdf(
                            context = context,
                            pdfUri = uri,
                            userPassword = password,
                            keyLengthBits = keyBits,
                            allowPrint = allowPrint,
                            allowCopy = allowCopy,
                            allowModify = allowModify
                        )
                    }
                    isBusy = false
                    res.onSuccess { result = it; onToast(it.summary) }
                        .onFailure { errorMsg = it.message ?: "Encryption failed." }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("pdf_lock_run_btn")
        )
        errorMsg?.let {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(14.dp))
            }
        }
        result?.let { out ->
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, TvSuccess.copy(alpha = 0.5f))) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(out.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = TvSuccess)
                    Text("Size: ${MediaProcessingEngine.formatBytes(out.sizeBytes)} • Processed 100% on-device", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val msg = withContext(Dispatchers.IO) {
                                    PdfAndImageStudioEngine.savePdfToDownloads(context, out.outputFile, out.outputFile.name)
                                }
                                onToast(msg.getOrElse { it.message ?: "Save failed" })
                            }
                        },
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Encrypted PDF to Downloads")
                    }
                }
            }
        }
    }
}

@Composable
fun PdfUnlockWorkspace(onToast: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pdfUri by remember { mutableStateOf<Uri?>(null) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PdfCryptoResult?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { pdfUri = uri; result = null; errorMsg = null }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = { picker.launch(arrayOf("application/pdf")) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pdf_unlock_pick_btn")
        ) {
            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (pdfUri == null) "Select Protected PDF" else "PDF Selected ✓")
        }
        OutlinedTextField(
            value = password,
            onValueChange = { password = it; errorMsg = null },
            label = { Text("Current PDF Password") },
            singleLine = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = if (showPassword) "Hide password" else "Show password")
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("pdf_unlock_pwd_input")
        )
        Text(
            "Only unlock PDFs you own or have permission to access. Your file and password stay on your device.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        GradientPrimaryButton(
            text = if (isBusy) "Unlocking PDF..." else "Remove Password Protection",
            leadingIcon = Icons.Outlined.LockOpen,
            enabled = !isBusy && pdfUri != null && password.isNotEmpty(),
            isLoading = isBusy,
            onClick = {
                val uri = pdfUri ?: return@GradientPrimaryButton
                isBusy = true; errorMsg = null; result = null
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        PdfCryptoEngine.unlockPdf(context, uri, password)
                    }
                    isBusy = false
                    res.onSuccess { result = it; onToast(it.summary) }
                        .onFailure { errorMsg = it.message ?: "Unlock failed." }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("pdf_unlock_run_btn")
        )
        errorMsg?.let {
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(14.dp))
            }
        }
        result?.let { out ->
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, TvSuccess.copy(alpha = 0.5f))) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(out.summary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = TvSuccess)
                    Text("Size: ${MediaProcessingEngine.formatBytes(out.sizeBytes)} • Processed 100% on-device", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val msg = withContext(Dispatchers.IO) {
                                    PdfAndImageStudioEngine.savePdfToDownloads(context, out.outputFile, out.outputFile.name)
                                }
                                onToast(msg.getOrElse { it.message ?: "Save failed" })
                            }
                        },
                        shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Unlocked PDF to Downloads")
                    }
                }
            }
        }
    }
}
