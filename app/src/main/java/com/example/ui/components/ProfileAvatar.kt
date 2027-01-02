package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.TvGradients
import java.io.ByteArrayOutputStream
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val DATA_URI_PREFIX = "data:image/"
private const val MAX_AVATAR_BYTES = 350_000
private const val TARGET_AVATAR_PX = 256

/**
 * Resolves the effective avatar source string following the convention:
 * - null profile photo -> fall back to default Google photo URL
 * - "" (empty string)  -> user explicitly removed photo (show monogram)
 * - non-blank string   -> custom data URI or remote URL
 */
fun resolveEffectivePhotoUrl(profilePhotoUrl: String?, fallbackPhotoUrl: String?): String? =
    when {
        profilePhotoUrl == null -> fallbackPhotoUrl?.takeIf { it.isNotBlank() }
        profilePhotoUrl.isBlank() -> null
        else -> profilePhotoUrl
    }

/**
 * Converts a photo source (HTTPS URL or base64 data URI) into a Coil-compatible model.
 */
@Composable
fun rememberAvatarImageModel(photoSource: String?): Any? = remember(photoSource) {
    if (photoSource.isNullOrBlank()) return@remember null
    if (photoSource.startsWith(DATA_URI_PREFIX)) {
        val commaIndex = photoSource.indexOf(',')
        if (commaIndex == -1 || commaIndex >= photoSource.length - 1) return@remember null
        try {
            val bytes = Base64.decode(photoSource.substring(commaIndex + 1), Base64.DEFAULT)
            if (bytes.isNotEmpty() && bytes.size <= MAX_AVATAR_BYTES) bytes else null
        } catch (_: Exception) {
            null
        }
    } else {
        photoSource
    }
}

/**
 * Shared circular avatar with gradient ring supporting remote URLs, base64 data URIs,
 * and clean monogram fallback.
 */
@Composable
fun ProfileAvatar(
    displayName: String,
    photoSource: String?,
    size: Dp,
    ringWidth: Dp = 2.dp,
    initialStyle: TextStyle = MaterialTheme.typography.titleLarge,
    contentDescription: String = "Profile photo",
    modifier: Modifier = Modifier
) {
    val model = rememberAvatarImageModel(photoSource)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(TvGradients.Primary)
            .padding(ringWidth),
        contentAlignment = Alignment.Center
    ) {
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayName.trim().firstOrNull()?.uppercase() ?: "T",
                    style = initialStyle,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * Safely decodes a picked image URI (via zero-permission Android Photo Picker),
 * center-crops it to a 256×256 square, and compresses it to a compact JPEG data URI
 * suitable for both Firestore profile sync and local guest storage.
 */
suspend fun encodePickedAvatarDataUri(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        try {
            val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val maxDim = maxOf(info.size.width, info.size.height)
                    if (maxDim > TARGET_AVATAR_PX * 2) {
                        val scale = (TARGET_AVATAR_PX * 2f) / maxDim
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                decodeLegacySampledBitmap(context, uri)
            } ?: return@withContext null

            val side = min(rawBitmap.width, rawBitmap.height).coerceAtLeast(1)
            val left = (rawBitmap.width - side) / 2
            val top = (rawBitmap.height - side) / 2
            val square = Bitmap.createBitmap(rawBitmap, left, top, side, side)
            val resized = if (side != TARGET_AVATAR_PX) {
                Bitmap.createScaledBitmap(square, TARGET_AVATAR_PX, TARGET_AVATAR_PX, true)
            } else {
                square
            }

            var quality = 82
            val out = ByteArrayOutputStream()
            do {
                out.reset()
                resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
                quality -= 12
            } while (out.size() > 140_000 && quality >= 34)

            if (resized !== square) resized.recycle()
            if (square !== rawBitmap) square.recycle()
            rawBitmap.recycle()

            val bytes = out.toByteArray()
            if (bytes.isEmpty() || bytes.size > MAX_AVATAR_BYTES) return@withContext null
            "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

private fun decodeLegacySampledBitmap(context: Context, uri: Uri): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, bounds)
    }
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > TARGET_AVATAR_PX * 2 ||
        bounds.outHeight / sampleSize > TARGET_AVATAR_PX * 2
    ) {
        sampleSize *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, opts)
    }
}
